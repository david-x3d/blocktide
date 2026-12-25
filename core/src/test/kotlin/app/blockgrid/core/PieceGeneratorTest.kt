package app.blockgrid.core

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PieceGeneratorTest {
    @Test fun `fair sets are solvable even on crowded boards`() {
        val random = Random(1)
        repeat(5_000) {
            val board = Board(random.nextLong() or random.nextLong()).resolved()
            val shapes = FairGenerator.next(board, random).map { it.shape }
            assertNotNull("$board $shapes", SetSolver.solve(board, shapes))
        }
    }

    @Test fun `solver agrees with naive search and its solutions can be replayed`() {
        val random = Random(2)
        var unsolvable = 0
        repeat(400) {
            val board = Board(random.nextLong() or random.nextLong()).resolved()
            val shapes = RandomGenerator.next(board, random).map { it.shape }
            val solution = SetSolver.solve(board, shapes)
            assertEquals(NaiveBoard(board).canPlaceAll(shapes), solution != null)
            if (solution == null) { unsolvable++; return@repeat }
            var current = board
            for ((index, row, col) in solution) {
                assertTrue(current.fits(shapes[index], row, col))
                current = current.with(shapes[index].maskAt(row, col)).resolved()
            }
        }
        assertTrue("the check must see both outcomes", unsolvable in 1..399)
    }

    @Test fun `random mode draws every shape equally often`() {
        val random = Random(3)
        val counts = IntArray(Shapes.all.size)
        repeat(1_000 * Shapes.all.size) { RandomGenerator.next(Board.EMPTY, random).forEach { counts[it.shape.id]++ } }
        counts.forEach { assertTrue("$it", it in 2_700..3_300) }
    }

    @Test fun `fair mode prefers pieces that complete lines but stays varied`() {
        val board = boardOf(
            "#####...", "........", "........", "........",
            "........", "........", "........", "........",
        )
        val random = Random(4)
        fun share(generator: PieceGenerator) =
            (0 until 4_000).count { generator.next(board, random).any { p -> p.shape.toString().startsWith("###") } } / 4_000.0
        val fair = share(FairGenerator)
        val chance = share(RandomGenerator)
        assertTrue("fair $fair vs random $chance", fair > chance + 0.05 && fair < 0.97)
        val seen = (0 until 3_000).flatMap { FairGenerator.next(board, random) }.map { it.shape.id }.toSet()
        assertEquals(Shapes.all.size, seen.size)
    }

    @Test fun `pieces of a set have different colors`() {
        val random = Random(5)
        repeat(200) {
            assertEquals(3, FairGenerator.next(Board.EMPTY, random).map { it.color }.toSet().size)
            assertEquals(3, RandomGenerator.next(Board.EMPTY, random).map { it.color }.toSet().size)
        }
    }

    @Test fun `generating a fair set is fast`() {
        val random = Random(6)
        val boards = List(2_000) { Board(random.nextLong() and random.nextLong()).resolved() }
        boards.forEach { FairGenerator.next(it, random) }
        val start = System.nanoTime()
        boards.forEach { FairGenerator.next(it, random) }
        val micros = (System.nanoTime() - start) / 1_000 / boards.size
        println("fair set: $micros µs on average")
        assertTrue(micros < 5_000)
    }

    @Test fun `sets follow a rhythm that gets tougher and help comes only on crowded boards`() {
        val random = Random(6)
        val open = Board((1L shl 20) - 1)
        val crowded = Board((1L shl 45) - 1)
        fun share(mood: FairGenerator.Mood, board: Board, moves: Int) =
            (0 until 4_000).count { FairGenerator.mood(board, random, moves) == mood } / 4_000.0
        assertTrue(share(FairGenerator.Mood.BUILD, open, 0) > 0.7)
        assertTrue(share(FairGenerator.Mood.PAYOFF, open, 3) > 0.7)
        assertTrue(share(FairGenerator.Mood.CHALLENGE, open, 9) > 0.7)
        assertTrue(share(FairGenerator.Mood.CHALLENGE, open, 300) > share(FairGenerator.Mood.CHALLENGE, open, 0) + 0.1)
        assertEquals(0.0, share(FairGenerator.Mood.RESCUE, open, 0), 0.0)
        assertTrue(share(FairGenerator.Mood.RESCUE, crowded, 0) in 0.55..0.65)
        assertTrue(share(FairGenerator.Mood.RESCUE, crowded, 300) in 0.35..0.45)
    }

    @Test fun `payoff sets offer clearly more lines than chance`() {
        val board = boardOf(
            "######..", "######..", "........", "...##...",
            "...##...", "........", "#######.", "........",
        )
        val random = Random(7)
        val naive = NaiveBoard(board)
        val lines = Shapes.all.associateWith { shape ->
            (0..63).filter { naive.fits(shape, it / 8, it % 8) }.maxOfOrNull { naive.place(shape, it / 8, it % 8).second } ?: 0
        }
        fun lines(generator: PieceGenerator) =
            (0 until 4_000).sumOf { generator.next(board, random, DealContext(moves = 3)).sumOf { p -> lines.getValue(p.shape) } } / 4_000.0
        val smart = lines(FairGenerator)
        val chance = lines(RandomGenerator)
        println("lines on offer per set: smart $smart, random $chance")
        assertTrue("$smart vs $chance", smart > chance * 1.2)
    }

    @Test fun `a new set repeats at most one shape of the last one`() {
        val random = Random(8)
        var previous = emptyList<Shape>()
        repeat(2_000) {
            val set = FairGenerator.next(Board.EMPTY, random, DealContext(previous = previous)).map { it.shape }
            assertTrue("$previous -> $set", set.count { it in previous } <= 1)
            previous = set
        }
    }

    @Test fun `tiny pieces become rare later in the game`() {
        val random = Random(9)
        fun tiny(score: Long) = (0 until 3_000).sumOf {
            FairGenerator.next(Board.EMPTY, random, DealContext(score)).count { p -> p.shape.cellCount <= 2 }
        }
        val early = tiny(0)
        val late = tiny(FairGenerator.TINY_LIMIT_SCORE)
        assertTrue("$early -> $late", late < early / 2 && late > 0)
    }
}
