package dev.lainaux.prism.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.scaffold.GlasmioListPage
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import kotlinx.coroutines.launch

/**
 * Import is the mirror of the backup flow: choose a set, see what is inside,
 * then restore only what is selected. It is not a file browser.
 */
@Composable
fun ImportScreen(state: AppState, contentPadding: PaddingValues) {
    val colors = LocalGlassColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()
        scope.launch { state.openImportFile(uri, name, null) }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch { state.openImportFolder(uri) }
    }

    GlasmioListPage(contentPadding = contentPadding) {
        if (!state.rootAvailable) {
            item {
                Spacer(Modifier.height(8.dp))
                RootGate(state)
            }
            return@GlasmioListPage
        }

        item { SectionTitle("Open") }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                    GlasmioListRow(
                        title = "Choose a file",
                        subtitle = "A bundle (.tar.xz), a password-protected .zip, or an older Prism archive",
                        detail = "Browse",
                        showTopSeparator = false,
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                    )
                    GlasmioListRow(
                        title = "Choose a folder",
                        subtitle = "A set of .img files with its manifest",
                        detail = "Browse",
                        onClick = { folderPicker.launch(null) },
                    )
                }
                state.importSource?.let { source ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        source.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryContent,
                    )
                }
                state.importMessage?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(message, style = MaterialTheme.typography.bodySmall, color = colors.destructive)
                }
            }
        }

        if (state.importNeedsPassword) {
            item { SectionTitle("Password") }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                        GlasmioListRow(
                            title = "Bundle password",
                            subtitle = "This bundle is encrypted",
                            showTopSeparator = false,
                            showDisclosure = false,
                            trailing = {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(colors.systemGray5, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    if (password.isEmpty()) {
                                        Text(
                                            "Password",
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
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    GlasmioButton(
                        onClick = {
                            scope.launch { state.retryImportPassword(password) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = password.isNotBlank() && !state.importBusy,
                    ) {
                        Text("Open", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (state.importEntries.isNotEmpty()) {
            item { SectionTitle("Inside") }
            item {
                GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                    state.importEntries.forEachIndexed { index, name ->
                        val checked = name in state.importSelected
                        GlasmioListRow(
                            title = name,
                            subtitle = state.importManifest?.entries
                                ?.firstOrNull { it.name.removeSuffix("_a").removeSuffix("_b") == name.removeSuffix(".img") }
                                ?.let { "${it.name} - ${Format.bytes(it.rawSize)}" },
                            showTopSeparator = index > 0,
                            showDisclosure = false,
                            onClick = {
                                state.importSelected = if (checked) {
                                    state.importSelected - name
                                } else {
                                    state.importSelected + name
                                }
                            },
                            trailing = {
                                Box(
                                    Modifier
                                        .size(22.dp)
                                        .background(
                                            if (checked) colors.accent else Color.White.copy(alpha = 0.14f),
                                            CircleShape,
                                        ),
                                )
                            },
                        )
                    }
                }
            }

            if (state.importRefusals.isNotEmpty()) {
                item { WarningPanel("Restore refused", state.importRefusals, colors.destructive) }
            }
            if (state.importWarnings.isNotEmpty()) {
                item { WarningPanel("This is not the same device state", state.importWarnings, colors.accent) }
            }

            item {
                Spacer(Modifier.height(12.dp))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    GlasmioButton(
                        onClick = {
                            scope.launch {
                                val result = state.restoreImport(force = false)
                                result.exceptionOrNull()?.let { error ->
                                    if (error is dev.lainaux.prism.core.RestoreNeedsConfirmationException) {
                                        // The warning panel is already on screen; a second press confirms.
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        emphasis = GlassEmphasis.Prominent,
                        enabled = state.importSelected.isNotEmpty() && !state.importBusy,
                    ) {
                        Text(
                            if (state.importWarnings.isNotEmpty()) {
                                "Restore anyway (${state.importSelected.size})"
                            } else {
                                "Restore ${state.importSelected.size}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(120.dp)) }
    }
}

@Composable
private fun WarningPanel(title: String, lines: List<String>, color: Color) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
            GlasmioListRow(
                title = title,
                subtitle = lines.joinToString("\n"),
                showTopSeparator = false,
                showDisclosure = false,
                titleColor = color,
            )
        }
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
