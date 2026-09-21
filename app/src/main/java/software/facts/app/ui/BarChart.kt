package software.facts.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.pow

class Bar(val label: String, val value: Double)

/** Rounds the axis up to a readable step × 10ⁿ (whose half is readable too, for the middle grid line). */
internal fun niceCeiling(value: Double): Double {
    if (value <= 0) return 1.0
    val magnitude = 10.0.pow(ceil(log10(value)) - 1)
    return listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0).first { it * magnitude >= value } * magnitude
}

/** A plain bar chart: one series, three grid lines, a label under every [labelStride]-th bar. */
@Composable
fun BarChart(bars: List<Bar>, description: String, modifier: Modifier = Modifier, labelStride: Int = 3) {
    val barColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle: TextStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val top = niceCeiling(bars.maxOfOrNull { it.value } ?: 0.0)

    Canvas(modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = description }) {
        val axisLabels = listOf(top, top / 2, 0.0).map { measurer.measure("$" + "%,.0f".format(it), labelStyle) }
        val left = axisLabels.maxOf { it.size.width } + 8.dp.toPx()
        val bottom = size.height - axisLabels[0].size.height - 6.dp.toPx()
        val plotTop = axisLabels[0].size.height / 2f

        axisLabels.forEachIndexed { index, label ->
            val y = plotTop + (bottom - plotTop) * index / 2f
            drawLine(gridColor, Offset(left, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            drawText(label, topLeft = Offset(left - 8.dp.toPx() - label.size.width, y - label.size.height / 2f))
        }

        val slot = (size.width - left) / bars.size
        val barWidth = (slot * 0.7f).coerceAtMost(28.dp.toPx())
        bars.forEachIndexed { index, bar ->
            val center = left + slot * (index + 0.5f)
            val height = ((bar.value / top) * (bottom - plotTop)).toFloat()
            if (height > 0) {
                drawRoundRect(
                    barColor,
                    topLeft = Offset(center - barWidth / 2, bottom - height),
                    size = Size(barWidth, height),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            if (index % labelStride == 0) {
                val label = measurer.measure(bar.label, labelStyle)
                val x = (center - label.size.width / 2f).coerceIn(left, size.width - label.size.width)
                drawText(label, topLeft = Offset(x, bottom + 6.dp.toPx()))
            }
        }
    }
}
