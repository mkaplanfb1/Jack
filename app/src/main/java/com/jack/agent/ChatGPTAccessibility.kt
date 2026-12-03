package com.jack.agent

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ChatGPTAccessibility : AccessibilityService() {

    private val worker = Executors.newSingleThreadExecutor()
    private val ramBusy = AtomicBoolean(false)

    private val prefs by lazy {
        getSharedPreferences("jack_state", MODE_PRIVATE)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() != packageName) return

        val root = rootInActiveWindow ?: return

        // Aşama 1: JACK mesajını ChatGPT WebView yazı alanına aktar.
        val pending = prefs.getString("pending_message", "").orEmpty()

        if (pending.isNotBlank()) {
            val edit = findEditable(root, 0)
            if (edit != null) {
                try {
                    val args = Bundle().apply {
                        putCharSequence(
                            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                            pending
                        )
                    }

                    if (edit.performAction(
                            AccessibilityNodeInfo.ACTION_SET_TEXT, args
                        )
                    ) {
                        prefs.edit()
                            .remove("pending_message")
                            .putBoolean("chat_draft_ready", true)
                            .apply()
                    }
                } finally {
                    edit.recycle()
                }
            }
            return
        }

        // Aşama 2: Yazı alanı dolduktan sonra gönder düğmesine bas.
        if (prefs.getBoolean("chat_draft_ready", false)) {
            val sendButton = findSendButton(root, 0)
            if (sendButton != null) {
                try {
                    if (sendButton.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        prefs.edit()
                            .remove("chat_draft_ready")
                            .putBoolean("chat_waiting_reply", true)
                            .putLong("chat_sent_at", System.currentTimeMillis())
                            .apply()
                    }
                } finally {
                    sendButton.recycle()
                }
            }
            return
        }

        // Mevcut RAM ölçüm özelliğini koru.
        if (!ramBusy.compareAndSet(false, true)) return

        val texts = ArrayList<String>()
        collectText(root, texts, 0)

        val marker = texts.firstOrNull { it.contains(RAM_MARKER) }
        if (marker == null) {
            ramBusy.set(false)
            return
        }

        val hash = sha256(marker)
        if (prefs.getString("last_ram_hash", "") == hash) {
            ramBusy.set(false)
            return
        }

        worker.execute {
            try {
                val result = requestRamMeasurement()
                prefs.edit().putString("last_ram_hash", hash).apply()
                mainExecutor.execute { insertIntoChatComposer(result) }
            } catch (e: Exception) {
                mainExecutor.execute {
                    insertIntoChatComposer("JACK Termux hatası: ${e.message}")
                }
            } finally {
                ramBusy.set(false)
            }
        }
    }

    private fun findEditable(
        node: AccessibilityNodeInfo,
        depth: Int
    ): AccessibilityNodeInfo? {
        if (depth > 25) return null
        if (node.isEditable && node.isEnabled) {
            return AccessibilityNodeInfo.obtain(node)
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findEditable(child, depth + 1)
            child.recycle()
            if (found != null) return found
        }
        return null
    }

    private fun findSendButton(
        node: AccessibilityNodeInfo,
        depth: Int
    ): AccessibilityNodeInfo? {
        if (depth > 25) return null

        val label = listOf(
            node.text?.toString().orEmpty(),
            node.contentDescription?.toString().orEmpty()
        ).joinToString(" ").lowercase()

        val isSend = listOf(
            "send prompt", "send message", "send",
            "gönder", "mesajı gönder"
        ).any { label.contains(it) }

        if (isSend && node.isEnabled && node.isClickable) {
            return AccessibilityNodeInfo.obtain(node)
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findSendButton(child, depth + 1)
            child.recycle()
            if (found != null) return found
        }
        return null
    }

    private fun collectText(
        node: AccessibilityNodeInfo,
        out: MutableList<String>,
        depth: Int
    ) {
        if (depth > 22) return
        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(out::add)
        node.contentDescription?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }?.let(out::add)

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectText(child, out, depth + 1)
            child.recycle()
        }
    }

    private fun requestRamMeasurement(): String {
        val connection =
            URL("http://127.0.0.1:8765/run").openConnection() as HttpURLConnection

        connection.requestMethod = "POST"
        connection.connectTimeout = 2500
        connection.readTimeout = 5000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")

        connection.outputStream.use {
            it.write("""{"task":"ram"}""".toByteArray(Charsets.UTF_8))
        }

        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream
                     else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        connection.disconnect()

        if (code !in 200..299) error("HTTP $code: $response")
        return "JACK RAM ölçümü:\n${JSONObject(response).optString("output")}"
    }

    private fun insertIntoChatComposer(message: String) {
        val root = rootInActiveWindow ?: return
        val edit = findEditable(root, 0) ?: return
        try {
            if (edit.text.isNullOrBlank()) {
                val args = Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        message
                    )
                }
                edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            }
        } finally {
            edit.recycle()
        }
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val RAM_MARKER = "[[JACK:RAM]]"
    }
}
