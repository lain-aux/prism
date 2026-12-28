package dev.lainaux.prism.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.core.BackupProgress
import dev.lainaux.prism.core.BackupService
import dev.lainaux.prism.core.BackupState
import dev.lainaux.prism.core.Compression
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.core.Profiles
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioProgressView
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import kotlinx.coroutines.launch

@Composable
fun BackupScreen(
    state: AppState,
    backupState: BackupState,
    onOpenPartitions: () -> Unit,
    onOpenArchives: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalGlassColors.current
    val device = state.device

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Backup",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.content,
                )
                Text(
                    text = if (device == null) "Reading this device" else "${device.manufacturer} ${device.model}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryContent,
                )
            }
            GlasmioButton(
                onClick = { scope.launch { state.load() } },
                size = GlasmioButtonSize.Small,
            ) {
                Text("Refresh", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(16.dp))
        GlasmioCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = device?.model?.ifBlank { "This device" } ?: "Reading device",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.content,
                        )
                        Text(
                            text = if (device != null) {
                                "${device.codename} - Android ${device.androidRelease}"
                            } else {
                                "Waiting for root"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondaryContent,
                        )
                    }
                    Text(
                        text = if (state.rootAvailable) "Root" else "No root",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.rootAvailable) Color(0xFF30D158) else Color(0xFFFF9F0A),
                    )
                }
                Spacer(Modifier.height(12.dp))
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "Partitions",
                        detail = if (state.partitions.isEmpty()) "-" else "${state.partitions.size}",
                        showTopSeparator = false,
                    )
                    GlasmioListRow(
                        title = "Selected",
                        detail = "${state.selectedPartitions.size} - ${Format.bytes(state.selectedBytes)}",
                    )
                    GlasmioListRow(
                        title = "Profile",
                        detail = state.profileTitle,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "Quick profiles",
            style = MaterialTheme.typography.titleMedium,
            color = colors.content,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(Profiles.builtIn) { profile ->
                val selected = state.profileTitle == profile.title
                GlasmioButton(
                    onClick = { state.selectProfile(profile) },
                    emphasis = if (selected) GlassEmphasis.Prominent else GlassEmphasis.Regular,
                    size = GlasmioButtonSize.Small,
                ) {
                    Text(profile.title, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "Archive",
            style = MaterialTheme.typography.titleMedium,
            color = colors.content,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        GlasmioCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Compression", style = MaterialTheme.typography.titleMedium, color = colors.content)
                Spacer(Modifier.height(10.dp))
                GlasmioSegmentedControl(
                    items = Compression.entries.map { it to it.label },
                    selected = state.compression,
                    onSelected = { value ->
                        state.compression = value
                        state.settings.compression = value
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.compression.detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryContent,
                )
                Spacer(Modifier.height(8.dp))
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "Password protection",
                        subtitle = "AES-256-GCM, key from PBKDF2",
                        showTopSeparator = false,
                        trailing = {
                            GlasmioSwitch(
                                checked = state.encrypt,
                                onCheckedChange = {
                                    state.encrypt = it
                                    state.settings.encryptByDefault = it
                                },
                            )
                        },
                    )
                }
                if (state.encrypt) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(colors.systemGray5, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (state.password.isEmpty()) {
                            Text(
                                "Archive password",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.tertiaryContent,
                            )
                        }
                        BasicTextField(
                            value = state.password,
                            onValueChange = { state.password = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.content),
                            cursorBrush = SolidColor(colors.accent),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "No recovery: a lost password leaves the archive closed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFF9F0A),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        GlasmioButton(
            onClick = { state.startBackup() },
            modifier = Modifier.fillMaxWidth(),
            emphasis = GlassEmphasis.Prominent,
            enabled = state.selectedPartitions.isNotEmpty() &&
                backupState !is BackupState.Running &&
                state.rootAvailable &&
                (!state.encrypt || state.password.isNotBlank()),
        ) {
            Text("Start backup", style = MaterialTheme.typography.titleMedium)
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlasmioButton(onClick = onOpenPartitions, modifier = Modifier.weight(1f)) {
                Text("Partitions", style = MaterialTheme.typography.bodyMedium)
            }
            GlasmioButton(onClick = onOpenArchives, modifier = Modifier.weight(1f)) {
                Text("Archives", style = MaterialTheme.typography.bodyMedium)
            }
        }

        when (backupState) {
            is BackupState.Running -> {
                Spacer(Modifier.height(16.dp))
                GlasmioCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Writing ${backupState.progress.entryName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.content,
                        )
                        Spacer(Modifier.height(8.dp))
                        GlasmioProgressView(
                            progress = backupState.progress.fraction,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${Format.bytes(backupState.progress.bytesDone)} of ${Format.bytes(backupState.progress.bytesTotal)} - ${Format.rate(backupState.progress.bytesPerSecond)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondaryContent,
                        )
                        Spacer(Modifier.height(10.dp))
                        GlasmioButton(
                            onClick = { BackupService.cancel(context) },
                            modifier = Modifier.fillMaxWidth(),
                            destructive = true,
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            is BackupState.Finished -> {
                Spacer(Modifier.height(16.dp))
                ResultLine(
                    title = "Backup complete",
                    detail = "${backupState.record.fileName} - ${Format.bytes(backupState.record.sizeBytes)}",
                    good = true,
                )
            }
            is BackupState.Failed -> {
                Spacer(Modifier.height(16.dp))
                ResultLine(title = "Backup failed", detail = backupState.message, good = false)
            }
            BackupState.Cancelled -> {
                Spacer(Modifier.height(16.dp))
                ResultLine(title = "Backup cancelled", detail = "Nothing was written", good = false)
            }
            BackupState.Idle -> Unit
        }

        Spacer(Modifier.height(120.dp))
    }
}

@Composable
private fun ResultLine(title: String, detail: String, good: Boolean) {
    val colors = LocalGlassColors.current
    GlasmioCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (good) Color(0xFF30D158) else colors.destructive)
            Text(detail, style = MaterialTheme.typography.labelMedium, color = colors.secondaryContent)
        }
    }
}

@Composable
fun ProgressLine(progress: BackupProgress) {
    GlasmioProgressView(progress = progress.fraction, modifier = Modifier.fillMaxWidth())
}
