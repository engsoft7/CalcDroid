package io.github.engsoft7.calcdroid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Separador de milhar no visor (só exibição; a conta interna não muda). */
class ThousandsSeparatorTest {

    private fun br(expression: String) = prettyExpression(expression, ',', '.')
    private fun en(expression: String) = prettyExpression(expression, '.', ',')

    @Test
    fun separaMilharesNoPortugues() {
        assertEquals("1.234.567,89", br("1234567.89"))
        assertEquals("1.000", br("1000"))
        assertEquals("999", br("999"))
        assertEquals("-12.345", br("-12345"))
        assertEquals("12.345×2.000+1", br("12345*2000+1"))
    }

    @Test
    fun separaMilharesNoIngles() {
        assertEquals("1,234,567.89", en("1234567.89"))
        assertEquals("1,234.5×2", en("1234.5*2"))
    }

    @Test
    fun casasDecimaisEExpoenteNaoSaoAgrupados() {
        assertEquals("0,3333333333", br("0.3333333333"))
        assertEquals("1.234,56789", br("1234.56789"))
        assertEquals("1,5E+12", br("1.5E+12"))
        assertEquals("2E-1234", br("2E-1234"))
        assertEquals("2E1234", br("2E1234"))
    }

    @Test
    fun funcoesEOperadoresContinuamIguais() {
        assertEquals("sin⁻¹(0,5)+1.000", br("asin(0.5)+1000"))
        assertEquals("10.000 mod 3", br("10000mod3"))
        assertEquals("2^1.000", br("2^1000"))
        // Espaço fino do francês, ou outro separador do idioma.
        assertEquals("1\u202F234,5", prettyExpression("1234.5", ',', '\u202F'))
    }

    @Test
    fun separadorPadraoEOOpostoDoDecimal() {
        val sep = groupingSeparatorFor(',')
        // Depende do idioma da JVM, mas nunca é o próprio separador decimal.
        assertNotEquals(',', sep)
        assertNotEquals('.', groupingSeparatorFor('.'))
    }
}
