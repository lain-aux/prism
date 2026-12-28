package dev.lainaux.prism.core

import java.io.File
import java.security.MessageDigest

/**
 * Provenance answers "was this archive made on the device and build that is in
 * front of me?". Restoring a boot or modem image from a different firmware
 * build is a silent mismatch with no way back, so it is recorded and compared.
 */
data class Provenance(
    val fingerprint: String,
    val vendorFingerprint: String,
    val model: String,
    val codename: String,
    val tableHash: String,
) {
    fun describe(): String = buildList {
        if (fingerprint.isNotBlank()) add(fingerprint)
        if (vendorFingerprint.isNotBlank()) add("vendor $vendorFingerprint")
    }.joinToString(" / ")
}

object ProvenanceReader {

    fun current(partitions: List<Partition>): Provenance {
        val fingerprint = DeviceProbe.fingerprint()
        return Provenance(
            fingerprint = fingerprint.build,
            vendorFingerprint = fingerprint.vendor,
            model = fingerprint.model,
            codename = fingerprint.device,
            tableHash = tableHash(partitions),
        )
    }

    /** A stable hash of the partition names and sizes, in name order. */
    fun tableHash(partitions: List<Partition>): String {
        val text = partitions
            .sortedBy { it.name }
            .joinToString("\n") { "${it.name}:${it.sizeBytes}" }
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}

/**
 * A partition that is mounted, or that backs a mounted device-mapper node, is
 * being written by the running system. Writing it from Android corrupts the
 * filesystem before the write finishes, and no dialog can undo that, so these
 * writes are refused rather than confirmed.
 */
object MountGuard {

    private data class MountLine(val source: String, val mountPoint: String, val fsType: String)

    fun mounts(): List<MountLine> = try {
        File("/proc/mounts").readLines().mapNotNull { line ->
            val parts = line.split(' ')
            if (parts.size < 3) null else MountLine(parts[0], parts[1], parts[2])
        }
    } catch (_: Throwable) {
        emptyList()
    }

    private fun basename(path: String): String = path.substringAfterLast('/')

    /** Why this partition cannot be written right now, or null when it can. */
    fun refusalFor(partitionName: String, devicePath: String, mounts: List<MountLine>): String? {
        val deviceBase = basename(devicePath)

        val direct = mounts.firstOrNull { mount ->
            mount.source.contains(deviceBase) ||
                mount.source.contains(partitionName) ||
                mount.mountPoint.trim('/').substringAfterLast('/') == partitionName
        }
        if (direct != null) {
            return "$partitionName is mounted at ${direct.mountPoint} (${direct.fsType}) while Android is running. " +
                "Writing to a mounted filesystem corrupts it before the write finishes."
        }

        val mapped = mounts.filter { it.source.startsWith("/dev/block/dm-") || it.source.contains("/mapper/") }
        if (mapped.isNotEmpty() && partitionName in CONTAINER_PARTITIONS) {
            val points = mapped.joinToString(", ") { it.mountPoint }
            return "$partitionName holds the dynamic partitions that are mounted right now ($points). " +
                "Writing the container while they are in use corrupts them."
        }

        if (partitionName in ALWAYS_IN_USE) {
            return "$partitionName is in use by the running system and cannot be written from Android."
        }
        return null
    }

    private val CONTAINER_PARTITIONS = setOf("super", "system", "vendor", "product", "system_ext", "odm")
    private val ALWAYS_IN_USE = setOf("userdata", "metadata", "cache", "misc", "persist", "nvdata", "nvram")
}

class RestoreRefusedException(val reasons: List<String>) :
    IllegalStateException(reasons.joinToString(" "))

class RestoreNeedsConfirmationException(val warnings: List<String>) :
    IllegalStateException(warnings.joinToString(" "))

data class RestoreCheck(val refusals: List<String>, val warnings: List<String>) {
    val blocked: Boolean get() = refusals.isNotEmpty()
}

object RestoreGuard {

    fun check(header: ArchiveHeader, current: Provenance, partitions: List<Partition>): RestoreCheck {
        val mounts = MountGuard.mounts()
        val byName = partitions.associateBy { it.name }
        val refusals = header.entries.mapNotNull { entry ->
            val device = byName[entry.name]?.device ?: entry.device
            MountGuard.refusalFor(entry.name, device, mounts)
        }
        val warnings = ArrayList<String>()
        if (header.firmware.isNotBlank() && current.fingerprint.isNotBlank() &&
            header.firmware != current.fingerprint
        ) {
            warnings.add(
                "Built on a different firmware. Archive: ${header.firmware}. This device: ${current.fingerprint}.",
            )
        }
        if (header.tableHash.isNotBlank() && current.tableHash.isNotBlank() &&
            header.tableHash != current.tableHash
        ) {
            warnings.add(
                "The partition table changed since this archive was made (${header.tableHash} then, ${current.tableHash} now).",
            )
        }
        if (header.deviceCodename.isNotBlank() && current.codename.isNotBlank() &&
            header.deviceCodename != current.codename
        ) {
            warnings.add("Built on ${header.deviceCodename}, this device is ${current.codename}.")
        }
        return RestoreCheck(refusals, warnings)
    }
}
