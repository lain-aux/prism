package dev.lainaux.prism.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.R
import dev.lainaux.prism.core.BackupBus
import dev.lainaux.prism.ui.screens.ArchivesScreen
import dev.lainaux.prism.ui.screens.BackupScreen
import dev.lainaux.prism.ui.screens.PartitionsScreen
import dev.lainaux.prism.ui.screens.SettingsScreen
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem

private enum class PrismTab(val label: String, val symbol: SfSymbol) {
    Backup("Backup", SfSymbol.SquareStack),
    Partitions("Partitions", SfSymbol.Layers),
    Archives("Archives", SfSymbol.Download),
    Settings("Settings", SfSymbol.Gearshape),
}

@Composable
fun PrismRoot(demo: Boolean = false) {
    val context = LocalContext.current
    val state = remember { AppState(context) }
    LaunchedEffect(Unit) { if (demo) state.loadDemo() else state.load() }
    val backupState by BackupBus.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var compact by remember { mutableFloatStateOf(0f) }

    GlasmioTheme(isDark = true) {
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Image(
                    painter = painterResource(R.drawable.wallpaper),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            },
            overlayContent = {
                Box(Modifier.fillMaxSize()) {
                    when (PrismTab.entries[tab]) {
                        PrismTab.Backup -> BackupScreen(
                            state = state,
                            backupState = backupState,
                            onOpenPartitions = { tab = 1 },
                            onOpenArchives = { tab = 2 },
                        )
                        PrismTab.Partitions -> PartitionsScreen(state = state)
                        PrismTab.Archives -> ArchivesScreen(state = state)
                        PrismTab.Settings -> SettingsScreen(state = state)
                    }

                    GlasmioNavigationBar(
                        items = PrismTab.entries.map { GlasmioTabItem(it.ordinal, it.label, it.symbol) },
                        selectedKey = tab,
                        onSelected = { tab = it },
                        onExpand = { },
                        compactProgress = remember { mutableFloatStateOf(compact) },
                        compactSize = 60.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            },
        )
    }
}
