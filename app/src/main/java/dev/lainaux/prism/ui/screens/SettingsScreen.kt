package dev.lainaux.prism.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.StatFs
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.lainaux.prism.core.AppInfo
import dev.lainaux.prism.core.Compression
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.ui.AppState
import dev.lainaux.prism.ui.components.HairLine
import dev.lainaux.prism.ui.components.InfoRow
import dev.lainaux.prism.ui.components.ScreenHeader
import dev.lainaux.prism.ui.components.SectionLabel
import dev.lainaux.prism.ui.components.SegmentedControl
import dev.lainaux.prism.ui.components.ToggleRow
import dev.lainaux.prism.ui.glass.GlassCard
import dev.lainaux.prism.ui.theme.PrismColors

@Composable
fun SettingsScreen(state: AppState, backdrop: Backdrop) {
    val context = LocalContext.current
    val outputDir = remember { state.settings.outputDir(context) }
    val freeBytes = remember(outputDir) {
        runCatching { StatFs(outputDir.absolutePath).availableBytes }.getOrDefault(0L)
    }
    val version = remember { AppInfo.version(context) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        ScreenHeader(title = "Settings", subtitle = "Defaults for every archive")
        Spacer(Modifier.height(18.dp))

        SectionLabel("Archive defaults")
        GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Compression",
                style = MaterialTheme.typography.titleMedium,
                color = PrismColors.TextPrimary,
            )
            Spacer(Modifier.height(10.dp))
            SegmentedControl(
                options = Compression.entries.map { it.label },
                selectedIndex = Compression.entries.indexOf(state.compression),
                onSelect = { index ->
                    state.compression = Compression.entries[index]
                    state.settings.compression = state.compression
                },
            )
            Spacer(Modifier.height(6.dp))
            HairLine()
            ToggleRow(
                title = "Encrypt by default",
                subtitle = "Ask for a password on every backup",
                checked = state.encrypt,
                onCheckedChange = {
                    state.encrypt = it
                    state.settings.encryptByDefault = it
                },
                icon = Icons.Filled.Lock,
            )
            ToggleRow(
                title = "Verify after backup",
                subtitle = "Re-read the archive and compare checksums",
                checked = state.settings.verifyAfterBackup,
                onCheckedChange = { state.settings.verifyAfterBackup = it },
                icon = Icons.Filled.Verified,
            )
            ToggleRow(
                title = "Keep the device awake",
                subtitle = "Hold a wake lock while an archive is written",
                checked = state.settings.keepScreenOn,
                onCheckedChange = { state.settings.keepScreenOn = it },
                icon = Icons.Filled.DarkMode,
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("Storage")
        GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.FolderZip,
                    contentDescription = null,
                    tint = PrismColors.AccentCool,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Archives live in app storage",
                        style = MaterialTheme.typography.titleMedium,
                        color = PrismColors.TextPrimary,
                    )
                    Text(
                        text = outputDir.absolutePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrismColors.TextTertiary,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HairLine()
            Spacer(Modifier.height(8.dp))
            InfoRow("Free space", Format.bytes(freeBytes))
            InfoRow("Archives", "${state.records.size} - ${Format.bytes(state.records.sumOf { it.sizeBytes })}")
            Text(
                text = "Use Save a copy to put an archive in Downloads, where other apps and your PC can reach it.",
                style = MaterialTheme.typography.labelSmall,
                color = PrismColors.TextTertiary,
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("About")
        GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = PrismColors.Accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Prism $version",
                        style = MaterialTheme.typography.titleMedium,
                        color = PrismColors.TextPrimary,
                    )
                    Text(
                        text = "Partition backups, on glass.",
                        style = MaterialTheme.typography.labelMedium,
                        color = PrismColors.TextTertiary,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HairLine()
            Spacer(Modifier.height(8.dp))
            InfoRow("Container", "PRISM-ARC1")
            InfoRow("Cipher", "AES-256-GCM, 4 MB chunks")
            InfoRow("Key", "PBKDF2-HMAC-SHA256, 210k rounds")
            InfoRow("Integrity", "SHA-256 per partition")
            InfoRow("Glass", "Kyant Backdrop")
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/lain-aux/prism")),
                            )
                        }
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = PrismColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Source on GitHub",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrismColors.Accent,
                )
            }
        }

        Spacer(Modifier.height(110.dp))
        Box(Modifier.fillMaxWidth())
    }
}
