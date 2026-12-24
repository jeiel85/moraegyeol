package com.jeiel85.moraegyeol

import com.jeiel85.moraegyeol.core.Garden
import com.jeiel85.moraegyeol.core.Rake
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CoreTest {
    private val gardens = (1..150).map { Garden(it) }
    private fun stroke(g: Garden, cells: List<Int>) = cells.size == cells.toSet().size && cells.none { it in g.stones } && cells.zipWithNext().all { (a, b) -> g.near(a, b) }

    @Test fun `every garden can be raked in one stroke`() = gardens.forEach { g ->
        assertEquals("garden ${g.number}", g.sand, g.solution.size); assertTrue("garden ${g.number}", stroke(g, g.solution))
        assertTrue("garden ${g.number}", g.stones.isNotEmpty() && g.stones.size <= g.w * g.h / 5)
    }

    @Test fun `a garden is the same every time and later ones are bigger`() {
        for (n in listOf(1, 8, 30)) { assertEquals(Garden(n).solution, Garden(n).solution); assertEquals(Garden(n).stones, Garden(n).stones) }
        assertEquals(16, gardens[0].w * gardens[0].h); assertEquals(48, gardens.last().w * gardens.last().h)
        assertTrue(gardens.zipWithNext().all { (a, b) -> a.w * a.h <= b.w * b.h })
    }

    @Test fun `the rake steps onto free sand beside it and back along its stroke`() {
        val g = gardens[4]; val s = g.solution; val r = Rake(g)
        assertEquals(1, r.move(s[1])); assertEquals(1, r.move(s[2])); assertEquals(0, r.move(s[2]))
        assertEquals(0, r.move(g.stones.first())); assertEquals(0, r.move(-1)); assertEquals(0, r.move(g.w * g.h))
        assertEquals(0, r.move(s.first { it !in r.cells && !g.near(r.head, it) }))
        assertEquals(-1, r.move(s[1])); assertEquals(s.take(2), r.cells)
        for (i in 2..5) r.move(s[i])
        assertTrue(r.backTo(s[2])); assertEquals(s.take(3), r.cells); assertFalse(r.backTo(s[2])); assertFalse(r.backTo(s[4]))
        r.clear(); assertEquals(s.take(1), r.cells)
    }

    @Test fun `a garden is done when all its sand is raked and then stays so`() = gardens.take(40).forEach { g ->
        val r = Rake(g); val s = g.solution
        for (i in 1 until s.size) { assertFalse(r.done); assertEquals(1, r.move(s[i])) }
        assertTrue(r.done); assertEquals(0, r.move(s[s.size - 2])); assertFalse(r.backTo(s[0])); assertFalse(r.hint()); assertTrue(Rake(g, r.log).done)
    }

    @Test fun `play goes on from the log and a useless log is ignored`() {
        val g = gardens[10]; val s = g.solution; val r = Rake(g); for (i in 1..6) r.move(s[i])
        assertEquals(r.cells, Rake(g, r.log).cells)
        val far = s.first { it != s[0] && !g.near(s[0], it) }
        for (bad in listOf("", "x", "999", "${s[0]},${s[0]}", "${s[1]}", "${s[0]},$far", "${s[0]},${g.stones.first()}", "${s[0]},,${s[1]}"))
            assertEquals(bad, s.take(1), Rake(g, bad).cells)
    }

    @Test fun `help finishes any garden from any stroke`() = gardens.take(90).forEach { g ->
        val r = Rake(g); val random = Random(g.number)
        repeat(random.nextInt(g.sand)) { g.around(r.head).filter { it !in r.cells }.randomOrNull(random)?.let { r.move(it) } }
        var asked = 0
        while (!r.done) { assertTrue(r.hint()); asked++; assertTrue("garden ${g.number}", asked <= g.sand); assertTrue(stroke(g, r.cells)) }
        assertEquals(g.sand, r.cells.size)
    }

    @Test fun `another way than the planned one is found`() {
        val g = gardens.first { g -> g.around(g.start).size > 1 }
        val other = g.around(g.start).first { it != g.solution[1] }
        g.finish(listOf(g.start, other))?.let { assertEquals(g.sand, it.size); assertTrue(stroke(g, it)); assertEquals(other, it[1]) }
    }
}
