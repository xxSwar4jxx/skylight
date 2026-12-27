package app.skylight

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import java.nio.ByteBuffer

/** Blits a Rust pixel buffer. Touches go straight to the engine. */
class StageView(context: Context, private val settings: Boolean) : View(context) {
    var originX = 0
    var originY = 0
    var onLongPress: (() -> Unit)? = null
    private var bitmap: Bitmap? = null
    private var lastGen = -1L
    private var downAt = 0L
    private var downX = 0f
    private var downY = 0f
    private var held = false

    fun blit(): Boolean {
        val size = Engine.frameSize(settings)
        val width = size.getOrElse(0) { 0 }
        val height = size.getOrElse(1) { 0 }
        val gen = Engine.frameGen(settings)
        if (width <= 0 || height <= 0) return false
        if (gen == lastGen && bitmap != null) return true
        val pixels = Engine.frame(settings) ?: return false
        if (pixels.size < width * height * 4) return false
        val next = if (bitmap?.width == width && bitmap?.height == height) bitmap!! else Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        next.copyPixelsFromBuffer(ByteBuffer.wrap(pixels))
        bitmap = next
        lastGen = gen
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val picture = bitmap ?: return
        if (settings) {
            val scale = minOf(width / picture.width.toFloat(), height / picture.height.toFloat())
            val left = (width - picture.width * scale) / 2f
            val top = (height - picture.height * scale) / 2f
            canvas.save()
            canvas.translate(left, top)
            canvas.scale(scale, scale)
            canvas.drawBitmap(picture, 0f, 0f, null)
            canvas.restore()
        } else {
            canvas.drawBitmap(picture, 0f, 0f, null)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val (x, y) = map(event.x, event.y)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downAt = event.eventTime
                downX = x
                downY = y
                held = false
                Engine.pointer(settings, 0, x, y)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!held && event.eventTime - downAt > 480 && kotlin.math.hypot(x - downX, y - downY) < 24f) {
                    held = true
                    onLongPress?.invoke()
                    Engine.pointer(settings, 4, x, y)
                } else {
                    Engine.pointer(settings, 1, x, y)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                Engine.pointer(settings, 2, x, y)
                Engine.pointer(settings, 3, x, y)
            }
            MotionEvent.ACTION_HOVER_MOVE -> Engine.pointer(settings, 1, x, y)
        }
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_SCROLL) {
            val delta = event.getAxisValue(MotionEvent.AXIS_VSCROLL) * -48f
            Engine.wheel(settings, delta, false)
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun map(x: Float, y: Float): Pair<Float, Float> {
        if (!settings) return (x + originX) to (y + originY)
        val picture = bitmap ?: return x to y
        val scale = minOf(width / picture.width.toFloat().coerceAtLeast(1f), height / picture.height.toFloat().coerceAtLeast(1f))
        val left = (width - picture.width * scale) / 2f
        val top = (height - picture.height * scale) / 2f
        return ((x - left) / scale) to ((y - top) / scale)
    }
}
