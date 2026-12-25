package conduit.engine

import conduit.engine.AngleOption.Fit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class EngineTest {
    private fun layout(bend: Bend) = BendEngine.calculate(bend) as BendResult.Layout

    @Test fun `reads the ways people write lengths`() {
        assertEquals(Length.ofInches(99, 8), len("12-3/8"))
        for (text in listOf("12 3/8", "12.375", " 12-3/8 ")) assertEquals(len("12-3/8"), len(text))
        assertEquals(Length.ofInches(3, 8), len("3/8"))
        assertEquals(Length.ofInches(240), len("240"))
    }

    @Test fun `rejects anything else`() {
        val bad = listOf(
            "", " ", "0", "0.000", "-1", "+1", "241", "240.001", "240 1/16", "1e3", "1,5", ".5", "5.", "1.2345", "3/0",
            "8/8", "9/8", "1/3", "1/128", "12--3/8", "12 3 / 8", "NaN", "١٢", "9".repeat(400), "1\n2",
        )
        assertEquals(emptyList<String>(), bad.filter { Length.parse(it) != null })
        for ((n, d) in listOf(0L to 1L, -1L to 1L, 1L to 0L, 1L to -1L, 1L to 3L, Long.MAX_VALUE to 1L, Long.MIN_VALUE to 1L, 1L to Long.MAX_VALUE)) {
            assertNull(Length.ofInches(n, d), "$n/$d")
        }
    }

    @Test fun `largest inputs never overflow`() {
        val sizes = listOf(len("240"), len("239.999"), len("239-63/64"), len("0.001"), len("1/64"))
        for (a in sizes) for (b in sizes) for (c in sizes) for (m in Method.entries) {
            for (x in OffsetAngle.entries) {
                BendEngine.calculate(Bend.RollingOffset(a, b, c, x, m))
                BendEngine.calculate(Bend.FourPointSaddle(a, b, c, x, m))
                BendEngine.calculate(Bend.Kick(a, x, m))
                BendEngine.compareAngles(a, b, c, m)
            }
            for (x in SaddleAngle.entries) BendEngine.calculate(Bend.Saddle(a, b, x, m))
        }
    }

    @Test fun `take-ups match Klein's table`() = assertEquals(
        listOf("5/1", "6/1", "8/1", "11/1", "6/1", "8/1", "11/1").map { "$it in" }, Conduit.entries.map { "${it.takeUp}" },
    )

    @Test fun `bender placement follows Klein's guide`() {
        fun placement(bend: Bend) = layout(bend).marks.map { Triple(it.step, it.symbol, it.hook) }
        assertEquals(listOf(Triple(1, BenderSymbol.ARROW, HookDirection.TOWARD_BENT_END)), placement(Bend.StubUp(len("12"), len("5"))))
        assertEquals(listOf(Triple(1, BenderSymbol.STAR_POINT, HookDirection.AWAY_FROM_FIRST_BEND)), placement(Bend.BackToBack(len("40"))))
        assertEquals(listOf(Triple(1, BenderSymbol.ARROW, HookDirection.TOWARD_FIRST_BEND)), placement(Bend.BackToBackTight(len("14"), len("5"))))
        assertEquals(
            listOf(Triple(2, BenderSymbol.ARROW, HookDirection.TOWARD_FIRST_BEND), Triple(1, BenderSymbol.ARROW, HookDirection.AWAY_FROM_OTHER_MARK)),
            placement(Bend.Offset(len("20"), len("6"), OffsetAngle.DEG_45)),
        )
        assertEquals(
            listOf(
                Triple(2, BenderSymbol.ARROW, HookDirection.TOWARD_FIRST_BEND),
                Triple(1, BenderSymbol.CENTER_NOTCH, HookDirection.UNCONFIRMED),
                Triple(3, BenderSymbol.ARROW, HookDirection.TOWARD_FIRST_BEND),
            ),
            placement(Bend.Saddle(len("20"), len("2"), SaddleAngle.CENTER_45)),
        )
    }

    @Test fun `degrees add up`() {
        val d = len("40"); val s = len("2"); val a = OffsetAngle.DEG_22_5
        assertEquals(
            listOf(900, 900, 900, 450, 450, 225, 900, 900),
            listOf(
                Bend.StubUp(d, s), Bend.BackToBack(d), Bend.BackToBackTight(d, s), Bend.Offset(d, s, a),
                Bend.RollingOffset(d, s, s, a), Bend.Kick(s, a), Bend.FourPointSaddle(d, s, s, a), Bend.Saddle(d, s, SaddleAngle.CENTER_45),
            ).map { layout(it).tenthsOfDegree },
        )
    }

    @Test fun `calibration finds the real take-up and flags likely typing mistakes`() {
        fun calibrate(mark: String, height: String) = BendEngine.calibrateTakeUp(len(mark), len(height), Conduit.EMT_3_4)
        assertEquals(Calibration(len("6-1/4"), false), calibrate("5", "11-1/4"))
        assertEquals(Calibration(len("6-1/8"), false), calibrate("5-1/64", "11-9/64"))
        assertEquals(Calibration(len("4"), false), calibrate("5", "9"))
        assertEquals(Calibration(len("8"), false), calibrate("5", "13"))
        for ((mark, height) in listOf("5" to "5.001", "1" to "240", "5" to "8.999", "5" to "13.001")) {
            assertEquals(true, calibrate(mark, height)?.differsFromUsual, "$mark to $height")
        }
        assertNull(calibrate("5", "5"))
        assertNull(calibrate("6", "5"))
    }

    @Test fun `angle helper suggests the gentlest angle that fits`() {
        val fits = BendEngine.compareAngles(len("20"), len("6"), len("6")).map { it.fit }
        assertEquals(listOf(Fit.STARTS_TOO_EARLY, Fit.STARTS_TOO_EARLY, Fit.FITS, Fit.FITS, Fit.FITS), fits)
        val shallow = BendEngine.compareAngles(len("40"), len("2"), len("6")).map { it.fit }
        assertEquals(listOf(Fit.FITS, Fit.FITS, Fit.TOO_SHALLOW_FOR_ANGLE, Fit.TOO_SHALLOW_FOR_ANGLE, Fit.TOO_SHALLOW_FOR_ANGLE), shallow)
    }

    @Test fun `rejections say what is wrong`() {
        fun problem(bend: Bend) = (BendEngine.calculate(bend) as BendResult.Rejected).problem
        assertEquals(Problem.HEIGHT_NOT_ABOVE_TAKE_UP, problem(Bend.StubUp(len("5"), len("5"))))
        assertEquals(Problem.DISTANCE_NOT_ABOVE_TAKE_UP, problem(Bend.BackToBackTight(len("5"), len("6"))))
        assertEquals(Problem.TOO_CLOSE_TO_PIPE_END, problem(Bend.Offset(len("5"), len("6"), OffsetAngle.DEG_30)))
        assertEquals(Problem.TOO_SHALLOW, problem(Bend.Offset(len("20"), len("0.015"), OffsetAngle.DEG_60)))
    }

    @Test fun `shows the numbers behind a rolling offset`() = assertEquals(
        "TRUE_DEPTH=5, MULTIPLIER=1.4142, SHRINK_PER_INCH=0.4142, TOTAL_SHRINK=2.071, SPACING=7.071",
        layout(Bend.RollingOffset(len("20"), len("3"), len("4"), OffsetAngle.DEG_45)).working.joinToString { "${it.name}=${it.value}" },
    )

    @Test fun `true depth rounds to the nearest ten-thousandth`() {
        fun depth(rise: String, roll: String) =
            layout(Bend.RollingOffset(len("40"), len(rise), len(roll), OffsetAngle.DEG_30)).working.first().value
        assertEquals("2.2361", depth("2", "1")) // 2.23606...
        assertEquals("1.4142", depth("1", "1")) // 1.41421...
    }
}
