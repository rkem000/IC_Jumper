package com.example.ic_jumper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.InputType
import android.text.TextUtils
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

//все экраны
class GameView(context: Context) : View(context) {

    private var state = GameState.MENU
    private val world = GameWorld()
    private val background = GameBackground(context)
    private val platformPainter = PlatformPainter(context)
    private val itemPainter = ItemPainter(context)

    // всплывающие надписи +100 при ловле звездочки
    private class Popup(val x: Float, var y: Float, val text: String) {
        var age = 0f
    }
    private val popups = ArrayList<Popup>()
    private val popupTime = 0.9f

    init {
        world.onGoodCatch = { x, y, points -> popups.add(Popup(x, y, "+$points")) }
    }

    // анимации берутся из CharacterConfig
    private val sprites = CharacterConfig.list.map { CharacterSprites(context, it) }
    private val characterCount = sprites.size
    private val gameScale = FloatArray(characterCount)
    private val previewScale = FloatArray(characterCount)
    private val fallbackColors = intArrayOf(Color.rgb(255, 193, 7), Color.rgb(233, 30, 99))

    private val prefs = context.getSharedPreferences("doodle", Context.MODE_PRIVATE)
    private var best = prefs.getInt("best", 0)
    private var playerName = prefs.getString("name", "") ?: ""
    private val displayName: String get() = playerName.ifBlank { "Игрок" }

    //рекорды и отправка на сервер
    private val recordsStore = RecordsStore(prefs)
    private var recordsCache: List<RecordEntry> = emptyList()
    private var sendStatus = ""
    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    //ввод имени
    private val maxNameLen = 12
    private var editingName = false
    private var nameDraft = ""
    private var composing = ""
    private var selected = prefs.getInt("char", 0).coerceIn(0, characterCount - 1)

    private var w = 0f
    private var h = 0f
    private var charSize = 0f //высота персонажа
    private var menuBg: Bitmap? = null // фон главного экрана если файл есть
    private var selectBg: Bitmap? = null // фон экрана выбора персонажа если файл есть

    private var gameOverTime = 0L
    private var lastTime = 0L

    //анимация
    private var clock = 0f
    private var pose = Pose.JUMP
    private var poseTime = 0f
    private var facingLeft = false

    //управление стрелками
    private var leftPressed = false
    private var rightPressed = false

    // кнопки
    private val playBtn = RectF()
    private val card = Array(characterCount) { RectF() }
    private val startBtn = RectF()
    private val backBtn = RectF()
    private val nameBtn = RectF()
    private val recordsBtn = RectF()
    private val nameEditRect = RectF()
    private val doneBtn = RectF()
    private val restartBtn = RectF()
    private val menuBtn = RectF()
    private val leftZone = RectF()
    private val rightZone = RectF()

    // цвета и шрифт
    private val bgPaint = Paint().apply { color = Color.rgb(200, 235, 255) }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val gameFont: Typeface? = try {
        Typeface.createFromAsset(context.assets, "fonts/game_font.ttf")
    } catch (e: Exception) {
        null
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textAlign = Paint.Align.CENTER
        typeface = gameFont ?: Typeface.DEFAULT_BOLD
        isFakeBoldText = gameFont == null
    }
    private val buttonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(76, 175, 80) }
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.rgb(255, 152, 0)
    }
    private val shadePaint = Paint().apply { color = Color.argb(150, 0, 0, 0) }
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 255, 255, 255) }
    private val stripePaint = Paint().apply { color = Color.argb(45, 33, 150, 243) }
    private val arrowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) }
    private val arrowBgActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 0, 0, 0) }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val tmpRect = RectF()
    private val path = Path()

    // размеры

    override fun onSizeChanged(newW: Int, newH: Int, oldW: Int, oldH: Int) {
        super.onSizeChanged(newW, newH, oldW, oldH)
        w = newW.toFloat()
        h = newH.toFloat()
        charSize = w * 0.15f
        world.resize(w, h)
        platformPainter.resize(world.platW)
        itemPainter.resize(world.itemSize)
        background.resize(w, h)
        // фон главного экрана
        menuBg = loadCoverBitmap(context, "menu_background", newW, newH)
        // фон экрана выбора перса
        selectBg = loadCoverBitmap(context, "select_background", newW, newH)

        // главное меню
        playBtn.set(w * 0.2f, h * 0.50f, w * 0.8f, h * 0.50f + h * 0.09f)
        recordsBtn.set(w * 0.2f, h * 0.62f, w * 0.8f, h * 0.62f + h * 0.09f)

        // выбор персонажа
        val cardW = w * 0.40f
        val cardH = w * 0.55f
        card[0].set(w * 0.06f, h * 0.24f, w * 0.06f + cardW, h * 0.24f + cardH)
        if (characterCount > 1) {
            card[1].set(w * 0.54f, h * 0.24f, w * 0.54f + cardW, h * 0.24f + cardH)
        }
        startBtn.set(w * 0.2f, h * 0.66f, w * 0.8f, h * 0.66f + h * 0.08f)
        backBtn.set(w * 0.2f, h * 0.77f, w * 0.8f, h * 0.77f + h * 0.08f)
        // поле имени
        val nameTop = card[0].bottom + h * 0.025f
        nameBtn.set(w * 0.2f, nameTop, w * 0.8f, nameTop + h * 0.065f)
        //окно ввода имени
        nameEditRect.set(w * 0.08f, h * 0.20f, w * 0.92f, h * 0.20f + h * 0.08f)
        doneBtn.set(w * 0.25f, h * 0.31f, w * 0.75f, h * 0.31f + h * 0.07f)
        //экран окончания игры
        restartBtn.set(w * 0.2f, h * 0.58f, w * 0.8f, h * 0.58f + h * 0.08f)
        menuBtn.set(w * 0.2f, h * 0.70f, w * 0.8f, h * 0.70f + h * 0.08f)
        //зоны нажатия стрелок
        leftZone.set(0f, h * 0.80f, w * 0.5f, h)
        rightZone.set(w * 0.5f, h * 0.80f, w, h)
        // масштаб кадров
        for (i in 0 until characterCount) {
            gameScale[i] = sprites[i].scaleFor(charSize, w * 0.25f)
            previewScale[i] = sprites[i].scaleFor(cardH * 0.8f, cardW * 0.8f)
        }
    }

    //начало и конец игры

    private fun startGame() {
        val sp = sprites[selected]
        // хитбокс перса
        val pW = if (sp.hasSprites) sp.hitW(gameScale[selected]) else charSize
        val pH = if (sp.hasSprites) sp.hitH(gameScale[selected]) else charSize
        world.start(pW, pH)

        sendStatus = ""
        popups.clear()
        pose = Pose.JUMP
        poseTime = 0f
        facingLeft = false
        leftPressed = false
        rightPressed = false
        lastTime = 0L
        state = GameState.PLAYING
    }

    private fun endGame() {
        state = GameState.GAME_OVER
        gameOverTime = System.currentTimeMillis()
        leftPressed = false
        rightPressed = false
        if (world.score > best) {
            best = world.score
            prefs.edit().putInt("best", best).apply()
        }

        // сохранение результат в рекорды на телефоне
        if (world.score > 0) recordsStore.add(displayName, world.score)

        // оправка результа на сервер
        sendStatus = "Отправка результата..."
        ApiClient.submitScore(displayName, world.score) { ok ->
            post { sendStatus = if (ok) "Результат отправлен" else "Не удалось отправить результат" }
        }
    }

    private fun updatePose(dt: Float) {
        val newPose = if (world.vy < 0f) Pose.JUMP else Pose.FALL
        if (newPose != pose) {
            pose = newPose
            poseTime = 0f
        } else {
            poseTime += dt
        }
        if (world.vx < -30f) facingLeft = true
        else if (world.vx > 30f) facingLeft = false
    }


    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (lastTime == 0L) 0f else min((now - lastTime) / 1_000_000_000f, 0.033f)
        lastTime = now
        clock += dt

        if (state == GameState.PLAYING) {
            val fell = world.update(dt, leftPressed, rightPressed)
            if (fell) endGame()
        }
        if (state == GameState.PLAYING || state == GameState.GAME_OVER) {
            updatePose(dt)
            background.update(dt)
            updatePopups(dt)
        }
        if (state == GameState.SELECT || state == GameState.RECORDS) background.update(dt)

        canvas.drawRect(0f, 0f, w, h, bgPaint)

        when (state) {
            GameState.MENU -> drawMenu(canvas)
            GameState.SELECT -> drawSelect(canvas)
            GameState.RECORDS -> drawRecords(canvas)
            GameState.PLAYING -> drawGame(canvas)
            GameState.GAME_OVER -> {
                drawGame(canvas)
                drawGameOver(canvas)
            }
        }

        postInvalidateOnAnimation()
    }

    private fun drawMenu(canvas: Canvas) {
        val bg = menuBg
        if (bg != null) {
            canvas.drawBitmap(bg, 0f, 0f, null) // своя картинка на весь экран
        } else {
            // платформы если картинки нету
            for (i in 0..4) {
                val px = if (i % 2 == 0) w * 0.1f else w * 0.65f
                val py = h * (0.15f + i * 0.17f)
                platformPainter.draw(canvas, px, py, false)
            }
        }

        //текст
        val titleColor = if (bg != null) Color.WHITE else Color.rgb(30, 80, 30)
        val infoColor = if (bg != null) Color.WHITE else Color.BLACK
        if (bg != null) textPaint.setShadowLayer(w * 0.012f, 0f, 0f, Color.BLACK)


        drawButton(canvas, playBtn, "Играть")
        drawButton(canvas, recordsBtn, "Рекорды")

        textPaint.clearShadowLayer()
    }

    private fun drawSelect(canvas: Canvas) {
        val bg = selectBg
        if (bg != null) {
            canvas.drawBitmap(bg, 0f, 0f, null)
        } else {
            background.draw(canvas, 0f, 0)
        }

        if (bg != null) textPaint.setShadowLayer(w * 0.012f, 0f, 0f, Color.BLACK)
        drawText(canvas, "Выбери персонажа", w / 2f, h * 0.16f, w * 0.08f, if (bg != null) Color.WHITE else Color.BLACK)
        textPaint.clearShadowLayer()

        for (i in 0 until characterCount) {
            val r = card[i]
            canvas.drawRoundRect(r, w * 0.04f, w * 0.04f, cardPaint)
            if (i == selected) {
                cardBorderPaint.strokeWidth = w * 0.015f
                canvas.drawRoundRect(r, w * 0.04f, w * 0.04f, cardBorderPaint)
            }
            // на карточке персонаж стоит неподвижно
            if (!sprites[i].drawPreview(canvas, r.centerX(), r.centerY(), r.width() * 0.8f, r.height() * 0.8f)) {
                // отдельной картинки нет — показываем первый кадр стойки без анимации
                val fallbackSize = w * 0.22f
                val ph = if (sprites[i].hasSprites) sprites[i].hitH(previewScale[i]) else fallbackSize
                drawCharacter(
                    canvas, i, r.centerX(), r.centerY() + ph / 2f,
                    previewScale[i], Pose.IDLE, 0f, false, fallbackSize
                )
            }
        }

        drawNameField(canvas)
        drawButton(canvas, startBtn, "Начать")
        drawButton(canvas, backBtn, "Назад")

        if (editingName) drawNameEditor(canvas)
    }

    // надпись +100

    private fun updatePopups(dt: Float) {
        val iter = popups.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.age += dt
            p.y -= h * 0.10f * dt //плывёт вверх
            if (p.age >= popupTime) iter.remove()
        }
    }

    private fun drawPopups(canvas: Canvas) {
        for (p in popups) {
            val alpha = (255 * (1f - p.age / popupTime)).toInt().coerceIn(0, 255)
            textPaint.setShadowLayer(w * 0.006f, 0f, 0f, Color.BLACK)
            drawText(canvas, p.text, p.x, p.y, w * 0.07f, Color.argb(alpha, 120, 255, 100))
            textPaint.clearShadowLayer()
        }
    }

    // рекорды

    private fun drawRecords(canvas: Canvas) {
        val bg = selectBg
        if (bg != null) canvas.drawBitmap(bg, 0f, 0f, null) else background.draw(canvas, 0f, 0)

        if (bg != null) textPaint.setShadowLayer(w * 0.012f, 0f, 0f, Color.BLACK)
        drawText(canvas, "Рекорды", w / 2f, h * 0.095f, w * 0.09f, if (bg != null) Color.WHITE else Color.BLACK)
        textPaint.clearShadowLayer()

        //панель с таблицей
        val top = h * 0.13f
        val bottom = h * 0.74f
        tmpRect.set(w * 0.03f, top, w * 0.97f, bottom)
        canvas.drawRoundRect(tmpRect, w * 0.04f, w * 0.04f, panelPaint)

        val rows = 11
        val rowH = (bottom - top) / rows
        val size = w * 0.038f
        val orange = Color.rgb(255, 152, 0)

        // заголовок таблицы
        val headerY = top + rowH * 0.68f
        drawCell(canvas, "#", w * 0.09f, headerY, size, orange, Paint.Align.CENTER)
        drawCell(canvas, "Имя", w * 0.14f, headerY, size, orange, Paint.Align.LEFT)
        drawCell(canvas, "Очки", w * 0.52f, headerY, size, orange, Paint.Align.RIGHT)
        drawCell(canvas, "Дата", w * 0.67f, headerY, size, orange, Paint.Align.CENTER)
        drawCell(canvas, "Время", w * 0.88f, headerY, size, orange, Paint.Align.CENTER)

        if (recordsCache.isEmpty()) {
            drawText(canvas, "Рекордов нет — ИГРАЙ!", w / 2f, (top + bottom) / 2f, w * 0.05f, Color.GRAY)
        }

        for ((i, rec) in recordsCache.withIndex()) {
            val rowTop = top + rowH * (i + 1)
            if (i % 2 == 0) {
                tmpRect.set(w * 0.05f, rowTop, w * 0.95f, rowTop + rowH)
                canvas.drawRect(tmpRect, stripePaint)
            }
            val y = rowTop + rowH * 0.68f
            val date = Date(rec.time)
            drawCell(canvas, "${i + 1}", w * 0.09f, y, size, Color.BLACK, Paint.Align.CENTER)
            drawCell(canvas, rec.name, w * 0.14f, y, size, Color.BLACK, Paint.Align.LEFT, w * 0.27f)
            drawCell(canvas, rec.score.toString(), w * 0.52f, y, size, Color.BLACK, Paint.Align.RIGHT)
            drawCell(canvas, dateFormat.format(date), w * 0.67f, y, size, Color.BLACK, Paint.Align.CENTER)
            drawCell(canvas, timeFormat.format(date), w * 0.88f, y, size, Color.BLACK, Paint.Align.CENTER)
        }

        drawButton(canvas, backBtn, "Назад")
    }

    private fun drawCell(
        canvas: Canvas, text: String, x: Float, baseY: Float, size: Float,
        color: Int, align: Paint.Align, maxW: Float = Float.MAX_VALUE
    ) {
        textPaint.textSize = size
        val tw = textPaint.measureText(text)
        if (tw > maxW) textPaint.textSize = size * maxW / tw
        textPaint.color = color
        textPaint.textAlign = align
        canvas.drawText(text, x, baseY, textPaint)
        textPaint.textAlign = Paint.Align.CENTER
    }

    private fun drawGame(canvas: Canvas) {
        background.draw(canvas, world.cameraY, world.score)

        for (p in world.platforms) {
            platformPainter.draw(canvas, p.x, p.y, p.moving)
        }

        for (item in world.items) {
            itemPainter.draw(canvas, item)
        }

        val cx = world.playerX
        val feetY = world.playerY + world.playerH // низ хитбокс
        val scale = gameScale[selected]
        val size = world.playerH
        drawCharacter(canvas, selected, cx, feetY, scale, pose, poseTime, facingLeft, size)
        if (cx < world.playerW / 2f) {
            drawCharacter(canvas, selected, cx + w, feetY, scale, pose, poseTime, facingLeft, size)
        }
        if (cx > w - world.playerW / 2f) {
            drawCharacter(canvas, selected, cx - w, feetY, scale, pose, poseTime, facingLeft, size)
        }

        drawPopups(canvas)
        drawText(canvas, displayName, w / 2f, h * 0.04f, w * 0.05f, Color.BLACK)
        drawText(canvas, "Очки: ${world.score}", w / 2f, h * 0.085f, w * 0.07f, Color.BLACK)

        if (state == GameState.PLAYING) drawArrows(canvas)
    }

    private fun drawArrows(canvas: Canvas) {
        val size = w * 0.17f
        val cy = h - size * 0.95f
        val leftCx = w * 0.17f
        val rightCx = w * 0.83f

        canvas.drawCircle(leftCx, cy, size / 2f, if (leftPressed) arrowBgActivePaint else arrowBgPaint)
        canvas.drawCircle(rightCx, cy, size / 2f, if (rightPressed) arrowBgActivePaint else arrowBgPaint)

        val a = size * 0.18f
        // стрелка влево
        path.reset()
        path.moveTo(leftCx - a, cy)
        path.lineTo(leftCx + a, cy - a * 1.2f)
        path.lineTo(leftCx + a, cy + a * 1.2f)
        path.close()
        canvas.drawPath(path, arrowPaint)
        // стрелка вправо
        path.reset()
        path.moveTo(rightCx + a, cy)
        path.lineTo(rightCx - a, cy - a * 1.2f)
        path.lineTo(rightCx - a, cy + a * 1.2f)
        path.close()
        canvas.drawPath(path, arrowPaint)
    }

    private fun drawGameOver(canvas: Canvas) {
        canvas.drawRect(0f, 0f, w, h, shadePaint)
        drawText(canvas, "Игра окончена", w / 2f, h * 0.30f, w * 0.10f, Color.WHITE)
        if (world.killedByItem) {
            drawText(canvas, "БОМБА!", w / 2f, h * 0.255f, w * 0.05f, Color.rgb(255, 120, 120))
        }
        drawText(canvas, displayName, w / 2f, h * 0.36f, w * 0.07f, Color.WHITE)
        drawText(canvas, "Очки: ${world.score}", w / 2f, h * 0.42f, w * 0.07f, Color.WHITE)
        drawText(canvas, "Рекорд: $best", w / 2f, h * 0.48f, w * 0.07f, Color.WHITE)
        drawText(canvas, sendStatus, w / 2f, h * 0.535f, w * 0.04f, Color.LTGRAY)
        drawButton(canvas, restartBtn, "Играть снова")
        drawButton(canvas, menuBtn, "В меню")
    }

    private fun drawCharacter(
        canvas: Canvas, index: Int, feetX: Float, feetY: Float,
        scale: Float, pose: Pose, time: Float, flip: Boolean, size: Float
    ) {
        if (sprites[index].draw(canvas, pose, time, scale, feetX, feetY, flip)) return

        val cx = feetX
        val cy = feetY - size / 2f
        bodyPaint.color = fallbackColors[index % fallbackColors.size]
        tmpRect.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        canvas.drawRoundRect(tmpRect, size * 0.3f, size * 0.3f, bodyPaint)
        val eyeY = cy - size * 0.15f
        val r = size * 0.14f
        canvas.drawCircle(cx - size * 0.2f, eyeY, r, eyePaint)
        canvas.drawCircle(cx + size * 0.2f, eyeY, r, eyePaint)
        canvas.drawCircle(cx - size * 0.2f, eyeY, r / 2f, pupilPaint)
        canvas.drawCircle(cx + size * 0.2f, eyeY, r / 2f, pupilPaint)
    }

    private fun drawButton(canvas: Canvas, r: RectF, text: String) {
        canvas.drawRoundRect(r, r.height() / 2f, r.height() / 2f, buttonPaint)
        drawText(canvas, text, r.centerX(), r.centerY() + r.height() * 0.18f, r.height() * 0.5f, Color.WHITE)
    }

    private fun drawText(canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int) {
        textPaint.textSize = size
        textPaint.color = color
        canvas.drawText(text, x, y, textPaint)
    }

    // имя игрока
    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private fun drawNameField(canvas: Canvas) {
        val r = nameBtn
        canvas.drawRoundRect(r, r.height() / 2f, r.height() / 2f, cardPaint)
        cardBorderPaint.strokeWidth = w * 0.008f
        canvas.drawRoundRect(r, r.height() / 2f, r.height() / 2f, cardBorderPaint)

        val empty = playerName.isBlank()
        drawText(
            canvas,
            if (empty) "Введи имя" else playerName,
            r.centerX(), r.centerY() + r.height() * 0.17f, r.height() * 0.45f,
            if (empty) Color.GRAY else Color.BLACK
        )
    }

    // окно ввода имени
    private fun drawNameEditor(canvas: Canvas) {
        canvas.drawRect(0f, 0f, w, h, shadePaint)
        drawText(canvas, "Введи имя", w / 2f, h * 0.15f, w * 0.08f, Color.WHITE)

        val r = nameEditRect
        canvas.drawRoundRect(r, r.height() / 2f, r.height() / 2f, cardPaint)
        cardBorderPaint.strokeWidth = w * 0.01f
        canvas.drawRoundRect(r, r.height() / 2f, r.height() / 2f, cardBorderPaint)

        val text = nameDraft + composing
        var size = r.height() * 0.5f
        textPaint.textSize = size
        var tw = textPaint.measureText(text)
        val maxW = r.width() * 0.85f
        if (tw > maxW) {
            size *= maxW / tw
            textPaint.textSize = size
            tw = textPaint.measureText(text)
        }
        val baseY = r.centerY() + size * 0.35f
        if (text.isEmpty()) {
            drawText(canvas, "Твоё имя", r.centerX(), baseY, size, Color.LTGRAY)
        } else {
            drawText(canvas, text, r.centerX(), baseY, size, Color.BLACK)
        }

        // мигающий курсор
        if ((clock * 2f).toInt() % 2 == 0) {
            val cx = r.centerX() + tw / 2f + w * 0.01f
            canvas.drawRect(cx, r.top + r.height() * 0.22f, cx + w * 0.006f, r.bottom - r.height() * 0.22f, pupilPaint)
        }

        drawButton(canvas, doneBtn, "Готово")
    }

    private fun onTapNameEditor(x: Float, y: Float) {
        when {
            doneBtn.contains(x, y) -> finishEditingName()
            nameEditRect.contains(x, y) -> showKeyboard()
            else -> finishEditingName()
        }
    }

    private fun startEditingName() {
        nameDraft = playerName
        composing = ""
        editingName = true
        showKeyboard()
    }

    private fun finishEditingName() {
        nameDraft += composing
        composing = ""
        playerName = nameDraft.trim()
        prefs.edit().putString("name", playerName).apply()
        editingName = false

        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(windowToken, 0)
        imm.restartInput(this)
    }

    private fun showKeyboard() {
        requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.restartInput(this)
        post { imm.showSoftInput(this, 0) }
    }

    private fun appendName(text: CharSequence) {
        for (c in text) {
            if (nameDraft.length >= maxNameLen) break
            val ok = c.isLetterOrDigit() || c == '-' || c == '_' || (c == ' ' && nameDraft.isNotEmpty())
            if (ok) nameDraft += c
        }
    }

    private fun deleteLast(count: Int) {
        var n = count
        if (composing.isNotEmpty()) {
            val k = min(n, composing.length)
            composing = composing.dropLast(k)
            n -= k
        }
        if (n > 0) nameDraft = nameDraft.dropLast(n)
    }

    //связь с экранной клавиатурой

    override fun onCheckIsTextEditor(): Boolean = editingName

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        if (!editingName) return null
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PERSON_NAME or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        outAttrs.imeOptions = EditorInfo.IME_ACTION_DONE or
                EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                EditorInfo.IME_FLAG_NO_FULLSCREEN
        return NameInputConnection()
    }

    private inner class NameInputConnection : BaseInputConnection(this@GameView, false) {

        override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
            composing = ""
            if (text != null) appendName(text)
            return true
        }

        override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
            val room = (maxNameLen - nameDraft.length).coerceAtLeast(0)
            composing = (text?.toString() ?: "")
                .filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == ' ' }
                .take(room)
            return true
        }

        override fun finishComposingText(): Boolean {
            if (composing.isNotEmpty()) {
                val c = composing
                composing = ""
                appendName(c)
            }
            return true
        }

        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            deleteLast(beforeLength)
            return true
        }

        override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
            deleteLast(beforeLength)
            return true
        }

        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.action == KeyEvent.ACTION_DOWN) handleKey(event.keyCode, event)
            return true
        }

        override fun performEditorAction(actionCode: Int): Boolean {
            finishEditingName()
            return true
        }

        override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? =
            (nameDraft + composing).takeLast(n)

        override fun getTextAfterCursor(n: Int, flags: Int): CharSequence? = ""

        override fun getSelectedText(flags: Int): CharSequence? = null

        override fun getCursorCapsMode(reqModes: Int): Int =
            if ((nameDraft + composing).isEmpty()) reqModes and TextUtils.CAP_MODE_WORDS else 0
    }

    // обработка клавиш
    private fun handleKey(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DEL -> deleteLast(1)
            KeyEvent.KEYCODE_ENTER -> finishEditingName()
            else -> {
                val ch = event.unicodeChar
                if (ch == 0) return false
                appendName(ch.toChar().toString())
            }
        }
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (editingName && handleKey(keyCode, event)) return true
        return super.onKeyDown(keyCode, event)
    }

    // косание

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (state == GameState.PLAYING) {
            updateArrows(event)
        } else if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            onTap(event.x, event.y)
        }
        return true
    }

    //нажатия на кнопки вменю выборе персонажа и на экране конца игры
    private fun onTap(x: Float, y: Float) {
        if (editingName) {
            onTapNameEditor(x, y)
            return
        }
        when (state) {
            GameState.MENU -> {
                if (playBtn.contains(x, y)) state = GameState.SELECT
                if (recordsBtn.contains(x, y)) {
                    recordsCache = recordsStore.top()
                    state = GameState.RECORDS
                }
            }
            GameState.RECORDS -> {
                if (backBtn.contains(x, y)) state = GameState.MENU
            }
            GameState.SELECT -> {
                for (i in 0 until characterCount) {
                    if (card[i].contains(x, y)) {
                        selected = i
                        prefs.edit().putInt("char", selected).apply()
                    }
                }
                if (nameBtn.contains(x, y)) startEditingName()
                if (startBtn.contains(x, y)) startGame()
                if (backBtn.contains(x, y)) state = GameState.MENU
            }
            GameState.GAME_OVER -> {
                // небольшая пауза, чтобы случайно не нажать сразу после падения
                if (System.currentTimeMillis() - gameOverTime > 400) {
                    if (restartBtn.contains(x, y)) startGame()
                    if (menuBtn.contains(x, y)) state = GameState.MENU
                }
            }
            else -> {}
        }
    }

    private fun updateArrows(event: MotionEvent) {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            leftPressed = false
            rightPressed = false
            return
        }
        var l = false
        var r = false
        for (i in 0 until event.pointerCount) {
            if (action == MotionEvent.ACTION_POINTER_UP && i == event.actionIndex) continue
            val x = event.getX(i)
            val y = event.getY(i)
            if (leftZone.contains(x, y)) l = true
            if (rightZone.contains(x, y)) r = true
        }
        leftPressed = l
        rightPressed = r
    }

    fun onBack(): Boolean {
        if (editingName) {
            finishEditingName()
            return true
        }
        if (state == GameState.MENU) return false
        state = GameState.MENU
        leftPressed = false
        rightPressed = false
        return true
    }
}