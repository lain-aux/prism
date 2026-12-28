package dev.lainaux.prism.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.core.AppInfo
import dev.lainaux.prism.core.Compression
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSwitch

@Composable
fun SettingsScreen(state: AppState) {
    val colors = LocalGlassColors.current
    val context = LocalContext.current
    val outputDir = remember { state.settings.outputDir(context) }
    val version = remember { AppInfo.version(context) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Settings", style = MaterialTheme.typography.headlineLarge, color = colors.content)
        Text(
            "Defaults for every archive",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryContent,
        )
        Spacer(Modifier.height(16.dp))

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
                Spacer(Modifier.height(12.dp))
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "Encrypt by default",
                        subtitle = "Ask for a password on every backup",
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
                    GlasmioListRow(
                        title = "Verify after backup",
                        subtitle = "Re-read and compare checksums",
                        trailing = {
                            GlasmioSwitch(
                                checked = state.settings.verifyAfterBackup,
                                onCheckedChange = { state.settings.verifyAfterBackup = it },
                            )
                        },
                    )
                    GlasmioListRow(
                        title = "Keep the device awake",
                        subtitle = "Hold a wake lock while writing",
                        trailing = {
                            GlasmioSwitch(
                                checked = state.settings.keepScreenOn,
                                onCheckedChange = { state.settings.keepScreenOn = it },
                            )
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        GlasmioCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Storage", style = MaterialTheme.typography.titleMedium, color = colors.content)
                Text(
                    outputDir.absolutePath,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.tertiaryContent,
                )
                Spacer(Modifier.height(10.dp))
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "Archives",
                        detail = "${state.records.size} - ${Format.bytes(state.records.sumOf { it.sizeBytes })}",
                        showTopSeparator = false,
                    )
                    GlasmioListRow(
                        title = "Save a copy",
                        subtitle = "Puts an archive in Download/Prism",
                        detail = "Downloads",
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        GlasmioCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Prism $version", style = MaterialTheme.typography.titleMedium, color = colors.content)
                    Text("PRISM-ARC1", style = MaterialTheme.typography.labelMedium, color = colors.tertiaryContent)
                }
                Spacer(Modifier.height(10.dp))
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    GlasmioListRow(title = "Cipher", detail = "AES-256-GCM", showTopSeparator = false)
                    GlasmioListRow(title = "Key", detail = "PBKDF2, 210k rounds")
                    GlasmioListRow(title = "Integrity", detail = "SHA-256 per partition")
                    GlasmioListRow(title = "Glass", detail = "Glasmio")
                }
            }
        }

        Spacer(Modifier.height(130.dp))
    }
}
