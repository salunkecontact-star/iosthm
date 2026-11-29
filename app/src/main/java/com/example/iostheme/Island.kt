package com.example.iostheme

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

private typealias LP = WindowManager.LayoutParams
private typealias LL2 = LinearLayout.LayoutParams

object Island {
    private val ui = Handler(Looper.getMainLooper())
    private var island: View? = null
    private var card: View? = null
    private var cardSub: TextView? = null

    private fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    private fun label(c: Context, s: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(c).apply {
            text = s; textSize = size; setTextColor(color); maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun params(w: Int, h: Int, g: Int, y: Int, touch: Boolean = false) = LP(
        w, h, LP.TYPE_APPLICATION_OVERLAY,
        LP.FLAG_NOT_FOCUSABLE or LP.FLAG_LAYOUT_IN_SCREEN or (if (touch) 0 else LP.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT
    ).apply { gravity = g; this.y = y }

    /**
     * Dynamic Island pill. [icon] = app icon, [emoji] = fallback glyph, [bar] = 0..100 progress bar
     * (charging), [onTap] makes the pill tappable (opens the message).
     */
    fun show(
        c: Context, title: String, sub: String, accent: Int = Color.WHITE,
        icon: Drawable? = null, emoji: String? = null, bar: Int = -1, onTap: (() -> Unit)? = null
    ) {
        ui.post {
            val ctx = c.applicationContext
            val wm = ctx.getSystemService(WindowManager::class.java)
            island?.let { runCatching { wm.removeView(it) } }

            val pill = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = dp(ctx, 26).toFloat() }
                setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 16), dp(ctx, 8))
                val lead = LL2(dp(ctx, 36), dp(ctx, 36)).apply { rightMargin = dp(ctx, 12) }
                if (icon != null) addView(ImageView(ctx).apply { setImageDrawable(icon) }, lead)
                else if (emoji != null) addView(label(ctx, emoji, 24f, accent).apply { gravity = Gravity.CENTER }, lead)
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(label(ctx, title, 14f, accent, true))
                    addView(label(ctx, sub, 12f, 0xFFBBBBBB.toInt()))
                    if (bar >= 0) addView(
                        ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
                            max = 100; progress = bar
                            progressTintList = ColorStateList.valueOf(accent)
                            progressBackgroundTintList = ColorStateList.valueOf(0xFF3A3A3C.toInt())
                        }, LL2(LL2.MATCH_PARENT, dp(ctx, 4)).apply { topMargin = dp(ctx, 6) }
                    )
                }, LL2(0, LL2.WRAP_CONTENT, 1f))
            }
            val w0 = dp(ctx, 120); val h0 = dp(ctx, 34)
            val w1 = dp(ctx, 330); val h1 = dp(ctx, 72)
            val lp = params(w0, h0, Gravity.TOP or Gravity.CENTER_HORIZONTAL, dp(ctx, 10), onTap != null)
            try { wm.addView(pill, lp) } catch (e: Exception) { return@post }
            island = pill

            fun morph(from: Float, to: Float, end: () -> Unit = {}): ValueAnimator =
                ValueAnimator.ofFloat(from, to).apply {
                    duration = 450
                    interpolator = OvershootInterpolator(1.1f)
                    addUpdateListener {
                        val f = it.animatedValue as Float
                        lp.width = (w0 + (w1 - w0) * f).toInt().coerceAtLeast(w0 / 2)
                        lp.height = (h0 + (h1 - h0) * f).toInt().coerceAtLeast(h0 / 2)
                        for (i in 0 until pill.childCount) pill.getChildAt(i).alpha = f.coerceIn(0f, 1f)
                        runCatching { wm.updateViewLayout(pill, lp) }
                    }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(a: Animator) { end() }
                    })
                }

            if (onTap != null) pill.setOnClickListener {
                onTap()
                runCatching { wm.removeView(pill) }
                if (island === pill) island = null
            }
            morph(0f, 1f).start()
            ui.postDelayed({
                morph(1f, 0f) {
                    runCatching { wm.removeView(pill) }
                    if (island === pill) island = null
                }.start()
            }, 4000)
        }
    }

    /** iOS-style bottom card with earbud picture (earbud pairing / connect). */
    fun card(c: Context, title: String, sub: String) {
        ui.post {
            val ctx = c.applicationContext
            val wm = ctx.getSystemService(WindowManager::class.java)
            card?.let { runCatching { wm.removeView(it) } }

            val subView = label(ctx, sub, 14f, 0xFF3C3C43.toInt())
            cardSub = subView
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable().apply {
                    setColor(0xF2F2F2F7.toInt()); cornerRadius = dp(ctx, 28).toFloat()
                }
                setPadding(dp(ctx, 24), dp(ctx, 20), dp(ctx, 24), dp(ctx, 24))
                addView(EarbudView(ctx), LL2(dp(ctx, 140), dp(ctx, 90)))
                addView(label(ctx, title, 18f, Color.BLACK, true))
                addView(subView)
            }
            val lp = params(dp(ctx, 320), LP.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, dp(ctx, 32))
            try { wm.addView(box, lp) } catch (e: Exception) { return@post }
            card = box

            val off = dp(ctx, 360).toFloat()
            box.translationY = off
            box.animate().translationY(0f).setDuration(500)
                .setInterpolator(OvershootInterpolator(0.8f)).start()
            ui.postDelayed({
                box.animate().translationY(off).setDuration(350)
                    .withEndAction { runCatching { wm.removeView(box) }; if (card === box) cardSub = null }.start()
            }, 4500)
        }
    }

    /** Update the open earbud card with a battery level, if the earbuds report one. */
    fun cardBattery(level: Int) {
        if (level in 0..100) ui.post { cardSub?.text = "Connected · $level%" }
    }
}
