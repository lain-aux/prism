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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.core.Partition
import dev.lainaux.prism.core.Profiles
import dev.lainaux.prism.ui.AppState
import dev.lainaux.prism.ui.components.Badge
import dev.lainaux.prism.ui.components.GlassTextField
import dev.lainaux.prism.ui.components.ScreenHeader
import dev.lainaux.prism.ui.glass.GlassRow
import dev.lainaux.prism.ui.glass.glass
import dev.lainaux.prism.ui.theme.PrismColors

private val identityPartitions = setOf(
    "nvram", "nvdata", "persist", "prodnv", "protect1", "protect2", "modemst1", "modemst2", "fsg",
)

@Composable
fun PartitionsScreen(state: AppState, backdrop: Backdrop) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = state.partitions.filter { partition ->
        query.isBlank() || partition.name.contains(query, ignoreCase = true)
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        ScreenHeader(
            title = "Partitions",
            subtitle = "${state.partitions.size} found - ${state.selectedPartitions.size} selected - ${Format.bytes(state.selectedBytes)}",
        )
        Spacer(Modifier.height(14.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .glass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(18.dp),
                    tint = Color.White.copy(alpha = 0.05f),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = PrismColors.TextTertiary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            GlassTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Filter partitions",
                modifier = Modifier.weight(1f),
            )
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Clear",
                    tint = PrismColors.TextTertiary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { query = "" },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallChip(backdrop, "All", onClick = { state.setAll(true) })
            SmallChip(backdrop, "None", onClick = { state.setAll(false) })
            SmallChip(backdrop, "Firmware only", onClick = {
                state.selected = Profiles.resolveFirmware(state.partitions).map { it.name }.toSet()
                state.profileTitle = "Firmware"
            })
            SmallChip(backdrop, "Identity", onClick = {
                state.selectProfile(Profiles.builtIn.first())
            })
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            items(filtered, key = { it.name }) { partition ->
                PartitionRow(
                    backdrop = backdrop,
                    partition = partition,
                    checked = partition.name in state.selected,
                    onClick = { state.toggle(partition.name) },
                )
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        text = if (state.partitions.isEmpty()) {
                            "No partitions read. Root is required to list block devices."
                        } else {
                            "Nothing matches \"$query\"."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrismColors.TextTertiary,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallChip(backdrop: Backdrop, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .glass(
                backdrop = backdrop,
                shape = RoundedCornerShape(percent = 50),
                tint = Color.White.copy(alpha = 0.05f),
                blurRadius = 10.dp,
                refraction = 8.dp,
                lensAmount = 14.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = PrismColors.TextSecondary)
    }
}

@Composable
private fun PartitionRow(
    backdrop: Backdrop,
    partition: Partition,
    checked: Boolean,
    onClick: () -> Unit,
) {
    GlassRow(
        backdrop = backdrop,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        contentPadding = 14.dp,
    ) {
        Icon(
            imageVector = if (checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (checked) PrismColors.Accent else PrismColors.TextTertiary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = partition.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrismColors.TextPrimary,
                )
                if (partition.name in identityPartitions) {
                    Spacer(Modifier.width(8.dp))
                    Badge("IMEI", PrismColors.Warning)
                }
            }
            Text(
                text = partition.device,
                style = MaterialTheme.typography.labelSmall,
                color = PrismColors.TextTertiary,
            )
        }
        Text(
            text = Format.bytes(partition.sizeBytes),
            style = MaterialTheme.typography.labelMedium,
            color = PrismColors.TextSecondary,
        )
    }
}
