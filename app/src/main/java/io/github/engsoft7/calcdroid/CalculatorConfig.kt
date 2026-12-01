package io.github.engsoft7.calcdroid

import androidx.compose.runtime.saveable.listSaver

const val MODE_BASIC = "basic"
const val MODE_SCIENTIFIC = "sci"
const val MODE_GRAPH = "graph"
const val MODE_MATRIX = "matrix"
const val MODE_CONVERTER = "converter"
const val MODE_STATS = "stats"
const val MODE_FINANCE = "finance"

internal val MODES = listOf(
    MODE_BASIC to R.string.mode_basic,
    MODE_SCIENTIFIC to R.string.mode_scientific,
    MODE_GRAPH to R.string.mode_graph,
    MODE_MATRIX to R.string.mode_matrix,
    MODE_CONVERTER to R.string.mode_converter,
    MODE_STATS to R.string.mode_stats,
    MODE_FINANCE to R.string.mode_finance,
)

// "2nd" troca estas teclas pelas inversas.
internal val SECOND_FUNCTIONS = mapOf("sin" to "asin", "cos" to "acos", "tan" to "atan", "√" to "abs")

internal val SCIENTIFIC_ROWS = listOf(
    listOf("2nd", "sin", "cos", "tan"),
    listOf("ln", "log", "√", "^"),
    listOf("(", ")", "x²", "x⁻¹"),
    listOf("π", "e", "!", "mod")
)
internal val GRAPH_ROWS = listOf(
    listOf("sin", "cos", "tan", "√"),
    listOf("ln", "log", "(", ")"),
    listOf("π", "e", "^", "x")
)
internal val BASIC_ROWS = listOf(
    listOf("C", "⌫", "%", "/"),
    listOf("7", "8", "9", "*"),
    listOf("4", "5", "6", "-"),
    listOf("1", "2", "3", "+"),
    listOf("0", ".", "=")
)
internal val MEMORY_ROW = listOf("MC", "MR", "M+", "M-")

// Rótulo exibido na tecla quando difere do código usado na expressão
// (o "." vira o separador decimal do idioma, em Keypad).
internal val KEY_LABELS = mapOf(
    "*" to "×", "/" to "÷", "M-" to "M−",
    "asin" to "sin⁻¹", "acos" to "cos⁻¹", "atan" to "tan⁻¹", "abs" to "|x|"
)

// O que o TalkBack lê em cada tecla; dígitos e letras são lidos como estão.
internal val KEY_DESCRIPTIONS: Map<String, Int> = mapOf(
    "C" to R.string.key_clear,
    "AC" to R.string.key_clear,
    "⌫" to R.string.key_backspace,
    "%" to R.string.key_percent,
    "/" to R.string.key_divide,
    "*" to R.string.key_multiply,
    "-" to R.string.key_minus,
    "+" to R.string.key_plus,
    "=" to R.string.key_equals,
    "." to R.string.key_decimal,
    "^" to R.string.key_power,
    "√" to R.string.key_sqrt,
    "!" to R.string.key_factorial,
    "(" to R.string.key_open_paren,
    ")" to R.string.key_close_paren,
    "π" to R.string.key_pi,
    "e" to R.string.key_e,
    "x" to R.string.key_x,
    "sin" to R.string.key_sin,
    "cos" to R.string.key_cos,
    "tan" to R.string.key_tan,
    "asin" to R.string.key_asin,
    "acos" to R.string.key_acos,
    "atan" to R.string.key_atan,
    "abs" to R.string.key_abs,
    "ln" to R.string.key_ln,
    "log" to R.string.key_log,
    "x²" to R.string.key_square,
    "x⁻¹" to R.string.key_inverse,
    "mod" to R.string.key_mod,
    "2nd" to R.string.key_second,
    "MC" to R.string.key_mc,
    "MR" to R.string.key_mr,
    "M+" to R.string.key_mplus,
    "M-" to R.string.key_mminus,
    "±" to R.string.key_plusminus,
)

internal val CalcStateSaver = listSaver<CalcState, Any>(
    save = { listOf(it.expression, it.lastExpression, it.justEvaluated, it.plotExpression, it.memory, it.plotExpression2) },
    restore = {
        CalcState(
            expression = it[0] as String,
            lastExpression = it[1] as String,
            justEvaluated = it[2] as Boolean,
            plotExpression = it[3] as String,
            memory = it[4] as Double,
            plotExpression2 = it[5] as String
        )
    }
)
