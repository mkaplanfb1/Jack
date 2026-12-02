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
    private val prefs by lazy { getSharedPreferences("jack_state", MODE_PRIVATE) }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() != CHATGPT_PACKAGE) return
        if (!busy.compareAndSet(false, true)) return

        var handedToWorker = false
        try {
            val root = rootInActiveWindow
            if (root == null) {
                busy.set(false)
                return
            }
            val texts = ArrayList<String>()
            collectText(root, texts, 0)
            val joined = texts.joinToString("\n")
            if (!joined.contains(RAM_MARKER)) {
                busy.set(false)
                return
            }

            val markerContext = texts.firstOrNull { it.contains(RAM_MARKER) } ?: joined
            val hash = sha256(markerContext)
            if (prefs.getString("last_ram_hash", "") == hash) {
                busy.set(false)
                return
            }

            prefs.edit().putString("last_ram_hash", hash).apply()
            handedToWorker = true
            worker.execute {
                try {
                    val result = requestRamMeasurement()
                    runOnUiThreadSafe {
                        insertIntoChatComposer(result)
                    }
                } catch (e: Exception) {
                    runOnUiThreadSafe {
                        insertIntoChatComposer("JACK hata: ${e.message ?: "Termux köprüsüne bağlanılamadı"}.")
                    }
                } finally {
                    busy.set(false)
                }
            }
        } catch (_: Exception) {
            busy.set(false)
        } finally {
            if (!handedToWorker) busy.set(false)
        }
    }

    private fun collectText(node: AccessibilityNodeInfo, out: MutableList<String>, depth: Int) {
        if (depth > 22) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) out.add(text)
        if (desc.isNotEmpty() && desc != text) out.add(desc)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectText(child, out, depth + 1)
            child.recycle()
        }
    }

    private fun requestRamMeasurement(): String {
        val connection = (URL("http://127.0.0.1:8765/run").openConnection() as HttpURLConnection)
        connection.requestMethod = "POST"
        connection.connectTimeout = 2500
        connection.readTimeout = 5000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        val body = """{"task":"ram"}"""
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        connection.disconnect()
        if (code !in 200..299) throw IllegalStateException("HTTP $code: $response")
        val json = JSONObject(response)
        return "JACK RAM ölçümü:\n${json.optString("output", "Çıktı boş")}\n\nBu metni kontrol edip gönderebilirsin."
    }

    private fun insertIntoChatComposer(message: String) {
        val root = rootInActiveWindow ?: return
        val edit = findEditable(root, 0) ?: return
        val current = edit.text?.toString().orEmpty()
        if (current.isNotBlank()) {
            edit.recycle()
            return
        }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, message)
        }
        edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        edit.recycle()
    }

    private fun findEditable(node: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
        if (depth > 22) return null
        if (node.isEditable && node.isEnabled) return AccessibilityNodeInfo.obtain(node)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findEditable(child, depth + 1)
            child.recycle()
            if (found != null) return found
        }
        return null
    }

    private fun runOnUiThreadSafe(block: () -> Unit) {
        mainExecutor.execute(block)
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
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
