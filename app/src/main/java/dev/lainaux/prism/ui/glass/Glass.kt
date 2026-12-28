package dev.lainaux.prism.ui.glass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * A liquid glass surface: the backdrop behind this element is sampled, blurred and
 * refracted through the shape, then a tint is painted on top for legibility.
 */
fun Modifier.glass(
    backdrop: Backdrop,
    shape: Shape,
    tint: Color = Color.White.copy(alpha = 0.06f),
    blurRadius: Dp = 16.dp,
    refraction: Dp = 14.dp,
    lensAmount: Dp = 26.dp,
    highlightAlpha: Float = 0.5f,
    shadowAlpha: Float = 0.35f,
    innerShadowAlpha: Float = 0.3f,
): Modifier = this.drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        vibrancy()
        blur(blurRadius.toPx())
        lens(refraction.toPx(), lensAmount.toPx())
    },
    highlight = { Highlight.Default.copy(alpha = highlightAlpha) },
    shadow = { Shadow(alpha = shadowAlpha) },
    innerShadow = { InnerShadow(radius = 6.dp, alpha = innerShadowAlpha) },
    onDrawSurface = { drawRect(tint) },
)

@Composable
fun GlassCard(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = Color.White.copy(alpha = 0.055f),
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .glass(backdrop = backdrop, shape = shape, tint = tint)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun GlassRow(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tint: Color = Color.White.copy(alpha = 0.05f),
    contentPadding: Dp = 14.dp,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .glass(backdrop = backdrop, shape = shape, tint = tint)
            .padding(contentPadding),
        verticalAlignment = verticalAlignment,
        horizontalArrangement = horizontalArrangement,
        content = content,
    )
}

@Composable
fun GlassPill(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    tint: Color = Color.White.copy(alpha = 0.08f),
    height: Dp = 44.dp,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .height(height)
            .glass(
                backdrop = backdrop,
                shape = RoundedCornerShape(percent = 50),
                tint = tint,
                blurRadius = 12.dp,
                refraction = 10.dp,
                lensAmount = 18.dp,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
fun GlassBar(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    tint: Color = Color.White.copy(alpha = 0.06f),
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .glass(
                backdrop = backdrop,
                shape = RoundedCornerShape(percent = 50),
                tint = tint,
                blurRadius = 18.dp,
                refraction = 16.dp,
                lensAmount = 26.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun GlassSpacerBox(modifier: Modifier = Modifier) {
    Box(modifier)
}
