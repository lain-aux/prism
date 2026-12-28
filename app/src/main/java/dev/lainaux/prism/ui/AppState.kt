package dev.lainaux.prism.ui

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import dev.lainaux.prism.core.ArchiveIO
import dev.lainaux.prism.core.BackupRecord
import dev.lainaux.prism.core.BackupRequest
import dev.lainaux.prism.core.BackupService
import dev.lainaux.prism.core.BackupStore
import dev.lainaux.prism.core.Compression
import dev.lainaux.prism.core.DeviceInfo
import dev.lainaux.prism.core.DeviceProbe
import dev.lainaux.prism.core.Partition
import dev.lainaux.prism.core.PartitionRepo
import dev.lainaux.prism.core.Profiles
import dev.lainaux.prism.core.RestoreCheck
import dev.lainaux.prism.core.RestoreGuard
import dev.lainaux.prism.core.RestoreNeedsConfirmationException
import dev.lainaux.prism.core.RestoreRefusedException
import dev.lainaux.prism.core.ProvenanceReader
import dev.lainaux.prism.core.Root
import dev.lainaux.prism.core.RootState
import dev.lainaux.prism.core.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppState(private val context: Context) {

    val settings = Settings(context)
    val store = BackupStore(context)

    var device by mutableStateOf<DeviceInfo?>(null)
        private set
    var partitions by mutableStateOf<List<Partition>>(emptyList())
        private set
    var rootState by mutableStateOf(RootState.Unknown)
        private set
    var rootBusy by mutableStateOf(false)
        private set

    /** The partitions, the device summary and the backup button all need this. */
    val rootAvailable: Boolean get() = rootState == RootState.Granted
    var loading by mutableStateOf(true)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set

    var selected by mutableStateOf<Set<String>>(emptySet())
    var profileTitle by mutableStateOf("Custom")
    var compression by mutableStateOf(settings.compression)
    var passwordDraft by mutableStateOf(settings.password)
    var locationLabel by mutableStateOf(settings.locationLabel)

    val encryptionEnabled: Boolean get() = settings.hasPassword
    val askEveryTime: Boolean get() = settings.askPasswordEveryTime
    var records by mutableStateOf(store.all())
        private set
    var notice by mutableStateOf<String?>(null)
    var busyMessage by mutableStateOf<String?>(null)

    val selectedPartitions: List<Partition>
        get() = partitions.filter { it.name in selected }

    val selectedBytes: Long
        get() = selectedPartitions.sumOf { it.sizeBytes }

    suspend fun load() {
        loading = true
        loadError = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val info = DeviceProbe.read()
                val root = detectRoot()
                val parts = if (root == RootState.Granted) PartitionRepo.list() else emptyList()
                Triple(info, root, parts)
            }
        }
        result.onSuccess { (info, root, parts) ->
            device = info
            rootState = root
            partitions = parts
            if (selected.isEmpty() && parts.isNotEmpty()) {
                selectProfile(Profiles.builtIn.first())
            }
        }.onFailure {
            loadError = it.message ?: "Could not read the device"
        }
        records = store.all()
        loading = false
    }


    /**
     * The state at launch. This never runs the root prompt: if the app has
     * already asked and been refused, the user gets the refused state and the
     * one button that asks again. A grant made in the manager while the app was
     * closed is picked up by that probe, not by prompting on its own.
     */
    private fun detectRoot(): RootState {
        if (Root.suBinary() == null) return RootState.Missing
        return when {
            settings.rootGranted -> Root.probe()
            settings.rootAsked -> RootState.Denied
            else -> RootState.Unknown
        }
    }

    /** The one deliberate request: this is what puts the manager's prompt up. */
    suspend fun requestRoot() {
        if (rootBusy) return
        rootBusy = true
        val state = withContext(Dispatchers.IO) {
            settings.rootAsked = true
            val probed = Root.probe()
            settings.rootGranted = probed == RootState.Granted
            probed
        }
        rootState = state
        rootBusy = false
        if (state == RootState.Granted) loadPartitionsAfterGrant()
    }

    /** Re-check without treating it as a new request, for "I allowed it". */
    suspend fun recheckRoot() {
        if (rootBusy) return
        rootBusy = true
        val state = withContext(Dispatchers.IO) {
            val probed = Root.probe()
            settings.rootGranted = probed == RootState.Granted
            probed
        }
        rootState = state
        rootBusy = false
        if (state == RootState.Granted) loadPartitionsAfterGrant()
    }

    /**
     * A grant has to land in the screen the user is looking at: the device
     * summary, the partition list and the backup button fill in without a
     * restart, which is what tells them the grant worked.
     */
    private suspend fun loadPartitionsAfterGrant() {
        val parts = withContext(Dispatchers.IO) { runCatching { PartitionRepo.list() }.getOrDefault(emptyList()) }
        partitions = parts
        if (selected.isEmpty() && parts.isNotEmpty()) {
            selectProfile(Profiles.builtIn.first())
        }
    }

    /**
     * Debug-only dataset so the interface can be rendered on a device or an
     * emulator that has no root. Never reachable from a release build.
     */
    fun loadDemo() {
        device = DeviceInfo(
            manufacturer = "Xiaomi",
            model = "POCO C71",
            codename = "serenity",
            androidRelease = "17",
            sdk = 37,
            slotSuffix = "_a",
            abi = "arm64-v8a",
        )
        rootState = RootState.Granted
        partitions = demoPartitions
        loading = false
        loadError = null
        selectProfile(Profiles.builtIn.first())
    }

    private val demoPartitions: List<Partition> = listOf(
        Partition("boot", "/dev/block/sde12", 100_663_296L),
        Partition("boot_a", "/dev/block/sde12", 100_663_296L),
        Partition("boot_b", "/dev/block/sde13", 100_663_296L),
        Partition("dtbo", "/dev/block/sde18", 8_388_608L),
        Partition("fsg", "/dev/block/sde24", 3_145_728L),
        Partition("init_boot", "/dev/block/sde14", 8_388_608L),
        Partition("md1img", "/dev/block/sde20", 67_108_864L),
        Partition("metadata", "/dev/block/sde36", 16_777_216L),
        Partition("misc", "/dev/block/sde6", 1_048_576L),
        Partition("modem", "/dev/block/sde19", 4_194_304L),
        Partition("modemst1", "/dev/block/sde25", 2_097_152L),
        Partition("modemst2", "/dev/block/sde26", 2_097_152L),
        Partition("nvdata", "/dev/block/sde28", 67_108_864L),
        Partition("nvram", "/dev/block/sde27", 33_554_432L),
        Partition("persist", "/dev/block/sde29", 33_554_432L),
        Partition("prodnv", "/dev/block/sde30", 16_777_216L),
        Partition("protect1", "/dev/block/sde31", 8_388_608L),
        Partition("protect2", "/dev/block/sde32", 8_388_608L),
        Partition("super", "/dev/block/sde33", 4_294_967_296L),
        Partition("userdata", "/dev/block/sde34", 57_982_664_704L),
        Partition("vbmeta", "/dev/block/sde16", 65_536L),
        Partition("vbmeta_system", "/dev/block/sde17", 65_536L),
        Partition("vendor_boot", "/dev/block/sde15", 100_663_296L),
    )

    fun refreshRecords() {
        records = store.all()
    }

    fun selectProfile(profile: dev.lainaux.prism.core.BackupProfile) {
        val resolved = Profiles.resolve(profile, partitions)
        selected = resolved.map { it.name }.toSet()
        profileTitle = profile.title
    }

    fun toggle(name: String) {
        selected = if (name in selected) selected - name else selected + name
        profileTitle = "Custom"
    }

    fun setAll(value: Boolean) {
        selected = if (value) partitions.map { it.name }.toSet() else emptySet()
        profileTitle = "Custom"
    }

    fun savePassword(value: String) {
        settings.password = value
        passwordDraft = value
        if (value.isBlank()) settings.askPasswordEveryTime = false
    }

    fun setLocation(uri: String?, label: String) {
        settings.locationUri = uri
        settings.locationLabel = label
        locationLabel = label
    }

    fun startBackup(promptedPassword: String? = null) {
        val parts = selectedPartitions
        if (parts.isEmpty()) return
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val codename = device?.codename?.ifBlank { "device" } ?: "device"
        val request = BackupRequest(
            partitions = parts,
            compression = compression,
            password = when {
                promptedPassword != null -> promptedPassword.ifBlank { null }
                settings.askPasswordEveryTime -> null
                settings.hasPassword -> settings.password
                else -> null
            },
            profileTitle = profileTitle,
            outputDir = settings.outputDir(context),
            fileName = "prism_${codename}_$stamp.prism",
        )
        BackupService.start(context, request)
        notice = "Backup started"
    }

    fun deleteRecord(record: BackupRecord) {
        runCatching { record.file.delete() }
        store.delete(record.id)
        refreshRecords()
        notice = "Deleted ${record.fileName}"
    }

    suspend fun verify(record: BackupRecord, password: String?): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            busyMessage = "Verifying ${record.fileName}"
            try {
                val summary = ArchiveIO.inspect(record.file)
                val expected = summary.footer?.entries?.associate { it.name to it.sha256 }.orEmpty()
                if (expected.isEmpty()) throw IOException("This archive has no footer, so it was never completed")
                val stream = ArchiveIO.rawStream(record.file, password?.toCharArray())
                var checked = 0
                stream.use { input ->
                    val buffer = ByteArray(1 shl 20)
                    for (entry in summary.header.entries) {
                        val digest = MessageDigest.getInstance("SHA-256")
                        var remaining = entry.rawSize
                        while (remaining > 0L) {
                            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                            if (read <= 0) throw IOException("Archive ended early at ${entry.name}")
                            digest.update(buffer, 0, read)
                            remaining -= read.toLong()
                        }
                        val actual = ArchiveIO.sha256Hex(digest.digest())
                        if (expected[entry.name] != null && expected[entry.name] != actual) {
                            throw IOException("Checksum mismatch on ${entry.name}")
                        }
                        checked++
                    }
                }
                store.save(record.copy(verified = true))
                refreshRecords()
                checked
            } finally {
                busyMessage = null
            }
        }
    }

    /** What would stop or warn a restore of this archive, before anything is written. */
    suspend fun preflight(record: BackupRecord): RestoreCheck = withContext(Dispatchers.IO) {
        runCatching {
            val summary = ArchiveIO.inspect(record.file)
            RestoreGuard.check(summary.header, ProvenanceReader.current(partitions), partitions)
        }.getOrElse { RestoreCheck(listOf(it.message ?: "This archive cannot be read"), emptyList()) }
    }

    suspend fun restore(
        record: BackupRecord,
        password: String?,
        names: Set<String>?,
        force: Boolean = false,
    ): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                busyMessage = "Restoring ${record.fileName}"
                try {
                    val summary = ArchiveIO.inspect(record.file)
                    val check = RestoreGuard.check(
                        summary.header,
                        ProvenanceReader.current(partitions),
                        partitions,
                    )
                    if (check.blocked) throw RestoreRefusedException(check.refusals)
                    if (check.warnings.isNotEmpty() && !force) {
                        throw RestoreNeedsConfirmationException(check.warnings)
                    }
                    val stream = ArchiveIO.rawStream(record.file, password?.toCharArray())
                    var written = 0
                    stream.use { input ->
                        val buffer = ByteArray(1 shl 20)
                        for (entry in summary.header.entries) {
                            val wanted = names == null || entry.name in names
                            val process = if (wanted) {
                                Root.stream("dd of=/dev/block/by-name/${entry.name} bs=1M 2>/dev/null")
                            } else {
                                null
                            }
                            val sink = process?.outputStream
                            var remaining = entry.rawSize
                            while (remaining > 0L) {
                                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                if (read <= 0) throw IOException("Archive ended early at ${entry.name}")
                                if (sink != null) sink.write(buffer, 0, read)
                                remaining -= read.toLong()
                            }
                            if (sink != null) {
                                sink.flush()
                                sink.close()
                                val code = process.waitFor()
                                if (code != 0) throw IOException("Writing ${entry.name} failed (exit $code)")
                                written++
                            }
                        }
                    }
                    written
                } finally {
                    busyMessage = null
                }
            }
        }

    suspend fun exportToDownloads(record: BackupRecord): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, record.fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Prism")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Could not create the download")
            resolver.openOutputStream(uri)?.use { out ->
                record.file.inputStream().use { input -> input.copyTo(out, 1 shl 20) }
            } ?: throw IOException("Could not open the download")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Download/Prism/${record.fileName}"
        }
    }

    fun archiveFor(record: BackupRecord): File = record.file
}
