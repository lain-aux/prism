package dev.lainaux.prism.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.weight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.lainaux.prism.ui.glass.GlassBar
import dev.lainaux.prism.ui.glass.GlassCard
import dev.lainaux.prism.ui.theme.PrismColors

private data class NavItem(val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("Backup", Icons.Filled.Storage),
    NavItem("Partitions", Icons.Filled.Memory),
    NavItem("Archives", Icons.Filled.Archive),
    NavItem("Settings", Icons.Filled.Settings),
)

@Composable
fun PrismRoot() {
    val backdrop = rememberLayerBackdrop {
        drawRect(PrismColors.Ink)
        drawContent()
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            PrismBackground()
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = navItems[tab].label,
                    style = MaterialTheme.typography.displayLarge,
                    color = PrismColors.TextPrimary,
                )
                Spacer(Modifier.height(24.dp))
                GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Prism",
                        style = MaterialTheme.typography.titleLarge,
                        color = PrismColors.TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Partition backups, on glass.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrismColors.TextSecondary,
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }

        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            GlassBar(backdrop = backdrop) {
                navItems.forEachIndexed { index, item ->
                    NavButton(
                        item = item,
                        selected = tab == index,
                        onClick = { tab = index },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NavButton(
    item: NavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = if (selected) PrismColors.Accent else PrismColors.TextTertiary,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun PrismBackground() {
    val base = Brush.linearGradient(
        colors = listOf(
            Color(0xFF07080C),
            Color(0xFF0A0E1A),
            Color(0xFF07080C),
        )
    )
    val glowA = remember {
        Brush.radialGradient(
            colors = listOf(Color(0x556C8CFF), Color(0x00000000)),
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(base)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(glowA)
        )
    }
}
