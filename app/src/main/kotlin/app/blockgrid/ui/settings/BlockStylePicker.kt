package app.blockgrid.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.blockgrid.R
import app.blockgrid.data.BlockStyle
import app.blockgrid.ui.game.BlockSprites
import app.blockgrid.ui.theme.GameLooks
import app.blockgrid.ui.theme.LocalLookMode

private val BlockStyle.title: Int
    get() = when (this) {
        BlockStyle.GEM -> R.string.style_gem
        BlockStyle.FLAT -> R.string.style_flat
        BlockStyle.GLASS -> R.string.style_glass
        BlockStyle.PIXEL -> R.string.style_pixel
        BlockStyle.ROUND -> R.string.style_round
    }

/** One card per style, each showing a few real blocks on a piece of the board. */
@Composable
internal fun BlockStylePicker(selected: BlockStyle, onSelect: (BlockStyle) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (style in BlockStyle.entries) {
            StyleCard(style, style == selected, Modifier.weight(1f)) { onSelect(style) }
        }
    }
}

@Composable
private fun StyleCard(style: BlockStyle, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val corner by animateDpAsState(if (selected) 24.dp else 12.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner")
    val container by animateColorAsState(if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh, label = "container")
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.semantics { role = Role.RadioButton }.testTag("style_${style.name}"),
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        border = if (selected) BorderStroke(2.dp, scheme.primary) else null,
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Preview(style)
            Text(
                stringResource(style.title),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun Preview(style: BlockStyle) {
    val look = GameLooks.resolve(0, MaterialTheme.colorScheme, LocalLookMode.current)
    Spacer(
        Modifier.fillMaxWidth().aspectRatio(1f).drawWithCache {
            val cell = size.width / 2
            val sprites = BlockSprites(look, cell, style)
            val images = PREVIEW.map { color -> color?.let { sprites.blocks[it].asImageBitmap() } }
            val gap = cell * BlockSprites.GAP
            val corner = CornerRadius(cell * sprites.radius)
            onDrawBehind {
                drawRoundRect(look.grid, cornerRadius = corner)
                images.forEachIndexed { i, image ->
                    val at = Offset(i % 2 * cell, i / 2 * cell)
                    drawRoundRect(look.cell, at + Offset(gap, gap), Size(cell - 2 * gap, cell - 2 * gap), corner)
                    if (image != null) drawImage(image, at)
                }
            }
        },
    )
}

/** Block colors of the four cells; the empty one shows the ground. */
private val PREVIEW = listOf(0, null, 5, 2)
