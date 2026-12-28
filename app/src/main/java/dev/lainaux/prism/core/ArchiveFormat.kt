package dev.lainaux.prism.core

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Container layout
 *
 *   [ "PRISM-ARC1" ][ int32 headerLength ][ header JSON ][ payload ][ footer JSON ][ int32 footerLength ]
 *
 * The header is plain, so an archive can be identified and listed without the
 * password. The payload is one continuous stream: every entry's raw partition
 * bytes in order, optionally deflated, optionally encrypted chunk by chunk.
 * The footer holds the per-entry SHA-256 digests and the payload length, and it
 * is written last, so an archive without a footer is an interrupted backup.
 */
object ArchiveFormat {
    val MAGIC: ByteArray = "PRISM-ARC1".toByteArray(Charsets.US_ASCII)
    const val VERSION = 1
    const val CHUNK = 4 * 1024 * 1024
    const val TAG_BITS = 128
    const val TAG_BYTES = 16
    const val ITERATIONS = 210_000
    const val SALT_BYTES = 16
    const val NONCE_BYTES = 8
    const val COMPRESSION_NONE = "none"
    const val COMPRESSION_DEFLATE = "deflate"
}

data class ArchiveEntry(
    val name: String,
    val device: String,
    val rawSize: Long,
    val sha256: String = "",
)

data class ArchiveHeader(
    val createdAt: Long,
    val appVersion: String,
    val profile: String,
    val deviceManufacturer: String,
    val deviceModel: String,
    val deviceCodename: String,
    val androidRelease: String,
    val compression: String,
    val encrypted: Boolean,
    val iterations: Int,
    val salt: String,
    val nonce: String,
    val entries: List<ArchiveEntry>,
    val firmware: String = "",
    val tableHash: String = "",
)

data class ArchiveFooter(
    val payloadLength: Long,
    val durationMs: Long,
    val complete: Boolean,
    val entries: List<ArchiveEntry>,
)

class CancelledException : IOException("Backup cancelled")

data class ArchiveSummary(
    val header: ArchiveHeader,
    val footer: ArchiveFooter?,
    val payloadStart: Long,
    val payloadLength: Long,
) {
    val complete: Boolean get() = footer?.complete == true
}

object ArchiveIO {

    private val random = SecureRandom()

    fun newSalt(): ByteArray = ByteArray(ArchiveFormat.SALT_BYTES).also { random.nextBytes(it) }
    fun newNonce(): ByteArray = ByteArray(ArchiveFormat.NONCE_BYTES).also { random.nextBytes(it) }

    fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    fun decode(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)

    fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val raw = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(raw, "AES")
    }

    fun sha256Hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    fun write(
        target: File,
        header: ArchiveHeader,
        password: CharArray?,
        openEntry: (ArchiveEntry) -> InputStream,
        onBytes: (Long) -> Unit,
        isCancelled: () -> Boolean,
    ): ArchiveFooter {
        val started = System.currentTimeMillis()
        val key = if (header.encrypted && password != null) {
            deriveKey(password, decode(header.salt), header.iterations)
        } else {
            null
        }
        val noncePrefix = decode(header.nonce)
        val results = ArrayList<ArchiveEntry>(header.entries.size)

        val stream = FileOutputStream(target)
        val out = BufferedOutputStream(stream, 1 shl 20)
        try {
            out.write(ArchiveFormat.MAGIC)
            val headerBytes = encodeHeader(header).toString().toByteArray(Charsets.UTF_8)
            writeInt(out, headerBytes.size)
            out.write(headerBytes)

            val counter = CountingOutputStream(out)
            val encrypted = if (key != null) ChunkedGcmOutputStream(counter, key, noncePrefix) else null
            val sink: OutputStream = encrypted ?: counter
            val deflater = if (header.compression == ArchiveFormat.COMPRESSION_DEFLATE) {
                DeflaterOutputStream(sink, Deflater(Deflater.DEFAULT_COMPRESSION, true), 1 shl 20)
            } else {
                null
            }
            val payload: OutputStream = deflater ?: sink

            val buffer = ByteArray(1 shl 20)
            for (entry in header.entries) {
                if (isCancelled()) throw CancelledException()
                val digest = MessageDigest.getInstance("SHA-256")
                var remaining = entry.rawSize
                val source = openEntry(entry)
                try {
                    while (remaining > 0) {
                        if (isCancelled()) throw CancelledException()
                        val want = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = source.read(buffer, 0, want)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        payload.write(buffer, 0, read)
                        remaining -= read.toLong()
                        onBytes(read.toLong())
                    }
                } finally {
                    try {
                        source.close()
                    } catch (_: Throwable) {
                    }
                }
                if (remaining > 0) {
                    throw IOException(
                        "Short read on ${entry.name}: got ${entry.rawSize - remaining} of ${entry.rawSize} bytes"
                    )
                }
                results.add(entry.copy(sha256 = sha256Hex(digest.digest())))
            }

            if (deflater != null) deflater.finish()
            if (encrypted != null) encrypted.finish()
            out.flush()

            val footer = ArchiveFooter(
                payloadLength = counter.count,
                durationMs = System.currentTimeMillis() - started,
                complete = true,
                entries = results,
            )
            val footerBytes = encodeFooter(footer).toString().toByteArray(Charsets.UTF_8)
            out.write(footerBytes)
            writeInt(out, footerBytes.size)
            out.flush()
            return footer
        } finally {
            try {
                out.close()
            } catch (_: Throwable) {
            }
        }
    }

    fun inspect(file: File): ArchiveSummary {
        val reader = RandomAccessFileReader(file)
        try {
            val magic = reader.readBytes(ArchiveFormat.MAGIC.size)
            if (!magic.contentEquals(ArchiveFormat.MAGIC)) throw IOException("Not a Prism archive")
            val headerLength = reader.readInt()
            val headerBytes = reader.readBytes(headerLength)
            val header = decodeHeader(JSONObject(String(headerBytes, Charsets.UTF_8)))
            val payloadStart = ArchiveFormat.MAGIC.size + 4L + headerLength
            val footer = try {
                val footerLength = reader.readIntFromEnd()
                val footerBytes = reader.readBytesBeforeEnd(footerLength)
                decodeFooter(JSONObject(String(footerBytes, Charsets.UTF_8)))
            } catch (_: Throwable) {
                null
            }
            val payloadLength = footer?.payloadLength ?: (file.length() - payloadStart).coerceAtLeast(0L)
            return ArchiveSummary(header, footer, payloadStart, payloadLength)
        } finally {
            reader.close()
        }
    }

    fun rawStream(file: File, password: CharArray?): InputStream {
        val summary = inspect(file)
        val header = summary.header
        var stream: InputStream = FileInputStream(file)
        var skipped = 0L
        while (skipped < summary.payloadStart) {
            val step = stream.skip(summary.payloadStart - skipped)
            if (step <= 0) {
                stream.close()
                throw IOException("Archive header is corrupt")
            }
            skipped += step
        }
        var current: InputStream = LimitedInputStream(stream, summary.payloadLength)
        if (header.encrypted) {
            if (password == null) {
                current.close()
                throw IOException("This archive needs its password")
            }
            val key = deriveKey(password, decode(header.salt), header.iterations)
            current = ChunkedGcmInputStream(current, key, decode(header.nonce), summary.payloadLength)
        }
        if (header.compression == ArchiveFormat.COMPRESSION_DEFLATE) {
            current = InflaterInputStream(current, Inflater(true), 1 shl 20)
        }
        return current
    }

    fun encodeHeader(header: ArchiveHeader): JSONObject = JSONObject().apply {
        put("format", ArchiveFormat.VERSION)
        put("createdAt", header.createdAt)
        put("appVersion", header.appVersion)
        put("profile", header.profile)
        put(
            "device",
            JSONObject().apply {
                put("manufacturer", header.deviceManufacturer)
                put("model", header.deviceModel)
                put("codename", header.deviceCodename)
                put("android", header.androidRelease)
            },
        )
        put("compression", header.compression)
        put("firmware", header.firmware)
        put("tableHash", header.tableHash)
        if (header.encrypted) {
            put(
                "encryption",
                JSONObject().apply {
                    put("algo", "AES-256-GCM")
                    put("kdf", "PBKDF2-HMAC-SHA256")
                    put("iterations", header.iterations)
                    put("salt", header.salt)
                    put("nonce", header.nonce)
                    put("chunk", ArchiveFormat.CHUNK)
                },
            )
        } else {
            put("encryption", JSONObject.NULL)
        }
        put(
            "entries",
            JSONArray().apply {
                header.entries.forEach { entry ->
                    put(
                        JSONObject().apply {
                            put("name", entry.name)
                            put("device", entry.device)
                            put("rawSize", entry.rawSize)
                        },
                    )
                }
            },
        )
    }

    fun decodeHeader(json: JSONObject): ArchiveHeader {
        val device = json.optJSONObject("device") ?: JSONObject()
        val encryption = json.optJSONObject("encryption")
        val entriesJson = json.optJSONArray("entries") ?: JSONArray()
        val entries = ArrayList<ArchiveEntry>(entriesJson.length())
        for (index in 0 until entriesJson.length()) {
            val item = entriesJson.optJSONObject(index) ?: continue
            entries.add(
                ArchiveEntry(
                    name = item.optString("name"),
                    device = item.optString("device"),
                    rawSize = item.optLong("rawSize"),
                ),
            )
        }
        return ArchiveHeader(
            createdAt = json.optLong("createdAt"),
            appVersion = json.optString("appVersion"),
            profile = json.optString("profile"),
            deviceManufacturer = device.optString("manufacturer"),
            deviceModel = device.optString("model"),
            deviceCodename = device.optString("codename"),
            androidRelease = device.optString("android"),
            compression = json.optString("compression", ArchiveFormat.COMPRESSION_NONE),
            encrypted = encryption != null,
            iterations = encryption?.optInt("iterations", ArchiveFormat.ITERATIONS) ?: ArchiveFormat.ITERATIONS,
            salt = encryption?.optString("salt").orEmpty(),
            nonce = encryption?.optString("nonce").orEmpty(),
            entries = entries,
            firmware = json.optString("firmware"),
            tableHash = json.optString("tableHash"),
        )
    }

    fun encodeFooter(footer: ArchiveFooter): JSONObject = JSONObject().apply {
        put("complete", footer.complete)
        put("payloadLength", footer.payloadLength)
        put("durationMs", footer.durationMs)
        put(
            "entries",
            JSONArray().apply {
                footer.entries.forEach { entry ->
                    put(
                        JSONObject().apply {
                            put("name", entry.name)
                            put("rawSize", entry.rawSize)
                            put("sha256", entry.sha256)
                        },
                    )
                }
            },
        )
    }

    fun decodeFooter(json: JSONObject): ArchiveFooter {
        val entriesJson = json.optJSONArray("entries") ?: JSONArray()
        val entries = ArrayList<ArchiveEntry>(entriesJson.length())
        for (index in 0 until entriesJson.length()) {
            val item = entriesJson.optJSONObject(index) ?: continue
            entries.add(
                ArchiveEntry(
                    name = item.optString("name"),
                    device = "",
                    rawSize = item.optLong("rawSize"),
                    sha256 = item.optString("sha256"),
                ),
            )
        }
        return ArchiveFooter(
            payloadLength = json.optLong("payloadLength"),
            durationMs = json.optLong("durationMs"),
            complete = json.optBoolean("complete", false),
            entries = entries,
        )
    }

    internal fun nonceFor(prefix: ByteArray, counter: Int): ByteArray {
        val iv = ByteArray(12)
        System.arraycopy(prefix, 0, iv, 0, minOf(8, prefix.size))
        iv[8] = (counter ushr 24).toByte()
        iv[9] = (counter ushr 16).toByte()
        iv[10] = (counter ushr 8).toByte()
        iv[11] = counter.toByte()
        return iv
    }

    private fun writeInt(out: OutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }
}

private class CountingOutputStream(private val inner: OutputStream) : OutputStream() {
    var count: Long = 0L
        private set

    override fun write(b: Int) {
        inner.write(b)
        count++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        inner.write(b, off, len)
        count += len.toLong()
    }

    override fun flush() = inner.flush()
    override fun close() = inner.close()
}

private class ChunkedGcmOutputStream(
    private val out: OutputStream,
    private val key: SecretKey,
    private val noncePrefix: ByteArray,
) : OutputStream() {

    private val buffer = ByteArray(ArchiveFormat.CHUNK)
    private var filled = 0
    private var counter = 0

    override fun write(b: Int) {
        write(byteArrayOf(b.toByte()), 0, 1)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        var offset = off
        var remaining = len
        while (remaining > 0) {
            val take = minOf(remaining, buffer.size - filled)
            System.arraycopy(b, offset, buffer, filled, take)
            filled += take
            offset += take
            remaining -= take
            if (filled == buffer.size) flushChunk()
        }
    }

    private fun flushChunk() {
        if (filled == 0) return
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            key,
            GCMParameterSpec(ArchiveFormat.TAG_BITS, ArchiveIO.nonceFor(noncePrefix, counter)),
        )
        out.write(cipher.doFinal(buffer, 0, filled))
        counter++
        filled = 0
    }

    fun finish() {
        flushChunk()
        out.flush()
    }

    override fun flush() {
        out.flush()
    }

    override fun close() {
        finish()
    }
}

private class ChunkedGcmInputStream(
    private val input: InputStream,
    private val key: SecretKey,
    private val noncePrefix: ByteArray,
    payloadLength: Long,
) : InputStream() {

    private var remaining = payloadLength
    private var counter = 0
    private var buffer = ByteArray(0)
    private var position = 0

    override fun read(): Int {
        if (!ensure()) return -1
        return buffer[position++].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (!ensure()) return -1
        val take = minOf(len, buffer.size - position)
        System.arraycopy(buffer, position, b, off, take)
        position += take
        return take
    }

    private fun ensure(): Boolean {
        if (position < buffer.size) return true
        if (remaining <= 0L) return false
        val chunkLength = minOf(remaining, (ArchiveFormat.CHUNK + ArchiveFormat.TAG_BYTES).toLong()).toInt()
        val chunk = ByteArray(chunkLength)
        var read = 0
        while (read < chunkLength) {
            val step = input.read(chunk, read, chunkLength - read)
            if (step <= 0) throw IOException("Archive ended in the middle of a chunk")
            read += step
        }
        remaining -= chunkLength.toLong()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            GCMParameterSpec(ArchiveFormat.TAG_BITS, ArchiveIO.nonceFor(noncePrefix, counter)),
        )
        buffer = cipher.doFinal(chunk)
        counter++
        position = 0
        return true
    }
}

private class LimitedInputStream(
    private val input: InputStream,
    private var remaining: Long,
) : InputStream() {

    override fun read(): Int {
        if (remaining <= 0L) return -1
        val value = input.read()
        if (value >= 0) remaining--
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (remaining <= 0L) return -1
        val want = minOf(len.toLong(), remaining).toInt()
        val read = input.read(b, off, want)
        if (read > 0) remaining -= read.toLong()
        return read
    }

    override fun close() = input.close()
}

private class RandomAccessFileReader(file: File) {
    private val raf = RandomAccessFile(file, "r")

    fun readBytes(count: Int): ByteArray {
        val bytes = ByteArray(count)
        raf.readFully(bytes)
        return bytes
    }

    fun readInt(): Int {
        val b = readBytes(4)
        return ((b[0].toInt() and 0xFF) shl 24) or
            ((b[1].toInt() and 0xFF) shl 16) or
            ((b[2].toInt() and 0xFF) shl 8) or
            (b[3].toInt() and 0xFF)
    }

    fun readIntFromEnd(): Int {
        raf.seek(raf.length() - 4)
        return readInt()
    }

    fun readBytesBeforeEnd(count: Int): ByteArray {
        raf.seek(raf.length() - 4 - count)
        return readBytes(count)
    }

    fun close() = raf.close()
}
