package app.blockgrid.core

import kotlin.random.Random

/** Automatic players of different skill for the simulations. */
object Bots {
    private fun moves(state: GameState): List<MoveResult> = buildList {
        state.tray.forEachIndexed { slot, piece ->
            if (piece == null) return@forEachIndexed
            for (r in 0..Board.SIZE - piece.shape.rows) for (c in 0..Board.SIZE - piece.shape.cols) {
                GameRules.place(state, slot, r, c)?.let(::add)
            }
        }
    }

    fun random(state: GameState, random: Random): MoveResult? = moves(state).randomOrNull(random)

    /** Clears lines when possible and otherwise keeps the board tidy. */
    fun greedy(state: GameState, random: Random): MoveResult? = moves(state).maxByOrNull {
        it.lines * 40 - FairGenerator.openEdges(it.after.board.bits) - it.after.board.filledCount + random.nextDouble()
    }
}
