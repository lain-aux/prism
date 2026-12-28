package dev.lainaux.prism.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.lainaux.prism.core.BackupBus
import dev.lainaux.prism.ui.glass.FloatingNavBar
import dev.lainaux.prism.ui.glass.GlassCard
import dev.lainaux.prism.ui.glass.NavEntry
import dev.lainaux.prism.ui.glass.glass
import dev.lainaux.prism.ui.screens.ArchivesScreen
import dev.lainaux.prism.ui.screens.BackupScreen
import dev.lainaux.prism.ui.screens.PartitionsScreen
import dev.lainaux.prism.ui.screens.SettingsScreen
import dev.lainaux.prism.ui.theme.PrismColors
import kotlinx.coroutines.delay

private val navEntries = listOf(
    NavEntry("Backup", Icons.Filled.Storage),
    NavEntry("Partitions", Icons.Filled.Memory),
    NavEntry("Archives", Icons.Filled.Archive),
    NavEntry("Settings", Icons.Filled.Settings),
)

@Composable
fun PrismRoot(demo: Boolean = false) {
    val context = LocalContext.current
    val state = remember { AppState(context) }
    LaunchedEffect(Unit) { if (demo) state.loadDemo() else state.load() }
    val backupState by BackupBus.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    val backdrop = rememberLayerBackdrop {
        drawRect(PrismColors.Ink)
        drawContent()
    }

    LaunchedEffect(state.notice) {
        if (state.notice != null) {
            delay(3600)
            state.notice = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            PrismBackground()
            when (tab) {
                0 -> BackupScreen(
                    state = state,
                    backdrop = backdrop,
                    backupState = backupState,
                    onOpenPartitions = { tab = 1 },
                    onOpenArchives = { tab = 2 },
                )
                1 -> PartitionsScreen(state = state, backdrop = backdrop)
                2 -> ArchivesScreen(state = state, backdrop = backdrop)
                else -> SettingsScreen(state = state, backdrop = backdrop)
            }
        }

        FloatingNavBar(
            backdrop = backdrop,
            entries = navEntries,
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
        )

        AnimatedVisibility(
            visible = state.notice != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 6.dp, start = 24.dp, end = 24.dp),
        ) {
            Row(
                Modifier
                    .glass(
                        backdrop = backdrop,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(percent = 50),
                        tint = Color(0xE614161D),
                        blurRadius = 16.dp,
                        refraction = 12.dp,
                        lensAmount = 18.dp,
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.notice.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = PrismColors.TextPrimary,
                )
            }
        }

        val busy = state.busyMessage
        if (busy != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(backdrop = backdrop, modifier = Modifier.padding(40.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = PrismColors.Accent,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = busy,
                            style = MaterialTheme.typography.titleMedium,
                            color = PrismColors.TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrismBackground() {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF05060A),
                        Color(0xFF0A0F1E),
                        Color(0xFF05060A),
                    ),
                ),
            ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x446C8CFF), Color(0x00000000)),
                        center = androidx.compose.ui.geometry.Offset(180f, 220f),
                        radius = 900f,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x33FF7AB6), Color(0x00000000)),
                        center = androidx.compose.ui.geometry.Offset(900f, 1400f),
                        radius = 1000f,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x2A48E0C0), Color(0x00000000)),
                        center = androidx.compose.ui.geometry.Offset(120f, 1900f),
                        radius = 800f,
                    ),
                ),
        )
    }
}
