package com.custom.bedrockclient

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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

    private val bannedClients = listOf("net.atlasclient.atlaspe", "io.mrarm.mctoolbox")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#090C10")) }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(40, 48, 40, 48)
        }

        val title = TextView(this).apply {
            text = "⚡ ULTRA BEDROCK CLIENT v5.0"
            textSize = 22f
            setTextColor(Color.parseColor("#00F5D4"))
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "F5 Perspektif • Zoom • Texture Pack İndirici • RGB HUD"
            textSize = 12f
            setTextColor(Color.parseColor("#8B949E"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 32)
        }

        // --- TEXTURE PACK LİNK İNDİRİCİ ---
        val packUrlInput = EditText(this).apply {
            hint = "Texture Pack (.mcpack / .zip) Direkt İndirme Linki"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#161B22"))
            setPadding(24, 24, 24, 24)
        }

        val btnDownloadPack = createStyledButton("📦 LİNKTEN TEXTURE PACK İNDİR VE KUR", "#D29922") {
            val url = packUrlInput.text.toString().trim()
            if (!url.startsWith("http")) {
                Toast.makeText(this, "Geçerli bir http/https indirme linki girin!", Toast.LENGTH_SHORT).show()
            } else {
                downloadAndImportPack(url)
            }
        }

        // --- ÖZEL SUNUCU ---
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
                Toast.makeText(this, "Önce bir Sunucu IP adresi girin!", Toast.LENGTH_SHORT).show()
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
                if (proc.processName != packageName && proc.processName != "com.mojang.minecraftpe") {
                    am.killBackgroundProcesses(proc.processName)
                }
            }
            System.gc()
            Toast.makeText(this, "RAM temizlendi, oyun hızlandırıldı!", Toast.LENGTH_SHORT).show()
        }

        val btnPlay = createStyledButton("▶ CLIENT İLE MINECRAFT'I BAŞLAT", "#238636") {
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

        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun downloadAndImportPack(fileUrl: String) {
        Toast.makeText(this, "Texture Pack indiriliyor, lütfen bekleyin...", Toast.LENGTH_SHORT).show()
        thread {
            try {
                val fileName = "UltraClient_Pack_${System.currentTimeMillis()}.mcpack"
                val outFile = File(cacheDir, fileName)
                URL(fileUrl).openStream().use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }

                runOnUiThread {
                    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", outFile)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/octet-stream")
                        setPackage("com.mojang.minecraftpe")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        startActivity(intent)
                        Toast.makeText(this, "Paket Minecraft'a aktarıldı!", Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(this, "Minecraft açılamadı, yüklü olduğundan emin olun.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "İndirme hatası: Link doğrudan dosya linki olmalı!", Toast.LENGTH_LONG).show()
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
            ).apply { setMargins(0, 12, 0, 16) }
            setOnClickListener { action() }
        }
    }

    private fun startClient(deepLink: String?) {
        for (pkg in bannedClients) {
            try {
                packageManager.getPackageInfo(pkg, 0)
                Toast.makeText(this, "Yasaklı client tespit edildi: $pkg", Toast.LENGTH_LONG).show()
                return
            } catch (_: PackageManager.NameNotFoundException) {}
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Üstte gösterme izni gerekli!", Toast.LENGTH_SHORT).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }

        startService(Intent(this, OverlayService::class.java))

        if (deepLink != null) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                return
            } catch (_: Exception) {}
        }

        val mcIntent = packageManager.getLaunchIntentForPackage("com.mojang.minecraftpe")
        if (mcIntent != null) {
            mcIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(mcIntent)
        } else {
            Toast.makeText(this, "Cihazda Minecraft yüklü değil!", Toast.LENGTH_LONG).show()
        }
    }
}
