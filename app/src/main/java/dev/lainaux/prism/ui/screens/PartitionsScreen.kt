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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.core.Profiles
import dev.lainaux.prism.ui.AppState
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow

@Composable
fun PartitionsScreen(state: AppState) {
    val colors = LocalGlassColors.current
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Partitions", style = MaterialTheme.typography.headlineLarge, color = colors.content)
        Text(
            "${state.partitions.size} found - ${state.selectedPartitions.size} selected - ${Format.bytes(state.selectedBytes)}",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryContent,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 130.dp),
        ) {
            items(state.partitions, key = { it.name }) { partition ->
                val checked = partition.name in state.selected
                GlasmioCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { state.toggle(partition.name) },
                ) {
                    GlasmioGroupedList(modifier = Modifier.fillMaxWidth()) {
                        GlasmioListRow(
                            title = partition.name,
                            subtitle = partition.device,
                            detail = Format.bytes(partition.sizeBytes),
                            showTopSeparator = false,
                            showDisclosure = false,
                            trailing = {
                                Box(
                                    Modifier
                                        .size(22.dp)
                                        .background(
                                            if (checked) colors.accent else Color.White.copy(alpha = 0.16f),
                                            CircleShape,
                                        ),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
