package com.example.iostheme

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** Simple drawn earbuds + charging case, used on the connect card. */
class EarbudView(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        // case
        p.style = Paint.Style.FILL; p.color = 0xFFE5E5EA.toInt()
        cv.drawRoundRect(w * 0.28f, h * 0.45f, w * 0.72f, h * 0.97f, w * 0.1f, w * 0.1f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = 0xFFC7C7CC.toInt()
        cv.drawRoundRect(w * 0.28f, h * 0.45f, w * 0.72f, h * 0.97f, w * 0.1f, w * 0.1f, p)
        cv.drawLine(w * 0.28f, h * 0.62f, w * 0.72f, h * 0.62f, p)
        // buds
        for (x in listOf(0.38f, 0.62f)) {
            p.style = Paint.Style.FILL; p.color = 0xFFFFFFFF.toInt()
            cv.drawRoundRect(w * x - w * 0.03f, h * 0.18f, w * x + w * 0.03f, h * 0.5f, w * 0.03f, w * 0.03f, p)
            cv.drawCircle(w * x, h * 0.16f, w * 0.075f, p)
            p.style = Paint.Style.STROKE; p.color = 0xFFC7C7CC.toInt()
            cv.drawCircle(w * x, h * 0.16f, w * 0.075f, p)
        }
    }
}
