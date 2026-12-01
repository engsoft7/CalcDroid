package io.github.engsoft7.calcdroid

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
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

@Composable
internal fun Chip(
    label: String,
    selected: Boolean,
    colors: CalcColors,
    modifier: Modifier = Modifier,
    small: Boolean = false
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colors.accent else colors.chip)
            .then(modifier)
            .padding(horizontal = 12.dp, vertical = if (small) 5.dp else 8.dp)
    ) {
        Text(
            text = label,
            fontSize = if (small) 12.sp else 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) colors.keyText else colors.chipText
        )
    }
}

/** Visor da conta ou, no modo gráfico, o gráfico com a f(x) embaixo. */
@Composable
internal fun CalcScreenArea(
    mode: String,
    calc: CalcState,
    degrees: Boolean,
    colors: CalcColors,
    decimalSep: Char,
    onPaste: (String) -> Unit,
    editingG: Boolean,
    modifier: Modifier = Modifier
) {
    if (mode == MODE_GRAPH) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GraphView(
                plotExpression = calc.plotExpression,
                plotExpression2 = calc.plotExpression2,
                degrees = degrees,
                colors = colors,
                decimalSep = decimalSep,
                modifier = Modifier.weight(1f)
            )
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                val graphText = prettyExpression(calc.expression, decimalSep).ifEmpty { "..." }
                Text(
                    text = (if (editingG) "g(x) = " else "f(x) = ") + graphText,
                    maxLines = 1,
                    fontSize = when {
                        graphText.length <= 18 -> 24.sp
                        graphText.length <= 34 -> 16.sp
                        else -> 12.sp
                    },
                    fontWeight = FontWeight.Light,
                    color = if (editingG) SecondCurveColor else colors.text
                )
            }
        }
    } else {
        ExpressionDisplay(calc, degrees, colors, decimalSep, onPaste, modifier)
    }
}

@Composable
internal fun ExpressionDisplay(
    calc: CalcState,
    degrees: Boolean,
    colors: CalcColors,
    decimalSep: Char,
    onPaste: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val errorText = stringResource(R.string.error)
    val copiedText = stringResource(R.string.copied)
    val pasteInvalid = stringResource(R.string.paste_invalid)
    // Copia o texto cru (com * e /, ponto decimal), que outros apps entendem
    // melhor do que os símbolos do visor.
    val rawText = calc.expression.ifEmpty { "0" }
    // Resultado como fração (1/3), quando ele é uma fração simples; o botão
    // alterna. Volta ao decimal a cada conta nova.
    val fraction = if (calc.justEvaluated) calc.expression.toDoubleOrNull()?.let { toFraction(it) } else null
    var showFraction by rememberSaveable(calc.expression) { mutableStateOf(false) }
    val displayText = when {
        rawText == ERROR_TEXT -> errorText
        showFraction && fraction != null -> fraction
        else -> prettyExpression(rawText, decimalSep)
    }
    // Prévia em cinza enquanto a conta é digitada.
    val preview = calc.preview(degrees)?.let { prettyExpression(it, decimalSep) }
    var menuOpen by remember { mutableStateOf(false) }

    fun copyToClipboard() {
        menuOpen = false
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("CalcDroid", rawText)))
        }
        // Do Android 13 em diante o próprio sistema confirma a cópia; um
        // Toast ali só duplicaria o aviso.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
        }
    }

    fun pasteFromClipboard() {
        menuOpen = false
        scope.launch {
            val text = clipboard.getClipEntry()?.clipData
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.coerceToText(context)?.toString()
            val clean = text?.let { sanitizePasted(it, decimalSep) }
            if (clean != null) onPaste(clean) else Toast.makeText(context, pasteInvalid, Toast.LENGTH_SHORT).show()
        }
    }

    val copyLabel = stringResource(R.string.copy)
    val pasteLabel = stringResource(R.string.paste)
    val memoryDesc = stringResource(R.string.memory_desc, prettyNumber(formatNumber(calc.memory), decimalSep))
    // Visor ocupa o espaço restante, ancorando o teclado embaixo
    BoxWithConstraints(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { menuOpen = true },
                    onTap = { menuOpen = false }
                )
            }
            // Mesmas ações para quem usa TalkBack.
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(copyLabel) { copyToClipboard(); true },
                    CustomAccessibilityAction(pasteLabel) { pasteFromClipboard(); true },
                )
            },
        contentAlignment = Alignment.BottomEnd
    ) {
        val displayHeight = maxHeight
        if (calc.memory != 0.0) {
            // Indica que há um valor guardado na memória.
            Text(
                text = "M",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .semantics { contentDescription = memoryDesc },
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colors.accent
            )
        }
        if (fraction != null && !menuOpen) {
            val label = stringResource(if (showFraction) R.string.decimal else R.string.fraction)
            val desc = stringResource(if (showFraction) R.string.decimal_desc else R.string.fraction_desc)
            Text(
                text = label,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.chip)
                    .clickable(role = Role.Button) { showFraction = !showFraction }
                    .semantics { contentDescription = desc }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                fontSize = 12.sp,
                color = colors.chipText
            )
        }
        if (menuOpen) {
            // Menu de copiar/colar, aberto ao segurar o visor.
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .shadow(4.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
            ) {
                Text(
                    text = copyLabel,
                    modifier = Modifier
                        .clickable(role = Role.Button) { copyToClipboard() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    fontSize = 15.sp,
                    color = colors.text
                )
                Text(
                    text = pasteLabel,
                    modifier = Modifier
                        .clickable(role = Role.Button) { pasteFromClipboard() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    fontSize = 15.sp,
                    color = colors.text
                )
            }
        }
        val previewSpace = if (preview != null) 30f else 0f
        Column(horizontalAlignment = Alignment.End) {
            if (calc.lastExpression.isNotEmpty()) {
                Text(
                    text = prettyExpression(calc.lastExpression, decimalSep),
                    fontSize = 18.sp,
                    color = colors.secondaryText,
                    maxLines = 1
                )
            }
            Text(
                text = displayText,
                textAlign = TextAlign.End,
                maxLines = 3,
                // Fonte diminui conforme a expressão cresce,
                // para não estourar a largura do visor.
                fontSize = minOf(
                    when {
                        displayText.length <= 9 -> 60f
                        displayText.length <= 14 -> 44f
                        displayText.length <= 24 -> 32f
                        displayText.length <= 40 -> 24f
                        else -> 20f
                    },
                    // Visor baixo (tela pequena ou dividida): a fonte cabe na
                    // altura que sobra depois da conta anterior e da prévia.
                    ((displayHeight.value - previewSpace - if (calc.lastExpression.isNotEmpty()) 26f else 0f) * 0.75f)
                        .coerceAtLeast(16f)
                ).sp,
                fontWeight = FontWeight.Light,
                color = colors.text
            )
            if (preview != null) {
                Text(
                    text = preview,
                    fontSize = 22.sp,
                    color = colors.secondaryText,
                    maxLines = 1
                )
            }
        }
    }
}

/** Lista das últimas contas; tocar numa a traz de volta para o visor. */
@Composable
internal fun HistoryPanel(
    entries: List<HistoryEntry>,
    colors: CalcColors,
    decimalSep: Char,
    onPick: (HistoryEntry) -> Unit,
    onClear: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.history),
                modifier = Modifier.weight(1f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = colors.text
            )
            if (entries.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.share),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onShare)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    fontSize = 14.sp,
                    color = colors.accent
                )
                Text(
                    text = stringResource(R.string.clear),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onClear)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    fontSize = 14.sp,
                    color = colors.accent
                )
            }
        }
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.history_empty), color = colors.secondaryText, fontSize = 15.sp)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(entries) { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { onPick(entry) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = prettyExpression(entry.expression, decimalSep) + " =",
                            fontSize = 14.sp,
                            color = colors.secondaryText,
                            maxLines = 1
                        )
                        Text(
                            text = prettyExpression(entry.result, decimalSep),
                            fontSize = 22.sp,
                            color = colors.text,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Grade de teclas. Com [rowHeight] as linhas têm altura fixa (retrato); sem
 * ele, dividem igualmente a altura disponível (paisagem). Posições "" ficam
 * vazias, e linhas mais curtas são completadas para manter a largura de
 * tecla igual em todas.
 */
@Composable
internal fun Keypad(
    rows: List<List<String>>,
    onKey: (String) -> Unit,
    colors: CalcColors,
    decimalSep: Char,
    modifier: Modifier = Modifier,
    rowHeight: Dp? = null,
    spacing: Dp = 12.dp,
    compact: Boolean = false,
    secondActive: Boolean = false
) {
    val columns = rows.maxOf { it.size }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        rows.forEach { row ->
            val rowModifier = if (rowHeight != null) Modifier.height(rowHeight) else Modifier.weight(1f)
            Row(
                modifier = rowModifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                row.forEach { key ->
                    if (key.isEmpty()) {
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        CalculatorButton(
                            key = key,
                            label = if (key == ".") decimalSep.toString() else KEY_LABELS[key] ?: key,
                            colors = colors,
                            compact = compact || key in MEMORY_ROW,
                            highlighted = key == "2nd" && secondActive,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { onKey(key) }
                        )
                    }
                }
                repeat(columns - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun keyColor(key: String, colors: CalcColors, highlighted: Boolean): Color =
    when {
        highlighted -> colors.operatorKey
        key in setOf("+", "-", "*", "/", "=", "%", "^") -> colors.operatorKey
        key in setOf("C", "AC", "⌫", "±") || key in MEMORY_ROW -> colors.grayKey
        key.length == 1 && (key[0].isDigit() || key == "." || key[0] in 'A'..'F') -> colors.numberKey
        else -> colors.functionKey
    }

@Composable
private fun CalculatorButton(
    key: String,
    label: String,
    colors: CalcColors,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val buttonColor = keyColor(key, colors, highlighted)
    val textColor = when (buttonColor) {
        colors.numberKey -> colors.numberKeyText
        colors.grayKey -> colors.grayKeyText
        else -> colors.keyText
    }
    val description = KEY_DESCRIPTIONS[key]?.let { stringResource(it) } ?: key
    val state = if (key == "2nd") stringResource(if (highlighted) R.string.key_on else R.string.key_off) else ""
    Box(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(buttonColor)
            .clickable(role = Role.Button, onClick = onClick)
            // O TalkBack lê "Multiplicar, botão" em vez do símbolo "×".
            .semantics { contentDescription = description + state },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            // A descrição acima já fala pela tecla; o texto não é lido de novo.
            modifier = Modifier.clearAndSetSemantics { },
            // Rótulos longos (sin, cos, log...) usam fonte menor para caber;
            // em paisagem as teclas são mais baixas, então tudo encolhe.
            fontSize = when {
                compact && label.length > 2 -> 15.sp
                compact -> 20.sp
                label.length > 3 -> 20.sp
                label.length > 2 -> 22.sp
                else -> 30.sp
            },
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}
