package com.sparse.launcher

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.pow

object QuickCalc {
    private val OPERATOR_CHARS = charArrayOf('+', '-', '*', '×', '/', '÷', '%', '^')

    fun evaluate(input: String): String? {
        val cleaned = input.trim()
        if (cleaned.isEmpty()) return null
        if (cleaned.none { it.isDigit() }) return null
        if (cleaned.none { it in OPERATOR_CHARS }) return null

        val normalized = cleaned
            .replace('×', '*')
            .replace('÷', '/')
            .replace(Regex("\\s+"), "")

        val parser = Parser(normalized)
        val result = parser.parseExpression() ?: return null
        if (!parser.isAtEnd()) return null
        if (!result.isFinite()) return null

        return format(result)
    }

    private fun format(value: Double): String {
        val rounded = BigDecimal.valueOf(value)
            .setScale(6, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        val normalized = if (rounded.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else rounded
        return normalized.toPlainString()
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= s.length

        fun parseExpression(): Double? {
            var left = parseTerm() ?: return null
            while (pos < s.length) {
                val op = s[pos]
                if (op != '+' && op != '-') break
                pos++
                val right = parseTerm() ?: return null
                left = if (op == '+') left + right else left - right
            }
            return left
        }

        private fun parseTerm(): Double? {
            var left = parsePower() ?: return null
            while (pos < s.length) {
                val op = s[pos]
                if (op != '*' && op != '/' && op != '%') break
                pos++
                val right = parsePower() ?: return null
                left = when (op) {
                    '*' -> left * right
                    '/' -> if (right == 0.0) return null else left / right
                    '%' -> if (right == 0.0) return null else left % right
                    else -> return null
                }
            }
            return left
        }

        private fun parsePower(): Double? {
            val base = parseUnary() ?: return null
            if (pos < s.length && s[pos] == '^') {
                pos++
                val exp = parsePower() ?: return null
                return base.pow(exp)
            }
            return base
        }

        private fun parseUnary(): Double? {
            if (pos >= s.length) return null
            return when (s[pos]) {
                '+' -> {
                    pos++
                    parseUnary()
                }
                '-' -> {
                    pos++
                    parseUnary()?.let { -it }
                }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double? {
            if (pos >= s.length) return null
            if (s[pos] == '(') {
                pos++
                val value = parseExpression() ?: return null
                if (pos >= s.length || s[pos] != ')') return null
                pos++
                return value
            }
            val start = pos
            var seenDot = false
            while (pos < s.length) {
                val ch = s[pos]
                if (ch.isDigit()) {
                    pos++
                } else if (ch == '.' && !seenDot) {
                    seenDot = true
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) return null
            val token = s.substring(start, pos)
            if (token == ".") return null
            return token.toDoubleOrNull()
        }
    }
}
