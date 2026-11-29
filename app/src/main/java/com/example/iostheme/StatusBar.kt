package com.example.iostheme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView

class BatteryView(c: Context) : View(c) {
    var level = 100
    var charging = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val body = w - h * 0.2f
        val r = h * 0.3f
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = 0x88FFFFFF.toInt()
        cv.drawRoundRect(1f, 1f, body - 1f, h - 1f, r, r, p)
        p.style = Paint.Style.FILL
        p.color = when {
            charging -> Color.rgb(48, 209, 88)
            level <= 20 -> Color.rgb(255, 69, 58)
            else -> Color.WHITE
        }
        val fillW = (body - 6f) * level.coerceIn(0, 100) / 100f
        cv.drawRoundRect(3f, 3f, 3f + fillW, h - 3f, r * 0.6f, r * 0.6f, p)
        p.color = 0x88FFFFFF.toInt()
        cv.drawRoundRect(body + 1f, h * 0.35f, w, h * 0.65f, 2f, 2f, p)
    }
}

/** iOS-style status bar drawn over the system one: clock left, signal / network / battery right. */
object StatusBar {
    private var view: View? = null
    private var rx: BroadcastReceiver? = null

    private fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    private fun tv(c: Context, size: Float) = TextView(c).apply {
        textSize = size; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
    }

    fun show(c: Context) {
        if (view != null) return
        val ctx = c.applicationContext
        val wm = ctx.getSystemService(WindowManager::class.java)
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        val barH = if (id > 0) ctx.resources.getDimensionPixelSize(id) else dp(ctx, 28)

        val clock = TextClock(ctx).apply {
            format12Hour = "h:mm"; format24Hour = "H:mm"
            setTextColor(Color.WHITE); textSize = 15f; typeface = Typeface.DEFAULT_BOLD
        }
        val signal = tv(ctx, 9f).apply { text = "▂▄▆█" }
        val net = tv(ctx, 12f).apply { setPadding(dp(ctx, 6), 0, 0, 0) }
        val pct = tv(ctx, 12f).apply { setPadding(dp(ctx, 8), 0, dp(ctx, 4), 0) }
        val bat = BatteryView(ctx)

        val right = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(signal); addView(net); addView(pct)
            addView(bat, LinearLayout.LayoutParams(dp(ctx, 25), dp(ctx, 12)))
        }
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(ctx, 28), 0, dp(ctx, 24), 0)
            addView(clock, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(right)
        }

        fun update(i: Intent?) {
            val lvl = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val st = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            if (lvl >= 0) {
                bat.level = lvl * 100 / scale
                bat.charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
                bat.invalidate()
                pct.text = "${bat.level}%"
            }
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            net.text = when {
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Data"
                else -> ""
            }
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, barH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP }
        try { wm.addView(bar, lp) } catch (e: Exception) { return }
        view = bar

        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = update(i)
        }
        rx = r
        val f = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(r, f, Context.RECEIVER_EXPORTED)
        else ctx.registerReceiver(r, f)
        update(sticky)
    }

    fun hide(c: Context) {
        val ctx = c.applicationContext
        view?.let { runCatching { ctx.getSystemService(WindowManager::class.java).removeView(it) } }
        rx?.let { runCatching { ctx.unregisterReceiver(it) } }
        view = null; rx = null
    }
}
