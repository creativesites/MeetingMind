package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The living jar shows every idea (no cap), each inside the glass, in the same place every time. */
class JarLayoutTest {

    private fun ids(n: Int) = (1..n).map { "seed-$it" }

    @Test
    fun everyIdeaGetsASpot_noCap() {
        listOf(1, 12, 13, 40, 120, 300).forEach { n ->
            assertEquals("spots for $n", n, JarLayout.place(ids(n)).size)
        }
    }

    @Test
    fun everySpotSitsInsideTheGlass_belowTheShoulder() {
        listOf(1, 5, 30, 120, 300).forEach { n ->
            JarLayout.place(ids(n)).forEach { s ->
                assertTrue("x in glass ($n): $s", s.x - s.d / 2 >= 0.15f - 1e-4f && s.x + s.d / 2 <= 0.85f + 1e-4f)
                assertTrue("above the floor ($n): $s", s.y + s.d / 2 <= 0.95f * JarLayout.ASPECT + 1e-3f)
                assertTrue("below the shoulder ($n): $s", s.y - s.d / 2 >= 0.30f * JarLayout.ASPECT - 1e-3f)
            }
        }
    }

    @Test
    fun seedsShrinkAsTheJarFills() {
        val few = JarLayout.place(ids(4)).first().d
        val many = JarLayout.place(ids(200)).first().d
        assertTrue("$many < $few", many < few)
    }

    @Test
    fun theOldestSeedSitsLowest_andThePlaceIsTheSameEveryTime() {
        val list = ids(40)
        val a = JarLayout.place(list)
        assertEquals(a, JarLayout.place(list))
        // The list is newest first: the newest lands on top of the pile.
        assertTrue(a.first().y < a.last().y)
    }

    @Test
    fun anEmptyJarHasNoSpots() {
        assertTrue(JarLayout.place(emptyList()).isEmpty())
    }
}
