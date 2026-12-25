package conduit.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class FieldToolsTest {
    private fun len(t: String) = checkNotNull(Length.parse(t))

    /** Smallest EMT for 3, 4, 6, 8, 10 and 12 equal wires, from a published fill guide (PRD section 13). "-" is over 2 inches. */
    @Test fun fillMatchesPublishedTable() {
        val table = """
            AWG_14 1/2 1/2 1/2 1/2 1/2 1/2
            AWG_12 1/2 1/2 1/2 1/2 3/4 3/4
            AWG_10 1/2 1/2 3/4 3/4 3/4 1
            AWG_8 1/2 3/4 1 1 1-1/4 1-1/4
            AWG_6 3/4 3/4 1 1-1/4 1-1/4 1-1/2
            AWG_4 1 1 1-1/4 1-1/2 2 2
            AWG_3 1 1-1/4 1-1/4 1-1/2 2 2
            AWG_2 1-1/4 1-1/4 1-1/2 2 2 -
            AWG_1 1-1/4 1-1/2 2 2 - -
            AWG_1_0 1-1/4 1-1/2 2 - - -
            AWG_2_0 1-1/2 2 2 - - -
            AWG_3_0 1-1/2 2 - - - -
            AWG_4_0 2 2 - - - -
        """.trimIndent()
        val names = listOf("1/2", "3/4", "1", "1-1/4", "1-1/2", "2")
        for (line in table.lines()) {
            val p = line.split(" ")
            listOf(3, 4, 6, 8, 10, 12).forEachIndexed { i, n ->
                val smallest = ConduitFill.check(PipeType.EMT, mapOf(Wire.valueOf(p[0]) to n))!!.smallest
                assertEquals(p[i + 1], smallest?.let { names[it.ordinal] } ?: "-", "$n x ${p[0]}")
            }
        }
    }

    /** Areas must equal those of circles with the listed diameters, which catches a mistyped number. */
    @Test fun areasMatchDiameters() {
        fun area(d: Double) = PI / 4 * d * d
        val wires = listOf(.111, .130, .164, .216, .254, .324, .352, .384, .446, .486, .532, .584, .642)
        Wire.entries.zip(wires).forEach { (w, d) -> assertEquals(area(d) * 10_000, w.area.toDouble(), 0.6, w.name) }
        val emt = listOf(.622, .824, 1.049, 1.380, 1.610, 2.067)
        val rigid = listOf(.632, .836, 1.063, 1.394, 1.624, 2.083)
        PipeSize.entries.forEachIndexed { i, s ->
            assertEquals(area(emt[i]) * 1000, s.area(PipeType.EMT).toDouble(), 0.7, s.name)
            assertEquals(area(rigid[i]) * 1000, s.area(PipeType.RIGID).toDouble(), 0.7, s.name)
        }
    }

    @Test fun fillLimitsDependOnHowManyWires() {
        fun limit(n: Int) = ConduitFill.check(PipeType.EMT, mapOf(Wire.AWG_12 to n))!!.limitPercent
        assertEquals(listOf(53, 31, 40, 40), listOf(1, 2, 3, 9).map(::limit))
        // Mixed sizes add up: 3 x 0.0133 + 0.0211 = 0.0610, which is 20.07% of 0.304.
        val mixed = ConduitFill.check(PipeType.EMT, mapOf(Wire.AWG_12 to 3, Wire.AWG_10 to 1))!!
        assertEquals(4, mixed.wires); assertEquals(201, mixed.sizes.first().percentTenths)
        // Two 1/0 wires: 0.3710 is over 31% of 1" EMT but under 31% of 1-1/4".
        assertEquals(PipeSize.ONE_AND_QUARTER, ConduitFill.check(PipeType.EMT, mapOf(Wire.AWG_1_0 to 2))!!.smallest)
        // 12 x 0.0133 = 0.1596 fits neither 1/2"; 13 x 0.0097 = 0.1261 is over 40% of EMT and of rigid (0.1256).
        assertFalse(ConduitFill.check(PipeType.RIGID, mapOf(Wire.AWG_14 to 13))!!.sizes.first().fits)
        assertNull(ConduitFill.check(PipeType.EMT, emptyMap()))
        assertNull(ConduitFill.check(PipeType.EMT, mapOf(Wire.AWG_14 to 0)))
        assertNull(ConduitFill.check(PipeType.EMT, mapOf(Wire.AWG_14 to -1, Wire.AWG_12 to 5)))
        assertNull(ConduitFill.check(PipeType.EMT, mapOf(Wire.AWG_14 to 100)))
        assertNull(ConduitFill.check(PipeType.EMT, Wire.entries.associateWith { 99 })!!.smallest)
    }

    /** PRD 4.6: 20" away, 6" deep, 45 degrees, pipes 4" apart. */
    @Test fun parallelExample() {
        val r = BendEngine.parallelOffsets(len("20"), len("6"), len("4"), 3, OffsetAngle.DEG_45)
        assertEquals(
            listOf("14, 22-1/2", "12-5/16, 20-13/16", "10-11/16, 19-3/16"),
            r.map { (it as BendResult.Layout).marks.joinToString { m -> "${m.position}" } },
        )
        assertEquals(BendEngine.calculate(Bend.Offset(len("20"), len("6"), OffsetAngle.DEG_45)), r.first())
    }

    /** Draws every pipe and measures the gap between neighbours along the slope and after it. */
    @Test fun parallelPipesKeepAnEvenGap() {
        val random = Random(7); var checked = 0
        repeat(5_000) {
            val angle = OffsetAngle.entries.random(random)
            val a = angle.tenthsOfDegree / 10.0 * PI / 180
            val spacing = random.nextInt(8, 97) / 8.0; val depth = random.nextInt(8, 193) / 8.0
            val pipes = BendEngine.parallelOffsets(
                len("${random.nextInt(30, 200)}"), len("$depth"), len("$spacing"), random.nextInt(2, 7), angle,
            ).map { it as? BendResult.Layout ?: return@repeat }
            val near = pipes.map { it.marks[0].position.count / 16.0 }
            val far = pipes.map { it.marks[1].position.count / 16.0 }
            for (i in 1 until pipes.size) {
                val slope = -sin(a) * (near[i] - near[i - 1]) + cos(a) * spacing
                assertTrue(abs(slope - spacing) < 0.07, "slope gap $slope, wanted $spacing")
                assertTrue(abs((far[i] - near[i]) - (far[0] - near[0])) < 0.13)
            }
            checked++
        }
        assertTrue(checked > 1_500, "only $checked checked")
    }

    @Test fun parallelHandlesTheLargestAndFinestInputs() {
        for (angle in OffsetAngle.entries) for (m in Method.entries) for (t in listOf("240", "239.999", "0.001", "239-63/64")) {
            for (s in listOf("240", "239.999", "0.001", "239-63/64")) BendEngine.parallelOffsets(len("239.999"), len(t), len(s), 6, angle, m)
        }
    }
}
