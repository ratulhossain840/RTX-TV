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
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlin.concurrent.thread

/** একই Wi-Fi-তে থাকা টিভি খুঁজে বের করে। */
class Discovery(private val context: Context) {
    data class Tv(val name: String, val host: String)

    private val main = Handler(Looper.getMainLooper())

    fun find(isLg: Boolean, onDone: (List<Tv>) -> Unit) {
        if (isLg) findLg(onDone) else findGoogle(onDone)
    }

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
