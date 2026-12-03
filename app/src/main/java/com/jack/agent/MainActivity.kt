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
import com.jack.agent.core.AgentCore
import com.jack.agent.core.TaskType
import com.jack.agent.memory.JackMemoryDb

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("jack_state", MODE_PRIVATE)
    }

    private val agentCore = AgentCore()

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
            text = "Yerel çekirdek aktif · Harici model bağlı değil"
            textSize = 12f
            setTextColor(Color.LTGRAY)
        }

        conversation = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(12, 16, 12, 16)
            text = prefs.getString("jack_history", "JACK hazır. Mesajını yaz.")
        }

        scroll = ScrollView(this).apply {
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

        root.addView(title)
        root.addView(subtitle)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        val browserButton = Button(this).apply {
            text = "ChatGPT Mini Tarayıcı"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, ChatGPTBrowserActivity::class.java))
            }
        }

        root.addView(input)
        root.addView(send)
        root.addView(browserButton)

        setContentView(root)
    }

    private fun sendMessage() {
        val message = input.text.toString().trim()

        if (message.isEmpty()) {
            Toast.makeText(this, "Önce mesaj yaz.", Toast.LENGTH_SHORT).show()
            return
        }

        val decision = agentCore.understand(message)
        var reply = decision.response

        if (decision.type != TaskType.CHAT &&
            decision.type != TaskType.UNKNOWN) {
            val db = JackMemoryDb(this)
            try {
                db.addMemory(
                    category = "experience",
                    title = "İşlem planı: ${decision.type}",
                    body = "İstek: $message\n\n${decision.response}",
                    source = "jack_local_core",
                    scope = "local_session",
                    confidence = 0.2,
                    verificationStatus = "unverified",
                    tags = "task,${decision.type.name.lowercase()}"
                )
                reply += "\n\nHafıza: Plan yerel veritabanına kaydedildi (doğrulanmamış)."
            } catch (e: Exception) {
                reply += "\n\nHafıza kaydı başarısız: ${e.message ?: "bilinmeyen hata"}"
            } finally {
                db.close()
            }
        }

        val oldHistory = prefs.getString("jack_history", "").orEmpty()
        val updated = oldHistory +
            "\n\nSEN:\n$message\n\nJACK:\n$reply"

        prefs.edit()
            .putString("jack_history", updated)
            .remove("pending_message")
            .apply()

        conversation.text = updated
        input.text.clear()
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}
