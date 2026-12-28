package dev.lainaux.prism.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.kyant.backdrop.Backdrop
import dev.lainaux.prism.core.ArchiveIO
import dev.lainaux.prism.core.ArchiveSummary
import dev.lainaux.prism.core.BackupRecord
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.ui.AppState
import dev.lainaux.prism.ui.components.Badge
import dev.lainaux.prism.ui.components.GlassTextField
import dev.lainaux.prism.ui.components.HairLine
import dev.lainaux.prism.ui.components.ScreenHeader
import dev.lainaux.prism.ui.components.SectionLabel
import dev.lainaux.prism.ui.glass.GlassCard
import dev.lainaux.prism.ui.glass.GlassSheet
import dev.lainaux.prism.ui.glass.glass
import dev.lainaux.prism.ui.theme.PrismColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.Intent

private data class PendingAction(val record: BackupRecord, val kind: String)

@Composable
fun ArchivesScreen(state: AppState, backdrop: Backdrop) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var detail by remember { mutableStateOf<BackupRecord?>(null) }
    var action by remember { mutableStateOf<PendingAction?>(null) }
    var password by remember { mutableStateOf("") }
    var confirmingRestore by remember { mutableStateOf(false) }

    fun runAction(pending: PendingAction, secret: String?) {
        scope.launch {
            when (pending.kind) {
                "verify" -> state.verify(pending.record, secret)
                    .onSuccess { state.notice = "Verified ${it} partitions in ${pending.record.fileName}" }
                    .onFailure { state.notice = "Verify failed: ${it.message}" }
                "restore" -> state.restore(pending.record, secret, null)
                    .onSuccess { state.notice = "Wrote ${it} partitions back" }
                    .onFailure { state.notice = "Restore failed: ${it.message}" }
            }
            state.refreshRecords()
            action = null
            confirmingRestore = false
            password = ""
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            ScreenHeader(
                title = "Archives",
                subtitle = if (state.records.isEmpty()) {
                    "Nothing backed up yet"
                } else {
                    "${state.records.size} archives - ${Format.bytes(state.records.sumOf { it.sizeBytes })}"
                },
            )
            Spacer(Modifier.height(16.dp))
            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 120.dp),
            ) {
                items(state.records, key = { it.id }) { record ->
                    ArchiveCard(backdrop = backdrop, record = record, onClick = { detail = record })
                }
                if (state.records.isEmpty()) {
                    item {
                        GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Archives you create show up here with their checksums, so you can verify one before you trust it.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrismColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        val record = detail
        if (record != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { detail = null },
            )
            ArchiveDetailSheet(
                state = state,
                backdrop = backdrop,
                record = record,
                onClose = { detail = null },
                onVerify = {
                    detail = null
                    if (record.encrypted) action = PendingAction(record, "verify") else runAction(PendingAction(record, "verify"), null)
                },
                onRestore = {
                    detail = null
                    action = PendingAction(record, "restore")
                },
                onExport = {
                    scope.launch {
                        state.exportToDownloads(record)
                            .onSuccess { state.notice = "Saved to $it" }
                            .onFailure { state.notice = "Save failed: ${it.message}" }
                    }
                },
                onShare = {
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.files",
                            record.file,
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/octet-stream"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share archive"))
                    }.onFailure { state.notice = "Could not share: ${it.message}" }
                },
                onDelete = {
                    state.deleteRecord(record)
                    detail = null
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        val pending = action
        if (pending != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable { action = null },
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth(), contentPadding = 22.dp) {
                    Text(
                        text = if (confirmingRestore) "Write back to the device?" else "Password needed",
                        style = MaterialTheme.typography.titleLarge,
                        color = PrismColors.TextPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (confirmingRestore) {
                            "This overwrites the partitions in ${pending.record.fileName} on this device. A wrong image on a boot or identity partition can stop it booting."
                        } else {
                            "This archive is encrypted. The password is never stored."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrismColors.TextSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    if (!confirmingRestore) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                        ) {
                            GlassTextField(
                                value = password,
                                onValueChange = { password = it },
                                placeholder = "Archive password",
                                password = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(percent = 50))
                                .clickable {
                                    action = null
                                    confirmingRestore = false
                                    password = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.titleMedium, color = PrismColors.TextSecondary)
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .background(
                                    if (pending.kind == "restore") PrismColors.Danger.copy(alpha = 0.30f) else PrismColors.Accent.copy(alpha = 0.30f),
                                    RoundedCornerShape(percent = 50),
                                )
                                .clickable {
                                    when {
                                        pending.kind == "restore" && !confirmingRestore -> confirmingRestore = true
                                        pending.record.encrypted && password.isBlank() -> Unit
                                        else -> runAction(pending, password.ifBlank { null })
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when {
                                    pending.kind == "restore" && !confirmingRestore -> "Continue"
                                    pending.kind == "restore" -> "Restore"
                                    else -> "Verify"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = PrismColors.TextPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveCard(backdrop: Backdrop, record: BackupRecord, onClick: () -> Unit) {
    GlassCard(
        backdrop = backdrop,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        contentPadding = 16.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Archive,
                contentDescription = null,
                tint = PrismColors.Accent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = record.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrismColors.TextPrimary,
                )
                Text(
                    text = "${Format.dateTime(record.createdAt)} - ${Format.bytes(record.sizeBytes)} - ${record.entryCount} partitions",
                    style = MaterialTheme.typography.labelMedium,
                    color = PrismColors.TextTertiary,
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = PrismColors.TextTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Badge(record.profile, PrismColors.AccentCool)
            if (record.encrypted) Badge("AES-256", PrismColors.Accent)
            if (record.compression != "none") Badge("Deflate", PrismColors.TextSecondary)
            if (record.verified == true) Badge("Verified", PrismColors.Success)
            if (!record.exists) Badge("Missing", PrismColors.Danger)
        }
    }
}

@Composable
private fun ArchiveDetailSheet(
    state: AppState,
    backdrop: Backdrop,
    record: BackupRecord,
    onClose: () -> Unit,
    onVerify: () -> Unit,
    onRestore: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary by produceState<ArchiveSummary?>(initialValue = null, record) {
        value = withContext(Dispatchers.IO) {
            runCatching { ArchiveIO.inspect(record.file) }.getOrNull()
        }
    }

    GlassSheet(
        backdrop = backdrop,
        title = "Archive",
        onDismiss = onClose,
        modifier = modifier,
    ) {
        Text(
            text = record.fileName,
            style = MaterialTheme.typography.titleMedium,
            color = PrismColors.TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${Format.dateTime(record.createdAt)} - ${Format.bytes(record.sizeBytes)}",
            style = MaterialTheme.typography.labelMedium,
            color = PrismColors.TextTertiary,
        )
        Spacer(Modifier.height(12.dp))
        HairLine()
        Spacer(Modifier.height(10.dp))
        SectionLabel("Contents")
        val entries = summary?.header?.entries.orEmpty()
        entries.take(6).forEach { entry ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = entry.name, style = MaterialTheme.typography.bodyMedium, color = PrismColors.TextSecondary)
                Text(text = Format.bytes(entry.rawSize), style = MaterialTheme.typography.labelMedium, color = PrismColors.TextTertiary)
            }
        }
        if (entries.size > 6) {
            Text(
                text = "+ ${entries.size - 6} more",
                style = MaterialTheme.typography.labelMedium,
                color = PrismColors.TextTertiary,
            )
        }
        if (summary != null && !summary!!.complete) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "No footer: this file was never completed, so it cannot be verified.",
                style = MaterialTheme.typography.labelMedium,
                color = PrismColors.Danger,
            )
        }
        Spacer(Modifier.height(14.dp))
        HairLine()
        Spacer(Modifier.height(6.dp))
        SheetAction(Icons.Filled.Verified, "Verify checksums", onVerify)
        SheetAction(Icons.Filled.Restore, "Restore to this device", onRestore, danger = true)
        SheetAction(Icons.Filled.Download, "Save a copy to Downloads", onExport)
        SheetAction(Icons.Filled.Share, "Share archive", onShare)
        SheetAction(Icons.Filled.Delete, "Delete archive", onDelete, danger = true)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SheetAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (danger) PrismColors.Danger else PrismColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (danger) PrismColors.Danger else PrismColors.TextPrimary,
        )
    }
}
