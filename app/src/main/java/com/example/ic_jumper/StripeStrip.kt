package com.example.ic_jumper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.min

class SpriteStrip(private val bitmap: Bitmap, private val spec: AnimSpec) {

    private val columns = spec.columns.coerceAtLeast(1)
    private val rows = spec.rows.coerceAtLeast(1)
    private val cellW = bitmap.width / columns
    private val cellH = bitmap.height / rows
    private val start = spec.start.coerceIn(0, columns * rows - 1)
    private val frames = spec.frames.coerceIn(1, columns * rows - start)

    private val bottoms = IntArray(frames) { cellH }

    var visW = cellW.toFloat()
        private set
    var visH = cellH.toFloat()
        private set
    private var refCenterX = cellW / 2f
    private var refBottom = cellH

    private val src = Rect()
    private val dst = RectF()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        analyze()
    }

    private fun analyze() {
        val px = IntArray(cellW * cellH)
        for (i in 0 until frames) {
            val idx = start + i
            bitmap.getPixels(px, 0, cellW, (idx % columns) * cellW, (idx / columns) * cellH, cellW, cellH)

            var left = cellW
            var right = -1
            var top = cellH
            var bottom = -1
            for (y in 0 until cellH) {
                val rowStart = y * cellW
                for (x in 0 until cellW) {
                    if ((px[rowStart + x] ushr 24) > 16) {
                        if (x < left) left = x
                        if (x > right) right = x
                        if (top == cellH) top = y
                        bottom = y
                    }
                }
            }
            if (bottom < 0) continue

            bottoms[i] = bottom + 1
            if (i == 0) {
                visW = (right - left + 1).toFloat()
                visH = (bottom + 1 - top).toFloat()
                refCenterX = (left + right + 1) / 2f
                refBottom = bottom + 1
            }
        }
    }

    private fun frameIndex(time: Float): Int {
        val i = (time * spec.fps).toInt()
        return if (spec.loop) i % frames else min(i, frames - 1)
    }

    fun draw(canvas: Canvas, time: Float, scale: Float, feetX: Float, feetY: Float, flip: Boolean) {
        val i = frameIndex(time)
        val idx = start + i
        val col = idx % columns
        val row = idx / columns
        src.set(col * cellW, row * cellH, (col + 1) * cellW, (row + 1) * cellH)

        val anchorY = if (spec.alignFeet) bottoms[i] else refBottom
        val left = feetX - refCenterX * scale
        val top = feetY - anchorY * scale
        dst.set(left, top, left + cellW * scale, top + cellH * scale)

        if (flip) {
            canvas.save()
            canvas.scale(-1f, 1f, feetX, feetY)
            canvas.drawBitmap(bitmap, src, dst, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(bitmap, src, dst, paint)
        }
    }

    companion object {
        private val cache = HashMap<String, Bitmap>()

        fun load(context: Context, spec: AnimSpec): SpriteStrip? {
            val bmp = cache[spec.resName]
                ?: decode(context, spec.resName)?.also { cache[spec.resName] = it }
                ?: return null
            return SpriteStrip(bmp, spec)
        }

        fun loadBitmap(context: Context, name: String): Bitmap? =
            cache[name] ?: decode(context, name)?.also { cache[name] = it }

        private fun decode(context: Context, name: String): Bitmap? {
            val id = context.resources.getIdentifier(name, "drawable", context.packageName)
            if (id == 0) return null
            val opts = BitmapFactory.Options().apply { inScaled = false }
            return BitmapFactory.decodeResource(context.resources, id, opts)
        }
    }
}