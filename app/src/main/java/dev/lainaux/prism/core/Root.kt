package dev.lainaux.prism.core

import java.io.File
import java.util.concurrent.TimeUnit

data class ShellResult(val code: Int, val stdout: String, val stderr: String)

/**
 * What the app knows about root right now.
 *
 * [Missing] and [Denied] look the same to a user ("it does not work") but they
 * need opposite advice: one is "install a root manager", the other is "allow
 * Prism in the one you already have". [Unknown] means a manager is installed
 * and the app has not asked yet.
 */
enum class RootState {
    Unknown,
    Granted,
    Denied,
    Missing,
}

/**
 * Everything that needs a block device goes through `su`. The app never asks for
 * root itself: it hands a single command to the device's own su binary, so any
 * root manager (Magisk, KernelSU, APatch) works without special handling. The
 * request only happens when the user presses the button, never in a loop.
 */
object Root {

    /** Paths the common root managers install their binary at. */
    private val suPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/debug_ramdisk/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
        "/system/bin/magisk",
    )

    /** The su binary, if this device has one at all. */
    fun suBinary(): String? = suPaths.firstOrNull { path ->
        try {
            File(path).exists()
        } catch (_: Throwable) {
            false
        }
    }

    fun isAvailable(): Boolean = try {
        run("id -u", timeoutSeconds = 20L).stdout.trim() == "0"
    } catch (t: Throwable) {
        false
    }

    /**
     * Asks the device's root manager for a shell. When the app has no grant yet
     * this is what puts the manager's own prompt on screen.
     */
    fun probe(): RootState = when {
        suBinary() == null -> RootState.Missing
        isAvailable() -> RootState.Granted
        else -> RootState.Denied
    }

    fun run(command: String, timeoutSeconds: Long = 30L): ShellResult {
        val process = ProcessBuilder("su", "-c", command).redirectErrorStream(false).start()
        val errBuffer = StringBuilder()
        val errThread = Thread {
            try {
                process.errorStream.bufferedReader().forEachLine { errBuffer.append(it).append('\n') }
            } catch (_: Throwable) {
            }
        }
        errThread.isDaemon = true
        errThread.start()
        val out = try {
            process.inputStream.bufferedReader().readText()
        } catch (_: Throwable) {
            ""
        }
        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroy()
        }
        errThread.join(1000L)
        val code = if (finished) process.exitValue() else -1
        return ShellResult(code, out, errBuffer.toString())
    }

    /** A running root process that reads its stdin, for writing a device. */
    fun sink(command: String): Process =
        ProcessBuilder("su", "-c", command).redirectErrorStream(false).start()

    /** A running root process whose stdout is the raw byte stream of a block device. */
    fun stream(command: String): Process =
        ProcessBuilder("su", "-c", command).redirectErrorStream(false).start()
}
