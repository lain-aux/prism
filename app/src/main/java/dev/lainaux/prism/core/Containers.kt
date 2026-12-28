package dev.lainaux.prism.core

import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.tukaani.xz.LZMA2Options
import org.tukaani.xz.XZOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Bundles: one file that holds the whole image set.
 *
 * Without a password it is a plain `tar.xz`, which `tar -xf` opens everywhere.
 * With a password it is a zip using AES-256 (WinZip AE-2), which 7-Zip, WinRAR
 * and most archive tools open; the implementation is zip4j, a pure-Java library
 * of that standard format. Nothing here is Prism's own crypto.
 */
object Bundles {

    fun writeTarXz(directory: File, target: File, files: List<File>) {
        FileOutputStream(target).buffered(1 shl 20).use { fileOut ->
            XZOutputStream(fileOut, LZMA2Options(LZMA2Options.PRESET_DEFAULT)).use { xz ->
                TarWriter(xz).use { tar ->
                    files.forEach { file ->
                        file.inputStream().buffered(1 shl 20).use { input ->
                            tar.writeEntry(file.name, file.length(), input)
                        }
                    }
                }
            }
        }
    }

    fun writeZipAes(directory: File, target: File, files: List<File>, password: String) {
        FileOutputStream(target).buffered(1 shl 20).use { fileOut ->
            ZipOutputStream(fileOut, password.toCharArray()).use { zip ->
                files.forEach { file ->
                    val parameters = ZipParameters().apply {
                        fileNameInZip = file.name
                        compressionMethod = CompressionMethod.DEFLATE
                        isEncryptFiles = true
                        encryptionMethod = EncryptionMethod.AES
                        aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                    }
                    zip.putNextEntry(parameters)
                    file.inputStream().buffered(1 shl 20).use { input -> input.copyTo(zip, 1 shl 20) }
                    zip.closeEntry()
                }
            }
        }
    }

    fun isZipAes(file: File): Boolean = runCatching {
        net.lingala.zip4j.ZipFile(file).isEncrypted
    }.getOrDefault(false)
}

/**
 * A minimal ustar writer. Tar's header is a fixed 512-byte block with octal
 * fields, which is small enough to write directly and avoids pulling a whole
 * archive library in for four files.
 */
class TarWriter(private val out: OutputStream) : AutoCloseable {

    fun writeEntry(name: String, size: Long, input: InputStream) {
        val header = ByteArray(512)
        putString(header, 0, 100, name)
        putOctal(header, 100, 8, 0b110_100_100L) // 0644
        putOctal(header, 108, 8, 0L)
        putOctal(header, 116, 8, 0L)
        putOctal(header, 124, 12, size)
        putOctal(header, 136, 12, 0L)
        header[156] = '0'.code.toByte()
        putString(header, 257, 6, "ustar")
        putString(header, 263, 2, "00")
        putOctal(header, 148, 8, 0L)
        var checksum = 0L
        header.forEach { checksum += (it.toInt() and 0xff) }
        putChecksum(header, checksum)
        out.write(header)

        var written = 0L
        val buffer = ByteArray(1 shl 20)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            out.write(buffer, 0, read)
            written += read
        }
        val padding = (512 - (written % 512)) % 512
        if (padding > 0) out.write(ByteArray(padding.toInt()))
    }

    private fun putString(header: ByteArray, offset: Int, length: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val count = minOf(bytes.size, length)
        System.arraycopy(bytes, 0, header, offset, count)
    }

    private fun putOctal(header: ByteArray, offset: Int, length: Int, value: Long) {
        val text = value.toString(8).padStart(length - 1, '0')
        putString(header, offset, length - 1, text)
        header[offset + length - 1] = 0
    }

    private fun putChecksum(header: ByteArray, value: Long) {
        val text = value.toString(8).padStart(6, '0')
        putString(header, 148, 6, text)
        header[154] = 0
        header[155] = ' '.code.toByte()
    }

    override fun close() {
        out.write(ByteArray(1024))
        out.flush()
    }
}

/** Reads the files of a tar stream, one entry at a time, skipping padding. */
class TarReader(private val input: InputStream) {

    data class Entry(val name: String, val size: Long)

    fun next(): Entry? {
        val header = ByteArray(512)
        var read = 0
        while (read < 512) {
            val got = input.read(header, read, 512 - read)
            if (got <= 0) return null
            read += got
        }
        if (header.all { it == 0.toByte() }) return null
        val name = readString(header, 0, 100)
        if (name.isBlank()) return null
        val size = readOctal(header, 124, 12)
        currentSize = size
        return Entry(name, size)
    }

    private var currentSize = 0L

    fun copyCurrentEntry(out: OutputStream): Long {
        var remaining = currentSize
        val buffer = ByteArray(1 shl 20)
        while (remaining > 0) {
            val want = minOf(remaining, buffer.size.toLong()).toInt()
            val got = input.read(buffer, 0, want)
            if (got <= 0) break
            out.write(buffer, 0, got)
            remaining -= got
        }
        val padding = (512 - (currentSize % 512)) % 512
        if (padding > 0) skipFully(padding)
        return currentSize
    }

    /** The current entry, held in memory. Only used for the small manifest. */
    fun readCurrentBytes(): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        var remaining = currentSize
        val chunk = ByteArray(8192)
        while (remaining > 0) {
            val got = input.read(chunk, 0, minOf(remaining, chunk.size.toLong()).toInt())
            if (got <= 0) break
            buffer.write(chunk, 0, got)
            remaining -= got
        }
        val padding = (512 - (currentSize % 512)) % 512
        if (padding > 0) skipFully(padding)
        return buffer.toByteArray()
    }

    fun skipCurrent() {
        val padding = (512 - (currentSize % 512)) % 512
        skipFully(currentSize + padding)
    }

    private fun skipFully(count: Long) {
        var remaining = count
        val buffer = ByteArray(8192)
        while (remaining > 0) {
            val got = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
            if (got <= 0) break
            remaining -= got
        }
    }

    private fun readString(header: ByteArray, offset: Int, length: Int): String {
        val end = (offset until offset + length).firstOrNull { header[it] == 0.toByte() } ?: (offset + length)
        return String(header, offset, end - offset, Charsets.UTF_8)
    }

    private fun readOctal(header: ByteArray, offset: Int, length: Int): Long {
        val text = readString(header, offset, length).trim().trim('\u0000')
        return if (text.isEmpty()) 0L else text.toLongOrNull(8) ?: 0L
    }

    fun setSize(size: Long) {
        currentSize = size
    }
}

/** A `.tar.xz` bundle: the manifest is read first, the images stream after. */
class TarXzSource(private val file: File) : ImportSource {

    override val label: String = file.name

    private var manifest: ImageManifest? = null

    override fun manifest(): ImageManifest? {
        if (manifest == null) {
            manifest = runCatching {
                XZInputStreamFactory.open(file).use { xz ->
                    val tar = TarReader(xz)
                    while (true) {
                        val entry = tar.next() ?: break
                        if (entry.name == ImageSet.MANIFEST) {
                            return@runCatching ImageManifest.fromJson(tar.readCurrentBytes().decodeToString())
                        }
                        tar.skipCurrent()
                    }
                    null
                }
            }.getOrNull()
        }
        return manifest
    }

    override fun names(): List<String> {
        val found = ArrayList<String>()
        runCatching {
            XZInputStreamFactory.open(file).use { xz ->
                val tar = TarReader(xz)
                while (true) {
                    val entry = tar.next() ?: break
                    if (entry.name.endsWith(".img")) found.add(entry.name)
                    tar.skipCurrent()
                }
            }
        }
        return found.sorted()
    }

    override fun open(name: String): InputStream = TarXzEntryStream(file, name)

    override fun sizeOf(name: String): Long =
        manifest()?.entries?.firstOrNull { ImageSet.flashName(it.name) == name }?.rawSize ?: 0L

}

object XZInputStreamFactory {
    fun open(file: File): org.tukaani.xz.XZInputStream =
        org.tukaani.xz.XZInputStream(FileInputStream(file).buffered(1 shl 20))
}

/** Streams one member out of a tar.xz, reading the archive from the start. */
private class TarXzEntryStream(private val file: File, private val wanted: String) : InputStream() {

    private val xz = XZInputStreamFactory.open(file)
    private val tar = TarReader(xz)
    private var remaining = -1L

    private fun position(): Boolean {
        if (remaining >= 0) return true
        while (true) {
            val entry = tar.next() ?: return false
            if (entry.name == wanted) {
                remaining = entry.size
                return true
            }
            tar.skipCurrent()
        }
    }

    override fun read(): Int {
        val one = ByteArray(1)
        val got = read(one, 0, 1)
        return if (got <= 0) -1 else one[0].toInt() and 0xff
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (!position()) return -1
        if (remaining <= 0) return -1
        val want = minOf(remaining, len.toLong()).toInt()
        val got = xz.read(b, off, want)
        if (got > 0) remaining -= got
        return got
    }

    override fun close() {
        runCatching { xz.close() }
    }
}

/** A zip bundle, AES-256 or plain, read member by member. */
class ZipSource(private val file: File, private val password: String?) : ImportSource {

    override val label: String = file.name

    private val zip = net.lingala.zip4j.ZipFile(file).apply {
        if (!password.isNullOrEmpty()) setPassword(password.toCharArray())
    }

    override fun manifest(): ImageManifest? = runCatching {
        val header = zip.fileHeaders.firstOrNull { it.fileName == ImageSet.MANIFEST } ?: return null
        zip.getInputStream(header).use { input ->
            ImageManifest.fromJson(input.readBytes().decodeToString())
        }
    }.getOrNull()

    override fun names(): List<String> = runCatching {
        zip.fileHeaders.map { it.fileName }.filter { it.endsWith(".img") }.sorted()
    }.getOrDefault(emptyList())

    override fun open(name: String): InputStream {
        val header = zip.fileHeaders.firstOrNull { it.fileName == name }
            ?: error("$name is not in ${file.name}")
        return zip.getInputStream(header)
    }

    override fun sizeOf(name: String): Long =
        runCatching { zip.fileHeaders.firstOrNull { it.fileName == name }?.uncompressedSize ?: 0L }
            .getOrDefault(0L)
}

/** An archive Prism wrote before the image set existed. Read-only. */
class LegacyArchiveSource(private val file: File, private val password: String?) : ImportSource {

    override val label: String = file.name

    private val summary: ArchiveSummary by lazy { ArchiveIO.inspect(file) }

    override fun manifest(): ImageManifest? = runCatching {
        val header = summary.header
        ImageManifest(
            createdAt = header.createdAt,
            appVersion = header.appVersion,
            profile = header.profile,
            deviceManufacturer = header.deviceManufacturer,
            deviceModel = header.deviceModel,
            deviceCodename = header.deviceCodename,
            androidRelease = header.androidRelease,
            firmware = header.firmware,
            tableHash = header.tableHash,
            entries = header.entries,
        )
    }.getOrNull()

    override fun names(): List<String> = runCatching {
        summary.header.entries.map { ImageSet.flashName(it.name) }
    }.getOrDefault(emptyList())

    override fun open(name: String): InputStream {
        val index = summary.header.entries.indexOfFirst { ImageSet.flashName(it.name) == name }
        require(index >= 0) { "$name is not in ${file.name}" }
        val stream = ArchiveIO.rawStream(file, password?.toCharArray())
        var toSkip = summary.header.entries.take(index).sumOf { it.rawSize }
        val scratch = ByteArray(1 shl 20)
        while (toSkip > 0) {
            val got = stream.read(scratch, 0, minOf(toSkip, scratch.size.toLong()).toInt())
            if (got <= 0) break
            toSkip -= got
        }
        return LimitedReadStream(stream, summary.header.entries[index].rawSize)
    }

    override fun sizeOf(name: String): Long =
        summary.header.entries.firstOrNull { ImageSet.flashName(it.name) == name }?.rawSize ?: 0L
}

/** Stops at the entry's recorded size so a reader cannot run into the next one. */
private class LimitedReadStream(private val inner: InputStream, private var remaining: Long) : InputStream() {

    override fun read(): Int {
        if (remaining <= 0) return -1
        val value = inner.read()
        if (value >= 0) remaining--
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (remaining <= 0) return -1
        val got = inner.read(b, off, minOf(remaining, len.toLong()).toInt())
        if (got > 0) remaining -= got
        return got
    }

    override fun close() {
        runCatching { inner.close() }
    }
}
