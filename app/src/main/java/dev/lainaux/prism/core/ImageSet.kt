package dev.lainaux.prism.core

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/**
 * An image set is the plain, flashable output: one `<partition>.img` per
 * partition, a `manifest.json` that records what was read and from which
 * firmware, a `SHA256SUMS` file, and a `flash-all.sh` with the fastboot
 * commands in order.
 *
 * The file name drops the A/B suffix. fastboot takes the unsuffixed name and
 * flashes the active slot itself, so `boot_a.img` would be the wrong file to
 * hand it, and a user who typed the suffix by hand would be flashing a slot
 * they did not mean.
 */
data class ImageManifest(
    val createdAt: Long,
    val appVersion: String,
    val profile: String,
    val deviceManufacturer: String,
    val deviceModel: String,
    val deviceCodename: String,
    val androidRelease: String,
    val firmware: String,
    val tableHash: String,
    val entries: List<ArchiveEntry>,
) {

    fun toHeader(): ArchiveHeader = ArchiveHeader(
        createdAt = createdAt,
        appVersion = appVersion,
        profile = profile,
        deviceManufacturer = deviceManufacturer,
        deviceModel = deviceModel,
        deviceCodename = deviceCodename,
        androidRelease = androidRelease,
        compression = ArchiveFormat.COMPRESSION_NONE,
        encrypted = false,
        iterations = 0,
        salt = "",
        nonce = "",
        entries = entries,
        firmware = firmware,
        tableHash = tableHash,
    )

    fun toJson(): String = JSONObject().apply {
        put("format", ImageSet.FORMAT)
        put("version", ImageSet.VERSION)
        put("createdAt", createdAt)
        put("appVersion", appVersion)
        put("profile", profile)
        put("manufacturer", deviceManufacturer)
        put("model", deviceModel)
        put("codename", deviceCodename)
        put("androidRelease", androidRelease)
        put("firmware", firmware)
        put("tableHash", tableHash)
        put("entries", JSONArray().apply {
            entries.forEach { entry ->
                put(JSONObject().apply {
                    put("name", entry.name)
                    put("device", entry.device)
                    put("size", entry.rawSize)
                    put("sha256", entry.sha256)
                })
            }
        })
    }.toString(2)

    companion object {
        fun fromJson(text: String): ImageManifest {
            val json = JSONObject(text)
            val entries = json.optJSONArray("entries") ?: JSONArray()
            return ImageManifest(
                createdAt = json.optLong("createdAt"),
                appVersion = json.optString("appVersion"),
                profile = json.optString("profile"),
                deviceManufacturer = json.optString("manufacturer"),
                deviceModel = json.optString("model"),
                deviceCodename = json.optString("codename"),
                androidRelease = json.optString("androidRelease"),
                firmware = json.optString("firmware"),
                tableHash = json.optString("tableHash"),
                entries = (0 until entries.length()).map { index ->
                    val entry = entries.getJSONObject(index)
                    ArchiveEntry(
                        name = entry.getString("name"),
                        device = entry.optString("device"),
                        rawSize = entry.optLong("size"),
                        sha256 = entry.optString("sha256"),
                    )
                },
            )
        }
    }
}

object ImageSet {

    const val FORMAT = "prism-images"
    const val VERSION = 1
    const val MANIFEST = "manifest.json"
    const val SUMS = "SHA256SUMS"
    const val SCRIPT = "flash-all.sh"

    /** Partitions fastboot can flash directly in the bootloader. */
    private val BOOTLOADER = setOf(
        "boot", "init_boot", "vendor_boot", "recovery", "dtbo", "vbmeta", "vbmeta_system", "vbmeta_vendor",
        "modem", "modemst1", "modemst2", "fsg", "fsc", "bluetooth", "dsp", "logo", "persist", "super",
    )

    /** The dynamic partitions inside `super`; these need fastbootd, not fastboot. */
    private val DYNAMIC = setOf("system", "system_ext", "vendor", "product", "odm")

    fun flashName(partitionName: String): String {
        val stripped = partitionName.removeSuffix("_a").removeSuffix("_b")
        return "$stripped.img"
    }

    fun isLogical(name: String): Boolean = name.removeSuffix("_a").removeSuffix("_b") in DYNAMIC

    fun scriptFor(entries: List<ArchiveEntry>): String {
        val lines = StringBuilder()
        lines.append("#!/bin/sh\n")
        lines.append("# Flash these images with the device in the bootloader.\n")
        lines.append("# Check the files first: sha256sum -c SHA256SUMS\n")
        lines.append("set -e\n\n")
        val direct = entries.filter { !isLogical(it.name) }
        val logical = entries.filter { isLogical(it.name) }
        if (direct.isNotEmpty()) {
            lines.append("fastboot flash").append('\n')
            direct.forEach { entry ->
                lines.append("fastboot flash ${entry.name.removeSuffix("_a").removeSuffix("_b")} ${flashName(entry.name)}\n")
            }
        }
        if (logical.isNotEmpty()) {
            lines.append("\n# These live inside super, so they need fastbootd, not the bootloader.\n")
            lines.append("fastboot reboot fastboot\n")
            logical.forEach { entry ->
                lines.append("fastboot flash ${entry.name.removeSuffix("_a").removeSuffix("_b")} ${flashName(entry.name)}\n")
            }
        }
        lines.append("\nfastboot reboot\n")
        return lines.toString()
    }

    fun sumsFor(entries: List<ArchiveEntry>): String =
        entries.joinToString("\n") { "${it.sha256}  ${flashName(it.name)}" } + "\n"
}

/**
 * Writes the image set: raw bytes straight from the block device into a file,
 * hashing as it goes, so nothing is staged and the hash costs one pass.
 */
object ImageSetWriter {

    fun write(
        outputDir: File,
        partitions: List<Partition>,
        profile: String,
        appVersion: String,
        onProgress: (BackupProgress) -> Unit,
        isCancelled: () -> Boolean,
    ): Pair<ImageManifest, Long> {
        require(partitions.isNotEmpty()) { "No partitions selected" }
        val device = DeviceProbe.read()
        val provenance = ProvenanceReader.current(partitions)
        outputDir.mkdirs()

        val total = partitions.sumOf { it.sizeBytes }
        val started = System.currentTimeMillis()
        var done = 0L
        var lastEmit = 0L
        val written = ArrayList<ArchiveEntry>(partitions.size)

        partitions.forEachIndexed { index, partition ->
            if (isCancelled()) throw CancelledException()
            val target = File(outputDir, ImageSet.flashName(partition.name))
            val digest = MessageDigest.getInstance("SHA-256")
            var copied = 0L
            val process = Root.stream("dd if=/dev/block/by-name/${partition.name} bs=1M 2>/dev/null")
            try {
                process.inputStream.use { input ->
                    target.outputStream().buffered(1 shl 20).use { output ->
                        val buffer = ByteArray(1 shl 20)
                        while (true) {
                            if (isCancelled()) throw CancelledException()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            copied += read
                            done += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 200L) {
                                lastEmit = now
                                val elapsed = (now - started).coerceAtLeast(1L)
                                onProgress(
                                    BackupProgress(
                                        entryIndex = index,
                                        entryCount = partitions.size,
                                        entryName = partition.name,
                                        bytesDone = done,
                                        bytesTotal = total,
                                        bytesPerSecond = (done * 1000L) / elapsed,
                                        elapsedMs = elapsed,
                                    ),
                                )
                            }
                        }
                    }
                }
            } finally {
                process.destroy()
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            written.add(ArchiveEntry(partition.name, partition.device, copied, hash))
        }

        val manifest = ImageManifest(
            createdAt = System.currentTimeMillis(),
            appVersion = appVersion,
            profile = profile,
            deviceManufacturer = device.manufacturer,
            deviceModel = device.model,
            deviceCodename = device.codename,
            androidRelease = device.androidRelease,
            firmware = provenance.fingerprint,
            tableHash = provenance.tableHash,
            entries = written,
        )

        File(outputDir, ImageSet.MANIFEST).writeText(manifest.toJson())
        File(outputDir, ImageSet.SUMS).writeText(ImageSet.sumsFor(written))
        File(outputDir, ImageSet.SCRIPT).apply {
            writeText(ImageSet.scriptFor(written))
            setExecutable(true)
        }
        return manifest to done
    }
}

/**
 * A folder the user picked, read through the document provider, so an image set
 * copied to a phone or a USB stick can be imported without being moved first.
 */
class FolderImageSource(private val context: Context, private val treeUri: Uri) : ImportSource {

    private val resolver = context.contentResolver
    private val children: Map<String, Uri> = runCatching {
        val root = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, root)
        val found = LinkedHashMap<String, Uri>()
        resolver.query(childrenUri, arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        ), null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                found[name] = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
            }
        }
        found
    }.getOrDefault(emptyMap())

    override val label: String = treeUri.lastPathSegment?.substringAfterLast(':') ?: "Folder"

    override fun manifest(): ImageManifest? = children[ImageSet.MANIFEST]?.let { uri ->
        runCatching {
            resolver.openInputStream(uri)?.use { ImageManifest.fromJson(it.readBytes().decodeToString()) }
        }.getOrNull()
    }

    override fun names(): List<String> = children.keys
        .filter { it.endsWith(".img") }
        .sorted()

    override fun open(name: String): InputStream =
        resolver.openInputStream(children.getValue(name)) ?: error("Cannot open $name")

    override fun sizeOf(name: String): Long = runCatching {
        val uri = children.getValue(name)
        resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)
}

/** What an import can read, whatever the file happens to be. */
interface ImportSource {
    val label: String
    fun manifest(): ImageManifest?
    fun names(): List<String>
    fun open(name: String): InputStream
    fun sizeOf(name: String): Long
}

fun OutputStream.copyCounted(input: InputStream, onBytes: (Long) -> Unit): Long {
    val buffer = ByteArray(1 shl 20)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        write(buffer, 0, read)
        total += read
        onBytes(total)
    }
    return total
}
