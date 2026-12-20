package dali.hamza.shared.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The converter accepts calculations, not just single numbers: a sum like
 * "100 + 200 + 50" evaluates to 350; anything that is not a usable number or
 * expression stays null so the conversion never guesses.
 */
class AmountExpressionTest {

    @Test
    fun plainNumbersReadAsThemselves() {
        assertEquals(1000.0, AmountExpression.evaluate("1000"))
        assertEquals(1.5, AmountExpression.evaluate("1,5"))
        assertEquals(0.25, AmountExpression.evaluate(" 0.25 "))
    }

    @Test
    fun sumsAndProductsEvaluate() {
        assertEquals(350.0, AmountExpression.evaluate("100 + 200 + 50"))
        assertEquals(71.0, AmountExpression.evaluate("2 * 35.5"))
        assertEquals(2.5, AmountExpression.evaluate("10 / 4"))
        assertEquals(5.0, AmountExpression.evaluate("-5 + 10"))
    }

    @Test
    fun precedenceAndParenthesesHold() {
        assertEquals(14.0, AmountExpression.evaluate("2 + 3 * 4"))
        assertEquals(20.0, AmountExpression.evaluate("(2 + 3) * 4"))
        assertEquals(6.0, AmountExpression.evaluate("2 * (1 + 2)"))
    }

    @Test
    fun unusableInputIsNeverGuessed() {
        assertNull(AmountExpression.evaluate(""))
        assertNull(AmountExpression.evaluate("abc"))
        assertNull(AmountExpression.evaluate("1..2"))
        assertNull(AmountExpression.evaluate("(1 + 2"))
        assertNull(AmountExpression.evaluate("1 +"))
        assertNull(AmountExpression.evaluate("1 / 0"))
        assertNull(AmountExpression.evaluate("12 €"))
    }

    @Test
    fun isExpressionSeparatesSumsFromNumbers() {
        assertTrue(AmountExpression.isExpression("100 + 200"))
        assertTrue(AmountExpression.isExpression("2*3"))
        assertFalse(AmountExpression.isExpression("1000"))
        assertFalse(AmountExpression.isExpression("1,5"))
    }
}
