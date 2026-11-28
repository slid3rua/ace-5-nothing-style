package com.slid3r.nothinglauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DotMatrixClockView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.FILL
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD71921.toInt()
        style = Paint.Style.FILL
    }

    private val digitsMap = mapOf(
        '0' to arrayOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
        '1' to arrayOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
        '2' to arrayOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
        '3' to arrayOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
        '4' to arrayOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
        '5' to arrayOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
        '6' to arrayOf("01110", "10000", "11110", "10001", "10001", "10001", "01110"),
        '7' to arrayOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to arrayOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to arrayOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
        ':' to arrayOf("00000", "00100", "00100", "00000", "00100", "00100", "00000")
    )

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            invalidate()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(ticker)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val rows = 7
        val dotSpacing = (height / (rows + 1f)).coerceAtMost(12f)
        val radius = dotSpacing * 0.36f
        var cursorX = 4f

        for (ch in timeStr) {
            val matrix = digitsMap[ch] ?: continue
            val cols = matrix[0].length
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (matrix[r][c] == '1') {
                        val cx = cursorX + c * dotSpacing + radius
                        val cy = (r + 1) * dotSpacing
                        val paint = if (ch == ':') accentPaint else dotPaint
                        canvas.drawCircle(cx, cy, radius, paint)
                    }
                }
            }
            cursorX += (cols + 1.5f) * dotSpacing
        }
    }
}
