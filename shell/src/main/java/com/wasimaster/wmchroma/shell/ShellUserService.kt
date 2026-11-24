package com.wasimaster.wmchroma.shell

import android.os.ParcelFileDescriptor
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * The process Shizuku starts from this APK as the shell user (uid 2000), or as root under Sui
 * or a root-started Shizuku. It runs the commands [ShellAccess] sends and nothing else; it never
 * touches WM Chroma's own data.
 *
 * Shizuku calls the no-argument constructor by reflection, so it must stay (and R8 must keep it;
 * see the app's proguard rules).
 */
class ShellUserService : IShellService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(command: String): String = runCommand(listOf("sh", "-c", command))

    override fun execStream(command: String): ParcelFileDescriptor? = runCatching {
        val (read, write) = ParcelFileDescriptor.createPipe()
        val process = ProcessBuilder(listOf("sh", "-c", command)).redirectError(ProcessBuilder.Redirect.to(File("/dev/null"))).start()
        Thread {
            runCatching {
                ParcelFileDescriptor.AutoCloseOutputStream(write).use { out -> process.inputStream.use { it.copyTo(out) } }
            }
            if (!process.waitFor(TIMEOUT_S, TimeUnit.SECONDS)) process.destroy()
        }.start()
        read
    }.getOrNull()

    companion object {
        private const val TIMEOUT_S = 10L
        private const val MAX_OUTPUT = 64 * 1024

        /** Runs [argv], returning "exit code\noutput" like [IShellService.exec]. */
        fun runCommand(argv: List<String>): String {
            val process = ProcessBuilder(argv).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = Thread {
                runCatching {
                    process.inputStream.bufferedReader().use { r ->
                        val buffer = CharArray(4096)
                        while (true) {
                            val n = r.read(buffer)
                            if (n < 0) break
                            if (output.length < MAX_OUTPUT) output.append(buffer, 0, minOf(n, MAX_OUTPUT - output.length))
                        }
                    }
                }
            }.apply { start() }
            val finished = process.waitFor(TIMEOUT_S, TimeUnit.SECONDS)
            if (!finished) process.destroy()
            reader.join(1_000)
            val code = if (finished) process.exitValue() else -1
            return "$code\n$output"
        }
    }
}
