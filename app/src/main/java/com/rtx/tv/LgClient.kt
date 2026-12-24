// File: LgClient.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/LgClient.kt

package com.rtx.tv

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/** LG webOS টিভি (SSAP, পোর্ট ৩০০১, পুরনো টিভিতে ৩০০০)। */
class LgClient(
    context: Context,
    private val certs: CertStore,
    private val host: String,
    private val listener: TvListener
) : TvController {
    private val prefs = context.getSharedPreferences("rtx_tv", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val http = buildHttp()
    private var socket: WebSocket? = null
    private var pointer: WebSocket? = null
    private var nextId = 0
    private var playing = true
    private var pairingType = "PIN"
    private var pinSent = false
    @Volatile private var closed = false
    private val reconnect = Runnable { if (!closed) connect() }

    private fun retryLater() {
        ui {
            listener.onStatus("আবার কানেক্ট হচ্ছে…")
            main.removeCallbacks(reconnect)
            main.postDelayed(reconnect, 3000)
        }
    }

    private fun ui(block: () -> Unit) {
        main.post { if (!closed) block() }
    }

    override fun connect() {
        closed = false
        pairingType = "PIN"
        pinSent = false
        socket?.cancel()
        pointer?.cancel()
        pointer = null
        main.removeCallbacks(reconnect)
        listener.onStatus("LG টিভিতে কানেক্ট হচ্ছে…")
        open("wss://$host:3001", true)
    }

    private fun open(url: String, canFallback: Boolean) {
        socket = http.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            private var opened = false

            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened = true
                val cert = response.handshake?.peerCertificates?.firstOrNull() as? X509Certificate
                val pin = "lg_$host"
                if (cert != null) {
                    if (certs.isPaired(pin) && !certs.matches(pin, cert)) {
                        // পরিচয় বদলালে পুরনো key পাঠানো হয় না
                        certs.forget(pin)
                        prefs.edit().remove("lgkey_$host").apply()
                    }
                    certs.remember(pin, cert)
                }
                webSocket.send(registerMessage())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { handle(webSocket, JSONObject(text)) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (closed || webSocket !== socket) return
                if (!opened && canFallback) ui { open("ws://$host:3000", false) }
                else retryLater()
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket === socket) retryLater()
            }
        })
    }

    private fun registerMessage(): String {
        val permissions = JSONArray(listOf(
            "LAUNCH", "LAUNCH_WEBAPP", "CONTROL_AUDIO", "CONTROL_DISPLAY",
            "CONTROL_INPUT_TEXT", "CONTROL_MOUSE_AND_KEYBOARD", "CONTROL_POWER",
            "CONTROL_INPUT_MEDIA_PLAYBACK", "CONTROL_INPUT_TV", "READ_INSTALLED_APPS",
            "READ_CURRENT_CHANNEL", "SEARCH"))
        val payload = JSONObject()
            .put("forcePairing", false)
            .put("pairingType", pairingType)
            .put("manifest", JSONObject().put("manifestVersion", 1).put("permissions", permissions))
        prefs.getString("lgkey_$host", null)?.let { payload.put("client-key", it) }
        return JSONObject().put("type", "register").put("id", "register")
            .put("payload", payload).toString()
    }

    private fun handle(webSocket: WebSocket, message: JSONObject) {
        val payload = message.optJSONObject("payload") ?: JSONObject()
        when {
            message.optString("type") == "registered" -> {
                prefs.edit().putString("lgkey_$host", payload.optString("client-key")).apply()
                request("ssap://com.webos.service.networkinput/getPointerInputSocket", id = "pointer")
            }
            message.optString("type") == "error" &&
                (message.optString("id") == "register" || message.optString("id") == "setpin") -> {
                if (pairingType == "PIN" && !pinSent) {
                    // পুরনো টিভি PIN না মানলে Accept পদ্ধতিতে চেষ্টা
                    pairingType = "PROMPT"
                    webSocket.send(registerMessage())
                } else {
                    ui { listener.onStatus("পেয়ারিং হয়নি: ${message.optString("error")}") }
                }
            }
            message.optString("id") == "register" && payload.optString("pairingType") == "PIN" ->
                ui { listener.onNeedCode() }
            message.optString("id") == "register" && payload.optString("pairingType") == "PROMPT" ->
                ui { listener.onStatus("টিভিতে Accept / হ্যাঁ চাপুন") }
            message.optString("id") == "pointer" -> {
                val path = payload.optString("socketPath")
                if (path.isEmpty()) {
                    ui { listener.onStatus("বাটন সংযোগ পাওয়া যায়নি") }
                    return
                }
                pointer = http.newWebSocket(Request.Builder().url(path).build(),
                    object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            ui { listener.onConnected() }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            if (webSocket === pointer) retryLater()
                        }
                    })
            }
        }
    }

    private fun request(uri: String, payload: JSONObject? = null, id: String = "req_${nextId++}") {
        val message = JSONObject().put("type", "request").put("id", id).put("uri", uri)
        if (payload != null) message.put("payload", payload)
        socket?.send(message.toString())
    }

    /** টিভিতে দেখানো PIN ফোন থেকে পাঠায়, রিমোট লাগে না। */
    override fun submitCode(code: String) {
        pinSent = true
        request("ssap://pairing/setPin", JSONObject().put("pin", code.trim()), id = "setpin")
    }

    override fun press(button: Btn) {
        if (button == Btn.POWER) {
            request("ssap://system/turnOff")
            return
        }
        val name = when (button) {
            Btn.OK -> "ENTER"
            Btn.VOL_UP -> "VOLUMEUP"
            Btn.VOL_DOWN -> "VOLUMEDOWN"
            Btn.CH_UP -> "CHANNELUP"
            Btn.CH_DOWN -> "CHANNELDOWN"
            Btn.FORWARD -> "FASTFORWARD"
            Btn.PLAY_PAUSE -> {
                playing = !playing
                if (playing) "PLAY" else "PAUSE"
            }
            else -> button.name
        }
        pointer?.send("type:button\nname:$name\n\n")
    }

    override fun typeText(text: String) {
        request("ssap://com.webos.service.ime/insertText",
            JSONObject().put("text", text).put("replace", 0))
    }

    override fun searchYoutube(query: String) {
        val target = "https://www.youtube.com/tv?q=" + Uri.encode(query)
        request("ssap://system.launcher/launch", JSONObject()
            .put("id", "youtube.leanback.v4")
            .put("params", JSONObject().put("contentTarget", target)))
    }

    override fun openTvSearch() {
        request("ssap://system.launcher/launch", JSONObject().put("id", "com.webos.app.voice"))
    }

    override fun close() {
        closed = true
        main.removeCallbacks(reconnect)
        pointer?.close(1000, null)
        socket?.close(1000, null)
    }

    /** LG টিভির সার্টিফিকেট self-signed, তাই শুধু এই client-এ যাচাই শিথিল। */
    private fun buildHttp(): OkHttpClient {
        val trust = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ssl = SSLContext.getInstance("TLS")
        ssl.init(null, arrayOf(trust), SecureRandom())
        return OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, trust)
            .hostnameVerifier { name, _ -> name == host }
            .connectTimeout(5, TimeUnit.SECONDS)
            .build()
    }
}
