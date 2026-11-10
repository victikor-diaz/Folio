package com.example.folio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.folio.ui.theme.Folio
import com.example.folio.util.DayLetters
import com.example.folio.util.monthShort
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil

private val EDGE = 2.dp

/**
 * Grid de actividad estilo contribuciones de GitHub: columnas = semanas,
 * filas = lunes…domingo. Arranca desplazado al final (la semana actual).
 */
@Composable
fun ActivityHeatmap(
    counts: Map<Long, Int>,
    today: LocalDate,
    modifier: Modifier = Modifier,
    weeks: Int = 26,
    cell: Dp = 13.dp,
    gap: Dp = 3.dp,
    binary: Boolean = false,
    showLabels: Boolean = true,
    onDayClick: ((LocalDate) -> Unit)? = null,
) {
    val palette = Folio.colors
    val start = remember(today, weeks) {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks((weeks - 1).toLong())
    }
    val max = remember(counts) { (counts.values.maxOrNull() ?: 0).coerceAtLeast(1) }
    val active = remember(counts, start) {
        counts.count { (day, n) -> n > 0 && day in start.toEpochDay()..today.toEpochDay() }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = palette.muted, fontSize = 10.sp)
    val labelHeight = if (showLabels) 16.dp else 0.dp
    val step = cell + gap

    Row(modifier) {
        if (showLabels) {
            Column(Modifier.padding(top = labelHeight + EDGE, end = 6.dp)) {
                DayLetters.forEachIndexed { i, letter ->
                    Box(Modifier.height(step), contentAlignment = Alignment.CenterStart) {
                        if (i % 2 == 0 && i < 6) Text(letter, style = labelStyle)
                    }
                }
            }
        }
        Box(Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true)) {
            val tap = if (onDayClick != null) {
                Modifier.pointerInput(start, weeks, step) {
                    detectTapGestures { o ->
                        val stepPx = step.toPx()
                        val edge = EDGE.toPx()
                        val col = ((o.x - edge) / stepPx).toInt()
                        val row = ((o.y - labelHeight.toPx() - edge) / stepPx).toInt()
                        if (col in 0 until weeks && row in 0..6 && o.y >= labelHeight.toPx() + edge) {
                            val day = start.plusDays(col * 7L + row)
                            if (!day.isAfter(today)) onDayClick(day)
                        }
                    }
                }
            } else Modifier
            Canvas(
                // Margen al borde: sin él, el redondeo de dp a px recorta la última columna.
                Modifier
                    .size(step * weeks - gap + EDGE * 2, labelHeight + step * 7 - gap + EDGE * 2)
                    .semantics { contentDescription = "$active días con actividad en las últimas $weeks semanas" }
                    .then(tap),
            ) {
                val c = cell.toPx()
                val st = step.toPx()
                val edge = EDGE.toPx()
                val top = labelHeight.toPx() + edge
                val radius = CornerRadius(c * 0.24f)
                for (w in 0 until weeks) {
                    val weekStart = start.plusWeeks(w.toLong())
                    if (showLabels && weekStart.dayOfMonth <= 7) {
                        drawText(measurer, monthShort(weekStart.month), Offset(edge + w * st, 0f), labelStyle)
                    }
                    for (d in 0 until 7) {
                        val day = weekStart.plusDays(d.toLong())
                        if (day.isAfter(today)) continue
                        val n = counts[day.toEpochDay()] ?: 0
                        val level = when {
                            n <= 0 -> 0
                            binary -> 3
                            else -> ceil(n * 4.0 / max).toInt().coerceIn(1, 4)
                        }
                        val topLeft = Offset(edge + w * st, top + d * st)
                        drawRoundRect(palette.heat[level], topLeft, Size(c, c), radius)
                        if (day == today) {
                            // El borde va por dentro del cuadro para no salirse de él.
                            val stroke = 1.5.dp.toPx()
                            drawRoundRect(
                                palette.ink.copy(alpha = 0.55f),
                                topLeft + Offset(stroke / 2, stroke / 2),
                                Size(c - stroke, c - stroke),
                                radius,
                                style = Stroke(stroke),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeatLegend(modifier: Modifier = Modifier) {
    val palette = Folio.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Menos", style = MaterialTheme.typography.labelSmall, color = palette.muted)
        palette.heat.forEach {
            Box(Modifier.size(11.dp).background(it, RoundedCornerShape(3.dp)))
        }
        Text("Más", style = MaterialTheme.typography.labelSmall, color = palette.muted)
    }
}
