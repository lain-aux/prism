package dev.lainaux.prism.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.lainaux.prism.core.BackupBus
import dev.lainaux.prism.ui.screens.ArchivesScreen
import dev.lainaux.prism.ui.screens.BackupScreen
import dev.lainaux.prism.ui.screens.ImportScreen
import dev.lainaux.prism.ui.screens.PartitionsScreen
import dev.lainaux.prism.ui.screens.SettingsScreen
import kotlinx.coroutines.launch
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioScaffold
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioTopBar

private enum class PrismTab(val label: String, val symbol: SfSymbol) {
    Backup("Backup", SfSymbol.SquareStack),
    Partitions("Partitions", SfSymbol.Layers),
    Archives("Archives", SfSymbol.Download),
    Import("Import", SfSymbol.DownloadFilled),
    Settings("Settings", SfSymbol.Gearshape),
}

/** The page background: dark, with nothing to sample but its own material. */
private val PrismBackground = Color(0xFF07080B)

@Composable
fun PrismRoot(demo: Boolean = false) {
    val context = LocalContext.current
    val state = remember { AppState(context) }
    LaunchedEffect(Unit) { if (demo) state.loadDemo() else state.load() }
    val backupState by BackupBus.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val compact = remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    GlasmioTheme(isDark = true) {
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledColor = PrismBackground,
            overlayContent = {
                val current = PrismTab.entries[tab]
                // The header is in the layout, not in the scaffold's top slot.
                // The slot measured the bar but handed the content a top padding
                // of zero, so the first row of every screen drew under the
                // title. A column cannot overlap: the bar takes its own space,
                // including the system's top inset, and the page gets the rest.
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top),
                        ),
                    ) {
                        GlasmioTopBar(
                            title = current.label,
                            subtitle = when (current) {
                                PrismTab.Backup -> state.device?.let { "${it.manufacturer} ${it.model}" }
                                PrismTab.Partitions -> "${state.selectedPartitions.size} of ${state.partitions.size} selected"
                                PrismTab.Archives -> if (state.records.isEmpty()) null else "${state.records.size} backups"
                                PrismTab.Import -> if (state.importEntries.isEmpty()) null else "${state.importEntries.size} images"
                                PrismTab.Settings -> null
                            },
                        )
                    }
                    GlasmioScaffold(
                    modifier = Modifier.weight(1f),
                    bottomBar = {
                        GlasmioNavigationBar(
                            items = PrismTab.entries.map { GlasmioTabItem(it.ordinal, it.label, it.symbol) },
                            selectedKey = tab,
                            onSelected = { tab = it },
                            onExpand = { },
                            compactProgress = compact,
                            compactSize = 60.dp,
                            // Same rule at the bottom: the floating bar clears the
                            // gesture handle by the system's inset, not by a guess.
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    },
                ) { padding ->
                    when (current) {
                        PrismTab.Backup -> BackupScreen(
                            state = state,
                            backupState = backupState,
                            contentPadding = padding,
                            onOpenPartitions = { tab = 1 },
                            onOpenSettings = { tab = 4 },
                        )
                        PrismTab.Partitions -> PartitionsScreen(
                            state = state,
                            contentPadding = padding,
                            onBackup = {
                                tab = 0
                                if (!state.askEveryTime) scope.launch { state.startBackup() }
                            },
                        )
                        PrismTab.Archives -> ArchivesScreen(state = state, contentPadding = padding)
                        PrismTab.Import -> ImportScreen(state = state, contentPadding = padding)
                        PrismTab.Settings -> SettingsScreen(state = state, contentPadding = padding)
                    }
                }
                }
            },
        )
    }
}
