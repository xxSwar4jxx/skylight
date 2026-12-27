package app.skylight

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.view.View
import kotlin.math.min

/**
 * Draws the island the way the desktop app does: same pill, corners, Inter
 * type, card spacing and theme colours. Coordinates inside a card are DIPs.
 */
class IslandView(context: Context) : View(context) {
    var density = 1f
    var originX = 0f
    var originY = 0f
    var islandW = 126f
    var islandH = 36.67f
    var form = 1
    var kind = NativeCore.MUSIC
    var bubble = -1
    var fill = 0xFF000000.toInt()
    var line = 0xFFFFFFFF.toInt()
    var ink = 0xFFFFFFFF.toInt()
    var round = 42f
    var corner = 0
    var pen = 1f
    var paper = false
    var snow = false
    var ribbon = false
    var angel = false
    var picture: Bitmap? = null
    var notch = false
    var gear = false

    var title = ""
    var artist = ""
    var playing = false
    var position = 0.0
    var length = 0.0
    var art: Bitmap? = null
    var volume = 0.6f
    var player = ""

    var noticeTitle = ""
    var noticeBody = ""
    var noticeApp = ""

    var statusTitle = ""
    var statusNote = ""
    var statusLevel: Int? = null
    var statusSlim = false
    var battery = 100
    var plugged = false

    var focusLeft = 25 * 60
    var focusLive = false
    var focusRest = false
    var focusRun = false

    var todo: List<Pair<String, Boolean>> = emptyList()
    var todoLeft = 0
    var draft = ""

    var menuPage = 0
    var themes: List<String> = emptyList()
    var themeIndex = 0
    var focusCard = true
    var todoCard = true
    var listenerOn = false
    var bluetoothOn = false

    var wave = floatArrayOf(0.3f, 0.6f, 0.45f, 0.8f, 0.35f)
    var apps: List<PhoneHub.App> = emptyList()
    var clips: List<String> = emptyList()
    var shelf: List<String> = emptyList()
    var calYear = 2026
    var calMonth = 0
    var calMarks: Set<Int> = emptySet()
    var petName = ""
    var petFrame = 0
    var coverTint = 20
    var extrasClock = false
    var extrasDate = false
    var extrasBattery = false
    var extrasTasks = false
    var clockText = ""
    var dateText = ""
    var language = 0
    var query = ""
    var upcoming = ""
    var calToday = 1

    private fun word(key: String) = Words.t(language, key)

    private val inter: Typeface = try {
        Typeface.createFromAsset(context.assets, "fonts/ui.ttf")
    } catch (_: Exception) {
        Typeface.SANS_SERIF
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val soft = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    fun cardHeight(): Float = when (kind) {
        NativeCore.MUSIC -> 248f
        NativeCore.FOCUS -> 92f
        NativeCore.NOTICE -> if (noticeBody.isNotEmpty()) 104f else 84f
        NativeCore.STATUS -> if (statusSlim) 40.67f else 78f
        NativeCore.TODO -> {
            val rows = todo.size.coerceIn(1, 5)
            42f + rows * 32f + 8f + 36f + 16f
        }
        NativeCore.MENU -> 50f + 42f * menuRows().size.coerceIn(1, 10) + 14f
        NativeCore.CLIPS -> 42f + 5f * 36f + 8f + 36f + 16f
        NativeCore.LAUNCHER, NativeCore.SHELF -> 44f + 2f * 92f + 10f + 36f + 16f
        NativeCore.PET -> 120f
        NativeCore.CALENDAR -> 65f + 29f * 6f + 14f + if (upcoming.isNotEmpty()) 22f else 0f
        else -> 120f
    }

    fun menuRows(): List<String> = when (menuPage) {
        1 -> themes
        else -> listOf(
            word("Look"),
            if (focusCard) "Focus timer  ·  On" else "Focus timer  ·  Off",
            if (todoCard) "${word("To-do")}  ·  On" else "${word("To-do")}  ·  Off",
            if (listenerOn) "Music and alerts  ·  On" else "Allow music and alerts",
            if (bluetoothOn) "Bluetooth  ·  On" else "Allow Bluetooth",
            if (notch) "Style  ·  Notch" else "Style  ·  Island",
            word("All settings"),
            word("Check for updates"),
            word("Hide island"),
            word("Quit"),
        )
    }

    override fun onDraw(canvas: Canvas) {
        if (islandW <= 0f || islandH <= 0f) return
        canvas.save()
        canvas.translate(originX, originY)
        canvas.scale(density, density)
        drawBody(canvas)
        canvas.save()
        clipBody(canvas)
        when (form) {
            3 -> drawCard(canvas)
            2 -> drawCompact(canvas)
            else -> drawIdle(canvas)
        }
        canvas.restore()
        if (gear && form == 3) drawGear(canvas)
        canvas.restore()
        if (bubble >= 0 && form != 3) drawBubble(canvas)
        if (petName.isNotEmpty() && form != 0 && form != 3) {
            canvas.save()
            canvas.translate(originX, originY)
            canvas.scale(density, density)
            Pet.draw(canvas, petName, islandW - 18f, islandH / 2f, 1.15f, petFrame)
            canvas.restore()
        }
    }

    private fun drawBody(c: Canvas) {
        bodyPath(islandW, islandH)
        if (picture != null) {
            c.save()
            c.clipPath(path)
            val src = picture!!
            val scale = maxOf(islandW / src.width, islandH / src.height)
            val dw = src.width * scale
            val dh = src.height * scale
            rect.set((islandW - dw) / 2f, (islandH - dh) / 2f, (islandW + dw) / 2f, (islandH + dh) / 2f)
            c.drawBitmap(src, null, rect, fillPaint)
            c.restore()
        }
        fillPaint.color = fill
        fillPaint.style = Paint.Style.FILL
        c.drawPath(path, fillPaint)
        // Light from above, as on the desktop skin.
        if (!paper) {
            val shine = Paint(Paint.ANTI_ALIAS_FLAG)
            shine.shader = LinearGradient(0f, 0f, 0f, islandH, intArrayOf(0x57FFFFFF, 0x12FFFFFF, 0x00FFFFFF), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.save()
            c.clipPath(path)
            c.drawRect(0f, 0f, islandW, islandH, shine)
            c.restore()
        }
        if (snow) drawSnow(c)
        if (ribbon) drawRibbon(c)
        if (angel) drawAngel(c)
        linePaint.color = line
        linePaint.strokeWidth = pen
        linePaint.alpha = if (paper) 255 else 180
        c.drawPath(path, linePaint)
        if (notch) drawEars(c)
    }

    private fun clipBody(c: Canvas) {
        bodyPath(islandW, islandH)
        c.clipPath(path)
    }

    private fun bodyPath(w: Float, h: Float) {
        path.reset()
        val r = min(round, h / 2f)
        if (notch && form != 3) {
            // Hang from the top edge, with square top corners.
            path.moveTo(0f, 0f)
            path.lineTo(w, 0f)
            path.lineTo(w, h - r)
            path.quadTo(w, h, w - r, h)
            path.lineTo(r, h)
            path.quadTo(0f, h, 0f, h - r)
            path.close()
            return
        }
        when (corner) {
            1 -> cutPath(w, h, r, slash = false)
            2 -> cutPath(w, h, r, slash = true)
            else -> {
                rect.set(0f, 0f, w, h)
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
        }
    }

    private fun cutPath(w: Float, h: Float, r: Float, slash: Boolean) {
        val cut = r * 0.586f
        path.moveTo(cut, 0f)
        path.lineTo(w - if (slash) r else cut, 0f)
        if (slash) {
            path.quadTo(w, 0f, w, r)
        } else {
            path.lineTo(w, cut)
        }
        path.lineTo(w, h - cut)
        path.lineTo(w - cut, h)
        path.lineTo(if (slash) r else cut, h)
        if (slash) {
            path.quadTo(0f, h, 0f, h - r)
        } else {
            path.lineTo(0f, h - cut)
        }
        path.lineTo(0f, cut)
        path.close()
    }

    private fun drawEars(c: Canvas) {
        val ear = 9f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
        path.reset()
        path.moveTo(-ear, 0f)
        path.quadTo(0f, 0f, 0f, ear)
        path.lineTo(0f, 0f)
        path.close()
        c.drawPath(path, p)
        path.reset()
        path.moveTo(islandW + ear, 0f)
        path.quadTo(islandW, 0f, islandW, ear)
        path.lineTo(islandW, 0f)
        path.close()
        c.drawPath(path, p)
    }

    private fun drawIdle(c: Canvas) {
        val parts = extras()
        if (parts.isEmpty()) return
        inkPaint(13.5f, 600)
        text.textAlign = Paint.Align.LEFT
        var x = 14f
        parts.forEach { part ->
            if (part == "battery") {
                Glyphs.draw(c, Glyphs.BATTERY, x + 12f, islandH / 2f, 18f, ink)
                x += 26f
                c.drawText("$battery%", x, islandH / 2f + 5f, text)
                x += text.measureText("$battery%") + 11f
            } else if (part == "tasks") {
                Glyphs.draw(c, Glyphs.CHECK, x + 8f, islandH / 2f, 15f, ink)
                x += 19f
                c.drawText("$todoLeft", x, islandH / 2f + 5f, text)
                x += text.measureText("$todoLeft") + 11f
            } else {
                c.drawText(part, x, islandH / 2f + 5f, text)
                x += text.measureText(part) + 11f
            }
        }
    }

    private fun extras(): List<String> {
        val parts = mutableListOf<String>()
        if (extrasDate && dateText.isNotEmpty()) parts += dateText
        if (extrasClock && clockText.isNotEmpty()) parts += clockText
        if (extrasBattery) parts += "battery"
        if (extrasTasks) parts += "tasks"
        return parts
    }

    private fun drawCompact(c: Canvas) {
        when (kind) {
            NativeCore.MUSIC -> {
                val side = 24f
                val edge = (islandH - side) / 2f
                drawArt(c, edge + 1f, edge, side, 6.5f)
                drawWave(c, islandW - edge - 4f - 22f, (islandH - 20f) / 2f)
            }
            NativeCore.FOCUS -> {
                val tint = if (focusRest) 0xFF30D158.toInt() else 0xFFFF9F0A.toInt()
                drawRing(c, islandH / 2f + 1f, islandH / 2f, 8.5f, 2.8f, focusPart(), tint)
                inkPaint(14f, 600)
                text.color = tint
                text.textAlign = Paint.Align.RIGHT
                c.drawText(clock(focusLeft), islandW - 16f, islandH / 2f + 5f, text)
            }
            NativeCore.TODO -> {
                inkPaint(13.5f, 600)
                text.textAlign = Paint.Align.CENTER
                val note = if (todoLeft == 0) word("To-do") else "$todoLeft ${word("left")}"
                c.drawText(note, islandW / 2f, islandH / 2f + 5f, text)
            }
            NativeCore.STATUS -> {
                inkPaint(13f, 600)
                text.textAlign = Paint.Align.CENTER
                c.drawText(if (plugged) word("Charging") else "$battery%", islandW / 2f, islandH / 2f + 5f, text)
            }
            NativeCore.NOTICE -> {
                inkPaint(13f, 600)
                text.textAlign = Paint.Align.CENTER
                c.drawText(ellipsize(noticeTitle.ifEmpty { noticeApp }, islandW - 24f), islandW / 2f, islandH / 2f + 5f, text)
            }
            NativeCore.CALENDAR -> {
                inkPaint(13.5f, 600)
                text.textAlign = Paint.Align.CENTER
                c.drawText(dateText.ifEmpty { "$calToday" }, islandW / 2f, islandH / 2f + 5f, text)
            }
            NativeCore.CLIPS -> compactWord(c, word("Clipboard"))
            NativeCore.LAUNCHER -> compactWord(c, word("Apps"))
            NativeCore.SHELF -> compactWord(c, word("Shelf"))
            NativeCore.PET -> compactWord(c, petName.ifEmpty { word("Choose a pet") })
            NativeCore.MENU -> compactWord(c, word("Settings"))
            else -> drawIdle(c)
        }
    }

    private fun compactWord(c: Canvas, value: String) {
        inkPaint(13.5f, 600)
        text.textAlign = Paint.Align.CENTER
        c.drawText(ellipsize(value, islandW - 24f), islandW / 2f, islandH / 2f + 5f, text)
    }

    private fun drawCard(c: Canvas) {
        when (kind) {
            NativeCore.MUSIC -> drawMusic(c)
            NativeCore.FOCUS -> drawFocus(c)
            NativeCore.TODO -> drawTodo(c)
            NativeCore.NOTICE -> drawNotice(c)
            NativeCore.STATUS -> drawStatus(c)
            NativeCore.MENU -> drawMenu(c)
            NativeCore.CALENDAR -> drawCalendar(c)
            NativeCore.CLIPS -> drawClips(c)
            NativeCore.LAUNCHER -> drawLauncher(c)
            NativeCore.SHELF -> drawShelf(c)
            NativeCore.PET -> drawPetCard(c)
        }
    }

    private fun drawMusic(c: Canvas) {
        val pad = 22f
        val cover = 60f
        val side = if (playing) cover else cover - 8f
        val inset = (cover - side) / 2f
        drawArt(c, pad + inset, 20f + inset, side, 13f)
        val headerX = pad + cover + 14f
        inkPaint(16f, 620)
        text.textAlign = Paint.Align.LEFT
        c.drawText(ellipsize(title.ifEmpty { word("Nothing playing") }, islandW - headerX - pad - 34f), headerX, 26f + 16f, text)
        inkPaint(13.5f, 450)
        text.alpha = 160
        c.drawText(ellipsize(artist, islandW - headerX - pad - 34f), headerX, 26f + 34f, text)
        drawWave(c, islandW - pad - 22f, 50f - 10f)
        val seekX = pad + 48f
        val seekW = islandW - pad * 2f - 96f
        inkPaint(11.5f, 500)
        text.alpha = 170
        text.textAlign = Paint.Align.LEFT
        c.drawText(clock(position.toInt()), pad, 104f + 10f, text)
        text.textAlign = Paint.Align.RIGHT
        val left = (length - position).coerceAtLeast(0.0)
        c.drawText("-" + clock(left.toInt()), islandW - pad, 104f + 10f, text)
        drawSlider(c, seekX, 104f, seekW, if (length > 0) (position / length).toFloat() else 0f)
        val mid = islandW / 2f
        drawSkip(c, mid - 86f, 144f, back = true)
        drawToggle(c, mid, 144f, playing)
        drawSkip(c, mid + 86f, 144f, back = false)
        Glyphs.draw(c, Glyphs.SPEAKER, pad + 10f, 184f + 3f, 18f, ink)
        drawSlider(c, pad + 34f, 184f, islandW - pad * 2f - 76f, volume)
        Glyphs.draw(c, Glyphs.NOTE, pad + 10f, 222f + 20f, 16f, ink, 160)
        inkPaint(12.5f, 550)
        text.alpha = 140
        text.textAlign = Paint.Align.LEFT
        c.drawText(player.ifEmpty { word("Music") }, pad + 26f, 222f + 25f, text)
        Glyphs.draw(c, Glyphs.MIXER, islandW - pad - 11f, 222f + 20f, 18f, ink, 200)
    }

    private fun drawFocus(c: Canvas) {
        val tint = if (focusRest) 0xFF30D158.toInt() else 0xFFFF9F0A.toInt()
        inkPaint(14f, 600)
        text.color = tint
        text.textAlign = Paint.Align.LEFT
        c.drawText(if (focusRest) word("Break") else word("Focus"), 22f, 16f + 14f, text)
        inkPaint(34f, 600)
        c.drawText(clock(focusLeft), 22f, 34f + 32f, text)
        val y = 46f
        val stop = islandW - 22f - 14f
        val play = stop - 98f
        val skip = stop - 48f
        soft.color = tint
        soft.alpha = 64
        c.drawCircle(play, y, 21f, soft)
        drawToggle(c, play, y, focusRun)
        drawSkip(c, skip, y, back = false)
        Glyphs.draw(c, Glyphs.CROSS, stop, y, 16f, ink, if (focusLive) 220 else 64)
    }

    private fun drawTodo(c: Canvas) {
        inkPaint(14f, 650)
        text.textAlign = Paint.Align.LEFT
        c.drawText(word("To-do"), 22f, 14f + 14f, text)
        inkPaint(12.5f, 560)
        text.alpha = 140
        text.textAlign = Paint.Align.RIGHT
        val note = when {
            todoLeft == 0 && todo.isNotEmpty() -> word("All done")
            todoLeft == 0 -> ""
            else -> "$todoLeft ${word("left")}"
        }
        c.drawText(note, islandW - 22f, 14f + 14f, text)
        if (todo.isEmpty()) {
            inkPaint(13.5f, 500)
            text.alpha = 115
            text.textAlign = Paint.Align.LEFT
            c.drawText(word("Nothing for today"), 22f, 42f + 20f, text)
        }
        todo.take(5).forEachIndexed { i, (name, done) ->
            val y = 42f + (i + 0.5f) * 32f
            drawCheck(c, 32f, y, done)
            inkPaint(14f, 500)
            text.alpha = if (done) 120 else 255
            text.textAlign = Paint.Align.LEFT
            c.drawText(ellipsize(name, islandW - 90f), 52f, y + 5f, text)
            if (done) {
                linePaint.color = ink
                linePaint.alpha = 140
                linePaint.strokeWidth = 1.8f
                c.drawLine(52f, y, 52f + text.measureText(ellipsize(name, islandW - 90f)), y, linePaint)
            }
        }
        val field = 42f + todo.size.coerceIn(1, 5) * 32f + 8f
        soft.color = ink
        soft.alpha = 28
        rect.set(22f, field, islandW - 22f, field + 36f)
        c.drawRoundRect(rect, 10f, 10f, soft)
        inkPaint(13.5f, 500)
        text.alpha = if (draft.isEmpty()) 110 else 255
        text.textAlign = Paint.Align.LEFT
        c.drawText(if (draft.isEmpty()) word("Add a task") else draft, 34f, field + 23f, text)
    }

    private fun drawNotice(c: Canvas) {
        val h = cardHeight()
        soft.color = ink
        soft.alpha = 30
        c.drawRoundRect(RectF(22f, (h - 40f) / 2f, 62f, (h + 40f) / 2f), 10f, 10f, soft)
        inkPaint(16f, 620)
        text.textAlign = Paint.Align.LEFT
        val top = (h - 22f - if (noticeBody.isEmpty()) 0f else 19f) / 2f
        c.drawText(ellipsize(noticeTitle.ifEmpty { noticeApp }, islandW - 96f), 76f, top + 16f, text)
        if (noticeBody.isNotEmpty()) {
            inkPaint(14f, 450)
            text.alpha = 166
            c.drawText(ellipsize(noticeBody, islandW - 96f), 76f, top + 36f, text)
        }
    }

    private fun drawStatus(c: Canvas) {
        if (statusSlim) {
            inkPaint(14f, 600)
            text.textAlign = Paint.Align.CENTER
            c.drawText("$statusTitle  ${battery}%", islandW / 2f, islandH / 2f + 5f, text)
            return
        }
        val tint = when {
            statusTitle.contains("Low") -> 0xFFFF453A.toInt()
            plugged || statusTitle.contains("Charg") -> 0xFF30D158.toInt()
            else -> 0xFF409CFF.toInt()
        }
        drawRing(c, 20f + 22f, 39f, 16f, 2.4f, 1f, tint)
        inkPaint(16f, 620)
        text.textAlign = Paint.Align.LEFT
        c.drawText(statusTitle, 76f, 32f, text)
        inkPaint(13.5f, 450)
        text.alpha = 166
        c.drawText(statusNote, 76f, 52f, text)
        statusLevel?.let {
            inkPaint(13f, 600)
            text.color = tint
            text.textAlign = Paint.Align.RIGHT
            c.drawText("$it%", islandW - 22f, 44f, text)
        }
    }

    private fun drawMenu(c: Canvas) {
        val sub = menuPage != 0
        if (sub) {
            inkPaint(16f, 500)
            text.alpha = 180
            text.textAlign = Paint.Align.LEFT
            c.drawText("‹", 22f, 32f, text)
        }
        inkPaint(17f, 680)
        text.textAlign = Paint.Align.LEFT
        c.drawText(if (sub) word("Look") else word("Quick settings"), if (sub) 44f else 22f, 15f + 18f, text)
        menuRows().forEachIndexed { i, row ->
            val y = 50f + i * 42f
            val quit = row == word("Quit")
            inkPaint(15f, 550)
            if (quit) text.color = 0xFFFF453A.toInt()
            if (menuPage == 1 && i == themeIndex) text.alpha = 255 else if (menuPage == 1) text.alpha = 180
            text.textAlign = Paint.Align.LEFT
            c.drawText(row, 22f, y + 26f, text)
        }
    }

    private fun drawGear(c: Canvas) {
        val cx = islandW + 8f + 14f
        val cy = 14f
        soft.color = 0xE61C1C1E.toInt()
        c.drawCircle(cx, cy, 14f, soft)
        Glyphs.draw(c, Glyphs.GEAR, cx, cy, 16f, 0xFFFFFFFF.toInt())
    }

    private fun drawCalendar(c: Canvas) {
        val months = arrayOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        inkPaint(16f, 650)
        text.textAlign = Paint.Align.LEFT
        c.drawText("${months[calMonth]} $calYear", 22f, 30f, text)
        Glyphs.draw(c, Glyphs.BACK, islandW - 62f, 24f, 18f, ink, 180)
        Glyphs.draw(c, Glyphs.MORE, islandW - 32f, 24f, 18f, ink, 180)
        val days = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val cell = (islandW - 44f) / 7f
        days.forEachIndexed { i, name ->
            inkPaint(11.5f, 600)
            text.alpha = 128
            text.textAlign = Paint.Align.CENTER
            c.drawText(name, 22f + cell * i + cell / 2f, 56f, text)
        }
        val first = java.util.Calendar.getInstance().apply { set(calYear, calMonth, 1) }.get(java.util.Calendar.DAY_OF_WEEK) - 1
        val count = java.util.Calendar.getInstance().apply { set(calYear, calMonth, 1) }.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
        val today = java.util.Calendar.getInstance()
        for (i in 0 until 42) {
            val day = i - first + 1
            if (day !in 1..count) continue
            val x = 22f + cell * (i % 7) + cell / 2f
            val y = 65f + 29f * (i / 7) + 18f
            val isToday = today.get(java.util.Calendar.YEAR) == calYear && today.get(java.util.Calendar.MONTH) == calMonth && today.get(java.util.Calendar.DAY_OF_MONTH) == day
            if (isToday) {
                soft.color = 0xFFFF453A.toInt()
                c.drawCircle(x, y - 5f, 13f, soft)
            }
            inkPaint(13f, if (isToday) 700 else 520)
            text.textAlign = Paint.Align.CENTER
            c.drawText("$day", x, y, text)
            if (calMarks.contains(day)) {
                soft.color = ink
                c.drawCircle(x, y + 8f, 1.8f, soft)
            }
        }
        if (upcoming.isNotEmpty()) {
            inkPaint(12f, 500)
            text.alpha = 170
            text.textAlign = Paint.Align.LEFT
            c.drawText(ellipsize(upcoming, islandW - 44f), 22f, 65f + 29f * 6f + 16f, text)
        }
    }

    private fun drawClips(c: Canvas) {
        inkPaint(14f, 650)
        text.textAlign = Paint.Align.LEFT
        c.drawText(word("Clipboard"), 22f, 28f, text)
        if (clips.isEmpty()) {
            inkPaint(13.5f, 500)
            text.alpha = 115
            c.drawText(word("Nothing copied yet"), 22f, 62f, text)
        }
        clips.take(5).forEachIndexed { i, textValue ->
            Glyphs.draw(c, Glyphs.NOTE, 22f + 13f, 42f + i * 36f + 18f, 16f, ink, 180)
            inkPaint(14f, 500)
            text.textAlign = Paint.Align.LEFT
            c.drawText(ellipsize(textValue, islandW - 80f), 22f + 36f, 42f + i * 36f + 22f, text)
        }
        drawFind(c, 42f + 5f * 36f + 8f, word("Find a clip"))
    }

    private fun drawLauncher(c: Canvas) {
        inkPaint(16f, 650)
        text.textAlign = Paint.Align.LEFT
        c.drawText(word("Apps"), 22f, 30f, text)
        val cols = 5
        val tileW = (islandW - 40f) / cols
        apps.take(10).forEachIndexed { i, app ->
            val x = 20f + (i % cols) * tileW
            val y = 44f + (i / cols) * 92f
            val mid = x + tileW / 2f
            if (app.icon != null) {
                rect.set(mid - 24f, y + 13f, mid + 24f, y + 61f)
                c.drawBitmap(app.icon, null, rect, fillPaint)
            } else {
                soft.color = ink
                soft.alpha = 30
                c.drawRoundRect(RectF(mid - 24f, y + 13f, mid + 24f, y + 61f), 11f, 11f, soft)
            }
            inkPaint(11f, 520)
            text.alpha = 217
            text.textAlign = Paint.Align.CENTER
            c.drawText(ellipsize(app.name, tileW - 14f), mid, y + 80f, text)
            if (app.pinned) Glyphs.draw(c, Glyphs.PIN, x + tileW - 14f, y + 14f, 13f, 0xFF63B3FF.toInt())
        }
        drawFind(c, 44f + 2f * 92f + 10f, word("Find an app"))
    }

    private fun drawFind(c: Canvas, y: Float, hint: String) {
        soft.color = ink
        soft.alpha = 28
        rect.set(22f, y, islandW - 22f, y + 36f)
        c.drawRoundRect(rect, 10f, 10f, soft)
        Glyphs.draw(c, Glyphs.SEARCH, 38f, y + 18f, 16f, ink, 160)
        inkPaint(13.5f, 500)
        text.alpha = if (query.isEmpty()) 110 else 255
        text.textAlign = Paint.Align.LEFT
        c.drawText(if (query.isEmpty()) hint else query, 52f, y + 23f, text)
    }

    private fun drawShelf(c: Canvas) {
        inkPaint(16f, 650)
        text.textAlign = Paint.Align.LEFT
        c.drawText(word("Shelf"), 22f, 30f, text)
        if (shelf.isEmpty()) {
            inkPaint(13.5f, 500)
            text.alpha = 115
            c.drawText(word("Share a file or link to Skylight"), 22f, 70f, text)
        }
        shelf.take(10).forEachIndexed { i, item ->
            val cols = 5
            val tileW = (islandW - 40f) / cols
            val x = 20f + (i % cols) * tileW
            val y = 44f + (i / cols) * 92f
            soft.color = ink
            soft.alpha = 28
            c.drawRoundRect(RectF(x + 8f, y + 10f, x + tileW - 8f, y + 58f), 11f, 11f, soft)
            inkPaint(11f, 520)
            text.textAlign = Paint.Align.CENTER
            c.drawText(ellipsize(item, tileW - 14f), x + tileW / 2f, y + 80f, text)
        }
    }

    private fun drawPetCard(c: Canvas) {
        inkPaint(16f, 650)
        text.textAlign = Paint.Align.LEFT
        c.drawText(if (petName.isEmpty()) word("Choose a pet") else petName, 22f, 30f, text)
        if (petName.isNotEmpty()) Pet.draw(c, petName, islandW / 2f, 74f, 3.2f, petFrame)
        inkPaint(12.5f, 500)
        text.alpha = 150
        text.textAlign = Paint.Align.CENTER
        c.drawText(word("Tap to choose another"), islandW / 2f, 108f, text)
    }

    private fun calendarTap(x: Float, y: Float): String? {
        if (y < 40f && x > islandW - 74f && x < islandW - 48f) return "cal-prev"
        if (y < 40f && x > islandW - 44f) return "cal-next"
        return null
    }

    private fun clipsTap(y: Float): String? {
        val row = ((y - 42f) / 36f).toInt()
        return if (row in clips.indices) "clip:$row" else null
    }

    private fun launcherTap(x: Float, y: Float): String? {
        if (y < 44f) return null
        val cols = 5
        val tileW = (islandW - 40f) / cols
        val col = ((x - 20f) / tileW).toInt()
        val row = ((y - 44f) / 92f).toInt()
        val at = row * cols + col
        if (at !in apps.indices) return null
        return if (x > 20f + col * tileW + tileW - 22f && y < 44f + row * 92f + 28f) "pin:$at" else "app:$at"
    }

    private fun shelfTap(x: Float, y: Float): String? {
        if (y < 44f) return null
        val cols = 5
        val tileW = (islandW - 40f) / cols
        val col = ((x - 20f) / tileW).toInt()
        val row = ((y - 44f) / 92f).toInt()
        val at = row * cols + col
        return if (at in shelf.indices) "shelf:$at" else null
    }

    private fun drawBubble(c: Canvas) {
        val size = 36.67f * density
        val x = originX + islandW * density + 8f * density
        val y = originY
        c.save()
        c.translate(x, y)
        c.scale(density, density)
        fillPaint.color = fill
        c.drawCircle(18.335f, 18.335f, 18.335f, fillPaint)
        linePaint.color = line
        linePaint.strokeWidth = pen
        c.drawCircle(18.335f, 18.335f, 18.335f, linePaint)
        if (bubble == NativeCore.FOCUS) {
            val tint = if (focusRest) 0xFF30D158.toInt() else 0xFFFF9F0A.toInt()
            drawRing(c, 18.335f, 18.335f, 12.5f, 2.4f, focusPart(), tint)
            inkPaint(11.5f, 680)
            text.color = ink
            text.textAlign = Paint.Align.CENTER
            c.drawText("${(focusLeft + 59) / 60}", 18.335f, 22.5f, text)
        }
        c.restore()
    }

    fun hitGear(x: Float, y: Float): Boolean {
        if (!gear || form != 3) return false
        val cx = originX + (islandW + 22f) * density
        val cy = originY + 14f * density
        val dx = x - cx
        val dy = y - cy
        return dx * dx + dy * dy <= (18f * density) * (18f * density)
    }

    fun hitBubble(x: Float, y: Float): Boolean {
        if (bubble < 0 || form == 3) return false
        val left = originX + islandW * density + 8f * density
        return x >= left && x <= left + 36.67f * density && y >= originY && y <= originY + 36.67f * density
    }

    /** Local DIP coordinates inside the island. */
    fun cardTap(dx: Float, dy: Float): String? {
        if (form != 3) return null
        return when (kind) {
            NativeCore.MUSIC -> musicTap(dx, dy)
            NativeCore.FOCUS -> focusTap(dx, dy)
            NativeCore.TODO -> todoTap(dx, dy)
            NativeCore.MENU -> menuTap(dx, dy)
            NativeCore.NOTICE -> "open-notice"
            NativeCore.CALENDAR -> calendarTap(dx, dy)
            NativeCore.CLIPS -> if (dy >= 42f + 5f * 36f + 8f) "find" else clipsTap(dy)
            NativeCore.LAUNCHER -> if (dy >= 44f + 2f * 92f + 10f) "find" else launcherTap(dx, dy)
            NativeCore.SHELF -> shelfTap(dx, dy)
            NativeCore.PET -> "pet-next"
            else -> null
        }
    }

    private fun musicTap(x: Float, y: Float): String? {
        val mid = islandW / 2f
        if (y in 120f..168f) {
            if (kotlin.math.abs(x - (mid - 86f)) < 24f) return "prev"
            if (kotlin.math.abs(x - mid) < 28f) return "toggle"
            if (kotlin.math.abs(x - (mid + 86f)) < 24f) return "next"
        }
        if (y in 92f..116f) return "seek:${((x - (22f + 48f)) / (islandW - 44f - 96f)).coerceIn(0f, 1f)}"
        if (y in 172f..196f) return "vol:${((x - (22f + 34f)) / (islandW - 44f - 76f)).coerceIn(0f, 1f)}"
        if (y < 90f && x > 22f) return "open-player"
        return null
    }

    private fun focusTap(x: Float, y: Float): String? {
        val stop = islandW - 22f - 14f
        if (y in 24f..68f) {
            if (kotlin.math.abs(x - (stop - 98f)) < 25f) return "focus-toggle"
            if (kotlin.math.abs(x - (stop - 48f)) < 24f) return "focus-skip"
            if (kotlin.math.abs(x - stop) < 24f) return "focus-stop"
        }
        return null
    }

    private fun todoTap(x: Float, y: Float): String? {
        val field = 42f + todo.size.coerceIn(1, 5) * 32f + 8f
        if (y in field..(field + 36f)) return "todo-add"
        val row = ((y - 42f) / 32f).toInt()
        if (row in todo.indices && x < 48f) return "todo-tick:$row"
        return null
    }

    private fun menuTap(x: Float, y: Float): String? {
        if (menuPage != 0 && y < 50f) return "menu-back"
        val row = ((y - 50f) / 42f).toInt()
        if (row in menuRows().indices) return "menu:$row"
        return null
    }

    private fun drawArt(c: Canvas, x: Float, y: Float, side: Float, r: Float) {
        rect.set(x, y, x + side, y + side)
        if (art != null) {
            c.save()
            path.reset()
            path.addRoundRect(rect, r, r, Path.Direction.CW)
            c.clipPath(path)
            c.drawBitmap(art!!, null, rect, fillPaint)
            c.restore()
        } else {
            soft.color = ink
            soft.alpha = 36
            c.drawRoundRect(rect, r, r, soft)
        }
    }

    private fun drawWave(c: Canvas, x: Float, y: Float) {
        val bar = 2.4f
        val step = (22f - bar) / 4f
        wave.forEachIndexed { i, level ->
            val h = bar + (20f - bar) * level.coerceIn(0.12f, 1f)
            soft.color = ink
            soft.alpha = 230
            val left = x + i * step
            c.drawRoundRect(RectF(left, y + (20f - h) / 2f, left + bar, y + (20f + h) / 2f), 1.2f, 1.2f, soft)
        }
    }

    private fun drawSlider(c: Canvas, x: Float, y: Float, w: Float, part: Float) {
        soft.color = ink
        soft.alpha = 40
        c.drawRoundRect(RectF(x, y, x + w, y + 6f), 3f, 3f, soft)
        soft.alpha = 230
        val filled = w * part.coerceIn(0f, 1f)
        c.drawRoundRect(RectF(x, y, x + filled, y + 6f), 3f, 3f, soft)
        soft.alpha = 255
        c.drawCircle(x + filled, y + 3f, 6.5f, soft)
    }

    private fun drawToggle(c: Canvas, x: Float, y: Float, pause: Boolean) {
        Glyphs.draw(c, if (pause) Glyphs.PAUSE else Glyphs.PLAY, x, y, 28f, ink)
    }

    private fun drawSkip(c: Canvas, x: Float, y: Float, back: Boolean) {
        Glyphs.draw(c, if (back) Glyphs.PREV else Glyphs.NEXT, x, y, 26f, ink)
    }

    private fun drawSpeaker(c: Canvas, x: Float, y: Float) {
        inkPaint(12f, 600)
        text.textAlign = Paint.Align.CENTER
        c.drawText("♪", x, y + 8f, text)
    }

    private fun drawNote(c: Canvas, x: Float, y: Float) {
        inkPaint(12f, 600)
        text.alpha = 160
        text.textAlign = Paint.Align.CENTER
        c.drawText("♫", x, y, text)
    }

    private fun drawCheck(c: Canvas, x: Float, y: Float, done: Boolean) {
        linePaint.color = if (done) 0xFF30D158.toInt() else ink
        linePaint.alpha = if (done) 255 else 140
        linePaint.strokeWidth = 1.6f
        c.drawCircle(x, y, 8f, linePaint)
        if (done) Glyphs.draw(c, Glyphs.CHECK, x, y, 12f, 0xFF30D158.toInt())
    }

    private fun drawRing(c: Canvas, x: Float, y: Float, r: Float, pen: Float, part: Float, tint: Int) {
        linePaint.color = tint
        linePaint.alpha = 64
        linePaint.strokeWidth = pen
        c.drawCircle(x, y, r, linePaint)
        linePaint.alpha = 255
        rect.set(x - r, y - r, x + r, y + r)
        c.drawArc(rect, -90f, 360f * part.coerceIn(0f, 1f), false, linePaint)
    }

    private fun drawSnow(c: Canvas) {
        soft.color = 0x66FFFFFF
        for (i in 0 until 18) {
            val x = ((i * 47) % islandW.toInt()).toFloat()
            val y = ((i * 29) % islandH.toInt()).toFloat()
            c.drawCircle(x, y, 1.4f, soft)
        }
    }

    private fun drawRibbon(c: Canvas) {
        soft.color = line
        path.reset()
        path.moveTo(islandW - 28f, 0f)
        path.lineTo(islandW, 0f)
        path.lineTo(islandW, 22f)
        path.close()
        c.drawPath(path, soft)
    }

    private fun drawAngel(c: Canvas) {
        soft.color = line
        soft.alpha = 180
        c.drawCircle(-2f, islandH / 2f, 7f, soft)
        c.drawCircle(islandW + 2f, islandH / 2f, 7f, soft)
    }

    private fun inkPaint(size: Float, weight: Int) {
        text.color = ink
        text.alpha = 255
        text.textSize = size
        text.typeface = inter
        if (Build.VERSION.SDK_INT >= 26) {
            text.fontVariationSettings = "'wght' $weight"
        } else if (weight >= 600) {
            text.typeface = Typeface.create(inter, Typeface.BOLD)
        }
    }

    private fun ellipsize(value: String, width: Float): String {
        if (text.measureText(value) <= width) return value
        var s = value
        while (s.isNotEmpty() && text.measureText("$s…") > width) s = s.dropLast(1)
        return "$s…"
    }

    private fun clock(total: Int): String {
        val t = total.coerceAtLeast(0)
        return "${t / 60}:${(t % 60).toString().padStart(2, '0')}"
    }

    private fun focusPart(): Float {
        val length = if (focusRest) 5 * 60 else 25 * 60
        return focusLeft / length.toFloat()
    }

    companion object {
        fun loadPicture(context: Context, name: String): Bitmap? {
            if (name.isEmpty()) return null
            return try {
                context.assets.open("themes/$name").use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
                null
            }
        }
    }
}
