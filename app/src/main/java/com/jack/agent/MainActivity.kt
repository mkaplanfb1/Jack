package com.jack.agent

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
        }

        val title = TextView(this).apply {
            text = "JACK 0.1 — ChatGPT köprüsü"
            textSize = 22f
        }
        val info = TextView(this).apply {
            text = """
                Bağlantı: Yalnızca mevcut ChatGPT uygulaması
                Termux: localhost Python köprüsü
                İlk görev: RAM ölçümü
                Güvenlik: Yalnızca izin listeli, salt okunur komutlar

                1. Erişilebilirlik servisini aç.
                2. Termux'ta köprüyü başlat.
                3. ChatGPT'de JACK protokolünü kullan.
            """.trimIndent()
            textSize = 15f
            setPadding(0, 24, 0, 24)
        }

        val accessibility = Button(this).apply {
            text = "JACK erişilebilirlik ayarları"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val chatgpt = Button(this).apply {
            text = "ChatGPT'yi aç"
            setOnClickListener {
                val launch = packageManager.getLaunchIntentForPackage("com.openai.chatgpt")
                if (launch != null) startActivity(launch)
                else Toast.makeText(this@MainActivity, "ChatGPT uygulaması bulunamadı.", Toast.LENGTH_LONG).show()
            }
        }

        val termux = Button(this).apply {
            text = "Termux'u aç"
            setOnClickListener {
                val launch = packageManager.getLaunchIntentForPackage("com.termux")
                if (launch != null) startActivity(launch)
                else Toast.makeText(this@MainActivity, "Termux bulunamadı.", Toast.LENGTH_LONG).show()
            }
        }

        layout.addView(title)
        layout.addView(info)
        layout.addView(accessibility)
        layout.addView(chatgpt)
        layout.addView(termux)
        setContentView(layout)
    }
}
