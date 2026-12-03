package com.example.ic_jumper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlin.math.min

fun loadScaledBitmap(context: Context, name: String, maxW: Float, maxH: Float): Bitmap? {
    val id = context.resources.getIdentifier(name, "drawable", context.packageName)
    if (id == 0) return null

    val opts = BitmapFactory.Options().apply { inScaled = false }
    val src = BitmapFactory.decodeResource(context.resources, id, opts) ?: return null

    val scale = min(maxW / src.width, maxH / src.height)
    return Bitmap.createScaledBitmap(
        src,
        (src.width * scale).toInt().coerceAtLeast(1),
        (src.height * scale).toInt().coerceAtLeast(1),
        true
    )
}
