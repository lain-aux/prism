package dev.lainaux.prism.core

import java.util.concurrent.TimeUnit

data class ShellResult(val code: Int, val stdout: String, val stderr: String)

/**
 * Everything that needs a block device goes through `su`. The app never asks for
 * root itself: it hands a single command to the device's own su binary, so any
 * root manager (Magisk, KernelSU, APatch) works without special handling.
 */
object Root {

    fun isAvailable(): Boolean = try {
        run("id -u").stdout.trim() == "0"
    } catch (t: Throwable) {
        false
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

    /** A running root process whose stdout is the raw byte stream of a block device. */
    fun stream(command: String): Process =
        ProcessBuilder("su", "-c", command).redirectErrorStream(false).start()
}
