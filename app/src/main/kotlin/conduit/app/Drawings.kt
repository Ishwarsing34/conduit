package conduit.app

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import conduit.engine.Mark
import kotlin.math.max
import kotlin.math.min

/** Side view of each finished bend, on a 100 by 40 grid. */
private fun outline(kind: Kind): List<Pair<Float, Float>> = when (kind) {
    Kind.STUB -> listOf(12f to 4f, 12f to 36f, 92f to 36f)
    Kind.BACK, Kind.TIGHT -> listOf(14f to 4f, 14f to 36f, 86f to 36f, 86f to 4f)
    Kind.OFFSET, Kind.ROLLING -> listOf(4f to 34f, 34f to 34f, 62f to 8f, 96f to 8f)
    Kind.SADDLE -> listOf(4f to 34f, 24f to 34f, 50f to 8f, 76f to 34f, 96f to 34f)
    Kind.FOUR_POINT -> listOf(4f to 34f, 18f to 34f, 36f to 10f, 64f to 10f, 82f to 34f, 96f to 34f)
    Kind.KICK -> listOf(10f to 2f, 10f to 22f, 52f to 34f, 96f to 34f)
}

@Composable
fun BendShape(kind: Kind, modifier: Modifier) {
    val pipe = MaterialTheme.colorScheme.onSurfaceVariant
    val obstacle = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val s = min(size.width / 100f, size.height / 40f)
        val left = (size.width - 100 * s) / 2; val top = (size.height - 40 * s) / 2
        fun at(p: Pair<Float, Float>) = Offset(left + p.first * s, top + p.second * s)
        when (kind) {
            Kind.SADDLE -> drawCircle(obstacle, 7 * s, at(50f to 31f))
            Kind.FOUR_POINT -> drawRect(obstacle, at(39f to 19f), Size(22 * s, 19 * s))
            Kind.OFFSET, Kind.ROLLING -> drawRect(obstacle, at(66f to 18f), Size(30 * s, 20 * s))
            else -> Unit
        }
        val points = outline(kind).map(::at)
        val path = Path().apply { moveTo(points[0].x, points[0].y); points.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, pipe, style = Stroke(5 * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.pipe(color: Color, y: Float, from: Float, to: Float, thick: Float) =
    drawLine(color, Offset(from, y), Offset(to, y), thick, StrokeCap.Butt)

/** The straight pipe with numbered marks. Spacing is to scale unless marks would overlap. */
@Composable
fun PipeWithMarks(marks: List<Mark>, modifier: Modifier) {
    val pipe = MaterialTheme.colorScheme.outline
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val y = size.height * 0.68f
        val gap = 30.dp.toPx(); val pad = 18.dp.toPx()
        pipe(pipe, y, 0f, size.width, 16.dp.toPx())
        val last = marks.last().position.count.toFloat()
        val usable = size.width - pad * 2 - 24.dp.toPx()
        val xs = marks.map { pad + usable * it.position.count / last }.toMutableList()
        // Push close marks apart so the numbers stay readable.
        for (i in xs.indices) if (i > 0) xs[i] = max(xs[i], xs[i - 1] + gap)
        for (i in xs.indices.reversed()) xs[i] = min(xs[i], size.width - pad - gap * (xs.lastIndex - i))
        marks.forEachIndexed { i, _ ->
            val x = xs[i]
            drawLine(Tape, Offset(x, y - 15.dp.toPx()), Offset(x, y + 15.dp.toPx()), 4.dp.toPx())
            val center = Offset(x, y - 27.dp.toPx())
            drawCircle(Tape, 12.dp.toPx(), center)
            val text = measurer.measure("${i + 1}", TextStyle(fontSize = (13f / fontScale).sp, fontWeight = FontWeight.Bold, color = Color(0xFF172126)))
            drawText(text, topLeft = Offset(center.x - text.size.width / 2f, center.y - text.size.height / 2f))
        }
    }
}

/** The bender shoe on the pipe, seen from the side. [side] is where the hook points; null draws no hook. */
@Composable
fun BenderOnMark(side: Side?, modifier: Modifier) {
    val pipe = MaterialTheme.colorScheme.outline
    val shoe = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val y = size.height * 0.74f; val x = size.width / 2; val thick = 12.dp.toPx()
        pipe(pipe, y, 0f, size.width, thick)
        drawLine(Tape, Offset(x, y - thick), Offset(x, y + thick), 4.dp.toPx())
        if (side == null) return@Canvas
        val d = if (side == Side.LEFT) -1f else 1f
        val r = 34.dp.toPx(); val w = 6.dp.toPx(); val seat = y - thick / 2 - w / 2
        val head = Path().apply {
            // Hook wraps under the pipe at the front; the shoe curves up and back.
            moveTo(x + d * r * 0.55f, y + thick / 2 + w / 2)
            lineTo(x + d * r * 0.95f, y + thick / 2 + w / 2)
            lineTo(x + d * r * 0.95f, seat)
            lineTo(x, seat)
            quadraticTo(x - d * r * 0.95f, seat, x - d * r * 1.15f, seat - r * 0.95f)
        }
        drawPath(head, shoe, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Arrow above the pipe repeats the hook direction for quick reading.
        val ay = 9.dp.toPx(); val a = 7.dp.toPx(); val tip = x + d * r * 1.7f
        drawLine(shoe, Offset(x + d * r * 0.4f, ay), Offset(tip, ay), 3.dp.toPx(), StrokeCap.Round)
        drawLine(shoe, Offset(tip, ay), Offset(tip - d * a, ay - a * 0.8f), 3.dp.toPx(), StrokeCap.Round)
        drawLine(shoe, Offset(tip, ay), Offset(tip - d * a, ay + a * 0.8f), 3.dp.toPx(), StrokeCap.Round)
    }
}
