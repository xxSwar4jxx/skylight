package app.skylight

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View

/** Blits a Rust pixel buffer. Touches go straight to the engine. */
class StageView(context: Context, private val settings: Boolean) : View(context) {
    var originX = 0
    var originY = 0
    var crop = false
    var onLongPress: (() -> Unit)? = null
    var onFrame: (() -> Unit)? = null
    private var front: Bitmap? = null
    private var back: Bitmap? = null
    private var lastGen = -1L
    private var downAt = 0L
    private var downX = 0f
    private var downY = 0f
    private var held = false
    private var tracker: VelocityTracker? = null
    private val fling = Handler(Looper.getMainLooper())
    private var flingSpeed = 0f
    private var pendingMove: Pair<Float, Float>? = null
    private var movePosted = false
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val choreographer = Choreographer.getInstance()

    fun blit(): Boolean {
        val size = Engine.frameSize(settings)
        val width = size.getOrElse(0) { 0 }
        val height = size.getOrElse(1) { 0 }
        val gen = Engine.frameGen(settings)
        if (width <= 0 || height <= 0) return false
        if (gen == lastGen && front != null) return false
        val target = if (back?.width == width && back?.height == height) back!! else Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val wrote = Engine.blit(settings, target)
        if (wrote == 0L) return false
        back = front
        front = target
        lastGen = wrote
        invalidate()
        onFrame?.invoke()
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (settings && w > 0 && h > 0) Engine.settingsView(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        val picture = front ?: return
        if (settings) {
            // One scale on both axes, so a 720px raster fills the view without stretching.
            val scale = minOf(width / picture.width.toFloat(), height / picture.height.toFloat())
            val dw = picture.width * scale
            val dh = picture.height * scale
            val left = (width - dw) / 2f
            val top = (height - dh) / 2f
            canvas.drawBitmap(picture, null, RectF(left, top, left + dw, top + dh), paint)
        } else if (crop) {
            val src = Rect(
                originX.coerceAtLeast(0),
                originY.coerceAtLeast(0),
                (originX + width).coerceAtMost(picture.width),
                (originY + height).coerceAtMost(picture.height),
            )
            canvas.drawBitmap(picture, src, Rect(0, 0, width, height), null)
        } else {
            canvas.drawBitmap(picture, 0f, 0f, null)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val (x, y) = map(event.x, event.y)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fling.removeCallbacksAndMessages(null)
                tracker?.recycle()
                tracker = VelocityTracker.obtain()
                tracker?.addMovement(event)
                downAt = event.eventTime
                downX = x
                downY = y
                held = false
                pendingMove = null
                Engine.pointer(settings, 0, x, y)
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(event)
                if (!held && event.eventTime - downAt > 480 && kotlin.math.hypot(x - downX, y - downY) < 24f) {
                    held = true
                    onLongPress?.invoke()
                    Engine.pointer(settings, 4, x, y)
                } else {
                    pendingMove = x to y
                    if (!movePosted) {
                        movePosted = true
                        choreographer.postFrameCallback {
                            movePosted = false
                            pendingMove?.let { Engine.pointer(settings, 1, it.first, it.second) }
                            pendingMove = null
                            onFrame?.invoke()
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                pendingMove?.let { Engine.pointer(settings, 1, it.first, it.second) }
                pendingMove = null
                tracker?.addMovement(event)
                tracker?.computeCurrentVelocity(1000)
                val speed = tracker?.yVelocity ?: 0f
                tracker?.recycle()
                tracker = null
                Engine.pointer(settings, 2, x, y)
                Engine.pointer(settings, 3, x, y)
                if (settings && kotlin.math.abs(speed) > 400f) startFling(speed)
            }
            MotionEvent.ACTION_HOVER_MOVE -> Engine.pointer(settings, 1, x, y)
        }
        onFrame?.invoke()
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_SCROLL) {
            val delta = event.getAxisValue(MotionEvent.AXIS_VSCROLL) * -48f
            Engine.wheel(settings, delta, false)
            onFrame?.invoke()
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun startFling(speed: Float) {
        flingSpeed = speed
        val step = object : Runnable {
            override fun run() {
                if (kotlin.math.abs(flingSpeed) < 80f) return
                Engine.wheel(true, -flingSpeed * 0.016f, false)
                flingSpeed *= 0.92f
                onFrame?.invoke()
                fling.postDelayed(this, 16)
            }
        }
        fling.post(step)
    }

    private fun map(x: Float, y: Float): Pair<Float, Float> {
        if (!settings) return (x + originX) to (y + originY)
        val picture = front ?: return x to y
        val scale = minOf(width / picture.width.toFloat().coerceAtLeast(1f), height / picture.height.toFloat().coerceAtLeast(1f))
        val left = (width - picture.width * scale) / 2f
        val top = (height - picture.height * scale) / 2f
        return ((x - left) / scale) to ((y - top) / scale)
    }
}
