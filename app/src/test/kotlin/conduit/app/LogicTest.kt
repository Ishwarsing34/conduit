package conduit.app

import conduit.engine.Bend
import conduit.engine.BendEngine
import conduit.engine.BendResult
import conduit.engine.Length
import conduit.engine.Method
import conduit.engine.OffsetAngle
import conduit.engine.SaddleAngle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

internal fun len(text: String): Length = requireNotNull(Length.parse(text)) { text }

class LogicTest {
    private val sizes = listOf(len("40"), len("12-3/8"), len("6.123"))
    private val all = Kind.entries.flatMap { k ->
        OffsetAngle.entries.flatMap { a -> SaddleAngle.entries.flatMap { s -> Method.entries.map { m -> k.build(sizes.take(k.fields.size), len("5"), a, s, m) } } }
    }.distinct()

    @Test fun storedBendsReadBackExactly() {
        for (b in all) assertEquals(b, decodeBend(b.encode()))
        assertEquals("OFFSET|20/1;6/1||DEG_45|EXACT", Bend.Offset(len("20"), len("6"), OffsetAngle.DEG_45).encode())
    }

    @Test fun damagedStoredBendsAreRejected() {
        val bad = listOf(
            "", "|", "||||", "NOPE|1/1|||", "OFFSET|20/1||DEG_45|EXACT", "OFFSET|20/1;6/1||DEG_99|EXACT", "OFFSET|20/1;6/1||DEG_45|",
            "OFFSET|20/1;6/1||CENTER_45|EXACT", "OFFSET|20/0;6/1||DEG_45|EXACT", "OFFSET|-20/1;6/1||DEG_45|EXACT", "STUB|12/1|||",
            "STUB|12/1|9999999999999999999/1||", "BACK|241/1|||", "BACK|1/3|||", "SADDLE|20/1;2/1||DEG_45|EXACT", "BACK|1/1||||x",
        )
        for (t in bad) assertNull(t, decodeBend(t))
    }

    @Test fun padOnlyMakesReadableLengths() {
        fun type(keys: String) = keys.split(" ").fold("") { t, k ->
            when { k == "<" -> PadInput.backspace(t); k == "." -> PadInput.point(t); "/" in k -> PadInput.fraction(t, k); else -> PadInput.digit(t, k[0]) }
        }
        assertEquals("13-7/8", type("1 3 7/8"))
        assertEquals("13-1/2", type("1 3 7/8 1/2"))
        assertEquals("13", type("1 3 7/8 7/8"))
        assertEquals("13", type("1 3 7/8 <"))
        assertEquals("3/8", type("0 3/8"))
        assertEquals("", type("3/8 <"))
        assertEquals("12.375", type("1 2 . 3 7 5 9"))
        assertEquals("12-1/4", type("1 2 . 3 1/4"))
        assertEquals("0.5", type(". 5"))
        assertEquals("5", type("0 5"))
        assertEquals(len("12"), readLength("12."))
        // Whatever is tapped, the result is empty, unfinished or readable: it never becomes a different number.
        val random = java.util.Random(3); val keys = listOf("0", "1", "9", ".", "<", "1/16", "3/4", "15/16")
        repeat(20_000) {
            val t = type((0..random.nextInt(8)).joinToString(" ") { keys[random.nextInt(keys.size)] })
            val value = t.removeSuffix(".").replace("-", " ")
            val zeroOrBig = readLength(t) == null
            if (t.isNotEmpty() && zeroOrBig) {
                val whole = value.substringBefore(" ").substringBefore(".")
                assert(whole.trimStart('0').isEmpty() || whole.toInt() >= 240) { t }
            }
        }
    }

    @Test fun lengthsAreShownAsPeopleWriteThem() {
        for (t in listOf("12", "12-3/8", "3/8", "12.123", "0.1", "5-1/64")) assertEquals(t, len(t).text())
    }

    @Test fun hookPicturesAgreeWithKlein() {
        fun sides(b: Bend) = (BendEngine.calculate(b) as BendResult.Layout).marks.let { ms -> ms.map { hookSide(ms, it) } }
        assertEquals(listOf(Side.LEFT), sides(Bend.StubUp(len("12"), len("5"))))
        assertEquals(listOf(Side.RIGHT), sides(Bend.BackToBack(len("40"))))
        assertEquals(listOf(Side.LEFT), sides(Bend.BackToBackTight(len("14"), len("5"))))
        assertEquals(listOf(Side.RIGHT, Side.RIGHT), sides(Bend.Offset(len("20"), len("6"), OffsetAngle.DEG_45)))
        assertEquals(listOf(Side.RIGHT, null, Side.LEFT), sides(Bend.Saddle(len("20"), len("2"), SaddleAngle.CENTER_45)))
    }

    @Test fun stepsBendTheRightAmountInTheRightOrder() {
        for (b in all) {
            val l = BendEngine.calculate(b) as? BendResult.Layout ?: continue
            assertEquals(l.marks.indices.map { it + 1 }, steps(b, l).map { it.mark.step })
            assertEquals("$b", l.tenthsOfDegree, l.marks.sumOf { b.turnAt(it) })
            assertNotNull(b.title())
        }
    }

    /** Follows the turning instructions literally, one after another, and checks which way each bend goes. */
    @Test fun followingTheTurnsGivesTheRightShape() {
        fun shape(b: Bend): List<Int> {
            var way = 1
            return steps(b, BendEngine.calculate(b) as BendResult.Layout).map { s ->
                if (s.lines.any { it.startsWith("Turn the pipe") }) way = -way
                s.mark.position.count to way
            }.sortedBy { it.first }.map { it.second }
        }
        val a = OffsetAngle.DEG_30
        assertEquals(listOf(-1, 1), shape(Bend.Offset(len("20"), len("6"), a)))
        assertEquals(listOf(-1, 1), shape(Bend.RollingOffset(len("20"), len("6"), len("3"), a)))
        assertEquals(listOf(-1, 1, -1), shape(Bend.Saddle(len("20"), len("2"), SaddleAngle.CENTER_45)))
        assertEquals(listOf(-1, 1, 1, -1), shape(Bend.FourPointSaddle(len("30"), len("6"), len("4"), a)))
    }

    /** Holds the phone with its edge along a pipe at [along] degrees, in a bend plane leaning [plane] degrees from upright. */
    private fun pose(along: Double, plane: Double = 0.0): Pose {
        val a = Math.toRadians(along); val p = Math.toRadians(plane); val g = 9.81
        return TiltMeter().run {
            repeat(12) { add((g * Math.cos(p) * Math.cos(a)).toFloat(), (g * Math.cos(p) * Math.sin(a)).toFloat(), (g * Math.sin(p)).toFloat()) }
            assertEquals(true, steady); pose!!
        }
    }

    /** Includes bends past upright and leaning bends, which an earlier method got wrong by 10 degrees and more. */
    @Test fun anglesAreRightInEveryPosition() {
        for (start in -180..180 step 15) for (bend in 0..115 step 5) for (plane in -40..40 step 10) for (way in listOf(1, -1)) {
            val m = measureBend(pose(start.toDouble(), plane.toDouble()), pose(start + way * bend.toDouble(), plane.toDouble()))
            assertEquals("$start $bend $plane", bend.toDouble(), (m as Measured.Angle).degrees, 0.05)
        }
    }

    @Test fun refusesToGuessWhenThePhoneIsHeldWrong() {
        fun why(a: Pose, b: Pose) = (measureBend(a, b) as Measured.Unsure).why
        assertEquals(true, "turned around" in why(pose(0.0), pose(150.0)))
        assertEquals(true, "same way" in why(pose(0.0), pose(30.0, 15.0)))
        assertEquals(true, "too flat" in why(pose(0.0, 70.0), pose(30.0, 70.0)))
    }

    @Test fun shakingIsNotSteady() {
        val meter = TiltMeter()
        fun hold(n: Int, angle: Double) = repeat(n) { meter.add((9.81 * Math.cos(Math.toRadians(angle))).toFloat(), (9.81 * Math.sin(Math.toRadians(angle))).toFloat(), 0f) }
        hold(1, 0.0); assertEquals(false, meter.steady); hold(20, 0.0); assertEquals(true, meter.steady)
        for (jump in listOf(3.0, 10.0, 45.0, 90.0)) {
            hold(100, 0.0); hold(1, jump)
            while (!meter.steady) hold(1, jump)
            assertEquals(jump, meter.pose!!.turn, 0.6)
        }
        meter.add(Float.NaN, 0f, 0f); assertEquals(true, meter.pose!!.turn.isFinite())
        assertEquals("22.5°", halfDegrees(22.4)); assertEquals("0°", halfDegrees(0.1)); assertEquals("45°", halfDegrees(45.2))
    }

    @Test fun sharedTextHasEverythingAndTheWarnings() {
        val b = Bend.Offset(len("20"), len("3"), OffsetAngle.DEG_45)
        val text = shareText(b, BendEngine.calculate(b) as BendResult.Layout, "Shop")
        for (part in listOf("Job: Shop", "Offset, 45°", "Distance to obstacle: 20\"", "Offset depth: 3\"", "Mark 1: 17\" (bend 2, 45°). Line up the arrow. Point the hook toward the first bend.", "Mark 2: 21-1/4\" (bend 1, 45°)", "Values used: Exact", "Warning:", "scrap")) assertEquals(part, true, part in text)
    }

    @Test fun sharedTextNamesTheRightBenderSymbol() {
        fun text(b: Bend) = shareText(b, BendEngine.calculate(b) as BendResult.Layout, "")
        assertEquals(true, "star point" in text(Bend.BackToBack(len("40"))))
        assertEquals(true, "arrow" in text(Bend.BackToBackTight(len("40"), len("5"))))
        assertEquals("Shop wall", cleanJob("  Shop   wall ")); assertEquals("a".repeat(39), cleanJob("a".repeat(39) + " b"))
    }
}
