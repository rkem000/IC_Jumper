package com.example.ic_jumper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.max

fun loadCoverBitmap(context: Context, name: String, targetW: Int, targetH: Int): Bitmap? {
    val res = context.resources
    val id = res.getIdentifier(name, "drawable", context.packageName)
    if (id == 0 || targetW <= 0 || targetH <= 0) return null

    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inScaled = false
    }
    BitmapFactory.decodeResource(res, id, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetW && bounds.outHeight / (sample * 2) >= targetH) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inScaled = false
    }
    val src = BitmapFactory.decodeResource(res, id, opts) ?: return null

    val scale = max(targetW.toFloat() / src.width, targetH.toFloat() / src.height)
    val dx = (targetW - src.width * scale) / 2f
    val dy = (targetH - src.height * scale) / 2f
    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate(dx, dy)
    }
    val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(src, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
    src.recycle()
    return out
}

fun loadWidthBitmap(context: Context, name: String, targetW: Int): Bitmap? {
    val res = context.resources
    val id = res.getIdentifier(name, "drawable", context.packageName)
    if (id == 0 || targetW <= 0) return null

    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inScaled = false
    }
    BitmapFactory.decodeResource(res, id, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetW) sample *= 2
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inScaled = false
    }
    val src = BitmapFactory.decodeResource(res, id, opts) ?: return null
    if (src.width == targetW) return src

    val targetH = (src.height * targetW.toFloat() / src.width).toInt().coerceAtLeast(1)
    val out = Bitmap.createScaledBitmap(src, targetW, targetH, true)
    if (out !== src) src.recycle()
    return out
}