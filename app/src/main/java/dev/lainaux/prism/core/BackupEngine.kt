package dev.lainaux.prism.core

import java.io.File
import java.io.InputStream

enum class Compression(val id: String, val label: String, val detail: String) {
    NONE(ArchiveFormat.COMPRESSION_NONE, "None", "Fastest. The archive is the size of the partitions."),
    DEFLATE(ArchiveFormat.COMPRESSION_DEFLATE, "Deflate", "Smaller archives. Costs some CPU, never any data."),
    ;

    companion object {
        fun from(id: String): Compression = entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class BackupRequest(
    val partitions: List<Partition>,
    val compression: Compression,
    val password: String?,
    val profileTitle: String,
    val outputDir: File,
    val fileName: String,
    /** Wrap the image set in one file: tar.xz, or zip with AES-256 when a password is set. */
    val bundle: Boolean = false,
)

data class BackupProgress(
    val entryIndex: Int,
    val entryCount: Int,
    val entryName: String,
    val bytesDone: Long,
    val bytesTotal: Long,
    val bytesPerSecond: Long,
    val elapsedMs: Long,
) {
    val fraction: Float
        get() = if (bytesTotal <= 0L) 0f else (bytesDone.toDouble() / bytesTotal.toDouble()).toFloat().coerceIn(0f, 1f)

    val etaMs: Long
        get() = if (bytesPerSecond <= 0L) 0L else ((bytesTotal - bytesDone) / bytesPerSecond) * 1000L
}

class BackupEngine(private val appVersion: String) {

    fun run(
        request: BackupRequest,
        onProgress: (BackupProgress) -> Unit,
        isCancelled: () -> Boolean,
    ): BackupRecord {
        require(request.partitions.isNotEmpty()) { "No partitions selected" }
        val started = System.currentTimeMillis()
        val total = request.partitions.sumOf { it.sizeBytes }

        // Images go into a working folder first. Unbundled, that folder is the
        // output. Bundled, it is packed into one file and then removed, so a
        // bundle never costs twice the space.
        val workDir = if (request.bundle) {
            File(request.outputDir, ".work-${request.fileName}").apply {
                deleteRecursively()
                mkdirs()
            }
        } else {
            File(request.outputDir, request.fileName).apply { mkdirs() }
        }

        val (manifest, bytes) = try {
            ImageSetWriter.write(
                outputDir = workDir,
                partitions = request.partitions,
                profile = request.profileTitle,
                appVersion = appVersion,
                onProgress = onProgress,
                isCancelled = isCancelled,
            )
        } catch (t: Throwable) {
            if (request.bundle) workDir.deleteRecursively()
            throw t
        }

        val finished: File = if (request.bundle) {
            val files = workDir.listFiles()?.sortedBy { it.name } ?: emptyList()
            val target = if (request.password.isNullOrEmpty()) {
                File(request.outputDir, "${request.fileName}.tar.xz")
            } else {
                File(request.outputDir, "${request.fileName}.zip")
            }
            if (request.password.isNullOrEmpty()) {
                Bundles.writeTarXz(workDir, target, files)
            } else {
                Bundles.writeZipAes(workDir, target, files, request.password)
            }
            workDir.deleteRecursively()
            target
        } else {
            workDir
        }

        return BackupRecord(
            id = finished.name,
            fileName = finished.name,
            path = finished.absolutePath,
            createdAt = manifest.createdAt,
            sizeBytes = if (finished.isDirectory) {
                finished.listFiles()?.sumOf { it.length() } ?: 0L
            } else {
                finished.length()
            },
            rawBytes = bytes,
            entryCount = manifest.entries.size,
            compression = if (request.bundle) "xz" else ArchiveFormat.COMPRESSION_NONE,
            encrypted = request.bundle && !request.password.isNullOrEmpty(),
            profile = request.profileTitle,
            deviceModel = manifest.deviceModel,
            deviceCodename = manifest.deviceCodename,
            durationMs = System.currentTimeMillis() - started,
            verified = null,
        )
    }

    private fun openPartition(entry: ArchiveEntry): InputStream {
        val process = Root.stream("dd if=/dev/block/by-name/${entry.name} bs=1M 2>/dev/null")
        return ProcessInputStream(process)
    }
}

private class ProcessInputStream(private val process: Process) : InputStream() {
    private val input = process.inputStream

    override fun read(): Int = input.read()

    override fun read(b: ByteArray, off: Int, len: Int): Int = input.read(b, off, len)

    override fun close() {
        try {
            input.close()
        } catch (_: Throwable) {
        }
        try {
            process.destroy()
        } catch (_: Throwable) {
        }
    }
}
