package app.blockgrid.core

/** Searches for an order and positions in which a whole set can be placed. */
object SetSolver {
    data class Step(val index: Int, val row: Int, val col: Int)

    /** Returns a full solution, clears between the moves included, or `null` if there is none. */
    fun solve(board: Board, shapes: List<Shape>): List<Step>? {
        val dead = HashSet<Key>()
        val steps = ArrayList<Step>(shapes.size)

        fun search(current: Board, remaining: Int): Boolean {
            if (remaining == 0) return true
            val key = Key(current.bits, remaining)
            if (key in dead) return false
            for (index in shapes.indices) {
                if (remaining and (1 shl index) == 0) continue
                val shape = shapes[index]
                for (row in 0..Board.SIZE - shape.rows) {
                    for (col in 0..Board.SIZE - shape.cols) {
                        val mask = shape.maskAt(row, col)
                        if (current.bits and mask != 0L) continue
                        steps.add(Step(index, row, col))
                        if (search(current.with(mask).resolved(), remaining and (1 shl index).inv())) return true
                        steps.removeAt(steps.lastIndex)
                    }
                }
            }
            dead.add(key)
            return false
        }

        return if (search(board, (1 shl shapes.size) - 1)) steps.toList() else null
    }

    private data class Key(val bits: Long, val remaining: Int)
}
