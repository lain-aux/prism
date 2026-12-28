package dev.lainaux.prism.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import dev.lainaux.prism.core.BackupRecord
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.core.RestoreCheck
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import kotlinx.coroutines.launch

@Composable
fun ArchivesScreen(state: AppState) {
    val colors = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var restoreTarget by remember { mutableStateOf<BackupRecord?>(null) }
    var restoreCheck by remember { mutableStateOf<RestoreCheck?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Archives", style = MaterialTheme.typography.headlineLarge, color = colors.content)
        Text(
            if (state.records.isEmpty()) {
                "Nothing backed up yet"
            } else {
                "${state.records.size} archives - ${Format.bytes(state.records.sumOf { it.sizeBytes })}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryContent,
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 130.dp),
        ) {
            items(state.records, key = { it.id }) { record ->
                GlasmioCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(4.dp)) {
                        GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                            GlasmioListRow(
                                title = record.fileName,
                                subtitle = Format.dateTime(record.createdAt),
                                detail = Format.bytes(record.sizeBytes),
                                showTopSeparator = false,
                                onClick = { open = if (open == record.id) null else record.id },
                            )
                        }
                        if (open == record.id) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                if (record.encrypted) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(colors.systemGray5, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        if (password.isEmpty()) {
                                            Text(
                                                "Archive password",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.tertiaryContent,
                                            )
                                        }
                                        BasicTextField(
                                            value = password,
                                            onValueChange = { password = it },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.content),
                                            cursorBrush = SolidColor(colors.accent),
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlasmioButton(
                                        onClick = {
                                            scope.launch {
                                                val check = state.preflight(record)
                                                restoreTarget = record
                                                restoreCheck = check
                                                if (!check.blocked && check.warnings.isEmpty()) {
                                                    state.restore(record, password.ifBlank { null }, null, force = true)
                                                        .onSuccess { state.notice = "Wrote ${it} partitions back" }
                                                        .onFailure { state.notice = "Restore failed: ${it.message}" }
                                                    restoreCheck = null
                                                    restoreTarget = null
                                                    state.refreshRecords()
                                                }
                                            }
                                        },
                                        size = GlasmioButtonSize.Small,
                                        destructive = true,
                                    ) {
                                        Text("Restore", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    GlasmioButton(
                                        onClick = {
                                            val secret = password.ifBlank { null }
                                            scope.launch {
                                                state.verify(record, secret)
                                                    .onSuccess { state.notice = "Verified ${it} partitions" }
                                                    .onFailure { state.notice = "Verify failed: ${it.message}" }
                                                state.refreshRecords()
                                            }
                                        },
                                        size = GlasmioButtonSize.Small,
                                    ) {
                                        Text("Verify", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    GlasmioButton(
                                        onClick = {
                                            scope.launch {
                                                state.exportToDownloads(record)
                                                    .onSuccess { state.notice = "Saved to $it" }
                                                    .onFailure { state.notice = "Save failed: ${it.message}" }
                                            }
                                        },
                                        size = GlasmioButtonSize.Small,
                                    ) {
                                        Text("Save", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    GlasmioButton(
                                        onClick = {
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
                                        size = GlasmioButtonSize.Small,
                                    ) {
                                        Text("Share", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    GlasmioButton(
                                        onClick = {
                                            state.deleteRecord(record)
                                            open = null
                                        },
                                        size = GlasmioButtonSize.Small,
                                        destructive = true,
                                    ) {
                                        Text("Delete", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                val check = restoreCheck
                                if (check != null && restoreTarget?.id == record.id) {
                                    Spacer(Modifier.height(10.dp))
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(
                                                (if (check.blocked) colors.destructive else Color(0xFFFF9F0A)).copy(alpha = 0.18f),
                                                RoundedCornerShape(12.dp),
                                            )
                                            .padding(12.dp),
                                    ) {
                                        Column {
                                            Text(
                                                if (check.blocked) "Restore refused" else "This is not the same device state",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (check.blocked) colors.destructive else Color(0xFFFF9F0A),
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            (check.refusals + check.warnings).forEach { line ->
                                                Text(
                                                    line,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colors.content,
                                                )
                                                Spacer(Modifier.height(4.dp))
                                            }
                                            if (check.blocked) {
                                                Text(
                                                    "Nothing was written. Restore this partition from recovery, where it is not mounted.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.secondaryContent,
                                                )
                                                Spacer(Modifier.height(8.dp))
                                                GlasmioButton(
                                                    onClick = { restoreCheck = null; restoreTarget = null },
                                                    size = GlasmioButtonSize.Small,
                                                ) {
                                                    Text("Close", style = MaterialTheme.typography.bodyMedium)
                                                }
                                            } else {
                                                Spacer(Modifier.height(8.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    GlasmioButton(
                                                        onClick = {
                                                            scope.launch {
                                                                state.restore(record, password.ifBlank { null }, null, force = true)
                                                                    .onSuccess { state.notice = "Wrote ${it} partitions back" }
                                                                    .onFailure { state.notice = "Restore failed: ${it.message}" }
                                                                restoreCheck = null
                                                                restoreTarget = null
                                                                state.refreshRecords()
                                                            }
                                                        },
                                                        size = GlasmioButtonSize.Small,
                                                        destructive = true,
                                                    ) {
                                                        Text("Restore anyway", style = MaterialTheme.typography.bodyMedium)
                                                    }
                                                    GlasmioButton(
                                                        onClick = { restoreCheck = null; restoreTarget = null },
                                                        size = GlasmioButtonSize.Small,
                                                    ) {
                                                        Text("Cancel", style = MaterialTheme.typography.bodyMedium)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "${record.entryCount} partitions - ${record.profile}" +
                                        if (record.compression != "none") " - Deflate" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.tertiaryContent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Suppress("unused")
private fun ArchiveTitle(record: BackupRecord): String = record.fileName
