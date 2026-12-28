package dev.lainaux.prism.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.core.AppInfo
import dev.lainaux.prism.core.Compression
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.scaffold.GlasmioListPage
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSwitch

@Composable
fun SettingsScreen(state: AppState, contentPadding: PaddingValues) {
    val colors = LocalGlassColors.current
    val context = LocalContext.current
    var editingPassword by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(state.passwordDraft) }
    val version = remember { AppInfo.version(context) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        val label = uri.lastPathSegment?.substringAfterLast(':')?.takeIf { it.isNotBlank() } ?: "Chosen folder"
        state.setLocation(uri.toString(), label)
    }

    GlasmioListPage(contentPadding = contentPadding) {
        item { SectionTitle("Archive") }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "Compression",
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
                        title = "Password",
                        subtitle = if (state.encryptionEnabled) "Stored in the keystore" else "No password set",
                        detail = if (state.encryptionEnabled) "Change" else "Set",
                        onClick = {
                            editingPassword = !editingPassword
                            draft = ""
                        },
                    )
                    if (editingPassword) {
                        GlasmioListRow(
                            title = "",
                            showTopSeparator = true,
                            showDisclosure = false,
                            trailing = {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(colors.systemGray5, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    if (draft.isEmpty()) {
                                        Text(
                                            "New archive password",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.tertiaryContent,
                                        )
                                    }
                                    BasicTextField(
                                        value = draft,
                                        onValueChange = { draft = it },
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
                    GlasmioListRow(
                        title = "Ask every time",
                        subtitle = "Prompt before each backup instead of using the saved one",
                        showDisclosure = false,
                        trailing = {
                            GlasmioSwitch(
                                checked = state.askEveryTime,
                                onCheckedChange = { state.settings.askPasswordEveryTime = it },
                                enabled = state.encryptionEnabled,
                            )
                        },
                    )
                }
                if (editingPassword) {
                    Spacer(Modifier.height(8.dp))
                    GlasmioButton(
                        onClick = {
                            state.savePassword(draft)
                            editingPassword = false
                            draft = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = draft.isNotBlank(),
                    ) {
                        Text("Save password", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    GlasmioButton(
                        onClick = {
                            state.savePassword("")
                            editingPassword = false
                            draft = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        destructive = true,
                    ) {
                        Text("Remove password", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item { SectionTitle("Storage") }
        item {
            GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                GlasmioListRow(
                    title = "Backup location",
                    subtitle = state.locationLabel,
                    detail = "Change",
                    showTopSeparator = false,
                    onClick = { picker.launch(null) },
                )
                GlasmioListRow(
                    title = "Use app storage",
                    subtitle = "Archives stay in this app's private folder",
                    showDisclosure = false,
                    onClick = { state.setLocation(null, "App storage") },
                    trailing = {
                        GlasmioButton(onClick = { state.setLocation(null, "App storage") }, size = GlasmioButtonSize.Small) {
                            Text("Reset", style = MaterialTheme.typography.bodyMedium)
                        }
                    },
                )
            }
        }

        item { SectionTitle("About") }
        item {
            GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                GlasmioListRow(
                    title = "Prism",
                    detail = version,
                    showTopSeparator = false,
                    showDisclosure = false,
                )
            }
        }

        item { Spacer(Modifier.height(120.dp)) }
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
