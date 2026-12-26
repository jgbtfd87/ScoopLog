package com.example.drawer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

class ColorPickerOverlay(
    context: Context,
    private val bitmap: Bitmap
) : View(context) {
    var onSampleChanged: ((String, Int) -> Unit)? = null

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = false
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(4f)
        color = Color.WHITE
    }
    private val ringShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(7f)
        color = Color.parseColor("#CC000000")
    }
    private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
        color = Color.WHITE
    }
    private val crossShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(3f)
        color = Color.parseColor("#CC000000")
    }
    private val gridPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = Color.parseColor("#55FFFFFF")
    }
    private val loupeClip = Path()
    private val dest = Rect()
    private val loupeRadius = dp(78f)
    private val loupeGap = dp(28f)
    private val zoomCells = 11
    private var sampleX = 0f
    private var sampleY = 0f
    private var sampledColor = Color.BLACK
    private var sampledHex = "#000000"
    private var placed = false

    fun currentHex(): String = sampledHex

    fun currentColor(): Int = sampledColor

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        dest.set(0, 0, w, h)
        if (!placed && w > 0 && h > 0) {
            sampleX = w / 2f
            sampleY = h / 2f
            placed = true
            updateSample()
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawBitmap(bitmap, null, dest, bitmapPaint)
        drawSampleCrosshair(canvas)
        drawLoupe(canvas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                moveSample(event.x, event.y)
            }
        }
        return true
    }

    private fun moveSample(x: Float, y: Float) {
        sampleX = x.coerceIn(0f, width.toFloat())
        sampleY = y.coerceIn(0f, height.toFloat())
        updateSample()
        invalidate()
    }

    private fun updateSample() {
        val (bx, by) = ColorPick.bitmapPoint(
            sampleX,
            sampleY,
            width,
            height,
            bitmap.width,
            bitmap.height
        )
        sampledColor = bitmap.getPixel(bx, by)
        sampledHex = ColorPick.hex(sampledColor)
        onSampleChanged?.invoke(sampledHex, sampledColor)
    }

    private fun drawSampleCrosshair(canvas: Canvas) {
        val arm = dp(10f)
        canvas.drawLine(sampleX - arm, sampleY, sampleX + arm, sampleY, crossShadowPaint)
        canvas.drawLine(sampleX, sampleY - arm, sampleX, sampleY + arm, crossShadowPaint)
        canvas.drawLine(sampleX - arm, sampleY, sampleX + arm, sampleY, crossPaint)
        canvas.drawLine(sampleX, sampleY - arm, sampleX, sampleY + arm, crossPaint)
    }

    private fun drawLoupe(canvas: Canvas) {
        val loupeCx = sampleX.coerceIn(loupeRadius + dp(8f), width - loupeRadius - dp(8f))
        val above = sampleY - loupeRadius - loupeGap
        val loupeCy = if (above - loupeRadius > dp(12f)) {
            above
        } else {
            (sampleY + loupeRadius + loupeGap).coerceAtMost(height - loupeRadius - dp(12f))
        }
        val (bx, by) = ColorPick.bitmapPoint(
            sampleX,
            sampleY,
            width,
            height,
            bitmap.width,
            bitmap.height
        )
        val cell = (loupeRadius * 2f) / zoomCells
        val originX = loupeCx - loupeRadius
        val originY = loupeCy - loupeRadius
        val half = zoomCells / 2

        loupeClip.reset()
        loupeClip.addCircle(loupeCx, loupeCy, loupeRadius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(loupeClip)
        canvas.drawColor(Color.BLACK)
        for (row in 0 until zoomCells) {
            for (col in 0 until zoomCells) {
                val px = (bx + col - half).coerceIn(0, bitmap.width - 1)
                val py = (by + row - half).coerceIn(0, bitmap.height - 1)
                val left = originX + col * cell
                val top = originY + row * cell
                val paint = Paint().apply { color = bitmap.getPixel(px, py) }
                canvas.drawRect(left, top, left + cell, top + cell, paint)
                canvas.drawRect(left, top, left + cell, top + cell, gridPaint)
            }
        }
        val centerLeft = originX + half * cell
        val centerTop = originY + half * cell
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2f)
            color = Color.WHITE
        }
        canvas.drawRect(centerLeft, centerTop, centerLeft + cell, centerTop + cell, centerPaint)
        canvas.restore()

        canvas.drawCircle(loupeCx, loupeCy, loupeRadius, ringShadowPaint)
        ringPaint.color = sampledColor
        canvas.drawCircle(loupeCx, loupeCy, loupeRadius, ringPaint)
        canvas.drawCircle(
            loupeCx,
            loupeCy,
            loupeRadius - dp(3f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = dp(2f)
                color = Color.WHITE
            }
        )
        canvas.drawRoundRect(
            RectF(
                loupeCx - dp(46f),
                loupeCy + loupeRadius + dp(8f),
                loupeCx + dp(46f),
                loupeCy + loupeRadius + dp(34f)
            ),
            dp(12f),
            dp(12f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E61C1C1E") }
        )
        canvas.drawText(
            sampledHex,
            loupeCx,
            loupeCy + loupeRadius + dp(26f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = dp(13f)
            }
        )
    }

    private fun dp(value: Float): Float {
        return value * resources.displayMetrics.density
    }
}
