package io.github.engsoft7.calcdroid

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.engsoft7.calcdroid.ui.theme.CalcColors
import io.github.engsoft7.calcdroid.ui.theme.CalcDroidTheme
import io.github.engsoft7.calcdroid.ui.theme.calcColors
import kotlinx.coroutines.launch
import java.text.DecimalFormatSymbols
import kotlin.math.ceil

/** Números no visor com o separador decimal do idioma. */
fun prettyNumber(text: String, decimalSep: Char = ','): String = text.replace('.', decimalSep)

/**
 * Teclado de paisagem: as teclas científicas viram um bloco à esquerda do
 * teclado básico, alinhado por baixo, para que todas as linhas caibam na
 * altura reduzida da tela deitada. Posições vazias são "".
 */
internal fun sideBySideRows(
    extraRows: List<List<String>>,
    basicRows: List<List<String>>
): List<List<String>> {
    val keys = extraRows.flatten()
    val columns = ceil(keys.size.toDouble() / basicRows.size).toInt()
    val extra = keys.chunked(columns).map { it + List(columns - it.size) { "" } }
    val offset = basicRows.size - extra.size
    val basicColumns = basicRows.maxOf { it.size }
    return basicRows.mapIndexed { i, row ->
        val left = extra.getOrNull(i - offset) ?: List(columns) { "" }
        left + row + List(basicColumns - row.size) { "" }
    }
}

/**
 * Abre a página do app na Play Store (ou no navegador, se não houver Play).
 * Usado no lugar da biblioteca de In-App Review, que traz uma Activity com
 * setSystemUiVisibility, API descontinuada que a Play Console sinaliza.
 */
private fun openPlayStorePage(context: Context) {
    val id = context.packageName
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(market)
    } catch (e: ActivityNotFoundException) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

class MainActivity : ComponentActivity() {
    // Não chame enableEdgeToEdge() aqui. Com targetSdk 37 o sistema já aplica
    // edge-to-edge sozinho a partir da API 35, e por dentro aquela função usa
    // setStatusBarColor/setNavigationBarColor/setDecorFitsSystemWindows, que a
    // Play Console sinaliza como APIs descontinuadas. Sem a chamada, o R8
    // remove esse código e o aviso não aparece. Os insets continuam tratados
    // pelo safeDrawingPadding() da tela, e a cor dos ícones das barras vem do
    // tema (res/values-v35 e values-night-v35).
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = CalcPrefs(applicationContext)
        setContent {
            var themeMode by rememberSaveable { mutableStateOf(prefs.themeMode) }
            CalcDroidTheme(themeMode = themeMode) {
                var mode by rememberSaveable { mutableStateOf(MODE_BASIC) }
                BeautifulCalculatorScreen(
                    mode = mode,
                    onModeChange = { mode = it },
                    themeMode = themeMode,
                    onThemeModeChange = {
                        themeMode = it
                        prefs.themeMode = it
                    },
                    prefs = prefs
                )
            }
        }
    }
}

@Composable
fun BeautifulCalculatorScreen(
    mode: String = MODE_BASIC,
    onModeChange: (String) -> Unit = {},
    themeMode: String = THEME_SYSTEM,
    onThemeModeChange: (String) -> Unit = {},
    prefs: CalcPrefs? = null
) {
    val colors = calcColors(themeMode)
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val decimalSep = remember(locale) { DecimalFormatSymbols.getInstance(locale).decimalSeparator }
    // Cada modo guarda o próprio estado (matrizes, conversor) ao trocar de aba.
    val stateHolder = rememberSaveableStateHolder()

    // ---- Estado da calculadora de expressões (básica/científico/gráfico),
    // preservado ao girar a tela (rememberSaveable). A lógica das teclas fica
    // em CalculatorInput.kt. Memória, graus/radianos e histórico também
    // sobrevivem a fechar o app (CalcPrefs). ----
    var calc by rememberSaveable(stateSaver = CalcStateSaver) {
        mutableStateOf(CalcState(memory = prefs?.memory ?: 0.0))
    }
    var degrees by rememberSaveable { mutableStateOf(prefs?.degrees ?: true) }
    var secondFunctions by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var history by remember { mutableStateOf(prefs?.history ?: emptyList()) }
    var showReviewDialog by rememberSaveable { mutableStateOf(false) }
    val shareHistoryTitle = stringResource(R.string.share_history_title)
    // No gráfico: o teclado edita a g(x) em vez da f(x).
    var editingG by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(calc.memory) { prefs?.memory = calc.memory }
    LaunchedEffect(degrees) { prefs?.degrees = degrees }

    val onKey: (String) -> Unit = { key ->
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        if (key == "2nd") {
            secondFunctions = !secondFunctions
        } else {
            val after = calc.press(key, graphMode = mode == MODE_GRAPH, degrees = degrees, secondPlot = editingG)
            if (key == "=" && after.justEvaluated && after.expression != ERROR_TEXT) {
                history = addToHistory(history, HistoryEntry(after.lastExpression.removeSuffix(" ="), after.expression))
                prefs?.history = history
                if (prefs?.countCalculationAndCheckReview() == true) showReviewDialog = true
            }
            calc = after
            // A segunda função vale para uma tecla, como nas calculadoras.
            if (key in SECOND_FUNCTIONS.values) secondFunctions = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                // Mantém o conteúdo fora da barra de status e da barra de
                // navegação nos aparelhos edge-to-edge (Android 15+).
                .safeDrawingPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Seletor de modo (com rolagem horizontal para telas estreitas). Os
            // últimos modos ficavam cortados na borda; a linha rola até o
            // escolhido.
            val modeScroll = rememberScrollState()
            LaunchedEffect(mode) {
                val index = MODES.indexOfFirst { it.first == mode }
                modeScroll.animateScrollTo(if (index >= MODES.size - 2) modeScroll.maxValue else 0)
            }
            Row(
                modifier = Modifier.horizontalScroll(modeScroll),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MODES.forEach { (id, label) ->
                    Chip(
                        label = stringResource(label),
                        selected = mode == id,
                        colors = colors,
                        modifier = Modifier.selectable(
                            selected = mode == id,
                            role = Role.Tab,
                            onClick = {
                                onModeChange(id)
                                showHistory = false
                            }
                        )
                    )
                }
            }

            // Tema pode ser alterado em qualquer modo e é salvo nas preferências.
            val themeName = stringResource(
                when (themeMode) {
                    THEME_LIGHT -> R.string.theme_light
                    THEME_DARK -> R.string.theme_dark
                    else -> R.string.theme_system
                }
            )
            val themeDescription = stringResource(R.string.theme_description, themeName)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Chip(
                    label = stringResource(R.string.theme) + ": " + themeName,
                    selected = false,
                    colors = colors,
                    small = true,
                    modifier = Modifier
                        .semantics { contentDescription = themeDescription }
                        .clickable(role = Role.Button) {
                            val next = when (themeMode) {
                                THEME_SYSTEM -> THEME_LIGHT
                                THEME_LIGHT -> THEME_DARK
                                else -> THEME_SYSTEM
                            }
                            onThemeModeChange(next)
                        }
                )
            }

            // Opções do modo, numa linha própria: na linha de modos, que rola de
            // lado, elas ficavam escondidas fora da tela nos celulares estreitos.
            if (mode == MODE_BASIC || mode == MODE_SCIENTIFIC || mode == MODE_GRAPH) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mode == MODE_GRAPH) {
                        // Qual função o teclado está editando.
                        listOf(false to "f(x)", true to "g(x)").forEach { (second, label) ->
                            Chip(
                                label = label,
                                selected = editingG == second,
                                colors = colors,
                                small = true,
                                modifier = Modifier.selectable(
                                    selected = editingG == second,
                                    role = Role.Tab,
                                    onClick = {
                                        if (editingG != second) {
                                            editingG = second
                                            calc = calc.copy(
                                                expression = if (second) calc.plotExpression2 else calc.plotExpression,
                                                lastExpression = "",
                                                justEvaluated = false
                                            )
                                        }
                                    }
                                )
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    if (mode == MODE_SCIENTIFIC || mode == MODE_GRAPH) {
                        // Mostra a unidade em uso; tocar alterna.
                        val desc = stringResource(if (degrees) R.string.degrees_desc else R.string.radians_desc)
                        Chip(
                            label = stringResource(if (degrees) R.string.degrees_short else R.string.radians_short),
                            selected = false,
                            colors = colors,
                            small = true,
                            modifier = Modifier
                                .semantics { contentDescription = desc }
                                .clickable(role = Role.Switch) { degrees = !degrees }
                        )
                    }
                    if (mode == MODE_BASIC || mode == MODE_SCIENTIFIC) {
                        Chip(
                            label = stringResource(R.string.history),
                            selected = showHistory,
                            colors = colors,
                            small = true,
                            modifier = Modifier.toggleable(
                                value = showHistory,
                                role = Role.Switch,
                                onValueChange = { showHistory = it }
                            )
                        )
                    }
                }
            }

            val contentModifier = Modifier
                .weight(1f)
                .fillMaxWidth()
            stateHolder.SaveableStateProvider(mode) {
                when (mode) {
                    MODE_MATRIX -> MatrixScreen(colors, decimalSep, contentModifier)
                    MODE_CONVERTER -> ConverterScreen(colors, decimalSep, contentModifier)
                    MODE_STATS -> StatsScreen(colors, decimalSep, contentModifier)
                    MODE_FINANCE -> FinanceScreen(colors, decimalSep, contentModifier)
                    else -> CalculatorArea(
                        mode = mode,
                        calc = calc,
                        degrees = degrees,
                        secondFunctions = secondFunctions,
                        showHistory = showHistory,
                        history = history,
                        colors = colors,
                        decimalSep = decimalSep,
                        onKey = onKey,
                        onPaste = { text -> calc = calc.paste(text) },
                        editingG = mode == MODE_GRAPH && editingG,
                        onPickHistory = { entry ->
                            calc = calc.copy(expression = entry.expression, lastExpression = "", justEvaluated = false)
                            showHistory = false
                        },
                        onClearHistory = {
                            history = emptyList()
                            prefs?.history = emptyList()
                        },
                        onShareHistory = {
                            val text = history.joinToString("\n") { entry ->
                                "${prettyExpression(entry.expression, decimalSep)} = ${prettyNumber(entry.result, decimalSep)}"
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, shareHistoryTitle))
                        },
                        modifier = contentModifier
                    )
                }
            }
        }
        if (showReviewDialog) {
            // Pedido de avaliação, uma única vez depois de uso de verdade.
            // Desenhado na própria tela: o Dialog/AlertDialog do Compose abre
            // outra janela e traz setDecorFitsSystemWindows/setSystemUiVisibility,
            // APIs descontinuadas que a Play Console sinaliza (ver build.yml).
            ReviewPrompt(
                colors = colors,
                onRate = {
                    showReviewDialog = false
                    openPlayStorePage(context)
                },
                onDismiss = { showReviewDialog = false }
            )
        }
    }
}

