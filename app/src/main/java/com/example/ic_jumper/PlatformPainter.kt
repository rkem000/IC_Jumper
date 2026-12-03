package com.example.ic_jumper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

private const val TOP_PAD = 0.15f

class PlatformPainter(private val context: Context) {

    private var platW = 0f
    private var vh = 0f

    private var normalBmp: Bitmap? = null
    private var movingBmp: Bitmap? = null
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val grassLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(124, 214, 45) }
    private val grassDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(64, 150, 36) }
    private val stonePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val stoneColor = Color.rgb(42, 52, 92)
    private val stoneMovingColor = Color.rgb(70, 40, 100)
    private val cyan = Color.rgb(0, 229, 255)
    private val pink = Color.rgb(255, 20, 147)

    private val path = Path()
    private val rect = RectF()

    fun resize(platW: Float) {
        this.platW = platW
        vh = platW * 0.42f
        normalBmp = loadWidthBitmap(context, "platform", platW.toInt())
        movingBmp = loadWidthBitmap(context, "platform_moving", platW.toInt()) ?: normalBmp
        stonePaint.pathEffect = CornerPathEffect(platW * 0.05f) // скруглённые углы камня
    }

    fun draw(canvas: Canvas, x: Float, y: Float, moving: Boolean) {
        val bmp = if (moving) movingBmp else normalBmp
        if (bmp != null) {
            canvas.drawBitmap(bmp, x, y - bmp.height * TOP_PAD, bmpPaint)
            return
        }
        drawDefault(canvas, x, y, moving)
    }

    private fun drawDefault(canvas: Canvas, x: Float, y: Float, moving: Boolean) {
        val w = platW

        stonePaint.color = if (moving) stoneMovingColor else stoneColor
        path.reset()
        path.moveTo(x + w * 0.04f, y + vh * 0.18f)
        path.lineTo(x + w * 0.96f, y + vh * 0.18f)
        path.lineTo(x + w * 0.84f, y + vh)
        path.lineTo(x + w * 0.16f, y + vh)
        path.close()
        canvas.drawPath(path, stonePaint)

        lightPaint.color = if (moving) pink else cyan
        rect.set(x + w * 0.40f, y + vh * 0.52f, x + w * 0.60f, y + vh * 0.60f)
        canvas.drawRoundRect(rect, vh * 0.04f, vh * 0.04f, lightPaint)

        rect.set(x, y - vh * 0.05f, x + w, y + vh * 0.30f)
        canvas.drawRoundRect(rect, vh * 0.18f, vh * 0.18f, grassDark)
        rect.set(x, y - vh * 0.12f, x + w, y + vh * 0.22f)
        canvas.drawRoundRect(rect, vh * 0.18f, vh * 0.18f, grassLight)
    }
}