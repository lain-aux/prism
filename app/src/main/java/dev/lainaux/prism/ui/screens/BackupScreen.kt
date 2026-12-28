package dev.lainaux.prism.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.core.BackupState
import dev.lainaux.prism.core.Compression
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.core.Profiles
import dev.lainaux.prism.core.RootState
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.scaffold.GlasmioListPage
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioProgressView
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSwitch

@Composable
fun BackupScreen(
    state: AppState,
    backupState: BackupState,
    contentPadding: PaddingValues,
    onOpenPartitions: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = LocalGlassColors.current
    var asking by remember { mutableStateOf(false) }
    var typedPassword by remember { mutableStateOf("") }
    val running = backupState is BackupState.Running

    GlasmioListPage(contentPadding = contentPadding) {
        if (!state.rootAvailable) {
            item {
                Spacer(Modifier.height(8.dp))
                RootGate(state)
                Spacer(Modifier.height(4.dp))
            }
        }

        item { SectionTitle("This device") }
        item {
            GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                GlasmioListRow(
                    title = "Model",
                    detail = state.device?.model?.ifBlank { "-" } ?: "-",
                    showTopSeparator = false,
                )
                GlasmioListRow(
                    title = "Android",
                    detail = state.device?.let { "${it.androidRelease} (API ${it.sdk})" } ?: "-",
                )
                GlasmioListRow(
                    title = "Partitions",
                    subtitle = when (state.rootState) {
                        RootState.Granted -> "Root granted"
                        RootState.Denied -> "Root refused"
                        RootState.Missing -> "No root manager"
                        RootState.Unknown -> "Root not requested"
                    },
                    detail = "${state.selectedPartitions.size} selected - ${Format.bytes(state.selectedBytes)}",
                    onClick = onOpenPartitions,
                )
            }
        }

        item { SectionTitle("Profile") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Profiles.builtIn) { profile ->
                    GlasmioButton(
                        onClick = { state.selectProfile(profile) },
                        emphasis = if (state.profileTitle == profile.title) GlassEmphasis.Prominent else GlassEmphasis.Regular,
                        size = GlasmioButtonSize.Small,
                    ) {
                        Text(profile.title, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item { SectionTitle("Archive") }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "Compression",
                        detail = state.compression.label,
                        showTopSeparator = false,
                        showDisclosure = false,
                        trailing = {
                            GlasmioSegmentedControl(
                                items = Compression.entries.map { it to it.label },
                                selected = state.compression,
                                onSelected = { value ->
                                    state.compression = value
                                    state.settings.compression = value
                                },
                                height = 30.dp,
                            )
                        },
                    )
                    GlasmioListRow(
                        title = "One file",
                        subtitle = "Pack the images into a single .tar.xz, or a .zip when a password is set",
                        showDisclosure = false,
                        trailing = {
                            GlasmioSwitch(
                                checked = state.bundle,
                                onCheckedChange = { state.bundle = it; state.settings.bundle = it },
                            )
                        },
                    )
                    GlasmioListRow(
                        title = "Password",
                        detail = if (state.encryptionEnabled) "Set" else "Not set",
                        subtitle = if (state.askEveryTime) "Asks every time" else null,
                        onClick = onOpenSettings,
                    )
                    GlasmioListRow(
                        title = "Save to",
                        detail = state.locationLabel,
                        onClick = onOpenSettings,
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(12.dp))
            GlasmioButton(
                onClick = {
                    if (state.askEveryTime) {
                        asking = true
                    } else {
                        state.startBackup()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                emphasis = GlassEmphasis.Prominent,
                enabled = state.selectedPartitions.isNotEmpty() && !running && state.rootAvailable,
            ) {
                Text("Start backup", style = MaterialTheme.typography.titleMedium)
            }
        }

        if (asking) {
            item {
                Spacer(Modifier.height(12.dp))
                GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                    GlasmioListRow(
                        title = "Archive password",
                        showTopSeparator = false,
                        showDisclosure = false,
                        trailing = {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .background(colors.systemGray5, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                if (typedPassword.isEmpty()) {
                                    Text(
                                        "Password",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.tertiaryContent,
                                    )
                                }
                                BasicTextField(
                                    value = typedPassword,
                                    onValueChange = { typedPassword = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.content),
                                    cursorBrush = SolidColor(colors.accent),
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlasmioButton(
                        onClick = {
                            state.startBackup(promptedPassword = typedPassword)
                            asking = false
                            typedPassword = ""
                        },
                        modifier = Modifier.weight(1f),
                        emphasis = GlassEmphasis.Prominent,
                        enabled = typedPassword.isNotBlank(),
                    ) {
                        Text("Encrypt and start", style = MaterialTheme.typography.bodyMedium)
                    }
                    GlasmioButton(
                        onClick = { asking = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        when (backupState) {
            is BackupState.Running -> item {
                Spacer(Modifier.height(14.dp))
                GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                    GlasmioListRow(
                        title = "Writing ${backupState.progress.entryName}",
                        subtitle = "${Format.bytes(backupState.progress.bytesDone)} of ${Format.bytes(backupState.progress.bytesTotal)} - ${Format.rate(backupState.progress.bytesPerSecond)}",
                        showTopSeparator = false,
                        showDisclosure = false,
                        trailing = {
                            GlasmioProgressView(
                                progress = backupState.progress.fraction,
                                modifier = Modifier.fillMaxWidth(0.6f),
                            )
                        },
                    )
                }
            }
            is BackupState.Finished -> item {
                Spacer(Modifier.height(14.dp))
                StatusRow(
                    title = "Backup complete",
                    detail = buildString {
                        append(backupState.record.fileName)
                        append(" - ")
                        append(Format.bytes(backupState.record.sizeBytes))
                        append("\n")
                        append(backupState.destination ?: "Kept in app storage")
                    },
                    good = true,
                )
            }
            is BackupState.Failed -> item {
                Spacer(Modifier.height(14.dp))
                StatusRow(title = "Backup failed", detail = backupState.message, good = false)
            }
            BackupState.Cancelled -> item {
                Spacer(Modifier.height(14.dp))
                StatusRow(title = "Backup cancelled", detail = "Nothing was written", good = false)
            }
            BackupState.Idle -> Unit
        }

        item { Spacer(Modifier.height(120.dp)) }
    }
}

@Composable
private fun StatusRow(title: String, detail: String, good: Boolean) {
    val colors = LocalGlassColors.current
    GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
        GlasmioListRow(
            title = title,
            subtitle = detail,
            showTopSeparator = false,
            showDisclosure = false,
            titleColor = if (good) colors.content else colors.destructive,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = LocalGlassColors.current.tertiaryContent,
        modifier = Modifier.padding(start = 32.dp, top = 18.dp, bottom = 6.dp),
    )
}
