package dev.lainaux.prism.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.core.RestoreCheck
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.scaffold.GlasmioListPage
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import kotlinx.coroutines.launch

@Composable
fun ArchivesScreen(state: AppState, contentPadding: PaddingValues) {
    val colors = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var restoreTarget by remember { mutableStateOf<String?>(null) }
    var restoreCheck by remember { mutableStateOf<RestoreCheck?>(null) }

    GlasmioListPage(contentPadding = contentPadding) {
        if (state.records.isEmpty()) {
            item {
                GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                    GlasmioListRow(
                        title = "No archives yet",
                        subtitle = "Backups you make show up here with their checksums.",
                        showTopSeparator = false,
                        showDisclosure = false,
                    )
                }
            }
        }

        items(state.records.size) { index ->
            val record = state.records[index]
            GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                GlasmioListRow(
                    title = record.fileName,
                    subtitle = "${Format.dateTime(record.createdAt)} - ${Format.bytes(record.sizeBytes)}" +
                        if (record.encrypted) " - locked" else "",
                    detail = "${record.entryCount} parts",
                    showTopSeparator = false,
                    onClick = { open = if (open == record.id) null else record.id },
                )
            }

            if (open == record.id) {
                Column(Modifier.padding(horizontal = 16.dp)) {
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
                                    if (!check.blocked && check.warnings.isEmpty()) {
                                        state.restore(record, password.ifBlank { null }, null, force = true)
                                            .onSuccess { state.notice = "Wrote $it partitions back" }
                                            .onFailure { state.notice = "Restore failed: ${it.message}" }
                                        state.refreshRecords()
                                    } else {
                                        restoreTarget = record.id
                                        restoreCheck = check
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
                                scope.launch {
                                    state.verify(record, password.ifBlank { null })
                                        .onSuccess { state.notice = "Verified $it partitions" }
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
                    if (check != null && restoreTarget == record.id) {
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
                                                        .onSuccess { state.notice = "Wrote $it partitions back" }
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
                }
            }
        }

        item { Spacer(Modifier.height(120.dp)) }
    }
}
