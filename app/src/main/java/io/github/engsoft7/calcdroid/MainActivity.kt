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
import androidx.compose.runtime.saveable.listSaver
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

const val MODE_BASIC = "basic"
const val MODE_SCIENTIFIC = "sci"
const val MODE_GRAPH = "graph"
const val MODE_MATRIX = "matrix"
const val MODE_CONVERTER = "converter"
const val MODE_STATS = "stats"
const val MODE_FINANCE = "finance"

private val MODES = listOf(
    MODE_BASIC to R.string.mode_basic,
    MODE_SCIENTIFIC to R.string.mode_scientific,
    MODE_GRAPH to R.string.mode_graph,
    MODE_MATRIX to R.string.mode_matrix,
    MODE_CONVERTER to R.string.mode_converter,
    MODE_STATS to R.string.mode_stats,
    MODE_FINANCE to R.string.mode_finance,
)

// "2nd" troca estas teclas pelas inversas.
private val SECOND_FUNCTIONS = mapOf("sin" to "asin", "cos" to "acos", "tan" to "atan", "√" to "abs")

private val SCIENTIFIC_ROWS = listOf(
    listOf("2nd", "sin", "cos", "tan"),
    listOf("ln", "log", "√", "^"),
    listOf("(", ")", "x²", "x⁻¹"),
    listOf("π", "e", "!", "mod")
)
private val GRAPH_ROWS = listOf(
    listOf("sin", "cos", "tan", "√"),
    listOf("ln", "log", "(", ")"),
    listOf("π", "e", "^", "x")
)
private val BASIC_ROWS = listOf(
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

private val CalcStateSaver = listSaver<CalcState, Any>(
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

@Composable
private fun ReviewPrompt(colors: CalcColors, onRate: () -> Unit, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            // Tocar fora fecha, como num diálogo.
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.card)
                .clickable(enabled = false) { }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.review_title), fontSize = 20.sp, fontWeight = FontWeight.Medium, color = colors.text)
            Text(stringResource(R.string.review_text), fontSize = 15.sp, color = colors.secondaryText)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Text(
                    stringResource(R.string.review_later),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = colors.secondaryText,
                    fontSize = 15.sp
                )
                Text(
                    stringResource(R.string.review_rate),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent)
                        .clickable(role = Role.Button, onClick = onRate)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    color = colors.keyText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/** Visor (ou gráfico, ou histórico) e teclado dos modos de expressão. */
@Composable
private fun CalculatorArea(
    mode: String,
    calc: CalcState,
    degrees: Boolean,
    secondFunctions: Boolean,
    showHistory: Boolean,
    history: List<HistoryEntry>,
    colors: CalcColors,
    decimalSep: Char,
    onKey: (String) -> Unit,
    onPaste: (String) -> Unit,
    onPickHistory: (HistoryEntry) -> Unit,
    onClearHistory: () -> Unit,
    onShareHistory: () -> Unit,
    modifier: Modifier = Modifier,
    editingG: Boolean = false,
) {
    BoxWithConstraints(modifier) {
        val extraRows = when (mode) {
            MODE_SCIENTIFIC -> SCIENTIFIC_ROWS
            MODE_GRAPH -> GRAPH_ROWS
            else -> emptyList()
        }.map { row ->
            row.map { key -> if (secondFunctions) SECOND_FUNCTIONS[key] ?: key else key }
        }
        val memoryRow = if (mode == MODE_GRAPH) null else MEMORY_ROW
        if (showHistory && mode != MODE_GRAPH) {
            // O histórico ocupa a área toda (visor e teclado): no lugar só do
            // visor cabia uma conta. Tocar numa conta a traz de volta.
            HistoryPanel(history, colors, decimalSep, onPickHistory, onClearHistory, onShareHistory, Modifier.fillMaxSize())
        } else if (maxWidth > maxHeight) {
            // Paisagem (ou janela larga e baixa): visor/gráfico à esquerda e
            // teclado à direita. Empilhados, as linhas do modo científico não
            // caberiam na altura.
            val rows = if (extraRows.isEmpty()) BASIC_ROWS else sideBySideRows(extraRows, BASIC_ROWS)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CalcScreenArea(
                    mode, calc, degrees, colors, decimalSep, onPaste, editingG,
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .weight(if (extraRows.isEmpty()) 1f else 1.6f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (memoryRow != null) {
                        Keypad(
                            listOf(memoryRow), onKey, colors, decimalSep,
                            rowHeight = 30.dp, spacing = 8.dp, compact = true, secondActive = secondFunctions
                        )
                    }
                    Keypad(
                        rows, onKey, colors, decimalSep,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        spacing = 8.dp, compact = true, secondActive = secondFunctions
                    )
                }
            }
        } else {
            val rows = extraRows + BASIC_ROWS
            val rowCount = rows.size
            // Teclas quadradas quando a tela permite, mas nunca mais altas do
            // que o espaço disponível (reservando área mínima para o visor —
            // ou para o gráfico — e para a linha de memória), para nenhuma
            // linha ficar cortada embaixo.
            fun cellMaxHeight(spacing: Dp, memoryKey: Dp, display: Dp): Dp {
                val memoryHeight = if (memoryRow != null) memoryKey + spacing else 0.dp
                val reserved = display + memoryHeight
                return (maxHeight - reserved - spacing * rowCount) / rowCount
            }
            // Em telas baixas (celulares pequenos, tela dividida) as teclas e
            // os espaços encolhem antes do visor: com altura mínima fixa de
            // 40dp o visor chegava a sumir e o resultado ficava fora dele.
            val normalDisplay = if (mode == MODE_GRAPH) 200.dp else 100.dp
            val tight = cellMaxHeight(12.dp, 34.dp, normalDisplay) < 40.dp
            val spacing = if (tight) 6.dp else 12.dp
            val memoryKeyHeight = if (tight) 28.dp else 34.dp
            // Muito apertado (modo científico em tela dividida): o visor
            // aceita ficar menor, mas nunca some.
            val display = if (tight) (if (mode == MODE_GRAPH) 140.dp else 72.dp) else normalDisplay
            val cellWidth = (maxWidth - spacing * 3) / 4
            // Em tablets (tela larga em pé) as teclas quadradas passariam de
            // 150dp; o teto de 96dp deixa o resto da altura para o visor.
            val buttonHeight = minOf(cellWidth, cellMaxHeight(spacing, memoryKeyHeight, display), 96.dp)
                .coerceAtLeast(20.dp)

            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing)) {
                CalcScreenArea(
                    mode, calc, degrees, colors, decimalSep, onPaste, editingG,
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                if (memoryRow != null) {
                    Keypad(
                        listOf(memoryRow), onKey, colors, decimalSep,
                        rowHeight = memoryKeyHeight, spacing = spacing, compact = true, secondActive = secondFunctions
                    )
                }
                Keypad(
                    rows, onKey, colors, decimalSep,
                    rowHeight = buttonHeight, spacing = spacing, compact = tight, secondActive = secondFunctions
                )
            }
        }
    }
}
