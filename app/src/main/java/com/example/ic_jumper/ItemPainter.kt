package com.example.ic_jumper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.sin

private const val SPIN_IMAGES = false

class ItemPainter(private val context: Context) {

    private var size = 0f
    private var goodBmp: Bitmap? = null
    private var badBmp: Bitmap? = null
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    // звездочка
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 214, 0) }
    private val starRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        color = Color.rgb(255, 143, 0)
    }

    // бомба
    private val minePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(45, 45, 60) }
    private val spikePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.rgb(45, 45, 60)
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(229, 57, 53) }

    private val path = Path()

    fun resize(size: Float) {
        this.size = size
        goodBmp = loadWidthBitmap(context, "item_good", size.toInt())
        badBmp = loadWidthBitmap(context, "item_bad", size.toInt())
        starRim.strokeWidth = size * 0.05f
        spikePaint.strokeWidth = size * 0.12f
    }

    fun draw(canvas: Canvas, item: FallingItem) {
        val bmp = if (item.good) goodBmp else badBmp

        canvas.save()
        if (bmp == null || SPIN_IMAGES) canvas.rotate(item.angle, item.x, item.y)

        when {
            bmp != null -> canvas.drawBitmap(bmp, item.x - bmp.width / 2f, item.y - bmp.height / 2f, bmpPaint)
            item.good -> drawStar(canvas, item.x, item.y)
            else -> drawMine(canvas, item.x, item.y)
        }
        canvas.restore()
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float) {
        val outer = size * 0.5f
        val inner = outer * 0.45f
        path.reset()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outer else inner
            val a = Math.toRadians((-90 + i * 36).toDouble())
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, starPaint)
        canvas.drawPath(path, starRim)
    }

    private fun drawMine(canvas: Canvas, cx: Float, cy: Float) {
        val r = size * 0.5f
        for (k in 0 until 8) {
            val a = Math.toRadians((k * 45).toDouble())
            canvas.drawLine(
                cx + (r * 0.6f * cos(a)).toFloat(), cy + (r * 0.6f * sin(a)).toFloat(),
                cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat(),
                spikePaint
            )
        }
        canvas.drawCircle(cx, cy, r * 0.7f, minePaint)
        canvas.drawCircle(cx, cy, r * 0.3f, corePaint)
    }
}