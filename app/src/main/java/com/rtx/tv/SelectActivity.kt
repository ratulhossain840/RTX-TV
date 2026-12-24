// File: SelectActivity.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/SelectActivity.kt

package com.rtx.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import kotlin.concurrent.thread

/** প্রথম স্ক্রিন: Vision TV অথবা LG TV বেছে নিয়ে কানেক্ট। */
class SelectActivity : AppCompatActivity() {
    private var isLg = false
    private var searchId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_select)
        findViewById<ViewGroup>(android.R.id.content).getChildAt(0).background =
            SpaceBackdrop(resources.displayMetrics.density)

        // চাবি আগেভাগে তৈরি/পড়ে রাখলে কানেক্ট বাটনে দেরি হয় না
        val app = applicationContext
        thread { runCatching { CertStore(app).clientCertificate } }

        val prefs = getSharedPreferences("rtx_tv", Context.MODE_PRIVATE)
        val panel = findViewById<View>(R.id.panelConnect)
        val vision = findViewById<View>(R.id.cardVision)
        val lg = findViewById<View>(R.id.cardLg)
        val title = findViewById<TextView>(R.id.txtSelected)
        val ip = findViewById<EditText>(R.id.editIp)
        val find = findViewById<TextView>(R.id.btnFind)

        fun connectTo(host: String) {
            prefs.edit().putString(key(), host).apply()
            startActivity(Intent(this, RemoteActivity::class.java)
                .putExtra("lg", isLg)
                .putExtra("host", host))
        }

        // টিভি নিজে খুঁজে IP বসায়; connectAfter হলে সাথে সাথে কানেক্টও করে
        fun search(connectAfter: Boolean) {
            val id = ++searchId
            find.text = "টিভি খোঁজা হচ্ছে…"
            Discovery(applicationContext).find(isLg) { list ->
                if (id != searchId || isFinishing || isDestroyed) return@find
                find.text = "আবার খুঁজুন"
                fun choose(host: String) {
                    ip.setText(host)
                    prefs.edit().putString(key(), host).apply()
                    if (connectAfter) connectTo(host)
                }
                val saved = ip.text.toString().trim()
                when {
                    list.isEmpty() -> {
                        toast("টিভি পাওয়া যায়নি। ফোন ও টিভি একই WiFi-তে আছে কি দেখুন")
                        if (connectAfter && saved.isNotEmpty()) connectTo(saved)
                    }
                    list.size == 1 -> choose(list[0].host)
                    list.any { it.host == saved } -> choose(saved)
                    else -> AlertDialog.Builder(this)
                        .setTitle("টিভি বেছে নিন")
                        .setItems(list.map { "${it.name}\n${it.host}" }.toTypedArray()) { _, index ->
                            choose(list[index].host)
                        }
                        .show()
                }
            }
        }

        fun select(lgChosen: Boolean) {
            isLg = lgChosen
            vision.isSelected = !lgChosen
            lg.isSelected = lgChosen
            title.text = if (lgChosen) "LG TV (webOS)" else "Vision TV (Google TV)"
            ip.setText(prefs.getString(key(), ""))
            panel.visibility = View.VISIBLE
            search(false)
        }
        vision.setOnClickListener { select(false) }
        lg.setOnClickListener { select(true) }
        find.setOnClickListener {
            ip.setText("")
            search(false)
        }

        findViewById<View>(R.id.btnConnect).setOnClickListener {
            val host = ip.text.toString().trim()
            if (host.isEmpty()) search(true) else {
                searchId++
                find.text = "আবার খুঁজুন"
                connectTo(host)
            }
        }
    }

    private fun key() = if (isLg) "ip_lg" else "ip_vision"

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
