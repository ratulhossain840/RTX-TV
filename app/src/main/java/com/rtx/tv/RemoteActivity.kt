// File: RemoteActivity.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/RemoteActivity.kt

package com.rtx.tv

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.speech.RecognizerIntent
import android.view.HapticFeedbackConstants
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

        tv.connect()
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
        runCatching { startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) }
            .onFailure { toast("ফোনের Quick Settings থেকে Cast / Screen Share চালু করুন") }
    }

    override fun onStatus(message: String) {
        status.text = "$message\n(আবার কানেক্ট করতে এখানে চাপুন)"
    }

    override fun onConnected() {
        status.text = "✅ কানেক্ট হয়েছে"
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
        if (::tv.isInitialized) tv.close()
        super.onDestroy()
    }
}
