package com.sparse.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickCalcTest {
    @Test
    fun evaluatesPrecedenceAndParentheses() {
        assertEquals("14", QuickCalc.evaluate("2 + 3 * 4"))
        assertEquals("20", QuickCalc.evaluate("(2 + 3) * 4"))
        assertEquals("512", QuickCalc.evaluate("2^3^2"))
        assertEquals("3", QuickCalc.evaluate("10 % 7 + 0"))
    }

    @Test
    fun evaluatesDecimalsUnicodeOpsAndUnaryMinus() {
        assertEquals("7.5", QuickCalc.evaluate("1.5 × 5"))
        assertEquals("2.5", QuickCalc.evaluate("5 ÷ 2"))
        assertEquals("-3", QuickCalc.evaluate("-5 + 2"))
        assertEquals("2", QuickCalc.evaluate("-(-2)"))
        assertEquals("0.333333", QuickCalc.evaluate("1 / 3"))
    }

    @Test
    fun rejectsDivisionByZeroAndIncompleteSyntax() {
        assertNull(QuickCalc.evaluate("10 / 0"))
        assertNull(QuickCalc.evaluate("10 % 0"))
        assertNull(QuickCalc.evaluate("2 +"))
        assertNull(QuickCalc.evaluate("(2 + 3"))
        assertNull(QuickCalc.evaluate("2 + abc"))
    }

    @Test
    fun rejectsNonExpressions() {
        assertNull(QuickCalc.evaluate(""))
        assertNull(QuickCalc.evaluate("   "))
        assertNull(QuickCalc.evaluate("42"))
        assertNull(QuickCalc.evaluate("maps"))
        assertNull(QuickCalc.evaluate("a-b"))
    }
}
