package com.wasimaster.wmchroma.shell

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process

/**
 * Standing permissions WM Chroma can give itself through the shell, each one a switch the person
 * flips on the System settings page and can flip back. Both outlive Shizuku: once given, they
 * hold after Shizuku stops or the phone restarts.
 */
object Grants {

    private const val OP_PROJECT_MEDIA = "android:project_media"

    /**
     * Screen sharing allowed for good: Android's screen-share prompt passes WM Chroma straight
     * through, so the live loupe and screen pictures start with no dialog.
     */
    fun projectionAllowed(context: Context): Boolean = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(OP_PROJECT_MEDIA, Process.myUid(), context.packageName)
        else @Suppress("DEPRECATION") ops.checkOpNoThrow(OP_PROJECT_MEDIA, Process.myUid(), context.packageName)
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    suspend fun setProjection(context: Context, allow: Boolean): Boolean {
        val mode = if (allow) "allow" else "default"
        val r = ShellAccess.exec(context, "appops set ${context.packageName} PROJECT_MEDIA $mode")
        return r?.ok == true && projectionAllowed(context) == allow
    }

    /** WRITE_SECURE_SETTINGS held: system colours and the phone's colour filter need no shell. */
    fun secureSettings(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    suspend fun setSecureSettings(context: Context, grant: Boolean): Boolean {
        val verb = if (grant) "grant" else "revoke"
        val r = ShellAccess.exec(context, "pm $verb ${context.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}")
        return r?.ok == true && secureSettings(context) == grant
    }

    /** Who commands run as, for the settings page's check: "uid=2000(shell) …" or "uid=0(root) …". */
    suspend fun whoAmI(context: Context): String? =
        ShellAccess.exec(context, "id")?.takeIf { it.ok }?.output?.trim()?.substringBefore(' ')
}
