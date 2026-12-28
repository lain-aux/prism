package dev.lainaux.prism.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.core.Profiles
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.scaffold.GlasmioListPage
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSearchBar

@Composable
fun PartitionsScreen(
    state: AppState,
    contentPadding: PaddingValues,
    onBackup: () -> Unit = {},
) {
    val colors = LocalGlassColors.current
    var query by remember { mutableStateOf(TextFieldValue("")) }
    var active by remember { mutableStateOf(false) }
    val filtered = state.partitions.filter { partition ->
        query.text.isBlank() || partition.name.contains(query.text, ignoreCase = true)
    }

    // The floating action sits above the navigation bar and needs its own
    // height reserved in the list, so the last row is never behind it.
    val barHeight = contentPadding.calculateBottomPadding()
    val fabReserve = 96.dp
    val listPadding = PaddingValues(
        top = contentPadding.calculateTopPadding(),
        bottom = barHeight + fabReserve,
    )

    Box(Modifier.fillMaxSize()) {
    GlasmioListPage(contentPadding = listPadding) {
        if (!state.rootAvailable) {
            item {
                Spacer(Modifier.height(8.dp))
                RootGate(state)
            }
            item { Spacer(Modifier.height(24.dp)) }
            return@GlasmioListPage
        }

        item {
            GlasmioSearchBar(
                query = query,
                onQueryChange = { query = it },
                active = active,
                onActiveChange = { active = it },
                onClose = {
                    active = false
                    query = TextFieldValue("")
                },
                placeholder = "Search partitions",
                closeContentDescription = "Close search",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlasmioButton(onClick = { state.setAll(true) }, size = GlasmioButtonSize.Small) {
                    Text("All", style = MaterialTheme.typography.bodyMedium)
                }
                GlasmioButton(onClick = { state.setAll(false) }, size = GlasmioButtonSize.Small) {
                    Text("None", style = MaterialTheme.typography.bodyMedium)
                }
                GlasmioButton(
                    onClick = {
                        state.selected = Profiles.resolveFirmware(state.partitions).map { it.name }.toSet()
                        state.profileTitle = "Firmware"
                    },
                    size = GlasmioButtonSize.Small,
                ) {
                    Text("Firmware", style = MaterialTheme.typography.bodyMedium)
                }
                GlasmioButton(
                    onClick = { state.selectProfile(Profiles.builtIn.first()) },
                    size = GlasmioButtonSize.Small,
                    emphasis = GlassEmphasis.Prominent,
                ) {
                    Text("IMEI", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            GlasmioGroupedList(modifier = Modifier.padding(horizontal = 16.dp)) {
                filtered.forEachIndexed { index, partition ->
                    val checked = partition.name in state.selected
                    GlasmioListRow(
                        title = partition.name,
                        subtitle = partition.device,
                        detail = Format.bytes(partition.sizeBytes),
                        showTopSeparator = index > 0,
                        showDisclosure = false,
                        onClick = { state.toggle(partition.name) },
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

        item { Spacer(Modifier.height(24.dp)) }
    }

        if (state.rootAvailable) {
            val count = state.selectedPartitions.size
            GlasmioButton(
                onClick = onBackup,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = barHeight + 16.dp)
                    .fillMaxWidth(0.62f),
                enabled = count > 0,
                emphasis = GlassEmphasis.Prominent,
            ) {
                Text(
                    if (count == 0) "Select partitions" else "Back up $count - ${Format.bytes(state.selectedBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
