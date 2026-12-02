package com.craftflowtechnologies.meetingmind.feature.learn.lesson

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckJudgingTest {
    @Test
    fun `the model answer is right exactly`() {
        assertEquals(NumberJudgement.Right(75.0), judgeNumber("75", expected = 75.0, tolerance = null))
    }

    @Test
    fun `a comma is read as the decimal mark`() {
        assertEquals(NumberJudgement.Right(2.5), judgeNumber("2,5", expected = 2.5, tolerance = null))
    }

    @Test
    fun `a spaced thousands separator is read as one number`() {
        assertEquals(NumberJudgement.Right(1200.0), judgeNumber("1 200", expected = 1200.0, tolerance = 0.5))
    }

    @Test
    fun `a value inside the tolerance is right, outside it is wrong`() {
        assertEquals(NumberJudgement.Right(75.4), judgeNumber("75.4", expected = 75.0, tolerance = 0.5))
        assertEquals(NumberJudgement.Wrong(75.6), judgeNumber("75.6", expected = 75.0, tolerance = 0.5))
    }

    @Test
    fun `with no tolerance a near miss is wrong`() {
        assertEquals(NumberJudgement.Wrong(75.01), judgeNumber("75.01", expected = 75.0, tolerance = null))
    }

    @Test
    fun `blank is empty and text is not a number`() {
        assertEquals(NumberJudgement.Empty, judgeNumber("   ", expected = 75.0, tolerance = null))
        assertEquals(NumberJudgement.NotANumber, judgeNumber("seventy five", expected = 75.0, tolerance = null))
        // The unit has its own field, so a unit typed into the number is not read as a number.
        assertEquals(NumberJudgement.NotANumber, judgeNumber("75 umol/min", expected = 75.0, tolerance = null))
    }

    @Test
    fun `parseNumber accepts a leading sign and a bare decimal, and rejects a dash or two points`() {
        assertEquals(-3.0, parseNumber("-3")!!, 1e-9)
        assertEquals(0.5, parseNumber(".5")!!, 1e-9)
        assertNull(parseNumber("1.2.3"))
        assertNull(parseNumber("-"))
    }

    @Test
    fun `an ordering is right only when every item is placed in the right position`() {
        val shown = listOf("Russia mobilises", "Germany's blank cheque", "Austria's ultimatum")
        val correct = listOf("Germany's blank cheque", "Austria's ultimatum", "Russia mobilises")

        // Tapping shown items 1, 2, 0 gives blank cheque, ultimatum, mobilises.
        assertTrue(judgeOrder(shown, listOf(1, 2, 0), correct))
        assertFalse(judgeOrder(shown, listOf(0, 1, 2), correct))
    }

    @Test
    fun `an ordering with an item missing is not right`() {
        val shown = listOf("a", "b")
        assertFalse(judgeOrder(shown, listOf(0), listOf("a", "b")))
    }

    @Test
    fun `a saved order reads back, dropping repeats and out-of-range indices`() {
        assertEquals(listOf(2, 0, 1), parseOrder("2,0,1", size = 3))
        assertEquals(listOf(2, 0), parseOrder("2,0,2,9", size = 3))
        assertEquals(emptyList<Int>(), parseOrder("", size = 3))
        assertEquals("2,0,1", encodeOrder(listOf(2, 0, 1)))
    }
}
