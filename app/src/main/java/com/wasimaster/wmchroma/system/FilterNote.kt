package com.wasimaster.wmchroma.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.shell.PhoneFilter
import kotlinx.coroutines.launch

/**
 * The notification that stays while the colour-vision filter covers the whole phone, so it is
 * never mistaken for the phone's real colours and is one tap from off in any app. It is a plain
 * notification, not a service: it outlives WM Chroma's process, and its button starts the
 * process again to turn the filter off.
 */
object FilterNote {
    private const val CHANNEL = "phone_filter"
    private const val ID = 21

    fun label(context: Context, kind: String): String = context.getString(
        when (kind) {
            "protan" -> R.string.c_vision_protan
            "deutan" -> R.string.c_vision_deutan
            "tritan" -> R.string.c_vision_tritan
            "achroma" -> R.string.c_vision_achroma
            else -> R.string.c_vision_none
        },
    )

    /** Reads the phone's filter and shows or clears the notification to match. */
    suspend fun sync(context: Context) {
        val kind = PhoneFilter.current(context)
        if (kind == null) hide(context) else show(context, kind)
    }

    fun show(context: Context, kind: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.filter_channel), NotificationManager.IMPORTANCE_LOW))
        val off = PendingIntent.getBroadcast(context, 0, Intent(context, FilterOffReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 1, it.putExtra(com.wasimaster.wmchroma.MainActivity.EXTRA_GO, "lab/vision"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_pick)
            .setContentTitle(context.getString(R.string.filter_note_title, label(context, kind)))
            .setContentText(context.getString(R.string.filter_note_text))
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, context.getString(R.string.phone_filter_turn_off), off).build())
            .build()
        runCatching { nm.notify(ID, n) }
    }

    fun hide(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(ID)
    }
}

/** The notification's Turn off: works with WM Chroma closed. */
class FilterOffReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext
        val done = goAsync()
        Wiring.io.launch {
            try {
                PhoneFilter.off(app)
                FilterNote.sync(app)
            } finally {
                done.finish()
            }
        }
    }
}
