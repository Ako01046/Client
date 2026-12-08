package com.custom.bedrockclient

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#090C10")) }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(40, 48, 40, 48)
        }

        val title = TextView(this).apply {
            text = "⚡ ULTRA BEDROCK CLIENT v5.1"
            textSize = 22f
            setTextColor(Color.parseColor("#00F5D4"))
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "F5 Perspektif • Zoom • Texture Pack • RGB HUD"
            textSize = 12f
            setTextColor(Color.parseColor("#8B949E"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 32)
        }

        val packUrlInput = EditText(this).apply {
            hint = "Texture Pack (.mcpack / .zip) İndirme Linki"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#161B22"))
            setPadding(24, 24, 24, 24)
        }

        val btnDownloadPack = createStyledButton("📦 LİNKTEN TEXTURE PACK KUR (.MCPACK)", "#D29922") {
            val url = packUrlInput.text.toString().trim()
            if (!url.startsWith("http")) {
                Toast.makeText(this, "Geçerli bir http/https linki girin!", Toast.LENGTH_SHORT).show()
            } else {
                downloadAndImportPack(url)
            }
        }

        val serverInput = EditText(this).apply {
            hint = "Sunucu IP:Port (Örn: https://sunucu.com)"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#161B22"))
            setPadding(24, 24, 24, 24)
        }

        val btnCustomServer = createStyledButton("🌐 SUNUCUYU EKLE VE OYNA", "#8957E5") {
            val raw = serverInput.text.toString().trim()
            if (raw.isEmpty()) {
                Toast.makeText(this, "Önce Sunucu IP adresi girin!", Toast.LENGTH_SHORT).show()
            } else {
                val parts = raw.split(":")
                val ip = parts[0]
                val port = if (parts.size > 1) parts[1] else "19132"
                startClient("minecraft://?addExternalServer=UltraClient|$ip:$port")
            }
        }

        val btnBoost = createStyledButton("🚀 FPS BOOST (BELLEK TEMİZLE)", "#1F6FEB") {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.runningAppProcesses?.forEach { proc ->
                if (proc.processName != packageName && !proc.processName.contains("minecraft")) {
                    am.killBackgroundProcesses(proc.processName)
                }
            }
            System.gc()
            Toast.makeText(this, "RAM temizlendi!", Toast.LENGTH_SHORT).show()
        }

        val btnPlay = createStyledButton("▶ CLIENT İLE MINECRAFT'I BAŞLAT", "#238636") {
            startClient("minecraft://")
        }

        val btnOnlyMenu = createStyledButton("⚡ SADECE MENÜYÜ AÇ (OYUNA KENDİN GİR)", "#30363D") {
            startClient(null)
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(packUrlInput)
        layout.addView(btnDownloadPack)
        layout.addView(serverInput)
        layout.addView(btnCustomServer)
        layout.addView(btnBoost)
        layout.addView(btnPlay)
        layout.addView(btnOnlyMenu)

        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun downloadAndImportPack(fileUrl: String) {
        Toast.makeText(this, "İndiriliyor, bekleyin...", Toast.LENGTH_SHORT).show()
        thread {
            try {
                val outFile = File(cacheDir, "UltraPack_${System.currentTimeMillis()}.mcpack")
                URL(fileUrl).openStream().use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                runOnUiThread {
                    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", outFile)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "*/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(Intent.createChooser(intent, "Minecraft ile Aç"))
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "İndirme hatası! Direkt dosya linki kullanın.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun createStyledButton(label: String, hexColor: String, action: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor(hexColor))
            cornerRadius = 18f
        }
        return Button(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.WHITE)
            background = bg
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 10, 0, 14) }
            setOnClickListener { action() }
        }
    }

    private fun startClient(deepLink: String?) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Üstte gösterme izni verin!", Toast.LENGTH_SHORT).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }

        // Önce yüzen menüyü her koşulda başlat
        startService(Intent(this, OverlayService::class.java))

        if (deepLink != null) {
            try {
                val uriIntent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(uriIntent)
            } catch (_: Exception) {
                Toast.makeText(this, "Menü açıldı! Şimdi ana ekrandan Minecraft'a girebilirsin.", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Menü açıldı! Oyuna girebilirsin.", Toast.LENGTH_SHORT).show()
        }
    }
}
