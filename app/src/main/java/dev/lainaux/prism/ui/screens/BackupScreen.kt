package dev.lainaux.prism.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch
import dev.lainaux.prism.core.BackupProfile
import dev.lainaux.prism.core.BackupProgress
import dev.lainaux.prism.core.BackupService
import dev.lainaux.prism.core.BackupState
import dev.lainaux.prism.core.Compression
import dev.lainaux.prism.core.Format
import dev.lainaux.prism.core.ProfileIcon
import dev.lainaux.prism.core.Profiles
import dev.lainaux.prism.ui.AppState
import dev.lainaux.prism.ui.components.Badge
import dev.lainaux.prism.ui.components.GlassTextField
import dev.lainaux.prism.ui.components.HairLine
import dev.lainaux.prism.ui.components.InfoRow
import dev.lainaux.prism.ui.components.ProgressBar
import dev.lainaux.prism.ui.components.ScreenHeader
import dev.lainaux.prism.ui.components.SectionLabel
import dev.lainaux.prism.ui.components.SegmentedControl
import dev.lainaux.prism.ui.components.ToggleRow
import dev.lainaux.prism.ui.glass.GlassButton
import dev.lainaux.prism.ui.glass.GlassCard
import dev.lainaux.prism.ui.glass.GlassIconButton
import dev.lainaux.prism.ui.glass.glass
import dev.lainaux.prism.ui.theme.PrismColors

fun iconForProfile(icon: ProfileIcon): ImageVector = when (icon) {
    ProfileIcon.IDENTITY -> Icons.Filled.Fingerprint
    ProfileIcon.BOOT -> Icons.Filled.Bolt
    ProfileIcon.MODEM -> Icons.Filled.CellTower
    ProfileIcon.SYSTEM -> Icons.Filled.Layers
    ProfileIcon.ALL -> Icons.Filled.SelectAll
    ProfileIcon.CUSTOM -> Icons.Filled.Tune
}

@Composable
fun BackupScreen(
    state: AppState,
    backdrop: Backdrop,
    backupState: BackupState,
    onOpenPartitions: () -> Unit,
    onOpenArchives: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val device = state.device
    val subtitle = when {
        device == null -> "Reading this device"
        else -> "${device.manufacturer} ${device.model} - ${device.codename}"
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        ScreenHeader(
            title = "Backup",
            subtitle = subtitle,
            trailing = {
                GlassIconButton(
                    backdrop = backdrop,
                    icon = Icons.Filled.Refresh,
                    contentDescription = "Re-read partitions",
                    onClick = { scope.launch { state.load() } },
                )
            },
        )
        Spacer(Modifier.height(18.dp))

        GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Storage,
                    contentDescription = null,
                    tint = PrismColors.Accent,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = device?.model?.ifBlank { "This device" } ?: "Reading device",
                        style = MaterialTheme.typography.titleLarge,
                        color = PrismColors.TextPrimary,
                    )
                    Text(
                        text = if (device != null) {
                            "Android ${device.androidRelease} - API ${device.sdk}"
                        } else {
                            "Waiting for root"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = PrismColors.TextTertiary,
                    )
                }
                if (state.rootAvailable) {
                    Badge("Root", PrismColors.Success)
                } else {
                    Badge("No root", PrismColors.Warning)
                }
            }
            Spacer(Modifier.height(12.dp))
            HairLine()
            Spacer(Modifier.height(8.dp))
            InfoRow("Partitions", if (state.partitions.isEmpty()) "-" else "${state.partitions.size} found")
            InfoRow("Selected", "${state.selectedPartitions.size} - ${Format.bytes(state.selectedBytes)}")
            InfoRow("Profile", state.profileTitle)
        }

        Spacer(Modifier.height(20.dp))
        SectionLabel("Quick profiles")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(Profiles.builtIn) { profile ->
                ProfileChip(
                    backdrop = backdrop,
                    profile = profile,
                    selected = state.profileTitle == profile.title,
                    onClick = { state.selectProfile(profile) },
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("Archive")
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
            Spacer(Modifier.height(10.dp))
            Text(
                text = state.compression.detail,
                style = MaterialTheme.typography.labelMedium,
                color = PrismColors.TextTertiary,
            )
            Spacer(Modifier.height(6.dp))
            HairLine()
            ToggleRow(
                title = "Password protection",
                subtitle = "AES-256-GCM, key from PBKDF2",
                checked = state.encrypt,
                onCheckedChange = {
                    state.encrypt = it
                    state.settings.encryptByDefault = it
                },
                icon = Icons.Filled.Lock,
            )
            if (state.encrypt) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    GlassTextField(
                        value = state.password,
                        onValueChange = { state.password = it },
                        placeholder = "Archive password",
                        password = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = "There is no recovery. If the password is lost, the archive stays closed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrismColors.Warning,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        GlassButton(
            backdrop = backdrop,
            label = if (backupState is BackupState.Running) "Backup running" else "Start backup",
            icon = Icons.Filled.Shield,
            onClick = { state.startBackup() },
            enabled = state.selectedPartitions.isNotEmpty() &&
                backupState !is BackupState.Running &&
                state.rootAvailable &&
                (!state.encrypt || state.password.isNotBlank()),
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.selectedPartitions.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Pick a profile or choose partitions below.",
                style = MaterialTheme.typography.labelMedium,
                color = PrismColors.TextTertiary,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                backdrop = backdrop,
                label = "Partitions",
                onClick = onOpenPartitions,
                enabled = true,
                height = 48.dp,
                modifier = Modifier.weight(1f),
            )
            GlassButton(
                backdrop = backdrop,
                label = "Archives",
                onClick = onOpenArchives,
                enabled = true,
                height = 48.dp,
                modifier = Modifier.weight(1f),
            )
        }

        when (backupState) {
            is BackupState.Running -> {
                Spacer(Modifier.height(18.dp))
                RunningCard(
                    backdrop = backdrop,
                    progress = backupState.progress,
                    fileName = backupState.fileName,
                    onCancel = { BackupService.cancel(context) },
                )
            }
            is BackupState.Finished -> {
                Spacer(Modifier.height(18.dp))
                ResultCard(
                    backdrop = backdrop,
                    title = "Backup complete",
                    detail = "${backupState.record.fileName} - ${Format.bytes(backupState.record.sizeBytes)}",
                    success = true,
                )
            }
            is BackupState.Failed -> {
                Spacer(Modifier.height(18.dp))
                ResultCard(backdrop = backdrop, title = "Backup failed", detail = backupState.message, success = false)
            }
            BackupState.Cancelled -> {
                Spacer(Modifier.height(18.dp))
                ResultCard(backdrop = backdrop, title = "Backup cancelled", detail = "Nothing was written", success = false)
            }
            BackupState.Idle -> Unit
        }

        if (state.records.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            SectionLabel("Recent archives")
            state.records.take(3).forEach { record ->
                GlassCard(
                    backdrop = backdrop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    contentPadding = 16.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = record.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                color = PrismColors.TextPrimary,
                            )
                            Text(
                                text = "${Format.dateTime(record.createdAt)} - ${Format.bytes(record.sizeBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PrismColors.TextTertiary,
                            )
                        }
                        if (record.encrypted) Badge("Locked", PrismColors.Accent)
                    }
                }
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun ProfileChip(
    backdrop: Backdrop,
    profile: BackupProfile,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .width(150.dp)
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = if (selected) PrismColors.Accent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.05f),
                blurRadius = 14.dp,
                refraction = 12.dp,
                lensAmount = 20.dp,
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Icon(
            imageVector = iconForProfile(profile.icon),
            contentDescription = null,
            tint = if (selected) PrismColors.TextPrimary else PrismColors.TextSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = profile.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = PrismColors.TextPrimary,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = profile.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = PrismColors.TextTertiary,
            maxLines = 2,
        )
    }
}

@Composable
fun RunningCard(backdrop: Backdrop, progress: BackupProgress, fileName: String, onCancel: () -> Unit) {
    GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Writing ${progress.entryName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrismColors.TextPrimary,
                )
                Text(
                    text = "${progress.entryIndex + 1} of ${progress.entryCount} - $fileName",
                    style = MaterialTheme.typography.labelMedium,
                    color = PrismColors.TextTertiary,
                )
            }
            Text(
                text = Format.percent(progress.fraction),
                style = MaterialTheme.typography.titleLarge,
                color = PrismColors.Accent,
            )
        }
        Spacer(Modifier.height(12.dp))
        ProgressBar(fraction = progress.fraction)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${Format.bytes(progress.bytesDone)} / ${Format.bytes(progress.bytesTotal)}",
                style = MaterialTheme.typography.labelMedium,
                color = PrismColors.TextSecondary,
            )
            Text(
                text = "${Format.rate(progress.bytesPerSecond)} - ${Format.duration(progress.etaMs)} left",
                style = MaterialTheme.typography.labelMedium,
                color = PrismColors.TextTertiary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(percent = 50))
                .clickable(onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Stop,
                    contentDescription = null,
                    tint = PrismColors.Danger,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrismColors.Danger,
                )
            }
        }
    }
}

@Composable
fun ResultCard(backdrop: Backdrop, title: String, detail: String, success: Boolean) {
    GlassCard(backdrop = backdrop, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (success) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (success) PrismColors.Success else PrismColors.Danger,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = PrismColors.TextPrimary)
                Text(text = detail, style = MaterialTheme.typography.labelMedium, color = PrismColors.TextTertiary)
            }
        }
    }
}
