package com.example.iostheme

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

class IosKeyboard : InputMethodService() {
    private var layer = 0   // 0 letters, 1 numbers, 2 symbols
    private var shift = 0   // 0 off, 1 once, 2 caps lock
    private var lastShiftTap = 0L
    private var dark = false
    private var popup: PopupWindow? = null
    private lateinit var root: LinearLayout
    private val ui = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreateInputView(): View {
        dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(if (dark) 0xFF2B2B2D.toInt() else 0xFFD1D4D9.toInt())
            setPadding(dp(3), dp(8), dp(3), dp(6))
        }
        render()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val cls = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        layer = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) 1 else 0
        val before = currentInputConnection?.getTextBeforeCursor(1, 0)
        shift = if (before.isNullOrEmpty()) 1 else 0
        if (::root.isInitialized) render()
    }

    // ---- actions ----
    private fun commit(s: String) { currentInputConnection?.commitText(s, 1) }

    private fun del() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) ic.deleteSurroundingText(1, 0) else ic.commitText("", 1)
    }

    private fun enter() {
        val ic = currentInputConnection ?: return
        val ei = currentInputEditorInfo ?: return
        val action = ei.imeOptions and EditorInfo.IME_MASK_ACTION
        val multi = (ei.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (multi || action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        } else ic.performEditorAction(action)
    }

    private fun onShift() {
        val now = System.currentTimeMillis()
        shift = if (now - lastShiftTap < 350) 2 else if (shift == 0) 1 else 0
        lastShiftTap = now
        render()
    }

    // ---- layout ----
    private fun row(build: (LinearLayout) -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        build(this)
    }

    private fun spacer(r: LinearLayout, w: Float) = r.addView(View(this), LinearLayout.LayoutParams(0, 1, w))

    private fun render() {
        root.removeAllViews()
        val letters = layer == 0
        val r = when (layer) {
            0 -> listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
            1 -> listOf("1234567890", "-/:;()$&@\"", ".,?!'")
            else -> listOf("[]{}#%^*+=", "_\\|~<>€£¥•", ".,?!'")
        }
        root.addView(row { l -> r[0].forEach { l.addView(letter(it)) } })
        root.addView(row { l ->
            val pad = if (r[1].length < 10) 0.5f else 0f
            if (pad > 0f) spacer(l, pad)
            r[1].forEach { l.addView(letter(it)) }
            if (pad > 0f) spacer(l, pad)
        })
        root.addView(row { l ->
            when (layer) {
                0 -> l.addView(key(arrayOf("⇧", "⬆", "⇪")[shift], 1.5f, true, 2) { onShift() })
                1 -> l.addView(key("#+=", 1.5f, true, 2) { layer = 2; render() })
                else -> l.addView(key("123", 1.5f, true, 2) { layer = 1; render() })
            }
            r[2].forEach { l.addView(letter(it, if (letters) 1f else 1.4f)) }
            l.addView(key("⌫", 1.5f, true, 1, repeat = true) { del() })
        })
        root.addView(row { l ->
            l.addView(key(if (letters) "123" else "ABC", 1.4f, true, 2) { layer = if (letters) 1 else 0; render() })
            l.addView(key("🌐", 1f, true, 2) { switchToNextInputMethod(false) })
            l.addView(key("space", 4.5f, false, 2) { commit(" ") })
            l.addView(key("return", 1.8f, true, 2) { enter() })
        })
    }

    private fun letter(ch: Char, w: Float = 1f): View {
        val s = if (layer == 0 && shift > 0) ch.uppercase() else ch.toString()
        return key(s, w, false, 0, popupChar = true) {
            commit(s)
            if (shift == 1) { shift = 0; render() }
        }
    }

    private fun key(
        label: String, w: Float, special: Boolean, snd: Int,
        popupChar: Boolean = false, repeat: Boolean = false, act: () -> Unit
    ): View {
        val light = Color.WHITE
        val lightSpecial = 0xFFADB3BC.toInt()
        val darkKey = 0xFF6A6A6C.toInt()
        val darkSpecial = 0xFF444446.toInt()
        val normal = if (special) (if (dark) darkSpecial else lightSpecial) else (if (dark) darkKey else light)
        val alt = if (special) (if (dark) darkKey else light) else (if (dark) darkSpecial else lightSpecial)
        val bg = GradientDrawable().apply { cornerRadius = dp(5).toFloat(); setColor(normal) }

        val v = TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = if (label.length > 1) 15f else 22f
            setTextColor(if (dark) Color.WHITE else Color.BLACK)
            background = bg
            layoutParams = LinearLayout.LayoutParams(0, dp(46), w).apply { setMargins(dp(3), dp(5), dp(3), dp(5)) }
        }
        var rep: Runnable? = null
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    bg.setColor(alt)
                    Sound.key(snd)
                    if (popupChar) showPop(view, label)
                    if (repeat) {
                        act()
                        val loop = object : Runnable {
                            override fun run() { act(); Sound.key(snd); ui.postDelayed(this, 60) }
                        }
                        rep = loop
                        ui.postDelayed(loop, 400)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    bg.setColor(normal)
                    popup?.dismiss(); popup = null
                    rep?.let { ui.removeCallbacks(it) }
                    if (e.actionMasked == MotionEvent.ACTION_UP && !repeat) ui.post { act() }
                }
            }
            true
        }
        return v
    }

    /** iOS-style magnified letter bubble above the pressed key. */
    private fun showPop(anchor: View, text: String) {
        runCatching {
            val w = anchor.width + dp(16)
            val h = anchor.height + dp(30)
            val t = TextView(this).apply {
                this.text = text; textSize = 32f; gravity = Gravity.CENTER
                setTextColor(if (dark) Color.WHITE else Color.BLACK)
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(if (dark) 0xFF6A6A6C.toInt() else Color.WHITE)
                }
            }
            popup?.dismiss()
            val p = PopupWindow(t, w, h).apply { isTouchable = false; elevation = 8f }
            popup = p
            val loc = IntArray(2)
            anchor.getLocationOnScreen(loc)
            p.showAtLocation(anchor, Gravity.NO_GRAVITY, loc[0] - dp(8), loc[1] - h)
        }
    }
}
