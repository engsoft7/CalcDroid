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


/** Componentes da área principal da calculadora, separados da Activity. */

@Composable
internal fun ReviewPrompt(colors: CalcColors, onRate: () -> Unit, onDismiss: () -> Unit) {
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
internal fun CalculatorArea(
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
