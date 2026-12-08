package com.seninadin.bedrockclient

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val btnLaunch = Button(this).apply {
            text = "MINECRAFT'I BAŞLAT (CLIENT)"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(intent)
                } else {
                    startService(Intent(this@MainActivity, OverlayService::class.java))
                    val mcIntent = packageManager.getLaunchIntentForPackage("com.mojang.minecraftpe")
                    if (mcIntent != null) {
                        startActivity(mcIntent)
                    } else {
                        Toast.makeText(this@MainActivity, "Cihazda Minecraft yüklü değil!", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        setContentView(btnLaunch)
    }
}
