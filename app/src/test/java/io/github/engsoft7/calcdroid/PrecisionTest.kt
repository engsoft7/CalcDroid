package io.github.engsoft7.calcdroid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Precisão e exibição de resultados (números pequenos, grandes, trigonometria). */
class PrecisionTest {

    private fun type(vararg keys: String, start: CalcState = CalcState(), degrees: Boolean = true) =
        keys.fold(start) { state, key -> state.press(key, degrees = degrees) }

    private fun result(expression: String, degrees: Boolean = true) =
        formatNumber(ExpressionEvaluator.evaluate(expression, degrees = degrees), showTiny = true)

    @Test
    fun numerosPequenosNaoViramZero() {
        assertEquals("1E-12", result("10^-12"))
        assertEquals("6.626E-34", result("6.626*10^-34"))
        assertEquals("1.234568E-8", result("1.23456789*10^-8"))
        // A faixa normal continua por extenso.
        assertEquals("0.000001", result("10^-6"))
        assertEquals("0.6666666667", result("2/3"))
        // Telas de matriz/estatística continuam escondendo o resíduo.
        assertEquals("0", formatNumber(1e-17))
    }

    @Test
    fun numerosGrandesSemLixoBinario() {
        assertEquals("33333333333.3333", result("10^11/3"))
        assertEquals("100000000000.1", result("100000000000.1"))
        assertEquals("100000000000.1", result("99999999999.9+0.2"))
        assertEquals("1E+15", result("10^15"))
    }

    @Test
    fun subtracaoQueDeveriaDarZero() {
        assertEquals("0", result("0.1+0.2-0.3"))
        assertEquals("0", result("1-0.9-0.1"))
        assertEquals("0", result("√2^2-2"))
        assertEquals("0", result("(0.1+0.2)*10-3"))
        // Diferenças reais ficam intactas.
        assertEquals("1", result("1E+12+1-1E+12"))
        assertEquals("1E-10", result("1.0000000001-1"))
    }

    @Test
    fun tangenteIndefinidaEValoresExatos() {
        assertEquals("Erro", result("tan(90)"))
        assertEquals("Erro", result("tan(270)"))
        assertEquals("Erro", result("tan(-90)"))
        assertEquals("Erro", result("tan(π/2)", degrees = false))
        assertEquals("0", result("tan(180)"))
        assertEquals("1", result("tan(45)"))
        assertEquals("0", result("sin(180)"))
        assertEquals("0", result("sin(π)", degrees = false))
        assertEquals("0", result("cos(90)"))
        assertEquals("-1", result("sin(-90)"))
        assertEquals("-1", result("cos(540)"))
        assertEquals("0.5", result("sin(30)"))
        // Ângulos minúsculos de verdade não são zerados.
        assertEquals("1E-9", result("sin(10^-9)", degrees = false))
    }

    @Test
    fun continuarContaUsaValorCompleto() {
        val third = type("1", "/", "3", "=")
        assertEquals("0.3333333333", third.expression)
        assertEquals("1", type("*", "3", "=", start = third).expression)
        assertEquals("1", type("2", "/", "3", "=", "*", "3", "/", "2", "=").expression)
        // Um dígito começa uma conta nova, sem o valor guardado.
        assertEquals("7", type("7", start = third).expression)
        assertEquals("", type("7", start = third).exactResult)
        // Resultado exato não guarda nada a mais.
        assertEquals("", type("2", "+", "3", "=").exactResult)
    }

    @Test
    fun memoriaUsaValorCompleto() {
        val s = type("1", "/", "3", "=", "M+", "C", "MR", "*", "3", "=")
        assertTrue(s.memory > 0.33333333333333)
        // MR mostra o valor arredondado, mas M+ guardou o completo.
        assertEquals(1.0 / 3, s.memory, 1e-14)
    }

    @Test
    fun resultadoNegativoVaiEntreParentesesNaPotencia() {
        val neg = type("5", "-", "8", "=")
        assertEquals("-3", neg.expression)
        assertEquals("9", type("x²", "=", start = neg).expression)
        assertEquals("(-3)^2", type("x²", start = neg).expression)
        assertEquals("-27", type("^", "3", "=", start = neg).expression)
        assertEquals("Erro", type("!", "=", start = neg).expression)
        // Soma e subtração continuam sem parênteses.
        assertEquals("-3+1", type("+", "1", start = neg).expression)
    }

    @Test
    fun zeroAEsquerdaNoMeioDaConta() {
        assertEquals("5+7", type("5", "+", "0", "7").expression)
        assertEquals("5+0", type("5", "+", "0", "0").expression)
        assertEquals("5+0.07", type("5", "+", "0", ".", "0", "7").expression)
        assertEquals("100", type("1", "0", "0").expression)
        assertEquals("2*30", type("2", "*", "3", "0").expression)
        assertEquals("7", type("0", "0", "7").expression)
    }
}
