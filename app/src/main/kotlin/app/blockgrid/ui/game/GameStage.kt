package app.blockgrid.ui.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.text.TextLayoutResult
import app.blockgrid.core.Board
import app.blockgrid.core.Breather
import app.blockgrid.core.Cell
import app.blockgrid.core.CellColors
import app.blockgrid.core.GameState
import app.blockgrid.core.MoveResult
import app.blockgrid.core.Piece
import app.blockgrid.core.dropSpot
import app.blockgrid.core.forEachCell
import app.blockgrid.ui.theme.GameLook
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.channels.Channel

/**
 * Everything that moves on the game screen. The rules are already settled when an animation starts,
 * so nothing in here can delay the next move; it only decides what is drawn.
 *
 * Runs on the main thread. Draw code reads [boardFrame] and [effectsFrame] to be repainted without
 * any recomposition.
 */
class GameStage {
    /** One tray slot and the piece that belongs to it, wherever it currently is. */
    class Slot {
        var piece: Piece? = null
            internal set
        /** Offset from the anchor, which is [heldX]/[heldY] while held and the tray otherwise. */
        internal val x = Spring()
        internal val y = Spring()
        internal val scale = Spring(stiffness = 520f, damping = 0.55f)
        internal val appear = Spring(stiffness = 380f, damping = 0.58f)
        internal var delay = 0f
        /** 1 while the piece fits nowhere on the board, 0 while it does, in between when that changes. */
        internal val dim = Spring(stiffness = 160f, damping = 1f)
        var held = false
            internal set
    }

    /** Blocks that were just dropped and still wobble into place. */
    class Settling {
        var mask = 0L
        var color = 0
        val x = Spring(stiffness = 900f, damping = 0.6f)
        val y = Spring(stiffness = 900f, damping = 0.6f)
        val squash = Spring(stiffness = 620f, damping = 0.34f)
        var pivotX = 0f
        var pivotY = 0f
        val active get() = mask != 0L
    }

    /** One cleared block: waits, flashes, then flies off on its own. */
    class Flyer {
        var active = false
        var color = 0
        var homeX = 0f
        var homeY = 0f
        var startX = 0f
        var startY = 0f
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var rotation = 0f
        var spin = 0f
        var delay = 0f
        var time = 0f
        var sparks = 0
        var launched = false
        val scale: Float
            get() {
                if (!launched) return 1f
                val p = ((time - delay) / FLIGHT).coerceIn(0f, 1f)
                return 1f - p * p
            }
        val flash: Float
            get() = if (!launched) {
                0.25f + 0.65f * (time / FLASH).coerceAtMost(1f)
            } else {
                (0.9f - (time - delay) * 5f).coerceAtLeast(0f)
            }
    }

    class FloatingText {
        var layout: TextLayoutResult? = null
        var x = 0f
        var y = 0f
        var time = 0f
        var delay = 0f
        var life = 1f
        var rise = 0f
        var big = false
        val scale = Spring(stiffness = 480f, damping = 0.42f)
    }

    val slots = List(GameState.TRAY_SIZE) { Slot() }
    val settling = List(6) { Settling() }
    val flyers = List(160) { Flyer() }
    val texts = List(8) { FloatingText() }
    val particles = Particles()

    var layout by mutableStateOf<GameLayout?>(null)
        private set
    var board = Board.EMPTY
        private set
    var colors = CellColors()
        private set

    var look: GameLook? = null
        private set
    var previousLook: GameLook? = null
        private set
    var waveRadius = 0f
        private set
    var waveX = 0f
        private set
    var waveY = 0f
        private set

    var reducedMotion = false
    var particlesEnabled = true

    /** Where the held piece would land, and the cells of all lines this would complete. */
    var preview: Cell? = null
        private set
    var previewLines = 0L
        private set
    var pulse = 0f
        private set

    var shakeX = 0f
        private set
    var shakeY = 0f
        private set
    private var shakePower = 0f
    private var shakeTime = 0f

    /** Seconds since the closing animation began, or negative while the game is running. */
    var fillTime = -1f
        private set
    val fillColors = IntArray(Board.CELLS)
    var fillDone by mutableStateOf(false)
        private set

    // The held piece moves relative to where it was picked up, not to the finger itself.
    private var touchX = 0f
    private var touchY = 0f
    private var liftX = 0f
    private var liftY = 0f
    private var heldX = 0f
    private var heldY = 0f
    private var fireworks = 0f

    private val random = Random(3)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var boardTick by mutableIntStateOf(0)
    private var effectsTick by mutableIntStateOf(0)
    val boardFrame: Int get() = boardTick
    val effectsFrame: Int get() = effectsTick

    val heldSlot: Int get() = slots.indexOfFirst { it.held }

    // ---- State coming in ----

    fun resize(newLayout: GameLayout) {
        if (newLayout == layout) return
        layout = newLayout
        cancelDrag()
        settling.forEach { it.mask = 0L }
        flyers.forEach { it.active = false }
        texts.forEach { it.layout = null }
        for (slot in slots) {
            slot.x.snapTo(0f)
            slot.y.snapTo(0f)
            slot.scale.snapTo(newLayout.trayScale)
        }
        invalidate()
    }

    /** Switches colors, either at once or as a wave that spreads from the last touched spot. */
    fun changeLook(newLook: GameLook, animated: Boolean) {
        if (newLook == look) return
        val l = layout
        if (animated && !reducedMotion && look != null && l != null) {
            previousLook = look
            waveRadius = 1f
            if (waveX == 0f && waveY == 0f) {
                waveX = l.boardLeft + l.boardSize / 2
                waveY = l.boardTop + l.boardSize / 2
            }
        } else {
            previousLook = null
        }
        look = newLook
        invalidate()
    }

    /** Shows [state] without a move animation: new pieces pop in, everything else just appears. */
    fun sync(state: GameState) {
        board = state.board
        colors = state.colors
        var fresh = 0
        state.tray.forEachIndexed { i, piece ->
            val slot = slots[i]
            if (slot.piece == piece) return@forEachIndexed
            slot.piece = piece
            slot.held = false
            slot.x.snapTo(0f)
            slot.y.snapTo(0f)
            slot.scale.snapTo(layout?.trayScale ?: 0.5f)
            slot.dim.snapTo(if (piece == null || board.fitsAnywhere(piece.shape)) 0f else 1f)
            if (piece != null) {
                slot.appear.snapTo(if (reducedMotion) 1f else 0f)
                slot.appear.target = 1f
                slot.delay = 0.05f * fresh++
            }
        }
        dimBlocked()
        if (heldSlot < 0) clearPreview()
        if (!state.isGameOver) {
            fillTime = -1f
            fillDone = false
        }
        invalidate()
    }

    /** Greys out the pieces that currently have no place on the board. */
    private fun dimBlocked() {
        for (slot in slots) {
            val shape = slot.piece?.shape ?: continue
            slot.dim.target = if (board.fitsAnywhere(shape)) 0f else 1f
            if (reducedMotion) slot.dim.snapTo(slot.dim.target)
        }
    }

    /** Drops every running effect, for a fresh game. */
    fun reset() {
        slots.forEach { it.piece = null }
        rewind()
    }

    /** Stops everything the last move has set in motion, so that taking it back looks clean. */
    fun rewind() {
        cancelDrag()
        settling.forEach { it.mask = 0L }
        flyers.forEach { it.active = false }
        texts.forEach { it.layout = null }
        particles.clear()
        shakePower = 0f
        shakeX = 0f
        shakeY = 0f
        fireworks = 0f
        fillTime = -1f
        fillDone = false
        invalidate()
    }

    // ---- Dragging ----

    fun pick(slotIndex: Int, x: Float, y: Float): Boolean {
        val l = layout ?: return false
        val slot = slots[slotIndex]
        if (slot.piece == null || heldSlot >= 0 || fillTime >= 0f) return false
        val shape = slot.piece?.shape ?: return false
        touchX = x
        touchY = y
        liftX = l.liftCenterX(shape, slotIndex, x)
        liftY = l.liftCenterY(shape, y)
        heldX = liftX
        heldY = liftY
        slot.delay = 0f
        slot.appear.target = 1f
        slot.held = true
        // The piece springs from the tray to its new anchor; moves of the finger apply at once.
        slot.x.value += l.slotCenterX(slotIndex) - heldX
        slot.y.value += l.trayCenterY - heldY
        slot.x.target = 0f
        slot.y.target = 0f
        slot.scale.target = 1f
        if (reducedMotion) settleNow(slot)
        invalidate()
        return true
    }

    fun drag(x: Float, y: Float) {
        val l = layout ?: return
        val slot = slots.getOrNull(heldSlot) ?: return
        heldX = liftX + (x - touchX) * GameLayout.DRAG_RATIO
        heldY = liftY + (y - touchY) * GameLayout.DRAG_RATIO
        // A mere tap never places anything, and going back to the start cancels.
        if (hypot(x - touchX, y - touchY) < l.cell * REST_ZONE) clearPreview() else aim(slot, l)
        invalidate()
    }

    private fun aim(slot: Slot, l: GameLayout) {
        val shape = slot.piece?.shape ?: return
        val row = (heldY - l.boardTop) / l.cell - shape.rows / 2f
        val col = (heldX - l.boardLeft) / l.cell - shape.cols / 2f
        val cell = board.dropSpot(shape, row, col, preview)
        if (cell == preview) return
        preview = cell
        previewLines = if (cell == null) 0L else board.with(shape.maskAt(cell.row, cell.col)).fullLinesMask()
    }

    /** Lets the held piece spring back to its place in the tray. Returns whether one was held. */
    fun cancelDrag(): Boolean {
        val index = heldSlot
        val slot = slots.getOrNull(index) ?: return false
        slot.held = false
        layout?.let { l ->
            slot.x.value += heldX - l.slotCenterX(index)
            slot.y.value += heldY - l.trayCenterY
            slot.x.target = 0f
            slot.y.target = 0f
            slot.scale.target = l.trayScale
        }
        if (reducedMotion) settleNow(slot)
        clearPreview()
        invalidate()
        return true
    }

    private fun settleNow(slot: Slot) {
        slot.x.snapTo(slot.x.target)
        slot.y.snapTo(slot.y.target)
        slot.scale.snapTo(slot.scale.target)
        slot.appear.snapTo(1f)
    }

    private fun clearPreview() {
        preview = null
        previewLines = 0L
        pulse = 0f
    }

    fun centerX(index: Int): Float {
        val l = layout ?: return 0f
        return (if (slots[index].held) heldX else l.slotCenterX(index)) + slots[index].x.value
    }

    fun centerY(index: Int): Float {
        val l = layout ?: return 0f
        return (if (slots[index].held) heldY else l.trayCenterY) + slots[index].y.value
    }

    // ---- Moves ----

    /** Turns the held piece into board blocks and starts all effects of the move. */
    fun placed(result: MoveResult) {
        val l = layout ?: return
        val slot = slots[result.slot]
        val shape = result.piece.shape
        val targetX = l.boardLeft + (result.col + shape.cols / 2f) * l.cell
        val targetY = l.boardTop + (result.row + shape.rows / 2f) * l.cell
        val dx = centerX(result.slot) - targetX
        val dy = centerY(result.slot) - targetY
        slot.held = false
        slot.piece = null
        clearPreview()

        board = result.after.board
        colors = result.after.colors
        dimBlocked()
        waveX = targetX
        waveY = targetY

        val stays = result.placedMask and result.clearedMask.inv()
        if (stays != 0L && !reducedMotion) settle(stays, result.piece.color, dx, dy, targetX, targetY + shape.rows * l.cell / 2)
        if (result.lines > 0) launch(result, l, dx, dy, targetX, targetY)
        invalidate()
    }

    private fun settle(mask: Long, color: Int, dx: Float, dy: Float, pivotX: Float, pivotY: Float) {
        val s = settling.firstOrNull { !it.active } ?: settling[0]
        s.mask = mask
        s.color = color
        s.pivotX = pivotX
        s.pivotY = pivotY
        s.x.snapTo(0f); s.x.value = dx
        s.y.snapTo(0f); s.y.value = dy
        s.squash.snapTo(0f)
        s.squash.velocity = 4.6f
    }

    private fun launch(result: MoveResult, l: GameLayout, dx: Float, dy: Float, fromX: Float, fromY: Float) {
        val power = intensity(result.lines, result.after.combo)
        fly(l, result.clearedMask, result.colorsBeforeClear, result.placedMask, dx, dy, fromX, fromY, power)
        if (!reducedMotion && (result.lines >= 2 || result.after.combo >= 3)) {
            shakePower = maxOf(shakePower, l.density * (2.5f + 7f * power))
            shakeTime = 0f
        }
    }

    /**
     * Lets the blocks of a [breather] drift off. Call right before [sync] with the state after it;
     * does nothing and returns false if the stage was not showing the state before it.
     */
    fun sweep(breather: Breather): Boolean {
        val l = layout ?: return false
        if (board != breather.before.board || breather.cleared == 0L) return false
        var row = 0f
        var col = 0f
        breather.cleared.forEachCell { row += it / 8 + 0.5f; col += it % 8 + 0.5f }
        val count = breather.cleared.countOneBits()
        fly(
            l, breather.cleared, breather.before.colors, placed = 0L, dx = 0f, dy = 0f,
            fromX = l.boardLeft + col / count * l.cell, fromY = l.boardTop + row / count * l.cell, power = 0f, wait = SWEEP_WAIT,
        )
        return true
    }

    /** Sends the blocks in [mask] off, starting around ([fromX], [fromY]). [placed] ones still travel by [dx], [dy]. */
    private fun fly(
        l: GameLayout, mask: Long, colors: CellColors, placed: Long, dx: Float, dy: Float,
        fromX: Float, fromY: Float, power: Float, wait: Float = 0f,
    ) {
        val sparks = if (particlesEnabled && !reducedMotion) (4 + 9 * power).toInt() else 0
        mask.forEachCell { cell ->
            val f = flyers.firstOrNull { !it.active } ?: return@forEachCell
            val x = l.boardLeft + (cell % 8 + 0.5f) * l.cell
            val y = l.boardTop + (cell / 8 + 0.5f) * l.cell
            val distance = hypot(x - fromX, y - fromY)
            val justPlaced = placed ushr cell and 1L != 0L
            f.active = true
            f.launched = false
            f.color = colors[cell]
            f.homeX = x
            f.homeY = y
            f.startX = if (justPlaced && !reducedMotion) dx else 0f
            f.startY = if (justPlaced && !reducedMotion) dy else 0f
            f.x = x + f.startX
            f.y = y + f.startY
            f.time = 0f
            f.delay = wait + if (reducedMotion) 0.08f else FLASH + distance / l.cell * STAGGER
            f.rotation = 0f
            f.sparks = sparks
            val away = if (distance < 1f) 0f else 1f / distance
            val spread = l.cell * (3.5f + 3f * random.nextFloat() + 2f * power)
            f.vx = (x - fromX) * away * spread + (random.nextFloat() - 0.5f) * l.cell * 4f
            f.vy = (y - fromY) * away * spread * 0.6f - l.cell * (5f + 5f * random.nextFloat() + 2f * power)
            f.spin = (random.nextFloat() - 0.5f) * 1_100f
            if (reducedMotion) { f.vx = 0f; f.vy = 0f; f.spin = 0f }
        }
    }

    fun showText(layout: TextLayoutResult, x: Float, y: Float, big: Boolean, delay: Float) {
        val l = this.layout ?: return
        val text = texts.firstOrNull { it.layout == null } ?: texts.maxBy { it.time }
        val half = layout.size.width / 2f + layout.size.height * 0.07f + 8 * l.density
        text.layout = layout
        text.x = x.coerceIn(minOf(half, l.width / 2), maxOf(l.width - half, l.width / 2))
        text.y = y
        text.big = big
        text.time = 0f
        text.delay = delay
        text.life = if (big) 1.15f else 0.95f
        text.rise = l.cell * (if (big) 0.5f else 1.5f)
        text.scale.snapTo(if (reducedMotion) 1f else 0.2f)
        text.scale.target = 1f
        invalidate()
    }

    /** Confetti for a new record. */
    fun celebrate() {
        if (reducedMotion || !particlesEnabled) return
        fireworks = 0.9f
        invalidate()
    }

    fun startFill() {
        if (fillTime >= 0f) return
        cancelDrag()
        for (i in fillColors.indices) fillColors[i] = random.nextInt(CellColors.COUNT)
        fillTime = if (reducedMotion) FILL_LENGTH else 0f
        fillDone = reducedMotion
        invalidate()
    }

    fun skipFill() {
        if (fillTime >= 0f) fillTime = maxOf(fillTime, FILL_LENGTH - 0.02f)
        invalidate()
    }

    /** Scale of the closing block in [row]; rows start at the bottom. */
    fun fillScale(row: Int, col: Int): Float {
        if (fillTime < 0f) return 0f
        val t = (fillTime - FILL_START - (7 - row) * FILL_ROW - col * 0.012f) / 0.26f
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        val u = t - 1f
        return 1f + 2.7f * u * u * u + 1.7f * u * u
    }

    // ---- Clock ----

    /** Runs frames while something moves and sleeps otherwise. */
    suspend fun run() {
        while (true) {
            wake.receive()
            var last = withFrameNanos { it }
            while (moving) {
                withFrameNanos { now ->
                    step(((now - last) / 1e9f).coerceIn(0f, 0.034f))
                    last = now
                }
            }
        }
    }

    val moving: Boolean
        get() = previousLook != null || shakePower > 0f || fireworks > 0f || particles.count > 0 ||
            (fillTime >= 0f && !fillDone) || (previewLines != 0L && !reducedMotion) ||
            settling.any { it.active } || flyers.any { it.active } || texts.any { it.layout != null } ||
            slots.any { it.piece != null && !(it.x.resting && it.y.resting && it.scale.resting && it.appear.resting && it.dim.resting) }

    fun step(dt: Float) {
        val l = layout ?: return
        for (slot in slots) {
            if (slot.piece == null) continue
            if (slot.delay > 0f) {
                slot.delay -= dt
                continue
            }
            slot.appear.step(dt)
            slot.x.step(dt, 0.2f)
            slot.y.step(dt, 0.2f)
            slot.scale.step(dt)
            slot.dim.step(dt)
        }
        for (s in settling) {
            if (!s.active) continue
            s.x.step(dt, 0.2f)
            s.y.step(dt, 0.2f)
            s.squash.step(dt)
            if (s.x.resting && s.y.resting && s.squash.resting) s.mask = 0L
        }
        for (f in flyers) if (f.active) stepFlyer(f, l, dt)
        particles.step(dt)
        for (t in texts) {
            if (t.layout == null) continue
            if (t.delay > 0f) {
                t.delay -= dt
                continue
            }
            t.time += dt
            t.scale.step(dt)
            if (t.time >= t.life) t.layout = null
        }
        if (previewLines != 0L) pulse += dt
        if (shakePower > 0f) {
            shakeTime += dt
            val fade = shakePower * exp(-7.5f * shakeTime)
            shakeX = fade * sin(shakeTime * 61f)
            shakeY = fade * 0.7f * sin(shakeTime * 47f + 1f)
            if (fade < 0.4f) { shakePower = 0f; shakeX = 0f; shakeY = 0f }
        }
        if (previousLook != null) {
            val full = hypot(l.width, l.height)
            waveRadius += dt * (full * 0.35f + waveRadius * 3.2f)
            if (waveRadius >= full) previousLook = null
        }
        if (fireworks > 0f) {
            fireworks -= dt
            repeat(5) {
                val left = random.nextBoolean()
                particles.burst(
                    atX = if (left) 0f else l.width, atY = l.boardTop + l.boardSize * 0.75f, amount = 1,
                    colorIndex = random.nextInt(CellColors.COUNT), unit = l.cell,
                    dirX = (if (left) 1f else -1f) * (4f + 9f * random.nextFloat()), dirY = -15f - 8f * random.nextFloat(),
                    confetti = true,
                )
            }
        }
        if (fillTime >= 0f && !fillDone) {
            fillTime += dt
            if (fillTime >= FILL_LENGTH) fillDone = true
        }
        invalidate()
    }

    private fun stepFlyer(f: Flyer, l: GameLayout, dt: Float) {
        f.time += dt
        if (f.time < f.delay) {
            val left = exp(-26f * f.time)
            f.x = f.homeX + f.startX * left
            f.y = f.homeY + f.startY * left
            return
        }
        if (!f.launched) {
            f.launched = true
            f.x = f.homeX
            f.y = f.homeY
            particles.burst(f.x, f.y, f.sparks, f.color, l.cell, f.vx / l.cell * 0.5f, f.vy / l.cell * 0.35f)
        }
        if (!reducedMotion) f.vy += l.cell * 38f * dt
        f.x += f.vx * dt
        f.y += f.vy * dt
        f.rotation += f.spin * dt
        if (f.time - f.delay >= FLIGHT) f.active = false
    }

    private fun invalidate() {
        boardTick++
        effectsTick++
        wake.trySend(Unit)
    }

    companion object {
        /** Finger travel, in cells, below which a piece counts as not moved yet. */
        const val REST_ZONE = 0.25f
        private const val FLASH = 0.09f
        private const val STAGGER = 0.032f
        private const val FLIGHT = 0.62f
        private const val SWEEP_WAIT = 0.25f
        private const val FILL_START = 0.35f
        private const val FILL_ROW = 0.075f
        private const val FILL_LENGTH = 1.45f

        /** 0 for a plain single line up to 1 for big clears and long combos. */
        fun intensity(lines: Int, combo: Int): Float = ((lines - 1) * 0.25f + (combo - 1) * 0.11f).coerceIn(0f, 1f)
    }
}
