package com.wasimaster.wmchroma

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import com.wasimaster.wmchroma.capture.Snapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * A round button floating over other apps while a screen pick waits: open what to pick from,
 * then tap it to take the picture. It drags out of the way, and dragged onto the × that shows
 * at the bottom while it moves, it goes and the pick is cancelled, as a chat bubble does. Shown when the person chose it over the notification and WM Chroma may draw over
 * other apps; it goes by itself when the pick ends some other way, or after [LIMIT_MS].
 */
object ScreenBubble {
    private val main = Handler(Looper.getMainLooper())
    private var view: View? = null
    private var target: View? = null
    private var windows: WindowManager? = null
    private var watch: Job? = null
    private val expire = Runnable { hide() }

    fun allowed(context: Context): Boolean = Settings.canDrawOverlays(context)

    /**
     * Floats the button. A tap starts [take] (as the notification's tap would); dragging it
     * onto the × calls [onCancel]. False when it may not draw over other apps, so the caller can fall back.
     */
    fun show(context: Context, take: Intent, onCancel: (Context) -> Unit): Boolean {
        val app = context.applicationContext
        if (!allowed(app)) return false
        main.post { attach(app, take, onCancel) }
        return true
    }

    /** Puts the button away, if it is out. Safe from any thread. */
    fun hide() {
        if (Looper.myLooper() != Looper.getMainLooper()) { main.post { hide() }; return }
        main.removeCallbacks(expire)
        watch?.cancel()
        watch = null
        view?.let { v -> runCatching { windows?.removeView(v) } }
        view = null
        target?.let { t -> runCatching { windows?.removeView(t) } }
        target = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attach(app: Context, take: Intent, onCancel: (Context) -> Unit) {
        hide()
        if (!allowed(app)) return
        val wm = app.getSystemService(WindowManager::class.java) ?: return
        val dm = app.resources.displayMetrics
        val d = dm.density
        val size = (56 * d).roundToInt()
        val button = ImageView(app).apply {
            setImageResource(R.drawable.ic_tile_pick)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
            val pad = (16 * d).roundToInt()
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xE6202124.toInt())
                setStroke((1.5f * d).roundToInt(), 0x80FFFFFF.toInt())
            }
            contentDescription = app.getString(R.string.bubble_take)
        }
        val lp = WindowManager.LayoutParams(
            size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // At the end edge, a little below the middle, where a thumb rests and little content sits.
            x = dm.widthPixels - size - (12 * d).roundToInt()
            y = dm.heightPixels * 3 / 5 - size / 2
            title = app.getString(R.string.bubble_take)
        }

        fun cancel() {
            button.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onCancel(app)
            hide()
        }
        button.setOnClickListener {
            // Android 15 lets an app that draws over others start an activity only while its
            // window shows: start the pick first, then put the button away. It goes clear at once,
            // so the picture, taken a moment later, never has it in.
            button.alpha = 0f
            button.isEnabled = false
            runCatching { app.startActivity(Intent(take).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            main.postDelayed({ hide() }, GONE_AFTER_MS)
        }
        // Dragging is no use to TalkBack: a double tap and hold cancels instead, and says so.
        button.setOnLongClickListener { cancel(); true }
        ViewCompat.replaceAccessibilityAction(button, AccessibilityActionCompat.ACTION_LONG_CLICK, app.getString(R.string.bubble_cancel), null)

        // The × the button is dragged to, shown only while it moves.
        // Drawn at four fifths of its window, so it has room to grow when the button is over it.
        val targetSize = (80 * d).roundToInt()
        val bin = ImageView(app).apply {
            setImageResource(R.drawable.ic_bubble_close)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
            val pad = (26 * d).roundToInt()
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC000000.toInt())
                setStroke((1.5f * d).roundToInt(), 0x80FFFFFF.toInt())
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            scaleX = 0.8f
            scaleY = 0.8f
        }
        val binLp = WindowManager.LayoutParams(
            targetSize, targetSize, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = (64 * d).roundToInt()
            title = app.getString(R.string.bubble_cancel)
        }
        fun showBin() {
            if (target != null) return
            if (runCatching { wm.addView(bin, binLp) }.isSuccess) target = bin
        }
        fun hideBin() {
            target?.let { t -> runCatching { wm.removeView(t) } }
            target = null
        }
        // Over the × when the button's middle is within the ×'s reach, a little past its edge.
        val reach = 56 * d
        fun overBin(): Boolean {
            val t = target ?: return false
            if (!t.isAttachedToWindow || !button.isAttachedToWindow) return false
            val a = IntArray(2).also { button.getLocationOnScreen(it) }
            val b = IntArray(2).also { t.getLocationOnScreen(it) }
            return hypot((a[0] + size / 2f) - (b[0] + targetSize / 2f), (a[1] + size / 2f) - (b[1] + targetSize / 2f)) < reach
        }
        var wasOver = false

        val slop = ViewConfiguration.get(app).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var fromX = 0
        var fromY = 0
        var dragging = false
        button.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; fromX = lp.x; fromY = lp.y; dragging = false; wasOver = false
                    v.isPressed = true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && hypot(dx, dy) > slop) { dragging = true; v.isPressed = false; showBin() }
                    if (dragging) {
                        lp.x = (fromX + dx.roundToInt()).coerceIn(0, dm.widthPixels - size)
                        lp.y = (fromY + dy.roundToInt()).coerceIn(0, dm.heightPixels - size)
                        runCatching { wm.updateViewLayout(v, lp) }
                        val over = overBin()
                        if (over != wasOver) {
                            wasOver = over
                            // The × grows under the button and a tick says it will go if let go here.
                            bin.animate().scaleX(if (over) 1f else 0.8f).scaleY(if (over) 1f else 0.8f).setDuration(120).start()
                            if (over) v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    v.isPressed = false
                    when {
                        dragging && overBin() -> cancel()
                        dragging -> hideBin()
                        view === button -> v.performClick()
                    }
                }
                MotionEvent.ACTION_CANCEL -> { v.isPressed = false; hideBin() }
            }
            true
        }

        if (runCatching { wm.addView(button, lp) }.isFailure) return
        view = button
        windows = wm
        main.postDelayed(expire, LIMIT_MS)
        // A pick that ends without the button (the notification's Stop, its time running out)
        // takes the button with it.
        val before = Snapshots.result.value
        watch = Wiring.io.launch {
            Snapshots.result.first { it != null && it !== before }
            withContext(Dispatchers.Main) { if (view === button && button.alpha > 0f) hide() }
        }
        Toast.makeText(app, R.string.bubble_hint, Toast.LENGTH_LONG).show()
    }

    /** As long as a pick waits for the notification. */
    private const val LIMIT_MS = 5 * 60_000L

    /** Long enough for the pick to start while the window still shows; well before the picture. */
    private const val GONE_AFTER_MS = 250L
}
