// File: RemoteActivity.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/RemoteActivity.kt

package com.rtx.tv

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.speech.RecognizerIntent
import android.text.InputFilter
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** রিমোট স্ক্রিন। */
class RemoteActivity : AppCompatActivity(), TvListener {
    private lateinit var tv: TvController
    private lateinit var status: TextView
    private lateinit var input: EditText
    private var wifiLock: WifiManager.WifiLock? = null
    private var pulse: ObjectAnimator? = null

    private val voice = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val words = it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (words != null) runCommand(words)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_remote)
        // রিমোট খোলা থাকলে স্ক্রিন বন্ধ হবে না, তাই সংযোগ টিকে থাকে
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        status = findViewById(R.id.txtStatus)
        input = findViewById(R.id.editText)

        val host = intent.getStringExtra("host") ?: return finish()
        val certs = CertStore(applicationContext)
        tv = if (intent.getBooleanExtra("lg", false)) LgClient(applicationContext, certs, host, this)
             else GoogleTvController(certs, host, this)

        mapOf(
            R.id.btnUp to Btn.UP, R.id.btnDown to Btn.DOWN,
            R.id.btnLeft to Btn.LEFT, R.id.btnRight to Btn.RIGHT,
            R.id.btnOk to Btn.OK, R.id.btnBack to Btn.BACK,
            R.id.btnHome to Btn.HOME, R.id.btnMenu to Btn.MENU,
            R.id.btnPower to Btn.POWER, R.id.btnMute to Btn.MUTE,
            R.id.btnVolUp to Btn.VOL_UP, R.id.btnVolDown to Btn.VOL_DOWN,
            R.id.btnChUp to Btn.CH_UP, R.id.btnChDown to Btn.CH_DOWN,
            R.id.btnPlay to Btn.PLAY_PAUSE, R.id.btnRewind to Btn.REWIND,
            R.id.btnForward to Btn.FORWARD
        ).forEach { (id, button) -> onTap(id) { tv.press(button) } }

        onTap(R.id.btnSend) { tv.typeText(input.text.toString()) }
        onTap(R.id.btnYoutube) { tv.searchYoutube(input.text.toString().trim()) }
        onTap(R.id.btnSearch) { tv.openTvSearch() }
        onTap(R.id.btnVoice) { listen() }
        onTap(R.id.btnCast) { openCast() }
        status.setOnClickListener { tv.connect() }
        onTap(R.id.btnSettings) { finish() } // অন্য টিভি বেছে নেওয়া

        Neon.apply(this)
        keepTextInside()
        repeatWhileHeld()
        lockWifi()

        tv.connect()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        (findViewById<View>(R.id.rootRemote)?.background as? SpaceBackdrop)?.rest()
        return super.dispatchTouchEvent(event)
    }

    /** লম্বা লেখা বক্সের ভেতরেই পাশে সরে। */
    private fun keepTextInside() {
        val side = (58 * resources.displayMetrics.density).toInt()
        input.setPadding(side, 0, side, 0)
        input.setSingleLine(true)
        input.setHorizontallyScrolling(true)
        input.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(200))
    }

    /** তীর আর ভলিউম চেপে ধরে রাখলে বারবার কাজ করে। */
    private fun repeatWhileHeld() {
        mapOf(
            R.id.btnUp to Btn.UP, R.id.btnDown to Btn.DOWN,
            R.id.btnLeft to Btn.LEFT, R.id.btnRight to Btn.RIGHT,
            R.id.btnVolUp to Btn.VOL_UP, R.id.btnVolDown to Btn.VOL_DOWN
        ).forEach { (id, button) ->
            val view = findViewById<View>(id)
            view.setOnLongClickListener {
                val again = object : Runnable {
                    override fun run() {
                        if (!view.isPressed) return
                        tv.press(button)
                        view.postDelayed(this, 140)
                    }
                }
                again.run()
                true
            }
        }
    }

    private fun onTap(id: Int, action: () -> Unit) {
        findViewById<View>(id).setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            action()
        }
    }

    private fun listen() {
        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "বলুন…")
        runCatching { voice.launch(request) }.onFailure { toast("ফোনে ভয়েস সার্ভিস পাওয়া যায়নি") }
    }

    /** চেনা কমান্ড হলে বাটন চাপে, নাহলে YouTube-এ খোঁজে। */
    private fun runCommand(words: String) {
        val text = words.lowercase().trim()
        val button = when (text) {
            "volume up", "ভলিউম বাড়াও", "আওয়াজ বাড়াও" -> Btn.VOL_UP
            "volume down", "ভলিউম কমাও", "আওয়াজ কমাও" -> Btn.VOL_DOWN
            "mute", "মিউট", "মিউট করো" -> Btn.MUTE
            "home", "হোম" -> Btn.HOME
            "back", "ব্যাক", "পিছনে যাও" -> Btn.BACK
            "pause", "play", "থামাও", "চালাও" -> Btn.PLAY_PAUSE
            "power off", "টিভি বন্ধ করো" -> Btn.POWER
            else -> null
        }
        input.setText(words)
        if (button != null) tv.press(button) else tv.searchYoutube(words)
    }

    private fun openCast() {
        AlertDialog.Builder(this)
            .setTitle("কাস্ট")
            .setItems(arrayOf("ফোনের স্ক্রিন টিভিতে দেখান", "Google Home দিয়ে কাস্ট")) { _, which ->
                if (which == 0) mirrorScreen() else openGoogleHome()
            }
            .show()
    }

    // ফোন ভেদে কাস্টের পেজ আলাদা, তাই একে একে চেষ্টা
    private fun mirrorScreen() {
        val actions = listOf(
            "com.samsung.wfd.LAUNCH_WFD_PICKER_DLG",
            Settings.ACTION_CAST_SETTINGS,
            "android.settings.WIFI_DISPLAY_SETTINGS")
        val opened = actions.any { runCatching { startActivity(Intent(it)) }.isSuccess }
        if (!opened) toast("ফোনের Quick Settings থেকে Screen Cast চালু করুন")
    }

    private fun openGoogleHome() {
        val id = "com.google.android.apps.chromecast.app"
        val home = packageManager.getLaunchIntentForPackage(id)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
        runCatching { startActivity(home) }.onFailure { toast("Google Home খোলা গেল না") }
    }

    /** রিমোট খোলা থাকলে WiFi যেন ঘুমিয়ে না পড়ে। */
    private fun lockWifi() {
        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                   else WifiManager.WIFI_MODE_FULL_HIGH_PERF
        wifiLock = wifi.createWifiLock(mode, "rtx-remote").apply { acquire() }
    }

    override fun onStatus(message: String) {
        pulse?.cancel()
        status.alpha = 1f
        status.setTextColor(Color.parseColor("#00E5FF"))
        status.text = "$message\n(আবার কানেক্ট করতে এখানে চাপুন)"
    }

    override fun onConnected() {
        status.text = "✅ কানেক্ট হয়েছে"
        status.setTextColor(Color.parseColor("#00FF88"))
        pulse?.cancel()
        pulse = ObjectAnimator.ofFloat(status, View.ALPHA, 1f, 0.6f).apply {
            duration = 900
            repeatCount = 3 // অল্প কয়েকবার, যাতে ফোন ভারী না হয়
            repeatMode = ValueAnimator.REVERSE
            start()
        }
    }

    override fun onNeedCode() {
        val field = EditText(this).apply {
            hint = "টিভিতে যে কোড দেখছেন"
            // কিবোর্ডের অটো-কারেক্ট বন্ধ
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        AlertDialog.Builder(this)
            .setTitle("টিভিতে দেখানো কোডটি লিখুন")
            .setView(field)
            .setCancelable(false)
            .setPositiveButton("পেয়ার") { _, _ -> tv.submitCode(field.text.toString()) }
            .setNegativeButton("বাতিল") { _, _ -> finish() }
            .show()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        pulse?.cancel()
        if (::tv.isInitialized) tv.close()
        wifiLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}
