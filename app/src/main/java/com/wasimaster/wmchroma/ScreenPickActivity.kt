package com.wasimaster.wmchroma

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.wasimaster.wmchroma.bridge.ChromaWire
import com.wasimaster.wmchroma.bridge.KeyboardPicks
import com.wasimaster.wmchroma.bridge.SuiteTrust
import com.wasimaster.wmchroma.capture.ScreenSnapService
import com.wasimaster.wmchroma.capture.Snap
import com.wasimaster.wmchroma.capture.Snapshots
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.shell.ScreenCap
import com.wasimaster.wmchroma.shell.ShellAccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Picks a colour from whatever is on screen. Invisible: it sits over the app the person is
 * using while Android asks for consent and the picture is taken.
 *
 * - From the Quick Settings tile on Android 17 and later, it opens the system eyedropper.
 * - From the tile below that, it takes one MediaProjection snapshot of the screen underneath.
 * - From inside the app ([EXTRA_DELAY]), the snapshot waits: the person goes to what they want
 *   to pick from and takes the picture from the notification.
 * - For the live loupe ([EXTRA_LIVE]), it first makes sure WM Chroma may draw over other apps,
 *   then asks for the whole screen and starts the loupe.
 *
 * With Shizuku or root (and "Screen pictures without the prompt" on), the snapshot is taken with
 * `screencap` instead: no consent dialog and no screen-share chip. If that fails it falls back
 * to MediaProjection, so the shell can only make picking quicker, never break it.
 */
class ScreenPickActivity : ComponentActivity() {
    private val consent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK || r.data == null) { finish(); return@registerForActivityResult }
        if (intent.getBooleanExtra(EXTRA_LIVE, false)) {
            com.wasimaster.wmchroma.loupe.LiveLoupeService.start(this, r.resultCode, r.data!!)
            // The loupe appears over the home screen: say so, or a screen reader user lands there with no idea it is on.
            Toast.makeText(this, R.string.loupe_started, Toast.LENGTH_LONG).show()
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return@registerForActivityResult
        }
        val wait = intent.getBooleanExtra(EXTRA_DELAY, false)
        val grab = Intent(this, ScreenPickActivity::class.java).setAction(ACTION_TAKE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ScreenSnapService.grabIntent = grab
        // With the button as the cue, the notification Android needs during a screen share stays quiet.
        val button = trigger == "button" && ScreenBubble.allowed(this)
        ScreenSnapService.start(this, r.resultCode, r.data!!, wait, loud = !button)
        if (wait) {
            // The service's notification stays (Android shows one for any screen share); the
            // button floats beside it when chosen.
            if (button) ScreenBubble.show(this, grab) { ctx ->
                runCatching { ctx.startService(Intent(ctx, ScreenSnapService::class.java).setAction(ScreenSnapService.ACTION_CANCEL)) }
            } else if (!canNotify()) sayCountdown()
            // Step aside so the person can open what they want to pick from.
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        } else {
            awaitSnapshot()
        }
    }

    private val eyedropper = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val c = if (r.resultCode == Activity.RESULT_OK) colourFrom(r.data) else null
        if (c != null && KeyboardPicks.done(this, c)) {
            // WM Keyboard asked: the colour waits for it, and the app being typed in comes back.
            Wiring.store(this).let { store -> Wiring.io.launch { runCatching { store.addHistory(c, Source.SCREEN, "", 0L, Wiring.prefs(this@ScreenPickActivity)[S.historyLimit]) } } }
            finish()
        } else if (c != null) {
            // When a Lab tool asked for this colour it goes there (via the edit link below), not to Pick.
            if (com.wasimaster.wmchroma.ui.lastHost?.collecting == null) Wiring.session(this).commit(c)
            Wiring.store(this).let { store -> Wiring.io.launch { runCatching { store.addHistory(c, Source.SCREEN, "", 0L, Wiring.prefs(this@ScreenPickActivity)[S.historyLimit]) } } }
            open(MainActivity.EXTRA_EDIT, com.wasimaster.wmchroma.data.ColourText.encode(c))
        } else {
            finish()
        }
    }

    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { askConsent() }

    /** What this screen has already explained, so each explanation shows once. */
    private val told by lazy { getSharedPreferences("disclosure", MODE_PRIVATE) }

    /**
     * Says why Android is about to ask for something, before it asks: nobody expects a colour
     * picker to want notifications or screen sharing. [key] marks it explained once Continue is tapped.
     */
    private fun explain(key: String, title: Int, body: Int, onGo: () -> Unit, onNo: () -> Unit) {
        var went = false
        step = "route"
        dialog = android.app.AlertDialog.Builder(this, dialogStyle())
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton(R.string.disclose_continue) { _, _ -> went = true; told.edit().putBoolean(key, true).apply(); onGo() }
            .setNegativeButton(R.string.disclose_not_now) { _, _ -> }
            .setOnDismissListener { if (!went) onNo() }
            .show()
    }

    /**
     * How a pick that waits for the person is taken: from a floating button or a notification,
     * or "ask" for the question each time. Read once per pick from Settings and never written
     * back: the answer to the question, or a refusal to draw over other apps (which falls back
     * to the notification), holds for this pick only.
     */
    private var trigger = "notification"

    /**
     * Where the pick is, kept across recreation (the phone turned, say): "route" while a question
     * is showing, "wait" while another screen answers, "snapshot" or "shell" while a picture is
     * taken. Null when there is nothing to come back to.
     */
    private var step: String? = null

    /** The explanation showing, if any, put away when this screen goes so its window does not leak. */
    private var dialog: android.app.AlertDialog? = null

    /** Back from the page that lets apps draw over others, for the floating button. */
    private val overlayForButton = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!ScreenBubble.allowed(this)) {
            Toast.makeText(this, R.string.bubble_no_overlay, Toast.LENGTH_LONG).show()
            trigger = "notification"
        }
        route()
    }

    /** Back from the system page that lets apps draw over others: go on only if it was allowed. */
    private val overlay = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (android.provider.Settings.canDrawOverlays(this)) askConsent()
        else { Toast.makeText(this, R.string.loupe_need_overlay, Toast.LENGTH_LONG).show(); finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Any app can start this screen, with extras of its own making. Ones that cannot be read
        // (a bad Parcelable throws on every read up to Android 12) are dropped, so later reads are safe.
        if (runCatching { intent.extras?.size() }.isFailure) intent.replaceExtras(null as Bundle?)
        if (savedInstanceState != null) {
            // Recreated: go on from where the pick was, or close, rather than sit unseen over the
            // screen catching touches. A screen asked for an answer gives it to this new instance.
            trigger = savedInstanceState.getString("trigger") ?: trigger
            when (savedInstanceState.getString("step")) {
                "route" -> route()
                "wait" -> step = "wait"
                "snapshot" -> awaitSnapshot()
                "shell" -> shellSnap(SHADE_SETTLE_MS)
                else -> finish()
            }
            return
        }
        // WM Keyboard opens the pick with a token; any other start is the person's own pick. A
        // token from anything else is ignored, or any app could send the person's pick to a wait
        // the keyboard never started.
        val token = intent.getStringExtra(ChromaWire.EXTRA_TOKEN)?.takeIf { it.isNotBlank() && fromKeyboard() }
        when {
            token != null -> KeyboardPicks.begin(this, token)
            intent.action != ACTION_TAKE && intent.action != ACTION_SHELL_TAKE -> KeyboardPicks.cancel(this)
        }
        trigger = Wiring.prefs(this)[S.screenTrigger]
        route()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("trigger", trigger)
        outState.putString("step", step)
    }

    override fun onDestroy() {
        // Put away without its dismiss action: that answers "Not now", which this screen going is not.
        dialog?.setOnDismissListener(null)
        dialog?.dismiss()
        dialog = null
        super.onDestroy()
    }

    /**
     * Whether the signed WM Keyboard opened this pick. The referrer extras are the caller's own
     * word, so they go first; the referrer left is the package Android saw start this screen.
     */
    private fun fromKeyboard(): Boolean {
        intent.removeExtra(Intent.EXTRA_REFERRER)
        intent.removeExtra(Intent.EXTRA_REFERRER_NAME)
        val from = referrer?.takeIf { it.scheme == "android-app" }?.host ?: return false
        return from == ChromaWire.KEYBOARD_PACKAGE && SuiteTrust.trusted(this, from) == true
    }

    /** Each start, and each answer to a question on the way, comes back here for the next step. */
    private fun route() {
        val delayed = intent.getBooleanExtra(EXTRA_DELAY, false)
        when {
            intent.getBooleanExtra(EXTRA_LIVE, false) && !android.provider.Settings.canDrawOverlays(this) ->
                explain("overlay", R.string.disclose_overlay_title, R.string.disclose_overlay_body, onGo = {
                    step = "wait"
                    runCatching { overlay.launch(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName"))) }.onFailure { finish() }
                }, onNo = { finish() })
            intent.getBooleanExtra(EXTRA_LIVE, false) -> askConsent()
            intent.action == ACTION_TAKE -> {
                ScreenBubble.hide()
                ScreenSnapService.grab(this)
                awaitSnapshot()
            }
            // From the shell's own "Take picture" notification: the shade is still closing.
            intent.action == ACTION_SHELL_TAKE -> {
                ScreenBubble.hide()
                shellSnap(NOTIFICATION_SETTLE_MS)
            }
            !delayed && Build.VERSION.SDK_INT >= 37 && canEyedrop() ->
                runCatching { step = "wait"; eyedropper.launch(Intent(ACTION_EYE_DROPPER)) }.onFailure { askConsent() }
            // Unless Settings has a way for every time, each pick that waits asks how to take it.
            delayed && trigger == "ask" -> askTrigger()
            delayed && trigger == "button" && !ScreenBubble.allowed(this) ->
                explain("bubble", R.string.disclose_overlay_title, R.string.disclose_bubble_body, onGo = {
                    step = "wait"
                    runCatching { overlayForButton.launch(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName"))) }
                        .onFailure { trigger = "notification"; route() }
                }, onNo = { trigger = "notification"; route() })
            // Asked once: after that, without notifications, the picture is taken after a countdown.
            delayed && trigger != "button" && Build.VERSION.SDK_INT >= 33 && !told.getBoolean("notify_asked", false) &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                explain("notify_asked", R.string.disclose_notify_title, R.string.disclose_notify_body, onGo = {
                    step = "wait"
                    notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }, onNo = { told.edit().putBoolean("notify_asked", true).apply(); askConsent() })
            else -> askConsent()
        }
    }

    private fun canEyedrop() = Intent(ACTION_EYE_DROPPER).resolveActivity(packageManager) != null

    /**
     * Asks how this pick should be taken, each way drawn so it is seen: a button floating over
     * the other app, a notification, or the Quick Settings tile, which takes the picture at once
     * from anywhere. The answer is for this pick only; a way for every time is set in Settings.
     */
    private fun askTrigger() {
        val p = Wiring.prefs(this)
        val seed = Wiring.session(this).colour.toArgb()
        step = "route"
        setContent {
            com.wasimaster.wmchroma.ui.kit.ChromaTheme(com.wasimaster.wmchroma.settings.Looks.look(p, seed), applyToWindow = false) {
                com.wasimaster.wmchroma.ui.capture.TriggerChooser(
                    onPick = { way ->
                        setContent {}
                        if (way == com.wasimaster.wmchroma.ui.capture.Trigger.TILE) addTile()
                        else { trigger = way.id; route() }
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }

    /**
     * Offers the Pick tile for Quick Settings, then steps aside for the person to use it from
     * the app they want. Before Android 13 an app cannot offer it, so it says how to add it.
     * Not added, the question comes back for another way.
     */
    private fun addTile() {
        val sbm = if (Build.VERSION.SDK_INT >= 33) getSystemService(android.app.StatusBarManager::class.java) else null
        // Android's own question answers this instance only; recreated meanwhile, the pick closes.
        step = null
        fun aside(how: Int) {
            Toast.makeText(this, how, Toast.LENGTH_LONG).show()
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        }
        if (Build.VERSION.SDK_INT < 33 || sbm == null) { aside(R.string.trigger_tile_how_manual); return }
        sbm.requestAddTileService(
            android.content.ComponentName(this, com.wasimaster.wmchroma.tiles.PickTileService::class.java),
            getString(R.string.tile_pick),
            android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_tile_pick),
            mainExecutor,
        ) { result ->
            if (isDestroyed) return@requestAddTileService
            if (result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED || result == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                com.wasimaster.wmchroma.tiles.PickTileState.set(this, true)
                aside(R.string.trigger_tile_how)
            } else {
                route()
            }
        }
    }

    private fun dialogStyle(): Int {
        val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        return if (night) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
    }

    /** Snapshots through the shell when it can, else through Android's screen-share consent. */
    private fun askConsent() {
        if (!intent.getBooleanExtra(EXTRA_LIVE, false) && Wiring.prefs(this)[S.shellScreen] && ShellAccess.available) {
            if (!intent.getBooleanExtra(EXTRA_DELAY, false)) { shellSnap(SHADE_SETTLE_MS); return }
            waitForShellTake()
            return
        }
        projectionConsent()
    }

    private fun projectionConsent() {
        if (!told.getBoolean("projection", false)) {
            explain("projection", R.string.disclose_share_title, R.string.disclose_share_body, onGo = { projectionConsent() }, onNo = { finish() })
            return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        // The loupe maps screen positions to the mirrored picture, so it needs the whole screen,
        // not the single app Android 14 also offers.
        val ask = if (intent.getBooleanExtra(EXTRA_LIVE, false) && Build.VERSION.SDK_INT >= 34) {
            mpm.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay())
        } else mpm.createScreenCaptureIntent()
        step = "wait"
        runCatching { consent.launch(ask) }.onFailure { finish() }
    }

    /** Takes the screen as it is after [wait] ms (for the shade or this window to get out of the way). */
    private fun shellSnap(wait: Long) {
        step = "shell"
        lifecycleScope.launch {
            delay(wait)
            val b = ScreenCap.take(applicationContext)
            when {
                // Shizuku died or root was refused: the ordinary way still works.
                b == null -> projectionConsent()
                ScreenCap.blank(b) -> { Toast.makeText(this@ScreenPickActivity, R.string.snap_secure, Toast.LENGTH_LONG).show(); finish() }
                else -> {
                    Snapshots.last = b
                    open(MainActivity.EXTRA_GO, "capture/snapshot")
                }
            }
        }
    }

    /**
     * From inside the app: step aside so the person can open what they want, and take the
     * picture when they tap the notification. Without notifications, after a countdown.
     */
    private fun waitForShellTake() {
        val take = Intent(this, ScreenPickActivity::class.java).setAction(ACTION_SHELL_TAKE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Nothing to stop on a hold: no screen share is running while the shell waits.
        if (trigger == "button" && ScreenBubble.show(this, take) { }) {
            // The button is the cue; no notification beside it.
        } else if (canNotify()) {
            val nm = getSystemService(android.app.NotificationManager::class.java)
            nm.createNotificationChannel(android.app.NotificationChannel(SHELL_CHANNEL, getString(R.string.shell_snap_channel), android.app.NotificationManager.IMPORTANCE_HIGH))
            val pi = android.app.PendingIntent.getActivity(this, 3, take, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
            val note = android.app.Notification.Builder(this, SHELL_CHANNEL)
                .setSmallIcon(R.drawable.ic_tile_pick)
                .setContentTitle(getString(R.string.shell_snap_title))
                .setContentText(getString(R.string.shell_snap_text))
                .setContentIntent(pi)
                .setCategory(android.app.Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setTimeoutAfter(WAIT_LIMIT_MS)
                .build()
            nm.notify(SHELL_NOTE_ID, note)
        } else {
            val app = applicationContext
            sayCountdown()
            Wiring.io.launch {
                delay(ScreenSnapService.COUNTDOWN_MS)
                val b = ScreenCap.take(app)?.takeUnless { ScreenCap.blank(it) }
                if (b != null) {
                    // The app opens it when it is next shown; see ChromaApp.
                    Snapshots.last = b
                    Snapshots.result.value = Snap.Ready(b)
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    Toast.makeText(app, if (b != null) R.string.snap_taken else R.string.snap_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun canNotify() = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * Says when the picture will be taken and what to do after. Without notifications this is the
     * only cue, and it has to come before this screen steps aside: Android drops the toasts of an
     * app that is in the background with its notifications off.
     */
    private fun sayCountdown() {
        val seconds = (ScreenSnapService.COUNTDOWN_MS / 1000).toInt()
        Toast.makeText(this, resources.getQuantityString(R.plurals.snap_countdown, seconds, seconds), Toast.LENGTH_LONG).show()
    }

    private fun awaitSnapshot() {
        step = "snapshot"
        lifecycleScope.launch {
            val s = Snapshots.result.filterNotNull().first()
            Snapshots.result.value = null
            when (s) {
                is Snap.Ready -> open(MainActivity.EXTRA_GO, "capture/snapshot")
                Snap.Secure -> { Toast.makeText(this@ScreenPickActivity, R.string.snap_secure, Toast.LENGTH_LONG).show(); finish() }
                Snap.Failed -> { Toast.makeText(this@ScreenPickActivity, R.string.snap_failed, Toast.LENGTH_LONG).show(); finish() }
            }
        }
    }

    private fun open(extra: String, value: String) {
        startActivity(Intent(this, MainActivity::class.java).putExtra(extra, value).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }

    /** The eyedropper's answer, which may come as an ARGB int, a packed colour long or a Color. */
    private fun colourFrom(data: Intent?): Colour? {
        val v: Any? = runCatching { data?.extras?.let { @Suppress("DEPRECATION") it.get(EXTRA_COLOUR) } }.getOrNull()
        return when (v) {
            is Int -> Colour.fromArgb(v)
            is Long -> runCatching {
                val c = Color.valueOf(v).convert(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.DISPLAY_P3))
                Colour(Space.DISPLAY_P3, c.red().toDouble(), c.green().toDouble(), c.blue().toDouble(), c.alpha().toDouble())
            }.getOrNull()
            is Parcelable -> (v as? Color)?.let { c ->
                val p = c.convert(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.DISPLAY_P3))
                Colour(Space.DISPLAY_P3, p.red().toDouble(), p.green().toDouble(), p.blue().toDouble(), p.alpha().toDouble())
            }
            else -> null
        }
    }

    companion object {
        const val EXTRA_DELAY = "com.wasimaster.wmchroma.DELAY"
        const val EXTRA_LIVE = "com.wasimaster.wmchroma.LIVE"
        const val ACTION_TAKE = "com.wasimaster.wmchroma.TAKE"
        const val ACTION_SHELL_TAKE = "com.wasimaster.wmchroma.SHELL_TAKE"
        private const val SHELL_CHANNEL = "shell_snap"
        /** Apart from the snapshot's (7), the loupe's (8) and the filter's (21). */
        private const val SHELL_NOTE_ID = 9
        /** Quick Settings closing after a tile tap. */
        private const val SHADE_SETTLE_MS = 450L
        /** The notification shade closing after the notification is tapped. */
        private const val NOTIFICATION_SETTLE_MS = 700L
        private const val WAIT_LIMIT_MS = 5 * 60_000L
        // Android 17's system eyedropper, named by value so the app builds against any SDK.
        private const val ACTION_EYE_DROPPER = "android.intent.action.OPEN_EYE_DROPPER"
        private const val EXTRA_COLOUR = "android.intent.extra.COLOR"
    }
}
