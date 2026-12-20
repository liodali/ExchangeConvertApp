package dali.hamza.shared.common

/**
 * The amount a conversion runs on. A plain number ("1,000" / "1000.5") reads
 * as itself; a sum or product the user types ("100 + 200 + 50", "2 * 35.5")
 * is evaluated so the converter accepts calculations, not just single numbers.
 *
 * Only `+ - * / ( )`, digits and a decimal point are accepted — anything else
 * (letters, a second decimal point, an unbalanced parenthesis, division by
 * zero) yields null and the conversion stays disabled rather than guessing.
 * Pure and platform-neutral: the ViewModel and any preview read the same rule.
 */
object AmountExpression {

    /** The value of [raw], or null when it is not a usable number/expression. */
    fun evaluate(raw: String): Double? {
        val text = raw.trim().replace(',', '.')
        if (text.isEmpty()) return null
        text.toDoubleOrNull()?.let { return it.takeIf { v -> v.isFinite() } }
        val parser = Parser(text)
        val value = parser.expression() ?: return null
        if (!parser.atEnd()) return null
        return value.takeIf { it.isFinite() }
    }

    /** True when [raw] is a calculation rather than a single number. */
    fun isExpression(raw: String): Boolean = raw.any { it in "+-*/()" }

    private class Parser(private val text: String) {
        private var pos = 0

        fun atEnd(): Boolean {
            skipSpace()
            return pos >= text.length
        }

        private fun skipSpace() {
            while (pos < text.length && text[pos] == ' ') pos++
        }

        private fun peek(): Char? {
            skipSpace()
            return text.getOrNull(pos)
        }

        private fun take(c: Char): Boolean {
            if (peek() == c) {
                pos++
                return true
            }
            return false
        }

        /** expression = term { ('+' | '-') term } */
        fun expression(): Double? {
            var left = term() ?: return null
            while (true) {
                left = when {
                    take('+') -> left + (term() ?: return null)
                    take('-') -> left - (term() ?: return null)
                    else -> return left
                }
            }
        }

        /** term = factor { ('*' | '/') factor } */
        private fun term(): Double? {
            var left = factor() ?: return null
            while (true) {
                left = when {
                    take('*') -> left * (factor() ?: return null)
                    take('/') -> {
                        val right = factor() ?: return null
                        if (right == 0.0) return null
                        left / right
                    }
                    else -> return left
                }
            }
        }

        /** factor = number | '(' expression ')' | ('+' | '-') factor */
        private fun factor(): Double? {
            when {
                take('+') -> return factor()
                take('-') -> return factor()?.let { -it }
                take('(') -> {
                    val inner = expression() ?: return null
                    if (!take(')')) return null
                    return inner
                }
            }
            return number()
        }

        private fun number(): Double? {
            skipSpace()
            val start = pos
            var dots = 0
            while (pos < text.length && (text[pos].isDigit() || text[pos] == '.')) {
                if (text[pos] == '.' && ++dots > 1) return null
                pos++
            }
            if (pos == start) return null
            return text.substring(start, pos).toDoubleOrNull()
        }
    }
}
