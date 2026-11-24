package com.wasimaster.wmchroma.shell

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Android's secure settings, read and written the way this phone allows: straight through the
 * settings provider once WM Chroma holds WRITE_SECURE_SETTINGS (granted once through Shizuku,
 * root or adb, it outlives them), otherwise as the shell user with `settings`.
 */
object SecureSettings {

    /** WM Chroma may write secure settings itself, with no shell at all. */
    fun direct(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Whether [put] can work right now. */
    fun writable(context: Context): Boolean = direct(context) || ShellAccess.available

    /**
     * The value of [key], or null when it is not set or cannot be read. Hidden settings are
     * closed to apps on Android 12 and later, so the shell reads those.
     */
    suspend fun get(context: Context, key: String): String? {
        runCatching { Settings.Secure.getString(context.contentResolver, key) }.getOrNull()?.let { return it }
        val r = ShellAccess.exec(context, "settings get secure ${ShellAccess.quote(key)}") ?: return null
        return r.output.trim().takeIf { r.ok && it.isNotEmpty() && it != "null" }
    }

    /** Sets [key] to [value], or removes it when [value] is null. True when it took. */
    suspend fun put(context: Context, key: String, value: String?): Boolean {
        if (direct(context)) {
            val done = runCatching { Settings.Secure.putString(context.contentResolver, key, value) }.getOrDefault(false)
            if (done) return true
        }
        val cmd = if (value == null) "settings delete secure ${ShellAccess.quote(key)}"
        else "settings put secure ${ShellAccess.quote(key)} ${ShellAccess.quote(value)}"
        return ShellAccess.exec(context, cmd)?.ok == true
    }
}
