package com.example.iostheme

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.format.DateUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*

private typealias LL = LinearLayout.LayoutParams

/** iOS-style dialer: Keypad / Recents / Voicemail. Calls go through the system in-call screen. */
class DialerActivity : Activity() {
    private val num = StringBuilder()
    private lateinit var display: TextView
    private lateinit var body: FrameLayout
    private val tones by lazy { runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 80) }.getOrNull() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val gray = 0xFF8E8E93.toInt()
    private val blue = 0xFF0A84FF.toInt()
    private val green = 0xFF30D158.toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        intent?.data?.schemeSpecificPart?.let { num.append(it) }

        body = FrameLayout(this)
        val labels = mutableListOf<TextView>()
        fun show(i: Int) {
            body.removeAllViews()
            body.addView(when (i) { 0 -> keypadView(); 1 -> recentsView(); 2 -> contactsView(); else -> voicemailView() })
            labels.forEachIndexed { k, t -> t.setTextColor(if (k == i) blue else gray) }
        }
        val tabs = LinearLayout(this).apply { setBackgroundColor(0xFF1C1C1E.toInt()) }
        listOf("Keypad", "Recents", "Contacts", "Voicemail").forEachIndexed { i, n ->
            val t = TextView(this).apply {
                text = n; gravity = Gravity.CENTER; textSize = 12f
                setPadding(0, dp(12), 0, dp(14)); setOnClickListener { show(i) }
            }
            labels.add(t); tabs.addView(t, LL(0, LL.WRAP_CONTENT, 1f))
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            addView(body, LL(LL.MATCH_PARENT, 0, 1f))
            addView(tabs)
        })
        show(0)
    }

    override fun onDestroy() { tones?.release(); super.onDestroy() }

    // ---- helpers ----
    private fun oval(c: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
    private fun keyLp() = LL(dp(76), dp(76)).apply { setMargins(dp(10), dp(8), dp(10), dp(8)) }
    private fun text(s: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); gravity = Gravity.CENTER
    }

    private fun dial(uri: Uri) {
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), 2); return
        }
        runCatching { startActivity(Intent(Intent.ACTION_CALL, uri)) }
            .onFailure { Toast.makeText(this, "Couldn't place the call", Toast.LENGTH_SHORT).show() }
    }

    // ---- keypad ----
    private fun keyBtn(d: String, l: String): View {
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = oval(0xFF333333.toInt())
            addView(text(d, 30f))
            if (l.isNotEmpty()) addView(text(l, 10f))
            setOnTouchListener { v, e ->
                v.alpha = when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> 0.6f
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> 1f
                    else -> v.alpha
                }
                false
            }
            setOnClickListener {
                tones?.startTone(
                    when (d) { "*" -> ToneGenerator.TONE_DTMF_S; "#" -> ToneGenerator.TONE_DTMF_P
                        else -> d.toInt() }, 120
                )
                num.append(d); display.text = num
            }
            if (d == "0") setOnLongClickListener { num.append("+"); display.text = num; true }
        }
        return k
    }

    private fun keypadView(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(8))
        }
        display = text(num.toString(), 34f).apply { minHeight = dp(64); maxLines = 1 }
        col.addView(display, LL(LL.MATCH_PARENT, LL.WRAP_CONTENT))

        val keys = listOf("1" to "", "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL", "6" to "MNO",
            "7" to "PQRS", "8" to "TUV", "9" to "WXYZ", "*" to "", "0" to "+", "#" to "")
        for (r in 0 until 4) {
            val row = LinearLayout(this)
            for (c in 0 until 3) { val (d, l) = keys[r * 3 + c]; row.addView(keyBtn(d, l), keyLp()) }
            col.addView(row)
        }
        val last = LinearLayout(this)
        last.addView(View(this), keyLp())
        last.addView(text("📞", 30f).apply {
            background = oval(green)
            setOnClickListener { if (num.isNotEmpty()) dial(Uri.fromParts("tel", num.toString(), null)) }
        }, keyLp())
        last.addView(text("⌫", 26f).apply {
            setOnClickListener { if (num.isNotEmpty()) num.setLength(num.length - 1); display.text = num }
            setOnLongClickListener { num.setLength(0); display.text = num; true }
        }, keyLp())
        col.addView(last)
        return col
    }

    // ---- recents ----
    private fun recentsView(): View {
        val sv = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(24), dp(20), dp(8))
        }
        sv.addView(list)
        list.addView(text("Recents", 28f).apply { gravity = Gravity.START; setPadding(0, 0, 0, dp(8)) })

        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            list.addView(Button(this).apply {
                text = "Allow call history"
                setOnClickListener { requestPermissions(arrayOf(Manifest.permission.READ_CALL_LOG), 3) }
            })
            return sv
        }
        runCatching {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE),
                null, null, "${CallLog.Calls.DATE} DESC"
            )?.use { c ->
                var n = 0
                while (c.moveToNext() && n++ < 50) {
                    val number = c.getString(0) ?: ""
                    val name = c.getString(1)
                    val missed = c.getInt(2) == CallLog.Calls.MISSED_TYPE
                    val whenTxt = DateUtils.getRelativeTimeSpanString(c.getLong(3)).toString()
                    list.addView(LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(0, dp(10), 0, dp(10))
                        addView(text(if (name.isNullOrEmpty()) number else name, 18f,
                            if (missed) 0xFFFF453A.toInt() else Color.WHITE).apply { gravity = Gravity.START })
                        addView(text(whenTxt, 13f, gray).apply { gravity = Gravity.START })
                        setOnClickListener { dial(Uri.fromParts("tel", number, null)) }
                    })
                }
            }
        }
        return sv
    }

    // ---- contacts ----
    private fun loadContacts(): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val p = ContactsContract.CommonDataKinds.Phone
        runCatching {
            contentResolver.query(
                p.CONTENT_URI, arrayOf(p.DISPLAY_NAME, p.NUMBER), null, null,
                "${p.DISPLAY_NAME} COLLATE NOCASE ASC"
            )?.use { c ->
                while (c.moveToNext()) out.add((c.getString(0) ?: "") to (c.getString(1) ?: ""))
            }
        }
        return out.distinct()
    }

    private fun contactsView(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(24), dp(20), dp(8))
        }
        col.addView(text("Contacts", 28f).apply { gravity = Gravity.START; setPadding(0, 0, 0, dp(8)) })

        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            col.addView(Button(this).apply {
                text = "Allow contacts"
                setOnClickListener { requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 4) }
            })
            return col
        }

        val search = EditText(this).apply {
            hint = "Search"; setHintTextColor(gray); setTextColor(Color.WHITE); setSingleLine()
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(0xFF1C1C1E.toInt()) }
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(search, LL(LL.MATCH_PARENT, LL.WRAP_CONTENT))
        col.addView(ScrollView(this).apply { addView(list) }, LL(LL.MATCH_PARENT, 0, 1f))

        val all = loadContacts()
        fun fill(q: String) {
            list.removeAllViews()
            var last = ' '
            all.filter { q.isEmpty() || it.first.contains(q, true) || it.second.contains(q) }
                .forEach { (name, number) ->
                    val letter = name.firstOrNull()?.uppercaseChar() ?: '#'
                    if (q.isEmpty() && letter != last) {
                        last = letter
                        list.addView(text(letter.toString(), 14f, gray).apply {
                            gravity = Gravity.START; setPadding(0, dp(14), 0, dp(4))
                        })
                    }
                    list.addView(LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(0, dp(8), 0, dp(8))
                        addView(text(name, 18f).apply { gravity = Gravity.START })
                        addView(text(number, 13f, gray).apply { gravity = Gravity.START })
                        setOnClickListener { dial(Uri.fromParts("tel", number, null)) }
                    })
                }
        }
        fill("")
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) { fill(e.toString()) }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
        return col
    }

    // ---- voicemail ----
    private fun voicemailView(): View {
        val prefs = getSharedPreferences("p", 0)
        val field = EditText(this).apply {
            hint = "Voicemail number (optional)"; setHintTextColor(gray); setTextColor(Color.WHITE)
            setSingleLine(); inputType = InputType.TYPE_CLASS_PHONE; gravity = Gravity.CENTER
            setText(prefs.getString("vm", ""))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(0xFF1C1C1E.toInt()) }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
            addView(text("Voicemail", 28f))
            addView(text("Most carriers (Jio, Airtel, Vi) don't support visual voicemail, so this dials " +
                "your voicemail number. Leave the box empty to use the one on your SIM, or type the " +
                "number your carrier gave you.", 14f, gray).apply { setPadding(0, dp(12), 0, dp(20)) })
            addView(field, LL(LL.MATCH_PARENT, LL.WRAP_CONTENT))
            addView(text("Call Voicemail", 18f).apply {
                setPadding(dp(32), dp(14), dp(32), dp(14))
                background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(green) }
                setOnClickListener {
                    val n = field.text.toString().trim()
                    prefs.edit().putString("vm", n).apply()
                    dial(if (n.isEmpty()) Uri.fromParts("voicemail", "", null) else Uri.fromParts("tel", n, null))
                }
            }, LL(LL.WRAP_CONTENT, LL.WRAP_CONTENT).apply { topMargin = dp(24) })
        }
    }
}
