package com.jack.agent

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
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
    private lateinit var scroll: ScrollView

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
            text = "ChatGPT bağlantı köprüsü"
            textSize = 12f
            setTextColor(Color.LTGRAY)
        }

        conversation = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(12, 16, 12, 16)
            text = prefs.getString("jack_history", "JACK hazır. Görevini yaz.")
        }

        scroll = ScrollView(this).apply {
            addView(conversation)
        }

        input = EditText(this).apply {
            hint = "JACK'e görev ver..."
            textSize = 16f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            minLines = 2
            maxLines = 5
            setPadding(12, 12, 12, 12)
        }

        val send = Button(this).apply {
            text = "ChatGPT'ye gönder"
            setOnClickListener { sendMessage() }
        }

        val browserButton = Button(this).apply {
            text = "ChatGPT Mini Tarayıcı"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, ChatGPTBrowserActivity::class.java))
            }
        }

        val accessibilityButton = Button(this).apply {
            text = "JACK erişilebilirlik ayarları"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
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
        root.addView(browserButton)
        root.addView(accessibilityButton)

        setContentView(root)
    }

    private fun sendMessage() {
        val message = input.text.toString().trim()
        if (message.isEmpty()) {
            Toast.makeText(this, "Önce görev yaz.", Toast.LENGTH_SHORT).show()
            return
        }

        prefs.edit()
            .putString("pending_message", message)
            .putBoolean("chat_draft_ready", false)
            .putBoolean("chat_waiting_reply", false)
            .apply()

        val old = prefs.getString("jack_history", "").orEmpty()
        val updated = old + "\n\nSEN:\n$message\n\nJACK:\nChatGPT'ye aktarılıyor..."
        prefs.edit().putString("jack_history", updated).apply()

        conversation.text = updated
        input.text.clear()
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }

        startActivity(Intent(this, ChatGPTBrowserActivity::class.java))
    }

    override fun onResume() {
        super.onResume()

        val replyReady = prefs.getBoolean("chat_reply_ready", false)
        val reply = prefs.getString("chat_reply", "").orEmpty()

        if (replyReady && reply.isNotBlank()) {
            val old = prefs.getString("jack_history", "").orEmpty()
            val updated = old + "\n\nJACK:\n" + reply
            prefs.edit()
                .putString("jack_history", updated)
                .putBoolean("chat_reply_ready", false)
                .apply()
            conversation.text = updated
        } else {
            conversation.text =
                prefs.getString("jack_history", "JACK hazır.\n")
        }

        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}
