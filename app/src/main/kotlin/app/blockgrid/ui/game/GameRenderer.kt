package app.blockgrid.ui.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.drawText
import app.blockgrid.core.Board
import app.blockgrid.core.forEachCell
import app.blockgrid.data.BlockStyle
import app.blockgrid.ui.theme.GameLook
import kotlin.math.sin

/** Paints a [GameStage]. Uses the platform canvas directly, so a frame allocates next to nothing. */
class GameRenderer(private val stage: GameStage) {
    var style = BlockStyle.GEM

    private val sprite = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clip = Path()

    private class Skin(val look: GameLook, val cell: Float, height: Float, val style: BlockStyle) {
        val sprites = BlockSprites(look, cell, style)
        val background = LinearGradient(
            0f, 0f, 0f, height, look.backgroundTop.toArgb(), look.backgroundBottom.toArgb(), Shader.TileMode.CLAMP,
        )
        val sparkColors = IntArray(look.blocks.size) { look.blocks[it].toArgb() }
        val frame = look.frame.toArgb()
        val cellColor = look.cell.toArgb()
        val grid = look.grid.toArgb()
    }

    private var skin: Skin? = null
    private var oldSkin: Skin? = null

    private fun skinFor(look: GameLook, l: GameLayout): Skin {
        skin?.let { if (it.look == look && it.cell == l.cell && it.style == style) return it }
        oldSkin?.let { if (it.look == look && it.cell == l.cell && it.style == style) return it }
        oldSkin = skin
        return Skin(look, l.cell, l.height, style).also { skin = it }
    }

    /** Background, board and resting blocks. */
    fun DrawScope.drawBoard() {
        stage.boardFrame
        val l = stage.layout ?: return
        val look = stage.look ?: return
        val previous = stage.previousLook
        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            if (previous == null) {
                drawScene(c, l, skinFor(look, l))
            } else {
                drawScene(c, l, skinFor(previous, l))
                c.save()
                clip.rewind()
                clip.addCircle(stage.waveX, stage.waveY, stage.waveRadius, Path.Direction.CW)
                c.clipPath(clip)
                drawScene(c, l, skinFor(look, l))
                c.restore()
            }
        }
    }

    private fun drawScene(c: Canvas, l: GameLayout, skin: Skin) {
        fill.shader = skin.background
        c.drawRect(0f, 0f, l.width, l.height, fill)
        fill.shader = null

        c.save()
        c.translate(stage.shakeX, stage.shakeY)
        val pad = minOf(10 * l.density, l.boardLeft)
        val radius = l.cell * skin.sprites.radius
        fill.color = skin.frame
        c.drawRoundRect(
            l.boardLeft - pad, l.boardTop - pad, l.boardLeft + l.boardSize + pad, l.boardBottom + pad,
            pad * 1.4f, pad * 1.4f, fill,
        )
        fill.color = skin.grid
        c.drawRoundRect(l.boardLeft, l.boardTop, l.boardLeft + l.boardSize, l.boardBottom, radius, radius, fill)
        fill.color = skin.cellColor
        val gap = l.cell * BlockSprites.GAP
        for (i in 0 until Board.CELLS) {
            val x = l.boardLeft + i % 8 * l.cell
            val y = l.boardTop + i / 8 * l.cell
            c.drawRoundRect(x + gap, y + gap, x + l.cell - gap, y + l.cell - gap, radius, radius, fill)
        }
        drawBlocks(c, l, skin)
        c.restore()
    }

    private fun drawBlocks(c: Canvas, l: GameLayout, skin: Skin) {
        val sprites = skin.sprites
        val lines = stage.previewLines
        val held = stage.slots.getOrNull(stage.heldSlot)?.piece
        val cell = stage.preview
        val glow = if (lines == 0L) 0f else if (stage.reducedMotion) 0.35f else 0.30f + 0.16f * sin(stage.pulse * 9f)

        var wobbling = 0L
        for (s in stage.settling) wobbling = wobbling or s.mask
        (stage.board.bits and wobbling.inv()).forEachCell { i ->
            val x = l.boardLeft + (i % 8 + 0.5f) * l.cell
            val y = l.boardTop + (i / 8 + 0.5f) * l.cell
            if (held != null && lines ushr i and 1L != 0L) {
                val scale = if (stage.reducedMotion) 1f else 1f + 0.03f * sin(stage.pulse * 9f)
                draw(c, sprites, sprites.blocks[held.color], l.cell, x, y, scale)
                draw(c, sprites, sprites.white, l.cell, x, y, scale, alpha = glow)
            } else {
                draw(c, sprites, sprites.blocks[stage.colors[i]], l.cell, x, y)
            }
        }
        if (held != null && cell != null) {
            held.shape.maskAt(cell.row, cell.col).forEachCell { i ->
                val x = l.boardLeft + (i % 8 + 0.5f) * l.cell
                val y = l.boardTop + (i / 8 + 0.5f) * l.cell
                draw(c, sprites, sprites.blocks[held.color], l.cell, x, y, alpha = 0.50f)
                if (lines ushr i and 1L != 0L) draw(c, sprites, sprites.white, l.cell, x, y, alpha = glow)
            }
        }
        for (s in stage.settling) {
            if (!s.active) continue
            c.save()
            c.translate(s.x.value, s.y.value)
            c.scale(1f + s.squash.value * 0.55f, 1f - s.squash.value, s.pivotX, s.pivotY)
            // A later clear may already have removed some of these blocks.
            (s.mask and stage.board.bits).forEachCell { i ->
                draw(
                    c, sprites, sprites.blocks[s.color], l.cell,
                    l.boardLeft + (i % 8 + 0.5f) * l.cell, l.boardTop + (i / 8 + 0.5f) * l.cell,
                )
            }
            c.restore()
        }
        if (stage.fillTime >= 0f) {
            for (i in 0 until Board.CELLS) {
                val scale = stage.fillScale(i / 8, i % 8)
                if (scale <= 0f) continue
                draw(
                    c, sprites, sprites.blocks[stage.fillColors[i]], l.cell,
                    l.boardLeft + (i % 8 + 0.5f) * l.cell, l.boardTop + (i / 8 + 0.5f) * l.cell, scale,
                )
            }
        }
    }

    /** Everything above the board: flying blocks, all particles, the pieces and floating texts. */
    fun DrawScope.drawEffects() {
        stage.effectsFrame
        val l = stage.layout ?: return
        val look = stage.look ?: return
        val skin = skinFor(look, l)
        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            for (f in stage.flyers) {
                if (!f.active) continue
                val scale = f.scale
                val alpha = if (stage.reducedMotion) scale else 1f
                val size = if (stage.reducedMotion) 1f else scale
                draw(c, skin.sprites, skin.sprites.blocks[f.color], l.cell, f.x, f.y, size, alpha, f.rotation)
                val flash = f.flash
                if (flash > 0f) draw(c, skin.sprites, skin.sprites.white, l.cell, f.x, f.y, size, flash * alpha, f.rotation)
            }
            drawParticles(c, l, skin)
            for (i in stage.slots.indices) if (!stage.slots[i].held) drawPiece(c, l, skin, i)
            val held = stage.heldSlot
            if (held >= 0) drawPiece(c, l, skin, held)
        }
        drawTexts(look)
    }

    private fun drawParticles(c: Canvas, l: GameLayout, skin: Skin) {
        stage.particles.forEachBatch(l.cell * 0.30f) { points, offset, count, color, square, size ->
            dots.color = skin.sparkColors[color]
            dots.strokeWidth = size
            dots.strokeCap = if (square) Paint.Cap.SQUARE else Paint.Cap.ROUND
            c.drawPoints(points, offset, count, dots)
        }
    }

    private fun drawPiece(c: Canvas, l: GameLayout, skin: Skin, index: Int) {
        val slot = stage.slots[index]
        val piece = slot.piece ?: return
        val size = slot.scale.value * slot.appear.value
        if (size <= 0.01f) return
        val shape = piece.shape
        val step = l.cell * size
        val left = stage.centerX(index) - shape.cols * step / 2
        val top = stage.centerY(index) - shape.rows * step / 2
        val lift = ((slot.scale.value - l.trayScale) / (1f - l.trayScale)).coerceIn(0f, 1f)
        val drop = l.density * (2.5f + 9f * lift)
        val dim = slot.dim.value.coerceIn(0f, 1f)
        for (pass in 0..1) {
            shape.mask.forEachCell { i ->
                val x = left + (i % 8 + 0.5f) * step
                val y = top + (i / 8 + 0.5f) * step
                if (pass == 0) {
                    draw(c, skin.sprites, skin.sprites.shadow, l.cell, x + drop * 0.35f, y + drop, size, 0.22f * (1f - dim))
                } else {
                    // Opaque underneath, so the shadow never shines through while the color changes.
                    if (dim > 0f) draw(c, skin.sprites, skin.sprites.muted, l.cell, x, y, size)
                    if (dim < 1f) draw(c, skin.sprites, skin.sprites.blocks[piece.color], l.cell, x, y, size, 1f - dim)
                }
            }
        }
    }

    private fun DrawScope.drawTexts(look: GameLook) {
        for (t in stage.texts) {
            val text = t.layout ?: continue
            if (t.delay > 0f) continue
            val p = t.time / t.life
            val alpha = ((1f - p) * 3.2f).coerceIn(0f, 1f)
            val eased = 1f - (1f - p) * (1f - p)
            val x = t.x - text.size.width / 2f
            val y = t.y - text.size.height / 2f - (if (stage.reducedMotion) 0f else t.rise * eased)
            withTransform({ scale(t.scale.value, t.scale.value, Offset(t.x, y + text.size.height / 2f)) }) {
                val outline = Stroke(width = text.size.height * 0.13f, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                drawText(text, color = OUTLINE, topLeft = Offset(x, y), alpha = alpha * 0.9f, drawStyle = outline)
                drawText(text, color = if (t.big) look.highlight else Color.White, topLeft = Offset(x, y), alpha = alpha, drawStyle = Fill)
            }
        }
    }

    private fun draw(
        c: Canvas, sprites: BlockSprites, bitmap: Bitmap, cell: Float, x: Float, y: Float,
        scale: Float = 1f, alpha: Float = 1f, rotation: Float = 0f,
    ) {
        sprite.alpha = (alpha * 255).toInt().coerceIn(0, 255)
        val s = scale * cell / sprites.size
        c.save()
        c.translate(x, y)
        if (rotation != 0f) c.rotate(rotation)
        c.scale(s, s)
        c.drawBitmap(bitmap, -sprites.size / 2f, -sprites.size / 2f, sprite)
        c.restore()
    }

    private companion object {
        val OUTLINE = Color(0xFF17171F)
    }
}
