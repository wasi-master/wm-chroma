package com.wasimaster.wmchroma.loupe

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import com.wasimaster.wmchroma.R
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The live loupe as it floats over other apps: a round magnifier of the pixels around the target,
 * the colour's hex under it, a Keep and a Close button, and the target itself, a crosshair whose
 * open centre leaves the sampled pixels untouched. Drag anywhere to move it; hold still for a
 * moment before dragging to move a quarter as fast. A second finger on the loupe zooms the
 * magnifier while the first keeps dragging: slide it up to look closer, down to see more.
 *
 * Near the top of the screen the layout turns upside down, target above and magnifier below, so
 * the target can reach every row.
 *
 * For a screen reader the whole loupe is one control: it says the colour under the target once
 * the colour has held still for a moment, a double tap keeps it, and its actions move the target
 * a step or a single pixel, zoom, or close it. A drag would only explore the screen under TalkBack.
 */
@SuppressLint("ViewConstructor")
class LoupeView(context: Context, private val listener: Listener, startAcross: Int) : View(context) {
    interface Listener {
        fun onMove(dx: Float, dy: Float)
        /** The magnifier now shows [across] screen pixels across; worth keeping for next time. */
        fun onZoom(across: Int)
        fun onKeep()
        fun onClose()
    }

    private val d = resources.displayMetrics.density
    /** Text follows the font size setting, up to what the pill can hold. */
    private val sp = d * resources.configuration.fontScale.coerceIn(1f, 1.3f)
    val widthPx = (176 * d).toInt()
    val heightPx = (256 * d).toInt()

    /**
     * The pixels around the target, [READ] by [READ], row by row, as ARGB. Always the widest
     * view, so a zoom shows at once, without waiting for the screen to change.
     */
    private var pixels = IntArray(READ * READ)

    /** Screen pixels across the magnifier, one of [ACROSS]: fewer is closer. */
    private var across = ACROSS.minBy { abs(it - startAcross) }
    private var hex = ""
    private var name: String? = null
    private var kept = false
    private var said = ""

    var flipped = false
        set(v) { if (field != v) { field = v; invalidate() } }

    private val cell = Paint()
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3 * d; color = Color.WHITE }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5 * d; color = 0x66000000 }
    private val centre = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * d }
    private val pill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 15 * sp; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f * sp; textAlign = Paint.Align.CENTER }
    private val button = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE61E1F22.toInt() }
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * d; color = Color.WHITE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2 * d; strokeCap = Paint.Cap.ROUND }

    private val clip = Path()

    // Layout, in pixels, for the upright arrangement; [y] mirrors it when flipped.
    private val cx = widthPx / 2f
    private val bubbleY = 84 * d
    private val bubbleR = 74 * d
    private val pillTop = 166 * d
    private val pillBottom = 206 * d
    private val rowY = 234 * d
    private val keepX = 30 * d
    private val closeX = widthPx - 30 * d
    private val buttonR = 18 * d

    private fun y(v: Float) = if (flipped) heightPx - v else v

    /** Where the target sits inside the view. */
    fun anchor(): PointF = PointF(cx, y(rowY))

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        contentDescription = context.getString(R.string.loupe_channel)
        sayZoom()
    }

    private fun sayZoom() {
        if (Build.VERSION.SDK_INT >= 30) stateDescription = resources.getQuantityString(R.plurals.loupe_across, across, across)
    }

    /** Zooms [steps] levels closer (fewer pixels across), or wider when negative. False at either end. */
    private fun zoom(steps: Int): Boolean {
        val now = ACROSS.indexOf(across)
        val next = (now - steps).coerceIn(0, ACROSS.lastIndex)
        if (next == now) return false
        across = ACROSS[next]
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        sayZoom()
        listener.onZoom(across)
        invalidate()
        return true
    }

    /** Tells a screen reader the colour, once it has stopped changing: frames keep coming while a video plays beneath. */
    private val sayIt = Runnable { contentDescription = context.getString(R.string.loupe_said, said) }

    /** [spokenText] is the colour as a screen reader should say it. */
    fun show(px: IntArray, hexText: String, colourName: String?, spokenText: String) {
        pixels = px; hex = hexText; name = colourName
        if (spokenText != said) {
            said = spokenText; kept = false
            removeCallbacks(sayIt); postDelayed(sayIt, SAY_AFTER_MS)
        }
        invalidate()
    }

    fun flashKept() {
        kept = true; invalidate(); performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        removeCallbacks(sayIt)
        contentDescription = context.getString(R.string.loupe_kept, said)
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = android.widget.Button::class.java.name
        info.isClickable = true
        info.addAction(AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, context.getString(R.string.loupe_keep)))
        for ((id, label) in MOVES) info.addAction(AccessibilityAction(id, context.getString(label)))
        if (across != ACROSS.first()) info.addAction(AccessibilityAction(R.id.loupe_zoom_in, context.getString(R.string.loupe_zoom_in)))
        if (across != ACROSS.last()) info.addAction(AccessibilityAction(R.id.loupe_zoom_out, context.getString(R.string.loupe_zoom_out)))
        info.addAction(AccessibilityAction(R.id.loupe_close, context.getString(R.string.close)))
    }

    override fun performAccessibilityAction(action: Int, arguments: android.os.Bundle?): Boolean {
        val step = 12 * d
        when (action) {
            AccessibilityNodeInfo.ACTION_CLICK -> listener.onKeep()
            R.id.loupe_close -> listener.onClose()
            R.id.loupe_up -> listener.onMove(0f, -step)
            R.id.loupe_down -> listener.onMove(0f, step)
            R.id.loupe_left -> listener.onMove(-step, 0f)
            R.id.loupe_right -> listener.onMove(step, 0f)
            R.id.loupe_nudge_up -> listener.onMove(0f, -1f)
            R.id.loupe_nudge_down -> listener.onMove(0f, 1f)
            R.id.loupe_nudge_left -> listener.onMove(-1f, 0f)
            R.id.loupe_nudge_right -> listener.onMove(1f, 0f)
            R.id.loupe_zoom_in -> return zoom(1)
            R.id.loupe_zoom_out -> return zoom(-1)
            else -> return super.performAccessibilityAction(action, arguments)
        }
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(sayIt)
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension(widthPx, heightPx)

    override fun onDraw(canvas: Canvas) {
        // The magnifier: the middle [across] of the pixels read, each as a square, clipped to a circle.
        val by = y(bubbleY)
        clip.reset(); clip.addCircle(cx, by, bubbleR, Path.Direction.CW)
        canvas.save(); canvas.clipPath(clip)
        val n = across; val skip = (READ - n) / 2
        val size = bubbleR * 2 / n
        val left = cx - bubbleR; val top = by - bubbleR
        for (r in 0 until n) for (c in 0 until n) {
            cell.color = pixels[(skip + r) * READ + skip + c] or (0xFF shl 24)
            canvas.drawRect(left + c * size, top + r * size, left + (c + 1) * size + 0.5f, top + (r + 1) * size + 0.5f, cell)
        }
        canvas.restore()
        canvas.drawCircle(cx, by, bubbleR, shade)
        canvas.drawCircle(cx, by, bubbleR, ring)
        val mid = pixels[READ * READ / 2]
        val ink = inkOn(mid)
        centre.color = ink
        // Just outside the middle pixel, so even a small one stays in view.
        val half = size / 2 + centre.strokeWidth / 2
        canvas.drawRect(cx - half, by - half, cx + half, by + half, centre)

        // The colour and its hex.
        val pt = if (flipped) heightPx - pillBottom else pillTop
        val pb = if (flipped) heightPx - pillTop else pillBottom
        pill.color = mid or (0xFF shl 24)
        canvas.drawRoundRect(RectF(20 * d, pt, widthPx - 20 * d, pb), 20 * d, 20 * d, pill)
        canvas.drawRoundRect(RectF(20 * d, pt, widthPx - 20 * d, pb), 20 * d, 20 * d, shade.apply { strokeWidth = 1 * d })
        shade.strokeWidth = 5 * d
        text.color = ink; small.color = ink
        val label = if (kept) "✓ $hex" else hex
        val mid2 = (pt + pb) / 2
        if (name.isNullOrBlank()) canvas.drawText(label, cx, mid2 + text.textSize / 3, text)
        else {
            canvas.drawText(label, cx, mid2 - 2 * d, text)
            canvas.drawText(name!!.take(22), cx, mid2 + small.textSize + 1 * d, small)
        }

        // Keep and Close.
        val ry = y(rowY)
        canvas.drawCircle(keepX, ry, buttonR, button)
        canvas.drawLines(floatArrayOf(keepX - 7 * d, ry, keepX - 2 * d, ry + 5 * d, keepX - 2 * d, ry + 5 * d, keepX + 8 * d, ry - 6 * d), glyph)
        canvas.drawCircle(closeX, ry, buttonR, button)
        canvas.drawLines(floatArrayOf(closeX - 6 * d, ry - 6 * d, closeX + 6 * d, ry + 6 * d, closeX + 6 * d, ry - 6 * d, closeX - 6 * d, ry + 6 * d), glyph)

        // The target: four strokes round an open centre, dark under light so it shows on anything.
        // The centre stays wider than the pixels shown, round caps and all, or the magnifier would
        // show the target itself.
        val gap = maxOf(5 * d, n / 2 + 2 + 2 * d); val len = 11 * d
        for ((paintColour, w) in listOf(0xAA000000.toInt() to 4 * d, Color.WHITE to 2 * d)) {
            cross.color = paintColour; cross.strokeWidth = w
            canvas.drawLine(cx - gap - len, ry, cx - gap, ry, cross)
            canvas.drawLine(cx + gap, ry, cx + gap + len, ry, cross)
            canvas.drawLine(cx, ry - gap - len, cx, ry - gap, cross)
            canvas.drawLine(cx, ry + gap, cx, ry + gap + len, cross)
        }
    }

    // ---- touch ----

    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var fine = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val goFine = Runnable { if (!moved) { fine = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } }

    /** The finger that drags, and the second one that zooms; -1 when there is none. */
    private var dragId = -1
    private var zoomId = -1
    private var zoomY = 0f
    /** How far the zooming finger has slid since the last step, in pixels; up is negative. */
    private var zoomTravel = 0f
    /** A second finger came down: lifting the first is no longer a tap on a button. */
    private var twoFingers = false
    private val zoomStep = 28 * d

    // A pointer's place on the screen. The window moves under a drag, so its own coordinates
    // won't do; every pointer shares pointer 0's offset between the two.
    private fun rawX(e: MotionEvent, i: Int) = e.getX(i) + (e.rawX - e.x)
    private fun rawY(e: MotionEvent, i: Int) = e.getY(i) + (e.rawY - e.y)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragId = e.getPointerId(0); zoomId = -1; twoFingers = false
                lastX = e.rawX; lastY = e.rawY; downX = e.rawX; downY = e.rawY
                moved = false; fine = false
                // Holding still first, away from the buttons, switches to fine movement.
                if (hit(e.x, e.y) == null) postDelayed(goFine, FINE_AFTER_MS)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                twoFingers = true
                if (zoomId == -1) {
                    val i = e.actionIndex
                    zoomId = e.getPointerId(i); zoomY = rawY(e, i); zoomTravel = 0f
                }
            }
            MotionEvent.ACTION_MOVE -> {
                // The second finger zooms a step for each stretch it slides: up closer, down wider.
                val z = if (zoomId == -1) -1 else e.findPointerIndex(zoomId)
                if (z >= 0) {
                    val y = rawY(e, z)
                    zoomTravel += y - zoomY; zoomY = y
                    while (zoomTravel <= -zoomStep) { zoomTravel += zoomStep; zoom(1) }
                    while (zoomTravel >= zoomStep) { zoomTravel -= zoomStep; zoom(-1) }
                }
                val m = if (dragId == -1) -1 else e.findPointerIndex(dragId)
                if (m < 0) return true
                val x = rawX(e, m); val y = rawY(e, m)
                if (!moved && hypot(x - downX, y - downY) < slop) return true
                moved = true
                removeCallbacks(goFine)
                val k = if (fine) 0.25f else 1f
                listener.onMove((x - lastX) * k, (y - lastY) * k)
                lastX = x; lastY = y
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                if (id == zoomId) zoomId = -1
                // The drag ends with its finger; the other one only zooms.
                if (id == dragId) { dragId = -1; removeCallbacks(goFine) }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(goFine)
                if (!moved && !twoFingers) when (hit(e.x, e.y)) {
                    Hit.KEEP -> listener.onKeep()
                    Hit.CLOSE -> { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); listener.onClose() }
                    null -> {}
                }
                dragId = -1; zoomId = -1
            }
            MotionEvent.ACTION_CANCEL -> { removeCallbacks(goFine); dragId = -1; zoomId = -1 }
        }
        return true
    }

    private enum class Hit { KEEP, CLOSE }

    private fun hit(x: Float, yv: Float): Hit? {
        val ry = y(rowY); val reach = buttonR + 8 * d
        return when {
            hypot(x - keepX, yv - ry) < reach -> Hit.KEEP
            hypot(x - closeX, yv - ry) < reach -> Hit.CLOSE
            else -> null
        }
    }

    private fun inkOn(argb: Int): Int {
        val r = Color.red(argb) / 255f; val g = Color.green(argb) / 255f; val b = Color.blue(argb) / 255f
        val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
        return if (lum > 0.45f) 0xFF111316.toInt() else Color.WHITE
    }

    companion object {
        /** The zoom levels, closest first, as screen pixels across the magnifier; odd, so one sits in the middle. */
        val ACROSS = intArrayOf(5, 7, 9, 11, 15, 21, 29, 41)
        const val DEFAULT_ACROSS = 11
        /** Pixels read across, each frame: as many as the widest zoom shows. */
        const val READ = 41
        private const val FINE_AFTER_MS = 350L
        private const val SAY_AFTER_MS = 700L
        private val MOVES = listOf(
            R.id.loupe_up to R.string.loupe_move_up, R.id.loupe_down to R.string.loupe_move_down,
            R.id.loupe_left to R.string.loupe_move_left, R.id.loupe_right to R.string.loupe_move_right,
            R.id.loupe_nudge_up to R.string.loupe_nudge_up, R.id.loupe_nudge_down to R.string.loupe_nudge_down,
            R.id.loupe_nudge_left to R.string.loupe_nudge_left, R.id.loupe_nudge_right to R.string.loupe_nudge_right,
        )
    }
}
