package dev.lainaux.prism.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.lainaux.prism.ui.theme.PrismColors
import kotlin.math.roundToInt

@Composable
fun GlassButton(
    backdrop: Backdrop,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accent: Color = PrismColors.Accent,
    height: Dp = 56.dp,
) {
    val shape = RoundedCornerShape(percent = 50)
    val tint = if (enabled) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.05f)
    val textColor = if (enabled) PrismColors.TextPrimary else PrismColors.TextTertiary
    Box(
        modifier
            .height(height)
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = tint,
                blurRadius = 14.dp,
                refraction = 12.dp,
                lensAmount = 22.dp,
                highlightAlpha = if (enabled) 0.7f else 0.25f,
            )
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(20.dp),
                )
                Box(Modifier.width(10.dp))
            }
            Text(text = label, style = MaterialTheme.typography.titleMedium, color = textColor)
        }
    }
}

@Composable
fun GlassIconButton(
    backdrop: Backdrop,
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PrismColors.TextPrimary,
    size: Dp = 44.dp,
) {
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier
            .size(size)
            .glass(
                backdrop = backdrop,
                shape = shape,
                tint = Color.White.copy(alpha = 0.06f),
                blurRadius = 12.dp,
                refraction = 10.dp,
                lensAmount = 18.dp,
            )
            .clip(shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

data class NavEntry(val label: String, val icon: ImageVector)

@Composable
fun FloatingNavBar(
    backdrop: Backdrop,
    entries: List<NavEntry>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(percent = 50)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(66.dp),
    ) {
        val width = maxWidth
        val itemWidth = width / entries.size
        val indicator by animateFloatAsState(
            targetValue = selected.toFloat(),
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
            label = "nav-indicator",
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .glass(
                    backdrop = backdrop,
                    shape = shape,
                    tint = Color.White.copy(alpha = 0.055f),
                    blurRadius = 20.dp,
                    refraction = 18.dp,
                    lensAmount = 30.dp,
                    highlightAlpha = 0.6f,
                    shadowAlpha = 0.45f,
                ),
        )
        Box(
            Modifier
                .offset { IntOffset((indicator * itemWidth.value * density).roundToInt(), 0) }
                .width(itemWidth)
                .padding(horizontal = 6.dp, vertical = 7.dp)
                .height(52.dp)
                .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(percent = 50)),
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            entries.forEachIndexed { index, entry ->
                NavItem(
                    entry = entry,
                    selected = selected == index,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RowScope.NavItem(
    entry: NavEntry,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .height(66.dp)
            .clip(RoundedCornerShape(percent = 50))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = entry.icon,
            contentDescription = entry.label,
            tint = if (selected) PrismColors.TextPrimary else PrismColors.TextTertiary,
            modifier = Modifier.size(23.dp),
        )
        Box(Modifier.height(3.dp))
        Text(
            text = entry.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PrismColors.TextPrimary else PrismColors.TextTertiary,
        )
    }
}

@Composable
fun GlassSheet(
    backdrop: Backdrop,
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .glass(
                backdrop = backdrop,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
                tint = Color(0xCC14161D),
                blurRadius = 24.dp,
                refraction = 18.dp,
                lensAmount = 26.dp,
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Column {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(percent = 50)),
            )
            Box(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = PrismColors.TextPrimary,
                )
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrismColors.Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Box(Modifier.height(14.dp))
            content()
        }
    }
}
