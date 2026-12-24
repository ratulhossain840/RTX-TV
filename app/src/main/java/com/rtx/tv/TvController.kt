// File: TvController.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/TvController.kt

package com.rtx.tv

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import kotlin.concurrent.thread

enum class Btn {
    UP, DOWN, LEFT, RIGHT, OK, BACK, HOME, MENU, POWER,
    VOL_UP, VOL_DOWN, MUTE, CH_UP, CH_DOWN, PLAY_PAUSE, REWIND, FORWARD
}

/** সব callback main thread-এ আসে। */
interface TvListener {
    fun onStatus(message: String)
    fun onConnected()
    fun onNeedCode()
}

interface TvController {
    fun connect()
    fun submitCode(code: String) {}
    fun press(button: Btn)
    fun typeText(text: String)
    fun searchYoutube(query: String)
    fun openTvSearch()
    fun close()
}

class GoogleTvController(
    private val certs: CertStore,
    private val host: String,
    private val listener: TvListener
) : TvController {
    private val main = Handler(Looper.getMainLooper())
    private var remote: RemoteClient? = null
    private var pairing: PairingClient? = null
    @Volatile private var closed = false

    private fun ui(block: () -> Unit) {
        main.post { if (!closed) block() }
    }

    override fun connect() {
        closed = false
        remote?.close()
        pairing?.close()
        if (certs.isPaired(host)) startRemote() else startPairing()
    }

    private fun startPairing() {
        listener.onStatus("পেয়ারিং শুরু হচ্ছে…")
        val client = PairingClient(certs, host)
        pairing = client
        thread {
            try {
                client.start()
                ui { listener.onNeedCode() }
            } catch (e: Exception) {
                client.close()
                ui { listener.onStatus("পেয়ারিং হয়নি: ${e.message}") }
            }
        }
    }

    override fun submitCode(code: String) {
        val client = pairing ?: return
        thread {
            try {
                client.finish(code)
                client.close()
                ui { startRemote() }
            } catch (e: Exception) {
                client.close()
                ui { listener.onStatus("পেয়ারিং হয়নি: ${e.message}") }
            }
        }
    }

    private fun startRemote() {
        listener.onStatus("কানেক্ট হচ্ছে…")
        remote = RemoteClient(certs, host,
            onReady = { ui { listener.onConnected() } },
            onClosed = { reason -> ui { listener.onStatus(reason) } }
        ).also { it.connect() }
    }

    override fun press(button: Btn) {
        val code = when (button) {
            Btn.UP -> KeyEvent.KEYCODE_DPAD_UP
            Btn.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
            Btn.LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
            Btn.RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
            Btn.OK -> KeyEvent.KEYCODE_DPAD_CENTER
            Btn.BACK -> KeyEvent.KEYCODE_BACK
            Btn.HOME -> KeyEvent.KEYCODE_HOME
            Btn.MENU -> KeyEvent.KEYCODE_SETTINGS // Google TV সাধারণ MENU key মানে না
            Btn.POWER -> KeyEvent.KEYCODE_POWER
            Btn.VOL_UP -> KeyEvent.KEYCODE_VOLUME_UP
            Btn.VOL_DOWN -> KeyEvent.KEYCODE_VOLUME_DOWN
            Btn.MUTE -> KeyEvent.KEYCODE_VOLUME_MUTE
            Btn.CH_UP -> KeyEvent.KEYCODE_CHANNEL_UP
            Btn.CH_DOWN -> KeyEvent.KEYCODE_CHANNEL_DOWN
            Btn.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            Btn.REWIND -> KeyEvent.KEYCODE_MEDIA_REWIND
            Btn.FORWARD -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
        }
        remote?.key(code)
    }

    override fun typeText(text: String) {
        remote?.text(text)
    }

    override fun searchYoutube(query: String) {
        remote?.openLink("https://www.youtube.com/results?search_query=" + Uri.encode(query))
    }

    override fun openTvSearch() {
        remote?.key(KeyEvent.KEYCODE_SEARCH)
    }

    override fun close() {
        closed = true
        pairing?.close()
        remote?.close()
    }
}
