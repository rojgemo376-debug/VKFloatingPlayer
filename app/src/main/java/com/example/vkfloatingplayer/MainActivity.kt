package com.example.vkfloatingplayer

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(36), dp(24), dp(24))
            setBackgroundColor(0xFF10131C.toInt())
        }
        page.addView(TextView(this).apply {
            text = "VK Floating Player"
            textSize = 26f; setTextColor(0xFFFFFFFF.toInt())
        })
        page.addView(TextView(this).apply {
            text = "Плавающий плеер для медиасессий Android"
            textSize = 14f; setTextColor(0xFFB8C0D4.toInt())
            setPadding(0, dp(8), 0, dp(24))
        })
        fun button(label: String, action: () -> Unit) {
            page.addView(Button(this).apply { text = label; setOnClickListener { action() } })
        }
        button("1. Разрешить доступ к уведомлениям / медиасессиям") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        button("2. Разрешить показ поверх других приложений") {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            }
        }
        button("3. Запустить плавающее окно") {
            if (Settings.canDrawOverlays(this)) {
                startForegroundService(Intent(this, FloatingPlayerService::class.java))
            } else {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            }
        }
        button("Остановить плавающее окно") {
            stopService(Intent(this, FloatingPlayerService::class.java))
        }
        page.addView(TextView(this).apply {
            text = "Важно: сначала включите доступ к уведомлениям, затем разрешите отображение поверх окон. Откройте VK Музыку и запустите трек."
            textSize = 13f; setTextColor(0xFFB8C0D4.toInt())
            setPadding(0, dp(20), 0, 0)
        })
        setContentView(page)
    }
}
