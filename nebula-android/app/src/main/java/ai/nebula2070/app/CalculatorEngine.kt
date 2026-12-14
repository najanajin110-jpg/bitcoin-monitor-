package ai.nebula2070.app

/**
 * Small recursive-descent calculator with operator precedence and parentheses.
 * Supports +, -, *, /, decimal points and Persian/Arabic numerals.
 */
object CalculatorEngine {
    fun evaluate(source: String): Double {
        val normalized = source
            .replace('۰','0').replace('۱','1').replace('۲','2').replace('۳','3')
            .replace('۴','4').replace('۵','5').replace('۶','6').replace('۷','7')
            .replace('۸','8').replace('۹','9')
            .replace('٠','0').replace('١','1').replace('٢','2').replace('٣','3')
            .replace('٤','4').replace('٥','5').replace('٦','6').replace('٧','7')
            .replace('٨','8').replace('٩','9')
            .replace('×','*').replace('÷','/').replace('−','-')
            .replace(" ", "").replace("٫", ".")
        require(normalized.isNotBlank()) { "ابتدا یک عبارت وارد کن." }
        val parser = Parser(normalized)
        val result = parser.expression()
        require(parser.atEnd()) { "بخشی از عبارت قابل محاسبه نیست." }
        require(result.isFinite()) { "نتیجه خارج از محدوده مجاز است." }
        return result
    }

    private class Parser(private val input: String) {
        private var pos = 0
        fun atEnd() = pos == input.length

        fun expression(): Double {
            var value = term()
            while (pos < input.length && (input[pos] == '+' || input[pos] == '-')) {
                val op = input[pos++]
                val rhs = term()
                value = if (op == '+') value + rhs else value - rhs
            }
            return value
        }

        private fun term(): Double {
            var value = factor()
            while (pos < input.length && (input[pos] == '*' || input[pos] == '/')) {
                val op = input[pos++]
                val rhs = factor()
                if (op == '/' && rhs == 0.0) throw IllegalArgumentException("تقسیم بر صفر مجاز نیست.")
                value = if (op == '*') value * rhs else value / rhs
            }
            return value
        }

        private fun factor(): Double {
            if (pos >= input.length) throw IllegalArgumentException("عبارت ناقص است.")
            if (input[pos] == '+') { pos++; return factor() }
            if (input[pos] == '-') { pos++; return -factor() }
            if (input[pos] == '(') {
                pos++
                val value = expression()
                if (pos >= input.length || input[pos] != ')') throw IllegalArgumentException("پرانتز بسته نشده است.")
                pos++
                return value
            }
            val start = pos
            var dots = 0
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                if (input[pos] == '.') dots++
                if (dots > 1) throw IllegalArgumentException("عدد اعشاری نامعتبر است.")
                pos++
            }
            if (start == pos) throw IllegalArgumentException("عدد یا عملگر نامعتبر است.")
            return input.substring(start, pos).toDoubleOrNull()
                ?: throw IllegalArgumentException("عدد نامعتبر است.")
        }
    }
}
