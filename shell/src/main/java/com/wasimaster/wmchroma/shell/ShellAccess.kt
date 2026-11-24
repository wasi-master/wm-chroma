package com.wasimaster.wmchroma.shell

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import rikka.sui.Sui
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/** One shell command's result: [code] is the exit status, -1 on timeout. */
data class ShellResult(val code: Int, val output: String) {
    val ok: Boolean get() = code == 0
}

/** Which identity commands run under right now. */
enum class ShellKind { NONE, SHIZUKU, ROOT }

/** Where Shizuku stands, for the settings page. */
enum class ShizukuState {
    /** Not installed (and no Sui). */
    MISSING,

    /** Installed but its service is not running: it needs starting from its own app. */
    STOPPED,

    /** Running; WM Chroma has not been allowed yet. */
    ASK,

    /** Running and WM Chroma is allowed. */
    READY,
}

/**
 * Commands as the shell user, for what no ordinary app may do: `screencap`, `appops`, `pm grant`
 * and secure settings.
 *
 * Two doors, both opt-in:
 *
 *  * **Shizuku** (or Sui): the person installs and starts it, then allows WM Chroma on its
 *    prompt. Commands go through [ShellUserService], which Shizuku starts from this APK.
 *  * **Root**: only once the person turns **Use root** on ([rootAllowed]); `su` is never touched
 *    before, so a root manager never prompts unasked.
 *
 * Shizuku wins when both are there: it needs no prompt per command.
 */
object ShellAccess {

    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE = 0x5e11
    private const val BIND_TIMEOUT_MS = 5_000L
    private const val ROOT_TIMEOUT_MS = 10_000L

    /** Read on every command: may commands go through `su`? Set by the app from its settings. */
    @Volatile
    var rootAllowed: () -> Boolean = { false }

    private val _granted = MutableStateFlow(false)

    /** Shizuku is running and has allowed this app; re-checked on every [refresh]. */
    val shizukuGranted: StateFlow<Boolean> = _granted.asStateFlow()

    private val _running = MutableStateFlow(false)

    /** Shizuku's binder is alive. */
    val shizukuRunning: StateFlow<Boolean> = _running.asStateFlow()

    private val service = MutableStateFlow<IShellService?>(null)
    private val bindLock = Mutex()
    private var listening = false
    private var suChecked = false

    /** What [requestShizuku] could do. */
    enum class Request {
        /** Shizuku's prompt is up, or the grant was already there. */
        ASKED,

        /** Shizuku is not running or too old to ask. */
        UNAVAILABLE,

        /** Denied with "don't ask again": only Shizuku's own app list can allow it now. */
        DENIED_FOR_GOOD,
    }

    /**
     * Starts listening for Shizuku's binder. Cheap and idempotent; call from the Application.
     * Sui (the Magisk/KernelSU module) hands its binder only to an app that calls `Sui.init`
     * with its own package, so that is asked too.
     */
    fun init(context: Context) {
        if (!suChecked) {
            suChecked = true
            runCatching { Sui.init(context.packageName) }
        }
        if (listening) return
        listening = true
        runCatching {
            Shizuku.addBinderReceivedListenerSticky { refresh() }
            Shizuku.addBinderDeadListener {
                service.value = null
                refresh()
            }
            Shizuku.addRequestPermissionResultListener { code, _ -> if (code == REQUEST_CODE) refresh() }
        }
    }

    fun refresh() {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        _running.value = running
        _granted.value = running && runCatching {
            !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun shizukuInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) }.isSuccess

    fun shizukuState(context: Context): ShizukuState = when {
        _granted.value -> ShizukuState.READY
        _running.value -> ShizukuState.ASK
        shizukuInstalled(context) -> ShizukuState.STOPPED
        else -> ShizukuState.MISSING
    }

    /** Opens Shizuku's own app, where its service is started. */
    fun openShizuku(context: Context): Boolean = runCatching {
        val i = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        context.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    /** Opens Shizuku's prompt; [shizukuGranted] flips when the person answers. */
    fun requestShizuku(): Request = runCatching {
        refresh()
        if (!_running.value || Shizuku.isPreV11()) return Request.UNAVAILABLE
        when {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> refresh()
            Shizuku.shouldShowRequestPermissionRationale() -> return Request.DENIED_FOR_GOOD
            else -> Shizuku.requestPermission(REQUEST_CODE)
        }
        Request.ASKED
    }.getOrDefault(Request.UNAVAILABLE)

    /**
     * Whether an `su` binary is on the usual paths. Says nothing about whether it will grant.
     * Looked up on every read: KernelSU and APatch show `su` only to apps already allowed root.
     */
    val suPresent: Boolean
        get() = SU_PATHS.any { File(it).exists() } ||
            System.getenv("PATH").orEmpty().split(':').any { it.isNotEmpty() && File(it, "su").exists() }

    private val SU_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/debug_ramdisk/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
    )

    /** Which door a command would take now, without starting anything. */
    fun kind(): ShellKind = when {
        _granted.value -> ShellKind.SHIZUKU
        rootAllowed() && suPresent -> ShellKind.ROOT
        else -> ShellKind.NONE
    }

    val available: Boolean get() = kind() != ShellKind.NONE

    private val rootBackup: Boolean get() = rootAllowed() && suPresent

    /**
     * Runs [command] as the shell (or root); null when no door is open or it failed to start.
     * When Shizuku says yes but its user service never binds, and Use root is on, `su` stands in.
     */
    suspend fun exec(context: Context, command: String): ShellResult? = withContext(Dispatchers.IO) {
        when (kind()) {
            ShellKind.SHIZUKU -> runCatching { parse(userService(context)?.exec(command)) }.getOrNull()
                ?: if (rootBackup) execRoot(command) else null
            ShellKind.ROOT -> execRoot(command)
            ShellKind.NONE -> null
        }
    }

    private suspend fun execRoot(command: String): ShellResult? = withTimeoutOrNull(ROOT_TIMEOUT_MS) {
        runCatching { parse(ShellUserService.runCommand(listOf("su", "-c", command))) }.getOrNull()
    }

    /**
     * Runs [command] and reads its whole stdout as bytes, for binary output (`screencap`). Null
     * when no door is open, it failed, or the output passed [maxBytes].
     */
    suspend fun execBytes(context: Context, command: String, maxBytes: Int = 96 * 1024 * 1024): ByteArray? =
        withContext(Dispatchers.IO) {
            when (kind()) {
                ShellKind.SHIZUKU -> withTimeoutOrNull(ROOT_TIMEOUT_MS) {
                    runCatching {
                        userService(context)?.execStream(command)?.let { pfd ->
                            ParcelFileDescriptor.AutoCloseInputStream(pfd).use { readCapped(it, maxBytes) }
                        }
                    }.getOrNull()
                } ?: if (rootBackup && service.value == null) execRootBytes(command, maxBytes) else null
                ShellKind.ROOT -> execRootBytes(command, maxBytes)
                ShellKind.NONE -> null
            }
        }

    private suspend fun execRootBytes(command: String, maxBytes: Int): ByteArray? = withTimeoutOrNull(ROOT_TIMEOUT_MS) {
        runCatching {
            val process = ProcessBuilder(listOf("su", "-c", command))
                .redirectError(ProcessBuilder.Redirect.to(File("/dev/null"))).start()
            try {
                process.inputStream.use { readCapped(it, maxBytes) }
            } finally {
                process.destroy()
            }
        }.getOrNull()
    }

    private fun readCapped(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream(16 * 1024 * 1024)
        val buffer = ByteArray(256 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > maxBytes) return null
        }
        return out.toByteArray().takeIf { it.isNotEmpty() }
    }

    private fun parse(raw: String?): ShellResult? {
        raw ?: return null
        val newline = raw.indexOf('\n')
        val code = raw.substring(0, if (newline < 0) raw.length else newline).trim().toIntOrNull() ?: -1
        return ShellResult(code, if (newline < 0) "" else raw.substring(newline + 1))
    }

    /** Quotes [s] for `sh -c`, so a value with spaces or quotes arrives as one argument. */
    fun quote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    private suspend fun userService(context: Context): IShellService? {
        service.value?.takeIf { it.asBinder().isBinderAlive }?.let { return it }
        if (!_granted.value) return null
        return bindLock.withLock {
            service.value?.takeIf { it.asBinder().isBinderAlive }?.let { return@withLock it }
            val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellUserService::class.java.name))
                .daemon(false)
                .processNameSuffix("shell")
                .tag("chroma-shell")
                .version(SERVICE_VERSION)
            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName, binder: IBinder?) {
                    if (binder != null && binder.pingBinder()) service.value = IShellService.Stub.asInterface(binder)
                }

                override fun onServiceDisconnected(name: ComponentName) {
                    service.value = null
                }
            }
            withContext(Dispatchers.Main) { runCatching { Shizuku.bindUserService(args, connection) } }
            withTimeoutOrNull(BIND_TIMEOUT_MS) { service.filterNotNull().first() }
        }
    }

    /** Bump when [IShellService] changes, so Shizuku replaces a running old copy. */
    private const val SERVICE_VERSION = 1
}
