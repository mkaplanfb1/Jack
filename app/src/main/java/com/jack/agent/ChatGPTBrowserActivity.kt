package com.jack.agent

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.graphics.Color
import android.view.ViewGroup
import org.json.JSONObject
import org.json.JSONTokener

class ChatGPTBrowserActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy {
        getSharedPreferences("jack_state", MODE_PRIVATE)
    }

    private var baselineReply = ""
    private var candidateReply = ""
    private var stableCount = 0
    private var pageReady = false

    private val captureLoop = object : Runnable {
        override fun run() {
            if (!pageReady || isFinishing) return
            captureAssistantReply()
            handler.postDelayed(this, 900)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(15, 20, 32))
        }

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(8, 6, 8, 6)
        }

        val back = Button(this).apply {
            text = "JACK'e Dön"
            setOnClickListener { finish() }
        }

        val status = TextView(this).apply {
            text = "ChatGPT · Güvenli HTTPS bağlantısı"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(10, 14, 4, 4)
        }

        toolbar.addView(back)
        toolbar.addView(status, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ))

        progress = ProgressBar(this, null,
            android.R.attr.progressBarStyleHorizontal)
        progress.max = 100

        webView = WebView(this)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode =
                android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                pageReady = true
                handler.removeCallbacks(captureLoop)
                handler.post(captureLoop)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility =
                    if (newProgress >= 100) View.GONE else View.VISIBLE
            }
        }

        root.addView(toolbar)
        root.addView(progress)
        root.addView(webView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)

        if (savedInstanceState == null) {
            webView.loadUrl("https://chatgpt.com/")
        } else {
            webView.restoreState(savedInstanceState)
        }
    }

    private fun captureAssistantReply() {
        val waiting = prefs.getBoolean("chat_waiting_reply", false)

        val script = """
            (function() {
              const nodes = document.querySelectorAll(
                '[data-message-author-role="assistant"]'
              );
              const last = nodes.length ? nodes[nodes.length - 1] : null;
              const text = last ? (last.innerText || last.textContent || '').trim() : '';
              const buttons = Array.from(document.querySelectorAll('button'));
              const generating = buttons.some(b => {
                const s = ((b.getAttribute('aria-label') || '') + ' ' +
                  (b.getAttribute('data-testid') || '')).toLowerCase();
                return s.includes('stop') || s.includes('durdur');
              });
              return JSON.stringify({text: text, generating: generating});
            })();
        """.trimIndent()

        webView.evaluateJavascript(script) { raw ->
            try {
                val decoded = JSONTokener(raw ?: "null").nextValue() as? String
                    ?: return@evaluateJavascript
                val result = JSONObject(decoded)
                val text = result.optString("text").trim()
                val generating = result.optBoolean("generating")

                if (!waiting) {
                    if (text.isNotBlank()) baselineReply = text
                    candidateReply = ""
                    stableCount = 0
                    return@evaluateJavascript
                }

                if (text.isBlank() || text == baselineReply || generating) {
                    candidateReply = ""
                    stableCount = 0
                    return@evaluateJavascript
                }

                if (text == candidateReply) {
                    stableCount++
                } else {
                    candidateReply = text
                    stableCount = 1
                }

                if (stableCount >= 2) {
                    prefs.edit()
                        .putString("chat_reply", text)
                        .putBoolean("chat_reply_ready", true)
                        .putBoolean("chat_waiting_reply", false)
                        .putLong("chat_reply_at", System.currentTimeMillis())
                        .apply()

                    baselineReply = text
                    candidateReply = ""
                    stableCount = 0
                }
            } catch (_: Exception) {
                // DOM henüz hazır değil; sonraki turda tekrar dene.
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        handler.removeCallbacks(captureLoop)
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
