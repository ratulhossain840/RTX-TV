// File: Discovery.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/Discovery.kt

package com.rtx.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** একই Wi-Fi-তে থাকা টিভি খুঁজে বের করে। */
class Discovery(private val context: Context) {
    data class Tv(val name: String, val host: String)

    private val main = Handler(Looper.getMainLooper())

    /** দুইভাবে একসাথে খোঁজে: নেটওয়ার্ক ঘোষণা (mDNS/SSDP) এবং প্রতিটি IP-র পোর্ট পরীক্ষা। */
    fun find(isLg: Boolean, onDone: (List<Tv>) -> Unit) {
        var delivered = false
        fun deliver(list: List<Tv>) {
            if (delivered) return
            delivered = true
            onDone(list)
        }
        if (isLg) findLg { deliver(it) } else findGoogle { deliver(it) }
        scan(isLg) { if (it.isNotEmpty()) deliver(it) }
    }

    /** router multicast আটকালেও এই পদ্ধতি কাজ করে। */
    private fun scan(isLg: Boolean, onDone: (List<Tv>) -> Unit) {
        thread {
            val ports = if (isLg) intArrayOf(3001, 3000) else intArrayOf(6466)
            val found = ConcurrentLinkedQueue<String>()
            val pool = Executors.newFixedThreadPool(48)
            for (own in localAddresses()) {
                val prefix = own.substringBeforeLast('.')
                for (last in 1..254) {
                    val ip = "$prefix.$last"
                    if (ip == own) continue
                    pool.execute { if (ports.any { isOpen(ip, it) }) found.add(ip) }
                }
            }
            pool.shutdown()
            pool.awaitTermination(15, TimeUnit.SECONDS)
            val name = if (isLg) "LG webOS TV" else "Google TV"
            val list = found.distinct().map { Tv(name, it) }
            main.post { onDone(list) }
        }
    }

    /** ফোনের WiFi বা hotspot-এর IP (মোবাইল ডেটার IP বাদ)। */
    private fun localAddresses(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && (it.name.contains("wlan") || it.name.startsWith("ap")) }
            .flatMap { it.inetAddresses.toList() }
            .filter { it is Inet4Address && it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
    }.getOrDefault(emptyList())

    private fun isOpen(ip: String, port: Int): Boolean = runCatching {
        Socket().use { it.connect(InetSocketAddress(ip, port), 700) }
    }.isSuccess

    private fun findGoogle(onDone: (List<Tv>) -> Unit) {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val found = LinkedHashMap<String, Tv>()
        val queue = ArrayDeque<NsdServiceInfo>()
        var busy = false

        // Android একসাথে একটির বেশি resolve করতে পারে না, তাই লাইন ধরে
        fun resolveNext() {
            if (busy) return
            val next = queue.removeFirstOrNull() ?: return
            busy = true
            @Suppress("DEPRECATION")
            nsd.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, error: Int) {
                    main.post { busy = false; resolveNext() }
                }

                override fun onServiceResolved(info: NsdServiceInfo) {
                    main.post {
                        @Suppress("DEPRECATION")
                        val ip = info.host?.hostAddress
                        if (ip != null) found[ip] = Tv(info.serviceName, ip)
                        busy = false
                        resolveNext()
                    }
                }
            })
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, error: Int) {}
            override fun onStopDiscoveryFailed(type: String, error: Int) {}
            override fun onServiceLost(info: NsdServiceInfo) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                main.post { queue.add(info); resolveNext() }
            }
        }
        nsd.discoverServices("_androidtvremote2._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
        main.postDelayed({
            runCatching { nsd.stopServiceDiscovery(listener) }
            onDone(found.values.toList())
        }, 6000)
    }

    private fun findLg(onDone: (List<Tv>) -> Unit) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        thread {
            val found = LinkedHashMap<String, Tv>()
            val lock = wifi.createMulticastLock("rtx-tv")
            runCatching {
                lock.acquire()
                DatagramSocket().use { socket ->
                    socket.soTimeout = 1000
                    val search = ("M-SEARCH * HTTP/1.1\r\n" +
                        "HOST: 239.255.255.250:1900\r\n" +
                        "MAN: \"ssdp:discover\"\r\n" +
                        "MX: 2\r\n" +
                        "ST: urn:lge-com:service:webos-second-screen:1\r\n\r\n").toByteArray()
                    val group = InetAddress.getByName("239.255.255.250")
                    repeat(2) { socket.send(DatagramPacket(search, search.size, group, 1900)) }
                    val end = System.currentTimeMillis() + 5000
                    val buffer = ByteArray(2048)
                    while (System.currentTimeMillis() < end) {
                        val reply = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(reply)
                        } catch (e: SocketTimeoutException) {
                            continue
                        }
                        val ip = reply.address.hostAddress ?: continue
                        found[ip] = Tv("LG webOS TV", ip)
                    }
                }
            }
            runCatching { lock.release() }
            main.post { onDone(found.values.toList()) }
        }
    }
}
