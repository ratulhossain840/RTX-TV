// File: RemoteClient.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/RemoteClient.kt

package com.rtx.tv

import android.view.KeyEvent
import com.rtx.tv.proto.RemoteAppLinkLaunchRequest
import com.rtx.tv.proto.RemoteConfigure
import com.rtx.tv.proto.RemoteDeviceInfo
import com.rtx.tv.proto.RemoteEditInfo
import com.rtx.tv.proto.RemoteImeBatchEdit
import com.rtx.tv.proto.RemoteImeObject
import com.rtx.tv.proto.RemoteKeyInject
import com.rtx.tv.proto.RemoteMessage
import com.rtx.tv.proto.RemotePingResponse
import com.rtx.tv.proto.RemoteSetActive
import java.io.IOException
import java.util.concurrent.Executors
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

/** Google TV রিমোট সংযোগ (পোর্ট ৬৪৬৬)। */
class RemoteClient(
    private val certs: CertStore,
    private val host: String,
    private val onReady: () -> Unit,
    private val onClosed: (String) -> Unit
) {
    private val sender = Executors.newSingleThreadExecutor()
    @Volatile private var socket: SSLSocket? = null
    @Volatile private var closed = false
    @Volatile private var imeCounter = 0
    @Volatile private var fieldCounter = 0

    /** সংযোগ কেটে গেলে নিজে থেকেই আবার জোড়া লাগায়। callback গুলো background thread থেকে আসে। */
    fun connect() {
        thread(name = "rtx-remote") {
            var failures = 0
            while (!closed) {
                var reason = "সংযোগ কেটে গেছে"
                var retry = true
                try {
                    val s = certs.openSocket(host, 6466)
                    socket = s
                    s.soTimeout = 40000
                    if (closed) {
                        s.close()
                        break
                    }
                    if (!certs.matches(host, certs.serverCertificate(s))) {
                        certs.forget(host)
                        retry = false
                        throw IOException("টিভির পরিচয় বদলেছে, আবার পেয়ার করুন")
                    }
                    while (!closed) {
                        val message = RemoteMessage.parseDelimitedFrom(s.inputStream) ?: break
                        handle(message)
                        failures = 0
                    }
                } catch (e: Exception) {
                    reason = e.message ?: reason
                } finally {
                    runCatching { socket?.close() }
                }
                if (closed) break
                if (!retry) {
                    onClosed(reason)
                    break
                }
                // এক-দুবারের ছোট বিচ্ছেদ চুপচাপ জোড়া লাগে
                failures++
                if (failures >= 3) onClosed("আবার কানেক্ট হচ্ছে… ($reason)")
                runCatching { Thread.sleep(if (failures == 1) 200L else 2000L) }
            }
        }
    }

    private fun handle(message: RemoteMessage) {
        when {
            message.hasRemoteConfigure() -> send(RemoteMessage.newBuilder().setRemoteConfigure(
                RemoteConfigure.newBuilder().setCode1(FEATURES).setDeviceInfo(
                    RemoteDeviceInfo.newBuilder()
                        .setUnknown1(1).setUnknown2("1")
                        .setPackageName("atvremote").setAppVersion("1.0.0"))))
            message.hasRemoteSetActive() -> send(RemoteMessage.newBuilder()
                .setRemoteSetActive(RemoteSetActive.newBuilder().setActive(FEATURES)))
            message.hasRemotePingRequest() -> send(RemoteMessage.newBuilder()
                .setRemotePingResponse(RemotePingResponse.newBuilder()
                    .setVal1(message.remotePingRequest.val1)))
            message.hasRemoteImeBatchEdit() -> {
                imeCounter = message.remoteImeBatchEdit.imeCounter
                fieldCounter = message.remoteImeBatchEdit.fieldCounter
            }
            message.hasRemoteStart() -> onReady()
        }
    }

    private fun send(message: RemoteMessage.Builder) {
        val built = message.build()
        if (sender.isShutdown) return
        sender.execute {
            try {
                val out = socket?.outputStream ?: return@execute
                built.writeDelimitedTo(out)
                out.flush()
            } catch (e: IOException) {
                runCatching { socket?.close() }
            }
        }
    }

    fun key(keyCode: Int, direction: Int = SHORT) {
        send(RemoteMessage.newBuilder().setRemoteKeyInject(
            RemoteKeyInject.newBuilder().setKeyCode(keyCode).setDirection(direction)))
    }

    /** টিভিতে লেখার ঘর খোলা থাকতে হবে। ইংরেজি অক্ষর key হিসেবে যায়, অন্য ভাষা IME দিয়ে। */
    fun text(value: String) {
        if (value.isEmpty()) return
        val keys = value.map { keyFor(it) }
        if (keys.all { it != null }) {
            keys.forEach {
                key(it!!)
                if (!sender.isShutdown) sender.execute { runCatching { Thread.sleep(30) } }
            }
            return
        }
        val position = value.length - 1
        send(RemoteMessage.newBuilder().setRemoteImeBatchEdit(
            RemoteImeBatchEdit.newBuilder()
                .setImeCounter(imeCounter)
                .setFieldCounter(fieldCounter)
                .addEditInfo(RemoteEditInfo.newBuilder().setInsert(1).setTextFieldStatus(
                    RemoteImeObject.newBuilder()
                        .setStart(position).setEnd(position).setValue(value)))))
    }

    private fun keyFor(char: Char): Int? = when (val c = char.lowercaseChar()) {
        in 'a'..'z' -> KeyEvent.KEYCODE_A + (c - 'a')
        in '0'..'9' -> KeyEvent.KEYCODE_0 + (c - '0')
        ' ' -> KeyEvent.KEYCODE_SPACE
        '.' -> KeyEvent.KEYCODE_PERIOD
        ',' -> KeyEvent.KEYCODE_COMMA
        '-' -> KeyEvent.KEYCODE_MINUS
        '@' -> KeyEvent.KEYCODE_AT
        '/' -> KeyEvent.KEYCODE_SLASH
        else -> null
    }

    fun enter() = key(KeyEvent.KEYCODE_ENTER)

    fun openLink(url: String) {
        send(RemoteMessage.newBuilder().setRemoteAppLinkLaunchRequest(
            RemoteAppLinkLaunchRequest.newBuilder().setAppLink(url)))
    }

    fun close() {
        closed = true
        sender.shutdown()
        thread { runCatching { socket?.close() } }
    }

    companion object {
        const val START_LONG = 1
        const val END_LONG = 2
        const val SHORT = 3
        // PING + KEY + IME + POWER + VOLUME + APP_LINK
        private const val FEATURES = 615
    }
}
