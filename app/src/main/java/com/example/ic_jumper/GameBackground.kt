package com.example.ic_jumper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import kotlin.math.min
import kotlin.random.Random

private const val CLOUD_FACTOR = 0.25f
private const val SKY_PAN_FACTOR = 0.05f
private const val FAR_CITY_FACTOR = 0.10f
private const val NEAR_CITY_FACTOR = 0.20f
private const val IMAGE_CITY_FACTOR = 0.15f


class GameBackground(private val context: Context) {

    private class Cloud(var x: Float, val y: Float, val r: Float, val speed: Float, val alpha: Int)
    private class Building(val x: Float, val w: Float, val h: Float, val light: Int)

    private var w = 0f
    private var h = 0f
    private val rnd = Random(7)

    private var skyBmp: Bitmap? = null
    private var cloudsBmp: Bitmap? = null
    private var cityBmp: Bitmap? = null

    // если не загрузиться картнки
    private val skyPaint = Paint()
    private var skyStep = -1
    private val dayTop = Color.rgb(70, 160, 255)
    private val dayBottom = Color.rgb(170, 225, 255)
    private val nightTop = Color.rgb(12, 10, 50)
    private val nightBottom = Color.rgb(70, 50, 140)

    // звёзды
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private var stars = FloatArray(0)

    //облака
    private val clouds = ArrayList<Cloud>()
    private var cloudStrip = 0f
    private val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // город
    private val farCity = ArrayList<Building>()
    private val nearCity = ArrayList<Building>()
    private var farMaxH = 0f
    private var nearMaxH = 0f
    private val farPaint = Paint().apply { color = Color.argb(170, 110, 160, 230) }
    private val nearPaint = Paint().apply { color = Color.argb(235, 70, 110, 190) }
    private val lightPaint = Paint()
    private val cyan = Color.rgb(0, 229, 255)
    private val pink = Color.rgb(255, 20, 147)

    fun resize(newW: Float, newH: Float) {
        w = newW
        h = newH

        // небо: если картинка ниже экрана — растягиваем на весь экран
        var sky = loadWidthBitmap(context, "game_bg", w.toInt())
        if (sky != null && sky.height < h) {
            sky = loadCoverBitmap(context, "game_bg", w.toInt(), h.toInt())
        }
        skyBmp = sky
        cloudsBmp = loadWidthBitmap(context, "game_clouds", w.toInt())
        cityBmp = loadWidthBitmap(context, "game_city", w.toInt())

        // звёзды
        stars = FloatArray(45 * 3)
        for (i in 0 until 45) {
            stars[i * 3] = rnd.nextFloat() * w
            stars[i * 3 + 1] = rnd.nextFloat() * h
            stars[i * 3 + 2] = w * (0.002f + rnd.nextFloat() * 0.004f)
        }

        // облака
        clouds.clear()
        cloudStrip = h * 1.4f
        for (i in 0 until 8) {
            clouds.add(
                Cloud(
                    x = rnd.nextFloat() * w,
                    y = rnd.nextFloat() * cloudStrip,
                    r = w * (0.07f + rnd.nextFloat() * 0.08f),
                    speed = (rnd.nextFloat() - 0.5f) * w * 0.04f,
                    alpha = 150 + rnd.nextInt(80)
                )
            )
        }

        farMaxH = h * 0.22f
        nearMaxH = h * 0.16f
        makeCity(farCity, h * 0.10f, farMaxH, w * 0.07f, w * 0.14f)
        makeCity(nearCity, h * 0.06f, nearMaxH, w * 0.06f, w * 0.12f)
        skyStep = -1
    }

    private fun makeCity(list: ArrayList<Building>, minH: Float, maxH: Float, minW: Float, maxW: Float) {
        list.clear()
        var x = -w * 0.05f
        while (x < w) {
            val bw = minW + rnd.nextFloat() * (maxW - minW)
            val bh = minH + rnd.nextFloat() * (maxH - minH)
            list.add(Building(x, bw, bh, if (rnd.nextBoolean()) cyan else pink))
            x += bw + w * 0.005f
        }
    }

    //Облака плывут в стороны
    fun update(dt: Float) {
        for (c in clouds) {
            c.x += c.speed * dt
            if (c.x > w + c.r * 2f) c.x = -c.r * 2f
            else if (c.x < -c.r * 2f) c.x = w + c.r * 2f
        }
    }

    fun draw(canvas: Canvas, camera: Float, score: Int) {
        val t = (score / 4000f).coerceIn(0f, 1f)
        drawSky(canvas, camera, t)
        drawClouds(canvas, camera)
        drawCity(canvas, camera)
    }

    // небо

    private fun drawSky(canvas: Canvas, camera: Float, t: Float) {
        val bmp = skyBmp
        if (bmp != null) {
            val extra = bmp.height - h
            val pan = min(camera * SKY_PAN_FACTOR, extra)
            canvas.drawBitmap(bmp, 0f, -extra + pan, null)
            return
        }

        val step = (t * 50).toInt()
        if (step != skyStep) {
            skyStep = step
            skyPaint.shader = LinearGradient(
                0f, 0f, 0f, h,
                lerpColor(dayTop, nightTop, t), lerpColor(dayBottom, nightBottom, t),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        if (t > 0.4f) {
            starPaint.alpha = (((t - 0.4f) / 0.6f) * 255).toInt().coerceIn(0, 255)
            for (i in 0 until stars.size / 3) {
                canvas.drawCircle(stars[i * 3], stars[i * 3 + 1], stars[i * 3 + 2], starPaint)
            }
        }
    }

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        val r = Color.red(a) + ((Color.red(b) - Color.red(a)) * t).toInt()
        val g = Color.green(a) + ((Color.green(b) - Color.green(a)) * t).toInt()
        val bl = Color.blue(a) + ((Color.blue(b) - Color.blue(a)) * t).toInt()
        return Color.rgb(r, g, bl)
    }

    // облака

    private fun drawClouds(canvas: Canvas, camera: Float) {
        val bmp = cloudsBmp
        if (bmp != null) {
            // картинка повторяется по вертикали и ползёт вниз медленнее платформ
            val ch = bmp.height.toFloat()
            var y = (camera * CLOUD_FACTOR) % ch - ch
            while (y < h) {
                canvas.drawBitmap(bmp, 0f, y, null)
                y += ch
            }
            return
        }

        for (c in clouds) {
            val sy = (c.y + camera * CLOUD_FACTOR) % cloudStrip - h * 0.2f
            cloudPaint.color = Color.argb(c.alpha, 255, 255, 255)
            val r = c.r
            canvas.drawCircle(c.x, sy, r, cloudPaint)
            canvas.drawCircle(c.x - r * 0.9f, sy + r * 0.2f, r * 0.7f, cloudPaint)
            canvas.drawCircle(c.x + r * 0.9f, sy + r * 0.15f, r * 0.75f, cloudPaint)
            canvas.drawRoundRect(
                c.x - r * 1.5f, sy + r * 0.2f, c.x + r * 1.6f, sy + r * 0.9f,
                r * 0.4f, r * 0.4f, cloudPaint
            )
        }
    }

    // гооод

    private fun drawCity(canvas: Canvas, camera: Float) {
        val bmp = cityBmp
        if (bmp != null) {
            val y = h - bmp.height + camera * IMAGE_CITY_FACTOR
            if (y < h) canvas.drawBitmap(bmp, 0f, y, null)
            return
        }
        if (skyBmp != null) return

        cityLayer(canvas, farCity, farMaxH, farPaint, camera * FAR_CITY_FACTOR, false)
        cityLayer(canvas, nearCity, nearMaxH, nearPaint, camera * NEAR_CITY_FACTOR, true)
    }

    private fun cityLayer(
        canvas: Canvas, list: List<Building>, maxH: Float, paint: Paint, shift: Float, lights: Boolean
    ) {
        val base = h + shift
        if (base - maxH >= h) return

        for (b in list) {
            val top = base - b.h
            canvas.drawRect(b.x, top, b.x + b.w, base, paint)
            if (lights) {
                lightPaint.color = b.light
                val ly = top + b.h * 0.12f
                canvas.drawRect(b.x + b.w * 0.15f, ly, b.x + b.w * 0.85f, ly + h * 0.004f, lightPaint)
            }
        }
    }
}
//такое как город и звезды предназначены если не будут загружены картинки