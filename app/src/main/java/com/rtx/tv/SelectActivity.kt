// File: SelectActivity.kt
// Path: RTX-TV/app/src/main/java/com/rtx/tv/SelectActivity.kt

package com.rtx.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** প্রথম স্ক্রিন: Vision TV অথবা LG TV বেছে নিয়ে কানেক্ট। */
class SelectActivity : AppCompatActivity() {
    private var isLg = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_select)

        val prefs = getSharedPreferences("rtx_tv", Context.MODE_PRIVATE)
        val panel = findViewById<View>(R.id.panelConnect)
        val vision = findViewById<View>(R.id.cardVision)
        val lg = findViewById<View>(R.id.cardLg)
        val title = findViewById<TextView>(R.id.txtSelected)
        val ip = findViewById<EditText>(R.id.editIp)
        val find = findViewById<TextView>(R.id.btnFind)

        fun select(lgChosen: Boolean) {
            isLg = lgChosen
            vision.isSelected = !lgChosen
            lg.isSelected = lgChosen
            title.text = if (lgChosen) "LG TV (webOS)" else "Vision TV (Google TV)"
            ip.setText(prefs.getString(key(), ""))
            panel.visibility = View.VISIBLE
        }
        vision.setOnClickListener { select(false) }
        lg.setOnClickListener { select(true) }

        find.setOnClickListener {
            val searchingLg = isLg
            find.isEnabled = false
            find.text = "খোঁজা হচ্ছে…"
            Discovery(this).find(searchingLg) { list ->
                find.isEnabled = true
                find.text = "টিভি খুঁজুন"
                if (isFinishing || searchingLg != isLg) return@find
                if (list.isEmpty()) {
                    toast("টিভি পাওয়া যায়নি। টিভির IP নিজে লিখুন")
                } else {
                    val names = list.map { "${it.name}\n${it.host}" }.toTypedArray()
                    AlertDialog.Builder(this)
                        .setTitle("টিভি বেছে নিন")
                        .setItems(names) { _, index -> ip.setText(list[index].host) }
                        .show()
                }
            }
        }

        findViewById<View>(R.id.btnConnect).setOnClickListener {
            val host = ip.text.toString().trim()
            if (host.isEmpty()) {
                toast("আগে টিভি খুঁজুন বা IP লিখুন")
                return@setOnClickListener
            }
            prefs.edit().putString(key(), host).apply()
            startActivity(Intent(this, RemoteActivity::class.java)
                .putExtra("lg", isLg)
                .putExtra("host", host))
        }
    }

    private fun key() = if (isLg) "ip_lg" else "ip_vision"

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
