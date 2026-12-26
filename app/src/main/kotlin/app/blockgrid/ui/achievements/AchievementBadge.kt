package app.blockgrid.ui.achievements

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import app.blockgrid.R
import app.blockgrid.core.Achievement
import app.blockgrid.ui.theme.Oklch

/** Icon, texts and medal of one achievement. */
internal class AchievementLook(val icon: Int, val title: Int, val text: Int, val shape: RoundedPolygon, val hue: Float)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal val Achievement.look: AchievementLook
    get() = when (this) {
        Achievement.FIRST_LINE -> AchievementLook(R.drawable.ach_first_line, R.string.ach_first_line, R.string.ach_first_line_text, MaterialShapes.Cookie6Sided, 215f)
        Achievement.CROSS -> AchievementLook(R.drawable.ach_cross, R.string.ach_cross, R.string.ach_cross_text, MaterialShapes.Clover4Leaf, 165f)
        Achievement.FOUR_LINES -> AchievementLook(R.drawable.ach_four_lines, R.string.ach_four_lines, R.string.ach_four_lines_text, MaterialShapes.Slanted, 285f)
        Achievement.COMBO_5 -> AchievementLook(R.drawable.ach_combo_5, R.string.ach_combo_5, R.string.ach_combo_5_text, MaterialShapes.Pentagon, 75f)
        Achievement.COMBO_10 -> AchievementLook(R.drawable.ach_combo_10, R.string.ach_combo_10, R.string.ach_combo_10_text, MaterialShapes.SoftBurst, 32f)
        Achievement.CLEAN_BOARD -> AchievementLook(R.drawable.ach_clean_board, R.string.ach_clean_board, R.string.ach_clean_board_text, MaterialShapes.Gem, 195f)
        Achievement.SCORE_10K -> AchievementLook(R.drawable.ach_score_10k, R.string.ach_score_10k, R.string.ach_score_10k_text, MaterialShapes.Arch, 140f)
        Achievement.SCORE_50K -> AchievementLook(R.drawable.ach_score_50k, R.string.ach_score_50k, R.string.ach_score_50k_text, MaterialShapes.Sunny, 262f)
        Achievement.COLORS -> AchievementLook(R.drawable.ach_colors, R.string.ach_colors, R.string.ach_colors_text, MaterialShapes.Flower, 335f)
        Achievement.LINES_500 -> AchievementLook(R.drawable.ach_lines_500, R.string.ach_lines_500, R.string.ach_lines_500_text, MaterialShapes.Cookie9Sided, 235f)
        Achievement.GAMES_25 -> AchievementLook(R.drawable.ach_games_25, R.string.ach_games_25, R.string.ach_games_25_text, MaterialShapes.Puffy, 305f)
        Achievement.ZEN_100 -> AchievementLook(R.drawable.ach_zen_100, R.string.ach_zen_100, R.string.ach_zen_100_text, MaterialShapes.Clover8Leaf, 178f)
    }

/** A medal in the shape and color of the achievement: a bright rim, a deep face and a gloss. Grey with a lock until earned. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AchievementBadge(achievement: Achievement, unlocked: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val look = achievement.look
    val shape = look.shape.toShape()
    val scheme = MaterialTheme.colorScheme
    fun tone(l: Float, c: Float, shift: Float = 0f) = Oklch(l, c, look.hue + shift).toColor()
    // Yellow turns to mud when it is as deep as the others.
    val lift = if (look.hue in 60f..110f) 0.12f else 0f
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (unlocked) {
            Box(Modifier.size(size).background(Brush.verticalGradient(listOf(tone(.90f, .11f), tone(.68f, .16f, 12f))), shape))
            Box(Modifier.size(size * 0.86f).background(Brush.verticalGradient(listOf(tone(.62f + lift, .19f), tone(.44f + lift, .17f, if (lift > 0f) -20f else 24f))), shape))
            Box(
                Modifier.size(size * 0.86f).background(
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.42f), 0.42f to Color.White.copy(alpha = 0.06f), 0.43f to Color.Transparent,
                        start = Offset.Zero, end = Offset.Infinite,
                    ),
                    shape,
                ),
            )
            Icon(
                painterResource(look.icon), null, Modifier.offset(y = size * 0.025f).size(size * 0.56f),
                tint = tone(.25f, .08f, 24f).copy(alpha = 0.55f),
            )
            Icon(painterResource(look.icon), null, Modifier.size(size * 0.56f), tint = Color.White)
        } else {
            Box(Modifier.size(size).background(scheme.outlineVariant, shape))
            Box(Modifier.size(size * 0.93f).background(scheme.surfaceContainerHighest, shape))
            Icon(painterResource(look.icon), null, Modifier.size(size * 0.56f), tint = scheme.onSurfaceVariant.copy(alpha = 0.55f))
            Box(
                Modifier.align(Alignment.BottomEnd).size(size * 0.32f).background(scheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(size * 0.27f).background(scheme.onSurfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(size * 0.17f), tint = scheme.surfaceContainerHigh)
                }
            }
        }
    }
}
