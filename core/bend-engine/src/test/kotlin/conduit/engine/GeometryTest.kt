package conduit.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** "Bends" a straight line at the marks and checks where it ends up. Uses no formula from the engine. */
class GeometryTest {
    private val random = Random(7)
    // Marks are rounded to 1/16, so each may be off by 1/32; allow for both ends plus the 4-decimal constants.
    private val tolerance = 0.08

    private fun sixteenths(range: IntRange) = checkNotNull(Length.ofInches(random.nextLong(range.first * 16L, range.last * 16L), 16))
    private fun Length.d() = numerator.toDouble() / denominator
    private fun marks(bend: Bend) = (BendEngine.calculate(bend) as? BendResult.Layout)?.marks?.map { it.position.count / 16.0 }

    /** Position reached along the pipe after turning by [turns] degrees at [marks]. */
    private fun walk(marks: List<Double>, turns: List<Double>, until: Int): Pair<Double, Double> {
        var x = 0.0; var y = 0.0; var at = 0.0; var heading = 0.0
        for (i in 0..until) {
            x += (marks[i] - at) * cos(Math.toRadians(heading)); y += (marks[i] - at) * sin(Math.toRadians(heading))
            at = marks[i]; heading += turns[i]
        }
        return x to y
    }

    @Test fun `offsets and rolling offsets reach the obstacle at full height`() {
        var checked = 0
        repeat(4000) {
            val angle = OffsetAngle.entries.random(random); val deg = angle.tenthsOfDegree / 10.0
            val distance = sixteenths(5..200); val rise = sixteenths(1..20); val roll = sixteenths(1..20)
            for ((bend, depth) in listOf(
                Bend.Offset(distance, rise, angle) to rise.d(),
                Bend.RollingOffset(distance, rise, roll, angle) to hypot(rise.d(), roll.d()),
            )) {
                val (x, y) = walk(marks(bend) ?: continue, listOf(deg, -deg), 1)
                assertEquals(distance.d(), x, tolerance, "$bend"); assertEquals(depth, y, tolerance, "$bend"); checked++
            }
        }
        check(checked > 3000) { "only $checked checked" }
    }

    @Test fun `saddles clear the obstacle and return to the line`() {
        var checked = 0
        repeat(4000) {
            val distance = sixteenths(20..200); val depth = sixteenths(1..12); val width = sixteenths(1..30)
            val angle = OffsetAngle.entries.random(random); val deg = angle.tenthsOfDegree / 10.0
            marks(Bend.FourPointSaddle(distance, width, depth, angle))?.let { m ->
                val turns = listOf(deg, -deg, -deg, deg)
                val (x1, y1) = walk(m, turns, 1); val (x2, y2) = walk(m, turns, 2); val (_, y3) = walk(m, turns, 3)
                assertEquals(distance.d(), x1, tolerance); assertEquals(depth.d(), y1, tolerance)
                assertEquals(distance.d() + width.d(), x2, tolerance * 2); assertEquals(depth.d(), y2, tolerance)
                assertEquals(0.0, y3, tolerance * 2); checked++
            }
            val center = SaddleAngle.entries.random(random); val half = center.centerTenthsOfDegree / 20.0
            marks(Bend.Saddle(distance, depth, center))?.let { m ->
                val turns = listOf(half, -2 * half, half)
                val (x, y) = walk(m, turns, 1); val (_, end) = walk(m, turns, 2)
                assertEquals(distance.d(), x, tolerance); assertEquals(depth.d(), y, tolerance)
                assertEquals(0.0, end, tolerance * 2); checked++
            }
        }
        check(checked > 3000) { "only $checked checked" }
    }

    @Test fun `a kick lifts the bend by the wanted depth`() = repeat(1000) {
        val angle = OffsetAngle.entries.random(random); val depth = sixteenths(1..30)
        val mark = checkNotNull(marks(Bend.Kick(depth, angle))).single()
        assertEquals(depth.d(), mark * sin(Math.toRadians(angle.tenthsOfDegree / 10.0)), tolerance)
    }
}
