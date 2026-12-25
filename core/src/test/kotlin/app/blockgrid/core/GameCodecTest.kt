package app.blockgrid.core

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GameCodecTest {
    @Test fun `round trip through a whole game`() {
        val random = Random(5)
        var state = GameState(seed = -77, bestAtStart = 1_234)
        repeat(200) {
            if (state.needsTray) state = state.withTray(FairGenerator.next(state.board, random))
            assertEquals(state, GameCodec.decode(GameCodec.encode(state)))
            state = Bots.greedy(state, random)?.after ?: return
            assertEquals(state, GameCodec.decode(GameCodec.encode(state)))
        }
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
            "", ";", "garbage", good.dropLast(3).substringBeforeLast(';'), "$good;1", "2" + good.drop(1),
            good.replaceFirst("1;0;0", "1;0;5"), // color without a block
            good.replaceFirst("1;0;", "1;255;"), // unresolved full row
            good.replace("0:0", "99:0"), good.replace("0:0", "0:9"), good.replace("0:0", "x"),
            good.replace("0:0,", ""),
        )
        for (text in bad) assertNull("accepted: $text", GameCodec.decode(text))
    }
}
