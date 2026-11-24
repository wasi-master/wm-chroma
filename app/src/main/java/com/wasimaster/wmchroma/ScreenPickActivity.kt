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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.wasimaster.wmchroma.capture.ScreenSnapService
import com.wasimaster.wmchroma.capture.Snap
import com.wasimaster.wmchroma.capture.Snapshots
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.settings.S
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
 */
class ScreenPickActivity : ComponentActivity() {
    private val consent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK || r.data == null) { finish(); return@registerForActivityResult }
        if (intent.getBooleanExtra(EXTRA_LIVE, false)) {
            com.wasimaster.wmchroma.loupe.LiveLoupeService.start(this, r.resultCode, r.data!!)
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return@registerForActivityResult
        }
        val wait = intent.getBooleanExtra(EXTRA_DELAY, false)
        ScreenSnapService.grabIntent = Intent(this, ScreenPickActivity::class.java).setAction(ACTION_TAKE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ScreenSnapService.start(this, r.resultCode, r.data!!, wait)
        if (wait) {
            // Step aside so the person can open what they want to pick from.
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        } else {
            awaitSnapshot()
        }
    }

    private val eyedropper = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val c = if (r.resultCode == Activity.RESULT_OK) colourFrom(r.data) else null
        if (c != null) {
            // When a Lab tool asked for this colour it goes there (via the edit link below), not to Pick.
            if (com.wasimaster.wmchroma.ui.lastHost?.collecting == null) Wiring.session(this).commit(c)
            Wiring.store(this).let { store -> Wiring.io.launch { runCatching { store.addHistory(c, Source.SCREEN, "", 0L, Wiring.prefs(this@ScreenPickActivity)[S.historyLimit]) } } }
            open(MainActivity.EXTRA_EDIT, Formats.Oklch.write(c))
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
        val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val style = if (night) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
        var went = false
        android.app.AlertDialog.Builder(this, style)
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton(R.string.disclose_continue) { _, _ -> went = true; told.edit().putBoolean(key, true).apply(); onGo() }
            .setNegativeButton(R.string.disclose_not_now) { _, _ -> }
            .setOnDismissListener { if (!went) onNo() }
            .show()
    }

    /** Back from the system page that lets apps draw over others: go on only if it was allowed. */
    private val overlay = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (android.provider.Settings.canDrawOverlays(this)) askConsent()
        else { Toast.makeText(this, R.string.loupe_need_overlay, Toast.LENGTH_LONG).show(); finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        when {
            intent.getBooleanExtra(EXTRA_LIVE, false) && !android.provider.Settings.canDrawOverlays(this) ->
                explain("overlay", R.string.disclose_overlay_title, R.string.disclose_overlay_body, onGo = {
                    runCatching { overlay.launch(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName"))) }.onFailure { finish() }
                }, onNo = { finish() })
            intent.getBooleanExtra(EXTRA_LIVE, false) -> askConsent()
            intent.action == ACTION_TAKE -> {
                ScreenSnapService.grab(this)
                awaitSnapshot()
            }
            !intent.getBooleanExtra(EXTRA_DELAY, false) && Build.VERSION.SDK_INT >= 37 && canEyedrop() ->
                runCatching { eyedropper.launch(Intent(ACTION_EYE_DROPPER)) }.onFailure { askConsent() }
            // Asked once: after that, without notifications, the picture is taken after a countdown.
            intent.getBooleanExtra(EXTRA_DELAY, false) && Build.VERSION.SDK_INT >= 33 && !told.getBoolean("notify_asked", false) &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                explain("notify_asked", R.string.disclose_notify_title, R.string.disclose_notify_body, onGo = {
                    notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }, onNo = { told.edit().putBoolean("notify_asked", true).apply(); askConsent() })
            else -> askConsent()
        }
    }

    private fun canEyedrop() = Intent(ACTION_EYE_DROPPER).resolveActivity(packageManager) != null

    private fun askConsent() {
        if (!told.getBoolean("projection", false)) {
            explain("projection", R.string.disclose_share_title, R.string.disclose_share_body, onGo = { askConsent() }, onNo = { finish() })
            return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        // The loupe maps screen positions to the mirrored picture, so it needs the whole screen,
        // not the single app Android 14 also offers.
        val ask = if (intent.getBooleanExtra(EXTRA_LIVE, false) && Build.VERSION.SDK_INT >= 34) {
            mpm.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay())
        } else mpm.createScreenCaptureIntent()
        runCatching { consent.launch(ask) }.onFailure { finish() }
    }

    private fun awaitSnapshot() {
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
        val v: Any? = data?.extras?.let { @Suppress("DEPRECATION") it.get(EXTRA_COLOUR) }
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
        // Android 17's system eyedropper, named by value so the app builds against any SDK.
        private const val ACTION_EYE_DROPPER = "android.intent.action.OPEN_EYE_DROPPER"
        private const val EXTRA_COLOUR = "android.intent.extra.COLOR"
    }
}
