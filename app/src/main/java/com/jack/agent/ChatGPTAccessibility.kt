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
    private val busy = AtomicBoolean(false)
    private val prefs by lazy {
        getSharedPreferences("jack_state", MODE_PRIVATE)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() != CHATGPT_PACKAGE) return
        if (!busy.compareAndSet(false, true)) return

        try {
            val root = rootInActiveWindow ?: return

            // 1. JACK'ten gelen kullanıcı mesajını ChatGPT kutusuna aktar.
            val pending = prefs.getString("pending_message", "").orEmpty()

            if (pending.isNotBlank()) {
                val edit = findEditable(root, 0)
                if (edit != null) {
                    val current = edit.text?.toString().orEmpty()

                    if (current.isBlank()) {
                        val args = Bundle().apply {
                            putCharSequence(
                                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                                pending
                            )
                        }

                        if (edit.performAction(
                                AccessibilityNodeInfo.ACTION_SET_TEXT,
                                args
                            )
                        ) {
                            prefs.edit()
                                .remove("pending_message")
                                .putBoolean("chat_draft_ready", true)
                                .apply()
                        }
                    }
                    edit.recycle()
                }
                return
            }

            // 2. Mevcut RAM görevini koru.
            val texts = ArrayList<String>()
            collectText(root, texts, 0)

            if (texts.none { it.contains(RAM_MARKER) }) return

            val markerContext = texts.firstOrNull {
                it.contains(RAM_MARKER)
            } ?: return

            val hash = sha256(markerContext)
            if (prefs.getString("last_ram_hash", "") == hash) return

            worker.execute {
                try {
                    val result = requestRamMeasurement()
                    prefs.edit().putString("last_ram_hash", hash).apply()
                    mainExecutor.execute {
                        insertIntoChatComposer(result)
                    }
                } catch (e: Exception) {
                    mainExecutor.execute {
                        insertIntoChatComposer(
                            "JACK hata: ${e.message ?: "Termux bağlantı hatası"}"
                        )
                    }
                } finally {
                    busy.set(false)
                }
            }
            return

        } catch (_: Exception) {
            // Sonraki erişilebilirlik olayı tekrar deneyebilir.
        } finally {
            busy.set(false)
        }
    }

    private fun collectText(
        node: AccessibilityNodeInfo,
        out: MutableList<String>,
        depth: Int
    ) {
        if (depth > 22) return

        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            out.add(it)
        }

        node.contentDescription?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }?.let {
                out.add(it)
            }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectText(child, out, depth + 1)
            child.recycle()
        }
    }

    private fun findEditable(
        node: AccessibilityNodeInfo,
        depth: Int
    ): AccessibilityNodeInfo? {
        if (depth > 22) return null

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

    private fun requestRamMeasurement(): String {
        val connection =
            URL("http://127.0.0.1:8765/run").openConnection()
                as HttpURLConnection

        connection.requestMethod = "POST"
        connection.connectTimeout = 2500
        connection.readTimeout = 5000
        connection.doOutput = true
        connection.setRequestProperty(
            "Content-Type",
            "application/json; charset=utf-8"
        )

        connection.outputStream.use {
            it.write("""{"task":"ram"}""".toByteArray(Charsets.UTF_8))
        }

        val code = connection.responseCode
        val stream =
            if (code in 200..299) connection.inputStream
            else connection.errorStream

        val response = stream.bufferedReader().use { it.readText() }
        connection.disconnect()

        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code: $response")
        }

        val json = JSONObject(response)
        return "JACK RAM ölçümü:\n${json.optString("output", "Çıktı boş")}"
    }

    private fun insertIntoChatComposer(message: String) {
        val root = rootInActiveWindow ?: return
        val edit = findEditable(root, 0) ?: return

        if (edit.text.isNullOrBlank()) {
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    message
                )
            }
            edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }

        edit.recycle()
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
        private const val CHATGPT_PACKAGE = "com.openai.chatgpt"
        private const val RAM_MARKER = "[[JACK:RAM]]"
    }
}
