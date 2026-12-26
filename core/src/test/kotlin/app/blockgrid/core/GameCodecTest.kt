package app.blockgrid.core

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GameCodecTest {
    @Test fun `round trip through a whole game`() {
        val random = Random(5)
        var state = GameState(seed = -77, bestAtStart = 1_234, undoUsed = true, zen = true)
        repeat(200) {
            if (state.needsTray) state = state.withTray(FairGenerator.next(state.board, random))
            assertEquals(state, GameCodec.decode(GameCodec.encode(state)))
            state = Bots.greedy(state, random)?.after ?: return
            assertEquals(state, GameCodec.decode(GameCodec.encode(state)))
        }
    }

    @Test fun `saves of version 1 still load`() {
        // Written by app version 1.0.4.
        val old = "1;1027;1;1026;0;22:1,-,0:4;1284;2;1;17;9;3;5000;-77;1;11870"
        val state = GameCodec.decode(old)!!
        assertEquals(Board(1027), state.board)
        assertEquals(listOf(1, 2, 2), listOf(0, 1, 10).map { state.colors[it] })
        assertEquals(listOf(Piece(Shapes.all[22], 1), null, Piece(Shapes.all[0], 4)), state.tray)
        assertEquals(listOf(1284L, 5000L, 11870L), listOf(state.score, state.bestAtStart, state.nextPaletteAt))
        assertEquals(listOf(2, 1, 17, 9, 3, -77, 1), state.run { listOf(combo, idleMoves, moves, lines, bestCombo, seed, paletteStep) })
        assertEquals(false, state.zen)
        assertEquals("the undo of a running game is still available", false, state.undoUsed)
        assertEquals(state, GameCodec.decode(GameCodec.encode(state)))
        assertNull(GameCodec.decode("$old;0"))
    }

    @Test fun `ids in existing saves keep their meaning`() {
        assertEquals("#", Shapes.all[0].toString())
        assertEquals("..#/..#/###", Shapes.all[36].toString())
        assertEquals("#./.#", Shapes.all[37].toString())
        assertEquals("..#/.#./#..", Shapes.all[40].toString())
    }

    @Test fun `damaged saves are rejected`() {
        val good = GameCodec.encode(stateOf(Board.EMPTY, "#", "##", "###"))
        assertNotNull(GameCodec.decode(good))
        val bad = listOf(
            "", ";", "garbage", good.dropLast(3).substringBeforeLast(';'), "$good;1", "3" + good.drop(1),
            "1" + good.drop(1), good.dropLast(1) + "2", // version 1 has fewer fields; flags are 0 or 1
            good.replaceFirst("2;0;0", "2;0;5"), // color without a block
            good.replaceFirst("2;0;", "2;255;"), // unresolved full row
            good.replace("0:0", "99:0"), good.replace("0:0", "0:9"), good.replace("0:0", "x"),
            good.replace("0:0,", ""),
        )
        for (text in bad) assertNull("accepted: $text", GameCodec.decode(text))
    }
}
