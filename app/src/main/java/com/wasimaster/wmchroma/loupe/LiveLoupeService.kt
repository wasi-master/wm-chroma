package com.wasimaster.wmchroma.loupe

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.spoken
import kotlinx.coroutines.launch

/**
 * The live loupe: a magnifier that floats over any app and reads the screen under its target as
 * it moves. The screen comes through MediaProjection, mirrored into an image reader at full
 * size; every new frame is read only around the target, so the reading follows both the drag
 * and whatever changes underneath. Nothing dims the screen while it runs.
 *
 * Started with the consent result, after the person has let WM Chroma draw over other apps.
 * Goes to the foreground before making the projection, as Android 14 requires. Stops from its
 * Close button, its notification, or when the person ends the screen share.
 */
class LiveLoupeService : Service(), LoupeView.Listener {
    private val main = Handler(Looper.getMainLooper())
    private var thread: HandlerThread? = null
    private var frames: Handler? = null
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var view: LoupeView? = null
    private var params: WindowManager.LayoutParams? = null
    private var stopped = false

    // Screen size in pixels, and the target on it. Read by the frame thread, written on main.
    @Volatile private var screenW = 0
    @Volatile private var screenH = 0
    @Volatile private var targetX = 0f
    @Volatile private var targetY = 0f

    /** Where the window really lands relative to where it was asked to go (status bar, cutout). */
    private var shiftX = 0
    private var shiftY = 0

    /** The colour under the target in the last frame read, and its name. */
    private var current: Colour? = null
    private var currentName: String? = null
    private var currentSaid = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { finish(); return START_NOT_STICKY }
        val code = intent?.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java) else intent?.getParcelableExtra(EXTRA_DATA)
        goForeground()
        if (code != Activity.RESULT_OK || data == null || !Settings.canDrawOverlays(this)) { finish(); return START_NOT_STICKY }
        // A second start while the loupe runs replaces it: the old overlay and screen share go first.
        release()
        runCatching { begin(code, data) }.onFailure {
            Toast.makeText(this, R.string.loupe_failed, Toast.LENGTH_LONG).show()
            finish()
        }
        return START_NOT_STICKY
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.loupe_channel), NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 3, Intent(this, LiveLoupeService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle(getString(R.string.loupe_running))
            .setContentText(getString(R.string.loupe_running_text))
            // Expanded, the notification shows all of how to use the loupe.
            .setStyle(Notification.BigTextStyle().bigText(getString(R.string.loupe_running_text)))
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.loupe_stop), stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) else startForeground(NOTE_ID, n)
    }

    private fun begin(code: Int, data: Intent) {
        val t = HandlerThread("chroma-loupe").also { it.start() }
        thread = t
        val h = Handler(t.looper)
        frames = h
        val p = getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data) ?: error("no projection")
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            // Only the share in use ends the loupe; one it replaced may report stopping late.
            override fun onStop() { main.post { if (p === projection) finish() } }
        }, h)
        val (w, hgt, dpi) = screenSize()
        screenW = w; screenH = hgt
        targetX = w / 2f; targetY = hgt / 2f
        val r = newReader(w, hgt, h)
        display = p.createVirtualDisplay("chroma-loupe", w, hgt, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, h)
        addOverlay()
    }

    private fun newReader(w: Int, h: Int, handler: Handler): ImageReader {
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        r.setOnImageAvailableListener({ ir ->
            val img = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            val px = runCatching { img.use { read(it) } }.getOrNull() ?: return@setOnImageAvailableListener
            main.post { shown(px) }
        }, handler)
        reader = r
        return r
    }

    /** The [LoupeView.READ] square of pixels round the target, as ARGB; black off the edge. */
    private fun read(img: Image): IntArray {
        val plane = img.planes[0]
        val buf = plane.buffer
        val ps = plane.pixelStride; val rs = plane.rowStride
        val n = LoupeView.READ; val half = n / 2
        val cx = targetX.toInt(); val cy = targetY.toInt()
        val out = IntArray(n * n)
        for (r in 0 until n) for (c in 0 until n) {
            val x = cx - half + c; val y = cy - half + r
            if (x < 0 || y < 0 || x >= img.width || y >= img.height) continue
            val i = y * rs + x * ps
            if (i + 3 >= buf.limit()) continue
            val red = buf.get(i).toInt() and 0xFF; val green = buf.get(i + 1).toInt() and 0xFF; val blue = buf.get(i + 2).toInt() and 0xFF
            out[r * n + c] = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
        }
        return out
    }

    private fun shown(px: IntArray) {
        val v = view ?: return
        val mid = px[px.size / 2]
        val c = Colour.fromArgb(mid)
        // Names are looked up only when the colour changes, not on every frame.
        if (current?.toArgb() != mid) {
            currentName = Wiring.namesFor(Wiring.nameChoice(Wiring.prefs(this)))?.nearest(c)?.firstOrNull()?.name
            currentSaid = spoken(Wiring.prefs(this), c, currentName)
        }
        current = c
        v.show(px, Formats.Hex.write(c), currentName, currentSaid)
    }

    /** The loupe's own settings: how close it last looked. */
    private val kept by lazy { getSharedPreferences("loupe", MODE_PRIVATE) }

    private fun addOverlay() {
        val v = LoupeView(this, this, kept.getInt(KEY_ACROSS, LoupeView.DEFAULT_ACROSS))
        view = v
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(
            v.widthPx, v.heightPx, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            title = getString(R.string.loupe_channel)
        }
        params = lp
        place()
        getSystemService(WindowManager::class.java).addView(v, lp)
        // Once on screen, learn how far the system shifted the window, and allow for it.
        v.viewTreeObserver.addOnGlobalLayoutListener { measureShift() }
    }

    private fun measureShift() {
        val v = view ?: return; val lp = params ?: return
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        val sx = loc[0] - lp.x; val sy = loc[1] - lp.y
        if (sx != shiftX || sy != shiftY) { shiftX = sx; shiftY = sy; place() }
    }

    /** Puts the window so its target sits on [targetX], [targetY]. */
    private fun place() {
        val v = view ?: return; val lp = params ?: return
        // Near the top, turn the loupe over so the target can still reach the first rows.
        v.flipped = targetY < v.heightPx * 0.92f
        val a = v.anchor()
        lp.x = (targetX - a.x).toInt() - shiftX
        lp.y = (targetY - a.y).toInt() - shiftY
        if (v.isAttachedToWindow) runCatching { getSystemService(WindowManager::class.java).updateViewLayout(v, lp) }
    }

    override fun onMove(dx: Float, dy: Float) {
        targetX = (targetX + dx).coerceIn(0f, screenW - 1f)
        targetY = (targetY + dy).coerceIn(0f, screenH - 1f)
        place()
    }

    override fun onZoom(across: Int) = kept.edit().putInt(KEY_ACROSS, across).apply()

    /** Keeps the colour under the target: into the editor, the tray and history, and copied. */
    override fun onKeep() {
        val c = current ?: return
        val prefs = Wiring.prefs(this)
        Wiring.session(this).commit(c)
        val store = Wiring.store(this)
        Wiring.io.launch {
            runCatching {
                store.addHistory(c, Source.SCREEN, "", 0L, prefs[S.historyLimit])
                store.addSwatch(store.trayId, c)
            }
        }
        val text = copyFormat(prefs).write(c, formatOptions(prefs))
        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(getString(R.string.clip_colour), text))
        view?.flashKept()
    }

    override fun onClose() = finish()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Turning the phone changes the screen's shape: mirror into a reader of the new size.
        val h = frames ?: return
        val (w, hgt, dpi) = screenSize()
        if (w == screenW && hgt == screenH) return
        val old = reader
        val r = newReader(w, hgt, h)
        display?.resize(w, hgt, dpi)
        display?.surface = r.surface
        // Closed on the frame thread, after any frame it is reading, not from under it.
        h.post { runCatching { old?.close() } }
        screenW = w; screenH = hgt
        targetX = targetX.coerceIn(0f, w - 1f); targetY = targetY.coerceIn(0f, hgt - 1f)
        place()
    }

    private fun screenSize(): Triple<Int, Int, Int> {
        val dpi = resources.displayMetrics.densityDpi
        if (Build.VERSION.SDK_INT >= 30) {
            val b = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            return Triple(b.width(), b.height(), dpi)
        }
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(m)
        return Triple(m.widthPixels, m.heightPixels, dpi)
    }

    private fun finish() {
        if (stopped) return
        stopped = true
        release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Lets go of the overlay and the screen share, if any; the service itself carries on. */
    private fun release() {
        view?.let { v -> runCatching { getSystemService(WindowManager::class.java).removeView(v) } }
        view = null
        params = null
        runCatching { display?.release() }
        display = null
        // The reader closes on the frame thread, after any frame it is reading, not from under it.
        val r = reader
        reader = null
        if (frames?.post { runCatching { r?.close() } } != true) runCatching { r?.close() }
        frames = null
        // Forgotten before it stops, so its own stop callback knows it is no longer the one in use.
        val p = projection
        projection = null
        runCatching { p?.stop() }
        thread?.quitSafely()
        thread = null
    }

    override fun onDestroy() {
        finish()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "loupe"
        private const val NOTE_ID = 8
        private const val EXTRA_CODE = "code"
        private const val EXTRA_DATA = "data"
        private const val ACTION_STOP = "com.wasimaster.wmchroma.loupe.STOP"
        private const val KEY_ACROSS = "across"

        fun start(context: Context, code: Int, data: Intent) {
            val i = Intent(context, LiveLoupeService::class.java).putExtra(EXTRA_CODE, code).putExtra(EXTRA_DATA, data)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
        }
    }
}
