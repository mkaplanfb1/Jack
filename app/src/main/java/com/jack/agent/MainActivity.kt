package com.jack.agent

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("jack_state", MODE_PRIVATE)
    }

    private lateinit var conversation: TextView
    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 16)
            setBackgroundColor(Color.rgb(15, 20, 32))
        }

        val title = TextView(this).apply {
            text = "JACK"
            textSize = 27f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
        }

        val subtitle = TextView(this).apply {
            text = "Kişisel teknik asistan"
            textSize = 13f
            setTextColor(Color.LTGRAY)
        }

        conversation = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(12, 16, 12, 16)
            text = prefs.getString("jack_history", "JACK hazır. Mesajını yaz.")
        }

        val scroll = ScrollView(this).apply {
            addView(conversation)
        }

        input = EditText(this).apply {
            hint = "JACK'e bir şey yaz..."
            textSize = 16f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setSingleLine(false)
            minLines = 2
            maxLines = 5
            setPadding(12, 12, 12, 12)
        }

        val send = Button(this).apply {
            text = "Gönder"
            setOnClickListener { sendMessage() }
        }

        val settings = Button(this).apply {
            text = "Erişilebilirlik ayarları"
            setOnClickListener {
                startActivity(Intent("android.settings.ACCESSIBILITY_SETTINGS"))
            }
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        root.addView(input)
        root.addView(send)
        root.addView(settings)

        setContentView(root)
    }

    private fun sendMessage() {
        val message = input.text.toString().trim()

        if (message.isEmpty()) {
            Toast.makeText(this, "Önce mesaj yaz.", Toast.LENGTH_SHORT).show()
            return
        }

        if (prefs.getString("pending_message", "").orEmpty().isNotEmpty()) {
            Toast.makeText(this, "Önceki mesaj henüz aktarılmadı.", Toast.LENGTH_LONG).show()
            return
        }

        val history = prefs.getString("jack_history", "").orEmpty()
        val updated = history + "\n\nSEN:\n" + message

        prefs.edit()
            .putString("jack_history", updated)
            .putString("pending_message", message)
            .apply()

        conversation.text = updated
        input.text.clear()

        val launch = packageManager.getLaunchIntentForPackage("com.openai.chatgpt")

        if (launch != null) {
            startActivity(launch)
            Toast.makeText(this, "Mesaj ChatGPT'ye aktarılmak üzere hazırlandı.", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "ChatGPT uygulaması bulunamadı.", Toast.LENGTH_LONG).show()
        }
    }
}
