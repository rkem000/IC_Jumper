package com.example.ic_jumper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.min

enum class Pose { IDLE, JUMP, FALL }

class CharacterSprites(context: Context, spec: CharacterSpec) {

    private val idle: SpriteStrip? =
        spec.idle?.let { SpriteStrip.load(context, it) }
            ?: SpriteStrip.load(context, AnimSpec(spec.staticName, frames = 1))
    private val jump: SpriteStrip? = spec.jump?.let { SpriteStrip.load(context, it) }
    private val fall: SpriteStrip? = spec.fall?.let { SpriteStrip.load(context, it) }

    private val previewBmp: Bitmap? = SpriteStrip.loadBitmap(context, "${spec.staticName}_preview")
    private val previewDst = RectF()
    private val previewPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun drawPreview(canvas: Canvas, cx: Float, cy: Float, maxW: Float, maxH: Float): Boolean {
        val b = previewBmp ?: return false
        val scale = min(maxW / b.width, maxH / b.height)
        val dw = b.width * scale
        val dh = b.height * scale
        previewDst.set(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f)
        canvas.drawBitmap(b, null, previewDst, previewPaint)
        return true
    }

    private val base: SpriteStrip? = idle ?: jump ?: fall

    val hasSprites: Boolean get() = base != null

    fun scaleFor(targetH: Float, maxW: Float): Float {
        val s = base ?: return 1f
        return min(targetH / s.visH, maxW / s.visW)
    }

    fun hitW(scale: Float): Float = (base?.visW ?: 0f) * scale
    fun hitH(scale: Float): Float = (base?.visH ?: 0f) * scale

    fun draw(
        canvas: Canvas, pose: Pose, time: Float, scale: Float,
        feetX: Float, feetY: Float, flip: Boolean
    ): Boolean {
        val strip = when (pose) {
            Pose.IDLE -> idle ?: jump ?: fall
            Pose.JUMP -> jump ?: idle ?: fall
            Pose.FALL -> fall ?: jump ?: idle
        } ?: return false
        strip.draw(canvas, time, scale, feetX, feetY, flip)
        return true
    }
}