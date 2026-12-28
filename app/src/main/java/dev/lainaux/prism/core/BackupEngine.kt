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
        val device = DeviceProbe.read()
        val provenance = ProvenanceReader.current(request.partitions)
        val total = request.partitions.sumOf { it.sizeBytes }
        val encrypted = !request.password.isNullOrEmpty()
        val header = ArchiveHeader(
            createdAt = System.currentTimeMillis(),
            appVersion = appVersion,
            profile = request.profileTitle,
            deviceManufacturer = device.manufacturer,
            deviceModel = device.model,
            deviceCodename = device.codename,
            androidRelease = device.androidRelease,
            compression = request.compression.id,
            encrypted = encrypted,
            iterations = ArchiveFormat.ITERATIONS,
            salt = ArchiveIO.encode(ArchiveIO.newSalt()),
            nonce = ArchiveIO.encode(ArchiveIO.newNonce()),
            entries = request.partitions.map { ArchiveEntry(it.name, it.device, it.sizeBytes) },
            firmware = provenance.fingerprint,
            tableHash = provenance.tableHash,
        )

        request.outputDir.mkdirs()
        val target = File(request.outputDir, request.fileName)
        val started = System.currentTimeMillis()
        var done = 0L
        var lastEmit = 0L
        var current: ArchiveEntry = header.entries.first()

        val footer = ArchiveIO.write(
            target = target,
            header = header,
            password = request.password?.toCharArray(),
            openEntry = { entry ->
                current = entry
                openPartition(entry)
            },
            onBytes = { delta ->
                done += delta
                val now = System.currentTimeMillis()
                if (now - lastEmit >= 200L || done >= total) {
                    lastEmit = now
                    val elapsed = (now - started).coerceAtLeast(1L)
                    val index = header.entries.indexOfFirst { it.name == current.name }.coerceAtLeast(0)
                    onProgress(
                        BackupProgress(
                            entryIndex = index,
                            entryCount = header.entries.size,
                            entryName = current.name,
                            bytesDone = done,
                            bytesTotal = total,
                            bytesPerSecond = (done * 1000L) / elapsed,
                            elapsedMs = elapsed,
                        ),
                    )
                }
            },
            isCancelled = isCancelled,
        )

        return BackupRecord(
            id = target.name,
            fileName = target.name,
            path = target.absolutePath,
            createdAt = header.createdAt,
            sizeBytes = target.length(),
            rawBytes = total,
            entryCount = footer.entries.size,
            compression = header.compression,
            encrypted = encrypted,
            profile = request.profileTitle,
            deviceModel = device.model,
            deviceCodename = device.codename,
            durationMs = footer.durationMs,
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
