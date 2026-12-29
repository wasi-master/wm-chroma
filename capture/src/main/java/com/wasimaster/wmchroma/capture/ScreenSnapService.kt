package com.wasimaster.wmchroma.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow

/** What a screen snapshot came to. */
sealed interface Snap {
    data class Ready(val bitmap: Bitmap) : Snap
    /** Every pixel came back black: the screen showed protected content, which Android hides. */
    data object Secure : Snap
    data object Failed : Snap
}

/** Where the one snapshot in flight lands, for the screen that asked for it. */
object Snapshots {
    val result = MutableStateFlow<Snap?>(null)
    /** The last snapshot taken, kept for the probe screen to open. */
    @Volatile var last: Bitmap? = null
}

/**
 * Takes one picture of the screen through MediaProjection and stops. Started with the consent
 * result; goes to the foreground first (Android 14 requires it before the projection is made),
 * registers its callback before the virtual display, reads rows by their real stride, and
 * waits past the first frames, which can still show the consent dialog fading out.
 */
class ScreenSnapService : Service() {
    private var thread: HandlerThread? = null
    @Volatile private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var started = 0L
    private var done = false
    /** The frame thread's handler for the share in progress; null once it ends. */
    @Volatile private var handler: Handler? = null
    /**
     * Held while the frame thread reads the reader or the held frame, and while they are let go,
     * so neither is closed in the middle of a read.
     */
    private val lock = Any()
    /** The newest frame, held so a still screen can still be read. */
    private var held: android.media.Image? = null
    private var waiting = false
    /** Whether the waiting notification drops down to be tapped; quiet when a floating button is the cue instead. */
    private var loud = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) { finish(Snap.Failed); return START_NOT_STICKY }
        if (intent?.action == ACTION_GRAB) {
            val h = handler
            if (h == null || done) Snapshots.result.value = Snap.Failed
            else h.post { waiting = false; started = SystemClock.uptimeMillis(); h.postDelayed({ grab() }, GRAB_DELAY_MS) }
            return START_NOT_STICKY
        }
        waiting = intent?.getBooleanExtra(EXTRA_WAIT, false) == true
        loud = intent?.getBooleanExtra(EXTRA_LOUD, true) != false
        val code = intent?.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java) else intent?.getParcelableExtra(EXTRA_DATA)
        goForeground()
        if (code != Activity.RESULT_OK || data == null) { finish(Snap.Failed); return START_NOT_STICKY }
        // A second start while a snapshot is in flight replaces it: the old screen share goes first.
        release()
        runCatching { begin(code, data) }.onFailure { finish(Snap.Failed) }
        return START_NOT_STICKY
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        // Two channels, not one: Android fixes a channel's importance when it is first made, so a
        // channel first made quiet for a quick snapshot kept every later "tap here" quiet too.
        // The one that waits for the person is high, so it drops down over the app they opened.
        // With a floating button to tap instead, Android still wants a notification while the
        // screen is shared, but it stays quiet in the shade: one cue, the same every time.
        val pops = waiting && loud
        val channel = if (pops) WAIT_CHANNEL else CHANNEL
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                if (pops) NotificationChannel(WAIT_CHANNEL, getString(R.string.snap_wait_channel), NotificationManager.IMPORTANCE_HIGH)
                else NotificationChannel(CHANNEL, getString(R.string.snap_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
        val b = Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(getString(if (waiting) R.string.snap_waiting else R.string.snap_running))
            .setOngoing(true)
            .setCategory(if (waiting) Notification.CATEGORY_REMINDER else Notification.CATEGORY_SERVICE)
        // Android 12 and later may hold a service's notification back for ten seconds; this one is the cue to act.
        if (pops && Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        if (waiting) {
            grabIntent?.let { gi ->
                val pi = android.app.PendingIntent.getActivity(this, 1, gi, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
                b.setContentText(getString(R.string.snap_waiting_text)).setContentIntent(pi)
                    .addAction(Notification.Action.Builder(null, getString(R.string.snap_take), pi).build())
            }
            val stop = android.app.PendingIntent.getService(this, 2, Intent(this, ScreenSnapService::class.java).setAction(ACTION_CANCEL), android.app.PendingIntent.FLAG_IMMUTABLE)
            b.addAction(Notification.Action.Builder(null, getString(R.string.snap_cancel), stop).build())
        }
        val n = b.build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) else startForeground(NOTE_ID, n)
    }

    private fun begin(code: Int, data: Intent) {
        val t = HandlerThread("chroma-snap").also { it.start() }
        thread = t
        val handler = Handler(t.looper)
        this.handler = handler
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = mpm.getMediaProjection(code, data) ?: return finish(Snap.Failed)
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            // Only the share in use ends the snapshot; one it replaced may report stopping late.
            override fun onStop() { if (!done && p === projection) finish(Snap.Failed) }
        }, handler)
        val (w, h, dpi) = screenSize()
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        reader = r
        started = SystemClock.uptimeMillis()
        r.setOnImageAvailableListener({
            synchronized(lock) {
                // A frame for a share that has since been replaced or ended is left to its reader.
                if (!current()) return@setOnImageAvailableListener
                runCatching { it.acquireLatestImage() }.getOrNull()?.let { img -> held?.close(); held = img }
            }
            if (!waiting && SystemClock.uptimeMillis() - started >= SETTLE_MS) grab()
        }, handler)
        display = p.createVirtualDisplay("chroma-snap", w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler)
        if (waiting) {
            // Without a way to tap the notification, take the picture after a countdown. A floating
            // button needs none: the picture waits for its tap.
            val canNotify = Build.VERSION.SDK_INT < 33 || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!canNotify && loud) handler.postDelayed({ if (current()) { waiting = false; grab() } }, COUNTDOWN_MS)
            handler.postDelayed({ if (!done && current()) finish(Snap.Failed) }, WAIT_LIMIT_MS)
        } else {
            // A still screen sends no new frames, so look at the newest one once the wait is over.
            handler.postDelayed({ grab() }, SETTLE_MS)
            handler.postDelayed({ if (!done && current()) finish(Snap.Failed) }, TIMEOUT_MS)
        }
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

    /** Whether this runs on the frame thread of the share in progress, not one replaced or ended. */
    private fun current(): Boolean = handler.let { it != null && Looper.myLooper() === it.looper }

    private fun grab() {
        synchronized(lock) {
            if (done || waiting || !current()) return
            runCatching { reader?.acquireLatestImage() }.getOrNull()?.let { held?.close(); held = it }
            val img = held ?: return
            held = null
            val bmp = runCatching {
                img.use {
                    val plane = it.planes[0]
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val padded = rowStride / pixelStride
                    val raw = Bitmap.createBitmap(padded, it.height, Bitmap.Config.ARGB_8888)
                    raw.copyPixelsFromBuffer(plane.buffer)
                    if (padded == it.width) raw else Bitmap.createBitmap(raw, 0, 0, it.width, it.height).also { raw.recycle() }
                }
            }.getOrNull() ?: return finish(Snap.Failed)
            finish(if (allBlack(bmp)) Snap.Secure else Snap.Ready(bmp))
        }
    }

    private fun allBlack(b: Bitmap): Boolean {
        val stepX = maxOf(1, b.width / 24); val stepY = maxOf(1, b.height / 48)
        var y = 0
        while (y < b.height) {
            var x = 0
            while (x < b.width) {
                if (b.getPixel(x, y) and 0xFFFFFF != 0) return false
                x += stepX
            }
            y += stepY
        }
        return true
    }

    private fun finish(s: Snap) {
        if (done) return
        done = true
        if (s is Snap.Ready) Snapshots.last = s.bitmap
        Snapshots.result.value = s
        release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Ends the screen share and lets go of the reader, if any; the service itself carries on. */
    private fun release() {
        synchronized(lock) {
            // From here the old frame thread's callbacks see they are no longer current.
            handler = null
            runCatching { held?.close() }
            held = null
            runCatching { display?.release() }
            display = null
            runCatching { reader?.close() }
            reader = null
        }
        // Forgotten before it stops, so its own stop callback knows it is no longer the one in use.
        val p = projection
        projection = null
        runCatching { p?.stop() }
        thread?.quitSafely()
        thread = null
    }

    companion object {
        private const val CHANNEL = "snap"
        private const val WAIT_CHANNEL = "snap_wait"
        private const val NOTE_ID = 7
        private const val SETTLE_MS = 450L
        private const val TIMEOUT_MS = 4000L
        private const val GRAB_DELAY_MS = 650L
        /** How long a waiting snapshot with nothing to tap gives the person before it is taken. */
        const val COUNTDOWN_MS = 6000L
        private const val WAIT_LIMIT_MS = 5 * 60_000L
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val EXTRA_WAIT = "wait"
        const val EXTRA_LOUD = "loud"
        const val ACTION_GRAB = "com.wasimaster.wmchroma.capture.GRAB"
        const val ACTION_CANCEL = "com.wasimaster.wmchroma.capture.CANCEL"

        /** The activity the notification opens to take the picture; set by the app. */
        @Volatile var grabIntent: Intent? = null

        /** Starts a snapshot. With [wait], the picture is taken when [grab] is called. */
        /** [loud] false keeps a waiting notification in the shade, for when a floating button is the cue to tap. */
        fun start(context: Context, code: Int, data: Intent, wait: Boolean = false, loud: Boolean = true) {
            Snapshots.result.value = null
            val i = Intent(context, ScreenSnapService::class.java).putExtra(EXTRA_CODE, code).putExtra(EXTRA_DATA, data).putExtra(EXTRA_WAIT, wait).putExtra(EXTRA_LOUD, loud)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
        }

        /** Takes the picture a waiting snapshot is holding for. */
        fun grab(context: Context) {
            context.startService(Intent(context, ScreenSnapService::class.java).setAction(ACTION_GRAB))
        }
    }
}
