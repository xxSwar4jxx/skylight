package app.skylight

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.MotionEvent
import android.view.View

/** Skylight-styled settings: themes, colours, extras, album cover, island and language. */
class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(Board(this))
    }

    private class Board(private val host: SettingsActivity) : View(host) {
        private val prefs = host.getSharedPreferences("skylight", MODE_PRIVATE)
        private val inter = try { Typeface.createFromAsset(host.assets, "fonts/ui.ttf") } catch (_: Exception) { Typeface.SANS_SERIF }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private var page = 0
        private val pages = listOf("Look", "Colours", "Extras", "Album cover", "Island", "Language", "Pet")
        private val languages = Words.NAMES
        private val themes = (0 until NativeCore.themeCount()).map { NativeCore.themeName(it) }
        private val fills = intArrayOf(
            0xFF000000.toInt(), 0x6B101116, 0xA31E222A.toInt(), 0x42000000,
            0xFF1E1E21.toInt(), 0xFF0A1230.toInt(), 0xFF260E34.toInt(), 0xFF09241A.toInt(),
            0xFF36100C.toInt(), 0x61000000, 0x99240D03.toInt(), 0x7A060312,
            0x8A040E05.toInt(), 0xFF620A16.toInt(), 0xFFFFFAFA.toInt(), 0xFFFFFAFA.toInt(),
        )
        private val lines = intArrayOf(
            0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFCEE0A.toInt(), 0xFFFF243C.toInt(),
            0xFFA8FF20.toInt(), 0xFFFFCD6E.toInt(), 0xFFDA1028.toInt(), 0xFF84B2EC.toInt(),
        )

        override fun onDraw(c: Canvas) {
            val d = resources.displayMetrics.density
            c.drawColor(0xFF0B0C10.toInt())
            paint.typeface = inter
            paint.color = 0xFFFFFFFF.toInt()
            paint.textSize = 22f * d
            c.drawText("Settings", 22f * d, 48f * d, paint)
            pages.forEachIndexed { i, name ->
                paint.textSize = 14f * d
                paint.color = if (i == page) 0xFFFFFFFF.toInt() else 0x99FFFFFF.toInt()
                c.drawText(name, 22f * d, (84f + i * 28f) * d, paint)
            }
            val left = 150f * d
            paint.color = 0xFFFFFFFF.toInt()
            paint.textSize = 18f * d
            c.drawText(pages[page], left, 48f * d, paint)
            when (page) {
                0 -> themes.forEachIndexed { i, name ->
                    val col = i % 4
                    val row = i / 4
                    val x = left + col * 78f * d
                    val y = 72f * d + row * 78f * d
                    paint.color = fills.getOrElse(i) { 0xFF000000.toInt() }
                    rect.set(x, y, x + 68f * d, y + 40f * d)
                    c.drawRoundRect(rect, 12f * d, 12f * d, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = if (i == prefs.getInt("theme", 0)) 2.4f * d else 1.2f * d
                    paint.color = lines.getOrElse(i) { 0xFFFFFFFF.toInt() }
                    c.drawRoundRect(rect, 12f * d, 12f * d, paint)
                    paint.style = Paint.Style.FILL
                    paint.textSize = 11f * d
                    paint.color = if (i == prefs.getInt("theme", 0)) 0xFFFFFFFF.toInt() else 0xB3FFFFFF.toInt()
                    c.drawText(name, x, y + 56f * d, paint)
                }
                1 -> {
                    paint.textSize = 15f * d
                    paint.color = 0xFFFFFFFF.toInt()
                    c.drawText("Theme colours follow the chosen look.", left, 84f * d, paint)
                    c.drawText("Cover tint strength  ${prefs.getInt("cover_tint", 20)}%", left, 120f * d, paint)
                }
                2 -> {
                    paint.textSize = 15f * d
                    paint.color = 0xFFFFFFFF.toInt()
                    c.drawText(on("Clock on the bar", prefs.getBoolean("bar_clock", false)), left, 84f * d, paint)
                    c.drawText(on("Date on the bar", prefs.getBoolean("bar_date", false)), left, 116f * d, paint)
                    c.drawText(on("Battery on the bar", prefs.getBoolean("bar_battery", false)), left, 148f * d, paint)
                    c.drawText(on("Tasks on the bar", prefs.getBoolean("bar_tasks", false)), left, 180f * d, paint)
                }
                3 -> {
                    paint.textSize = 15f * d
                    paint.color = 0xFFFFFFFF.toInt()
                    c.drawText(on("Tint the island from the album cover", prefs.getBoolean("cover_tint_on", true)), left, 84f * d, paint)
                    c.drawText(on("Outline from the album cover", prefs.getBoolean("cover_line", false)), left, 116f * d, paint)
                    c.drawText("Strength  ${prefs.getInt("cover_tint", 20)}%", left, 148f * d, paint)
                }
                4 -> {
                    paint.textSize = 15f * d
                    paint.color = 0xFFFFFFFF.toInt()
                    c.drawText(if (prefs.getBoolean("notch", false)) "Style  ·  Notch" else "Style  ·  Island", left, 84f * d, paint)
                }
                5 -> languages.forEachIndexed { i, name ->
                    paint.textSize = 15f * d
                    paint.color = if (i == prefs.getInt("language", 0)) 0xFFFFFFFF.toInt() else 0xB3FFFFFF.toInt()
                    c.drawText(name, left, (84f + i * 28f) * d, paint)
                }
                6 -> (listOf("None") + Pet.ALL).forEachIndexed { i, name ->
                    paint.textSize = 15f * d
                    val on = (prefs.getString("pet", "") ?: "") == if (i == 0) "" else name
                    paint.color = if (on) 0xFFFFFFFF.toInt() else 0xB3FFFFFF.toInt()
                    c.drawText(name, left, (84f + i * 26f) * d, paint)
                }
            }
        }

        private fun on(label: String, value: Boolean) = "$label  ·  ${if (value) "On" else "Off"}"

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action != MotionEvent.ACTION_UP) return true
            val d = resources.displayMetrics.density
            if (event.x < 140f * d) {
                val row = ((event.y / d - 68f) / 28f).toInt()
                if (row in pages.indices) page = row
                invalidate()
                return true
            }
            val y = event.y / d
            val x = event.x / d
            when (page) {
                0 -> {
                    val col = ((x - 150f) / 78f).toInt()
                    val row = ((y - 72f) / 78f).toInt()
                    val i = row * 4 + col
                    if (col in 0..3 && i in themes.indices) prefs.edit().putInt("theme", i).apply()
                }
                1, 3 -> {
                    if (page == 3 && y in 70f..100f) toggle("cover_tint_on", true)
                    if (page == 3 && y in 102f..132f) toggle("cover_line", false)
                    if (y in 134f..164f || page == 1 && y in 106f..136f) {
                        val next = (prefs.getInt("cover_tint", 20) + 20).let { if (it > 100) 0 else it }
                        prefs.edit().putInt("cover_tint", next).apply()
                    }
                }
                2 -> {
                    if (y in 70f..100f) toggle("bar_clock", false)
                    if (y in 102f..132f) toggle("bar_date", false)
                    if (y in 134f..164f) toggle("bar_battery", false)
                    if (y in 166f..196f) toggle("bar_tasks", false)
                }
                4 -> prefs.edit().putBoolean("notch", !prefs.getBoolean("notch", false)).apply()
                5 -> {
                    val i = ((y - 68f) / 28f).toInt()
                    if (i in languages.indices) prefs.edit().putInt("language", i).apply()
                }
                6 -> {
                    val i = ((y - 68f) / 26f).toInt()
                    val all = listOf("") + Pet.ALL
                    if (i in all.indices) prefs.edit().putString("pet", all[i]).apply()
                }
            }
            invalidate()
            return true
        }

        private fun toggle(key: String, fallback: Boolean) {
            prefs.edit().putBoolean(key, !prefs.getBoolean(key, fallback)).apply()
        }
    }
}
