package app.skylight

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Album-cover accent and island tint, matching the desktop cover_tint blend. */
object CoverTint {
    fun accent(art: Bitmap?): IntArray? {
        if (art == null) return null
        val w = art.width
        val h = art.height
        if (w < 2 || h < 2) return null
        var r = 0.0
        var g = 0.0
        var b = 0.0
        var n = 0
        val step = max(1, min(w, h) / 24)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val c = art.getPixel(x, y)
                r += ((c shr 16) and 255) / 255.0
                g += ((c shr 8) and 255) / 255.0
                b += (c and 255) / 255.0
                n++
                x += step
            }
            y += step
        }
        if (n == 0) return null
        val spread = max(r / n, max(g / n, b / n)) - min(r / n, min(g / n, b / n))
        if (spread < 0.05) return null
        return intArrayOf(
            ((r / n) * 255.0).roundToInt().coerceIn(0, 255),
            ((g / n) * 255.0).roundToInt().coerceIn(0, 255),
            ((b / n) * 255.0).roundToInt().coerceIn(0, 255),
        )
    }

    fun outline(accent: IntArray?, paper: Boolean): Int? {
        val of = accent ?: return null
        val line = line(of[0] / 255.0, of[1] / 255.0, of[2] / 255.0, paper) ?: return null
        return (0xFF shl 24) or (line[0] shl 16) or (line[1] shl 8) or line[2]
    }

    fun blend(base: Int, accent: IntArray?, strength: Int, paper: Boolean): Int {
        if (accent == null || strength <= 0) return base
        val of = line(accent[0] / 255.0, accent[1] / 255.0, accent[2] / 255.0, paper) ?: return base
        val mix = strength.coerceIn(0, 100) / 100.0
        val a = base ushr 24
        fun ch(shift: Int, acc: Int): Int {
            val b = (base shr shift) and 255
            return (b + (acc - b) * mix).roundToInt().coerceIn(0, 255)
        }
        return (a shl 24) or (ch(16, of[0]) shl 16) or (ch(8, of[1]) shl 8) or ch(0, of[2])
    }

    private fun line(r0: Double, g0: Double, b0: Double, paper: Boolean): IntArray? {
        val r = r0.coerceIn(0.0, 1.0)
        val g = g0.coerceIn(0.0, 1.0)
        val b = b0.coerceIn(0.0, 1.0)
        val spread = max(r, max(g, b)) - min(r, min(g, b))
        if (spread < 0.05) return null
        val lum = 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
        val adjusted = when {
            paper && lum > 0.24 -> scale(r, g, b, 0.24)
            !paper && lum > 0.52 -> scale(r, g, b, 0.52)
            !paper && lum < 0.12 -> scale(r, g, b, 0.12)
            else -> Triple(r, g, b)
        }
        return intArrayOf(
            (adjusted.first * 255.0).roundToInt().coerceIn(0, 255),
            (adjusted.second * 255.0).roundToInt().coerceIn(0, 255),
            (adjusted.third * 255.0).roundToInt().coerceIn(0, 255),
        )
    }

    private fun lin(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun srgb(c: Double): Double {
        val v = c.coerceIn(0.0, 1.0)
        return if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1.0 / 2.4) - 0.055
    }

    private fun scale(r: Double, g: Double, b: Double, target: Double): Triple<Double, Double, Double> {
        val lr = lin(r)
        val lg = lin(g)
        val lb = lin(b)
        val lum = 0.2126 * lr + 0.7152 * lg + 0.0722 * lb
        if (lum <= 1e-6) {
            val v = srgb(target)
            return Triple(v, v, v)
        }
        val factor = target / lum
        val maxC = max(lr, max(lg, lb))
        return if (maxC * factor <= 1.0) {
            Triple(srgb(lr * factor), srgb(lg * factor), srgb(lb * factor))
        } else {
            val lift = 1.0 / maxC
            val br = lr * lift
            val bg = lg * lift
            val bb = lb * lift
            val base = 0.2126 * br + 0.7152 * bg + 0.0722 * bb
            val mix = ((target - base) / (1.0 - base).coerceAtLeast(1e-6)).coerceIn(0.0, 1.0)
            Triple(srgb(br + (1.0 - br) * mix), srgb(bg + (1.0 - bg) * mix), srgb(bb + (1.0 - bb) * mix))
        }
    }
}
