package com.example.ic_jumper

import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

private const val MOVING_FROM_SCORE = 150

private const val ITEMS_FROM_SCORE = 300

private const val GOOD_ITEM_POINTS = 100

class GameWorld {

    //размеры
    var width = 0f
        private set
    var height = 0f
        private set
    var platW = 0f
        private set
    var platH = 0f
        private set

    //физика
    private var gravity = 0f
    private var jumpSpeed = 0f

    var playerX = 0f
        private set
    var playerY = 0f
        private set
    var playerW = 0f
        private set
    var playerH = 0f
        private set
    var vx = 0f
        private set
    var vy = 0f
        private set

    //платформы и очки
    private val _platforms = ArrayList<Platform>()
    val platforms: List<Platform> get() = _platforms

    private var climbed = 0f

    val cameraY: Float get() = climbed

    //падающие предметы
    var itemSize = 0f
        private set
    private val _items = ArrayList<FallingItem>()
    val items: List<FallingItem> get() = _items
    private var spawnTimer = 0f
    private var bonus = 0 // очки полученные за предметы
    var killedByItem = false // игра закончилась изза предмета
        private set

    var onGoodCatch: ((x: Float, y: Float, points: Int) -> Unit)? = null
    var score = 0
        private set

    fun resize(w: Float, h: Float) {
        width = w
        height = h
        platW = w * 0.20f
        platH = w * 0.035f
        itemSize = w * 0.11f

        // высота прыжка 30% экрана
        gravity = h * 2.0f
        jumpSpeed = sqrt(2f * gravity * (h * 0.30f))
    }

    fun start(pW: Float, pH: Float) {
        playerW = pW
        playerH = pH

        _platforms.clear()
        _items.clear()
        climbed = 0f
        score = 0
        bonus = 0
        killedByItem = false
        spawnTimer = 1f
        vx = 0f

        val startY = height * 0.75f
        _platforms.add(Platform(width / 2f - platW / 2f, startY))
        playerX = width / 2f
        playerY = startY - playerH
        vy = -jumpSpeed

        generatePlatforms()
    }

    private fun generatePlatforms() {
        var topY = _platforms.minOf { it.y }
        val difficulty = min(climbed / height / 60f, 1f)
        val minGap = height * 0.08f
        val maxGap = height * (0.13f + 0.08f * difficulty)
        val movingChance = (0.25f + (score - MOVING_FROM_SCORE) / 10000f).coerceIn(0.25f, 0.5f)
        while (topY > -height * 0.2f) {
            topY -= minGap + Random.nextFloat() * (maxGap - minGap)
            val platform = Platform(Random.nextFloat() * (width - platW), topY)
            if (score >= MOVING_FROM_SCORE && Random.nextFloat() < movingChance) {
                val dir = if (Random.nextBoolean()) 1f else -1f
                platform.speed = dir * width * (0.15f + Random.nextFloat() * 0.15f)
            }
            _platforms.add(platform)
        }
    }

    private fun updateItems(dt: Float): Boolean {
        if (score >= ITEMS_FROM_SCORE) {
            val t = min((score - ITEMS_FROM_SCORE) / 6000f, 1f)
            spawnTimer -= dt
            if (spawnTimer <= 0f && _items.size < 5) {
                spawnItem(t)
                spawnTimer = (1.2f + Random.nextFloat() * 1.4f) * (1f - 0.5f * t)
            }
        }

        val left = playerX - playerW * 0.35f
        val right = playerX + playerW * 0.35f
        val top = playerY
        val bottom = playerY + playerH
        val half = itemSize * 0.4f

        var hitBad = false
        val iter = _items.iterator()
        while (iter.hasNext()) {
            val item = iter.next()
            item.y += item.vy * dt
            item.angle += item.spin * dt

            val touch = item.x + half > left && item.x - half < right &&
                    item.y + half > top && item.y - half < bottom
            if (touch) {
                if (item.good) {
                    bonus += GOOD_ITEM_POINTS
                    score += GOOD_ITEM_POINTS
                    onGoodCatch?.invoke(item.x, item.y, GOOD_ITEM_POINTS)
                } else {
                    hitBad = true
                }
                iter.remove()
            } else if (item.y - itemSize > height) {
                iter.remove()
            }
        }
        return hitBad
    }

    private fun spawnItem(t: Float) {
        val badChance = 0.35f + 0.15f * t
        val good = Random.nextFloat() >= badChance
        val x = itemSize / 2f + Random.nextFloat() * (width - itemSize)
        val vy = height * (0.22f + Random.nextFloat() * 0.18f) // скорость падения, пикс/сек
        val spin = (Random.nextFloat() - 0.5f) * 120f
        _items.add(FallingItem(x, -itemSize, vy, good, Random.nextFloat() * 360f, spin))
    }

    fun update(dt: Float, left: Boolean, right: Boolean): Boolean {
        for (p in _platforms) {
            if (!p.moving) continue
            p.x += p.speed * dt
            if (p.x < 0f) {
                p.x = 0f
                p.speed = -p.speed
            } else if (p.x > width - platW) {
                p.x = width - platW
                p.speed = -p.speed
            }
        }

        val input = (if (right) 1f else 0f) - (if (left) 1f else 0f)
        val targetVx = input * width * 0.9f
        vx += (targetVx - vx) * min(1f, 12f * dt)
        playerX += vx * dt

        if (playerX < -playerW / 2f) playerX = width + playerW / 2f
        if (playerX > width + playerW / 2f) playerX = -playerW / 2f

        val prevBottom = playerY + playerH
        vy += gravity * dt
        playerY += vy * dt
        val bottom = playerY + playerH

        if (vy > 0) {
            for (p in _platforms) {
                val overlapsX = playerX + playerW * 0.35f > p.x &&
                        playerX - playerW * 0.35f < p.x + platW
                if (overlapsX && prevBottom <= p.y + 1f && bottom >= p.y) {
                    vy = -jumpSpeed
                    playerY = p.y - playerH
                    break
                }
            }
        }

        val limit = height * 0.4f
        if (playerY < limit) {
            val dy = limit - playerY
            playerY = limit
            for (p in _platforms) p.y += dy
            climbed += dy
            score = (climbed / height * 50f).toInt() + bonus
        }

        _platforms.removeAll { it.y > height }
        generatePlatforms()

        val hitBad = updateItems(dt)
        if (hitBad) killedByItem = true
        return playerY > height || hitBad
    }
}
