package app.skylight

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** The same 24×24 icons the desktop island draws. */
object Glyphs {
    data class Icon(val fill: String, val line: String, val fillPen: Float, val linePen: Float)

    val PLAY = Icon("M7.5 5 L19 12 L7.5 19 Z", "", 2.6f, 0f)
    val PAUSE = Icon("M7.2 5.2 L8.8 5.2 L8.8 18.8 L7.2 18.8 Z M15.2 5.2 L16.8 5.2 L16.8 18.8 L15.2 18.8 Z", "", 2.4f, 0f)
    val NEXT = Icon("M3.4 7 L11.2 12 L3.4 17 Z M12.8 7 L20.6 12 L12.8 17 Z", "", 2.0f, 0f)
    val PREV = Icon("M20.6 7 L12.8 12 L20.6 17 Z M11.2 7 L3.4 12 L11.2 17 Z", "", 2.0f, 0f)
    val SPEAKER = Icon(
        "M3.5 9.8 L6.5 9.8 L10.8 6 L10.8 18 L6.5 14.2 L3.5 14.2 Z",
        "M14.4 9 C16 10.7 16 13.3 14.4 15 M17.2 6.6 C20.3 9.6 20.3 14.4 17.2 17.4",
        1.6f, 1.8f,
    )
    val NOTE = Icon(
        "M9.4 17.4 C9.4 20 4.8 20.4 4.8 17.8 C4.8 15.6 9.4 15 9.4 17.4 Z M18.6 15.4 C18.6 18 14 18.4 14 15.8 C14 13.6 18.6 13 18.6 15.4 Z",
        "M9.4 17.4 L9.4 6.4 L18.6 4.4 L18.6 15.4",
        0.8f, 1.8f,
    )
    val GEAR = Icon(
        "",
        "M17.3 12 C17.3 14.93 14.93 17.3 12 17.3 C9.07 17.3 6.7 14.93 6.7 12 C6.7 9.07 9.07 6.7 12 6.7 C14.93 6.7 17.3 9.07 17.3 12 Z M18 12 L19.7 12 M16.24 16.24 L17.44 17.44 M12 18 L12 19.7 M7.76 16.24 L6.56 17.44 M6 12 L4.3 12 M7.76 7.76 L6.56 6.56 M12 6 L12 4.3 M16.24 7.76 L17.44 6.56",
        0f, 3.0f,
    )
    val BELL = Icon(
        "M6.4 16 C7.8 14 7.4 12.4 7.6 10.2 C7.9 4.6 16.1 4.6 16.4 10.2 C16.6 12.4 16.2 14 17.6 16 Z",
        "M10.6 19.6 C11.4 20.4 12.6 20.4 13.4 19.6",
        1.6f, 1.8f,
    )
    val CHECK = Icon("", "M5.5 12.8 L10 17.2 L18.5 7.2", 0f, 2.6f)
    val CROSS = Icon("", "M7 7 L17 17 M17 7 L7 17", 0f, 2.6f)
    val BACK = Icon("", "M14.6 5.6 L8.2 12 L14.6 18.4", 0f, 2.4f)
    val MORE = Icon("", "M9.4 5.6 L15.8 12 L9.4 18.4", 0f, 2.2f)
    val BOLT = Icon("M13.4 3.4 L6 13.4 L11.2 13.4 L10.6 20.6 L18 10.6 L12.8 10.6 Z", "", 1.4f, 0f)
    val PIN = Icon("M9 4.4 L15 4.4 L14.2 10.4 L17 13.6 L7 13.6 L9.8 10.4 Z", "M12 13.6 L12 20", 1.6f, 1.9f)
    val PIN_LINE = Icon("", "M9 4.4 L15 4.4 L14.2 10.4 L17 13.6 L7 13.6 L9.8 10.4 Z M12 13.6 L12 20", 0f, 1.7f)
    val BATTERY = Icon(
        "M6.6 10.4 L13 10.4 L13 13.6 L6.6 13.6 Z",
        "M5.6 6.8 L16.2 6.8 C17.8 6.8 18.8 7.8 18.8 9.4 L18.8 14.6 C18.8 16.2 17.8 17.2 16.2 17.2 L5.6 17.2 C4 17.2 3 16.2 3 14.6 L3 9.4 C3 7.8 4 6.8 5.6 6.8 Z M21.4 10.6 L21.4 13.4",
        1.6f, 1.8f,
    )
    val HEADPHONES = Icon(
        "M5 14 L7 14 L7 18.6 L5 18.6 Z M17 14 L19 14 L19 18.6 L17 18.6 Z",
        "M4.4 15 C3.4 1.8 20.6 1.8 19.6 15",
        2.2f, 1.9f,
    )
    val SEARCH = Icon(
        "",
        "M10.6 4.8 C13.8 4.8 16.4 7.4 16.4 10.6 C16.4 13.8 13.8 16.4 10.6 16.4 C7.4 16.4 4.8 13.8 4.8 10.6 C4.8 7.4 7.4 4.8 10.6 4.8 Z M15 15 L19.4 19.4",
        0f, 2.1f,
    )
    val MIXER = Icon(
        "M8.2 5.2 L8.2 7.8 L9 7.8 L9 5.2 Z M15 10.7 L15 13.3 L15.8 13.3 L15.8 10.7 Z M10.2 16.2 L10.2 18.8 L11 18.8 L11 16.2 Z",
        "M4 6.5 L20 6.5 M4 12 L20 12 M4 17.5 L20 17.5",
        2.6f, 1.7f,
    )

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun draw(c: Canvas, icon: Icon, cx: Float, cy: Float, size: Float, color: Int, alpha: Int = 255) {
        val scale = size / 24f
        c.save()
        c.translate(cx - size / 2f, cy - size / 2f)
        c.scale(scale, scale)
        if (icon.fill.isNotEmpty()) {
            fillPaint.color = color
            fillPaint.alpha = alpha
            c.drawPath(path(icon.fill), fillPaint)
            if (icon.fillPen > 0f) {
                linePaint.color = color
                linePaint.alpha = alpha
                linePaint.strokeWidth = icon.fillPen
                c.drawPath(path(icon.fill), linePaint)
            }
        }
        if (icon.line.isNotEmpty()) {
            linePaint.color = color
            linePaint.alpha = alpha
            linePaint.strokeWidth = icon.linePen
            c.drawPath(path(icon.line), linePaint)
        }
        c.restore()
    }

    private fun path(src: String): Path {
        val p = Path()
        val tok = src.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        var i = 0
        fun n() = tok[i++].toFloat()
        while (i < tok.size) {
            when (tok[i++]) {
                "M" -> p.moveTo(n(), n())
                "L" -> p.lineTo(n(), n())
                "C" -> p.cubicTo(n(), n(), n(), n(), n(), n())
                "Z" -> p.close()
            }
        }
        return p
    }
}
