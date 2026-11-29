package com.example.iostheme

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        fun btn(label: String, fn: () -> Unit) = root.addView(Button(this).apply {
            text = label; setOnClickListener { fn() }
        })

        btn("1. Allow display over other apps") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        btn("2. Allow notification access") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        btn("3. Allow Bluetooth + notifications") {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        btn("4. Start theme (island, charging, earbuds)") {
            startForegroundService(Intent(this, ThemeService::class.java))
        }
        btn("5. Apply iOS-style wallpaper") { applyWallpaper() }
        btn("6. Pick notification sound") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "audio/*"
                addCategory(Intent.CATEGORY_OPENABLE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }, 7)
        }
        btn("7. Enable iOS keyboard") { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        btn("8. Switch to iOS keyboard") {
            getSystemService(android.view.inputmethod.InputMethodManager::class.java).showInputMethodPicker()
        }
        btn("9. Open iOS Dialer (keypad + voicemail)") { startActivity(Intent(this, DialerActivity::class.java)) }
        btn("Test charging island") { Island.show(this, "Charging", "72%", Color.rgb(48, 209, 88), emoji = "⚡", bar = 72) }
        btn("Test message island") {
            Island.show(this, "Alex", "Hey, are you free tonight?", icon = packageManager.getApplicationIcon(packageName), onTap = {})
        }
        btn("Test Dynamic Island") { Island.show(this, "Dynamic Island", "It works") }
        btn("Test earbud card") { Island.card(this, "AirPods Pro", "Connected") }
        btn("Toggle iOS status bar") {
            val p = getSharedPreferences("p", 0)
            val on = !p.getBoolean("sb", true)
            p.edit().putBoolean("sb", on).apply()
            if (on) StatusBar.show(this) else StatusBar.hide(this)
        }

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data ?: return
        if (req == 7) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Sound.set(this, uri)
            Sound.play(this)
        }
    }

    private fun applyWallpaper() {
        val m = resources.displayMetrics
        val w = m.widthPixels; val h = m.heightPixels
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF0A1A4F.toInt(), 0xFF5B2A86.toInt(), 0xFFFF6F61.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = RadialGradient(w * 0.2f, h * 0.3f, w * 0.8f, 0x6600C2FF, 0x0000C2FF, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = RadialGradient(w * 0.85f, h * 0.75f, w * 0.8f, 0x66FF3D9A, 0x00FF3D9A, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        WallpaperManager.getInstance(this).setBitmap(bmp)
        Toast.makeText(this, "Wallpaper applied", Toast.LENGTH_SHORT).show()
    }
}
