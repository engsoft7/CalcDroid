package io.github.engsoft7.calcdroid

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CalcPrefsTest {

    private lateinit var context: Context
    private lateinit var prefs: CalcPrefs

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("calcdroid", Context.MODE_PRIVATE)
            .edit().clear().commit()
        prefs = CalcPrefs(context)
    }

    @Test
    fun historicoPersisteEntreInstancias() {
        val entries = listOf(
            HistoryEntry("2+2", "4"),
            HistoryEntry("6*7", "42")
        )
        prefs.history = entries

        assertEquals(entries, CalcPrefs(context).history)
    }

    @Test
    fun memoriaEGrausPersistemEntreInstancias() {
        prefs.memory = 123.5
        prefs.degrees = false

        val restored = CalcPrefs(context)
        assertEquals(123.5, restored.memory, 0.0)
        assertFalse(restored.degrees)
    }

    @Test
    fun historicoRespeitaLimiteDeCinquentaItens() {
        val entries = (1..(HISTORY_LIMIT + 10)).map {
            HistoryEntry("$it+1", (it + 1).toString())
        }

        prefs.history = entries

        assertEquals(HISTORY_LIMIT, prefs.history.size)
        assertEquals(entries.take(HISTORY_LIMIT), prefs.history)
    }

    @Test
    fun historicoCodificadoIgnoraLinhasInvalidas() {
        val decoded = decodeHistory("2+2\\t4\\nlinha inválida\\n3*3\\t9")

        assertEquals(
            listOf(HistoryEntry("2+2", "4"), HistoryEntry("3*3", "9")),
            decoded
        )
    }

    @Test
    fun temaPersisteEValorInvalidoVoltaAoSistema() {
        prefs.themeMode = THEME_DARK
        assertEquals(THEME_DARK, CalcPrefs(context).themeMode)

        context.getSharedPreferences("calcdroid", Context.MODE_PRIVATE)
            .edit().putString("theme_mode", "unknown").commit()
        assertEquals(THEME_SYSTEM, CalcPrefs(context).themeMode)
    }

    @Test
    fun pedidoDeAvaliacaoAconteceUmaUnicaVez() {
        repeat(REVIEW_AFTER - 1) {
            assertFalse(prefs.countCalculationAndCheckReview())
        }
        assertTrue(prefs.countCalculationAndCheckReview())
        assertFalse(CalcPrefs(context).countCalculationAndCheckReview())
    }
}
