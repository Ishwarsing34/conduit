package conduit.engine

import conduit.engine.BenderSymbol.ARROW
import conduit.engine.BenderSymbol.CENTER_NOTCH
import conduit.engine.BenderSymbol.STAR_POINT

/** Turns measurements into pipe marks, following PRD section 4. */
public object BendEngine {
    /** Raise when any result can change, so saved results can say which rules made them. */
    public const val VERSION: Int = 1

    /** The usual limit on total bending between two pull points, in tenths of a degree (360). */
    public const val RUN_LIMIT_TENTHS: Int = 3600

    private val MIN_SPACING = Fraction.of(5, 1)
    private val MIN_SADDLE_HEIGHT = Fraction.of(1, 1)
    private val MIN_FROM_END = Fraction.of(2, 1)
    private val STANDARD_PIPE = Fraction.of(120, 1)
    private val TAKE_UP_TOLERANCE = Fraction.of(2, 1)

    public fun calculate(bend: Bend): BendResult = when (bend) {
        is Bend.StubUp -> layout(
            listOf(Draft(bend.height.inches - bend.takeUp.inches, 1, ARROW, HookDirection.TOWARD_BENT_END)),
            MeasuredFrom.PIPE_END, Problem.HEIGHT_NOT_ABOVE_TAKE_UP, listOf(takeUp(bend.takeUp)), 900,
        )
        is Bend.BackToBack -> layout(
            listOf(Draft(bend.distance.inches, 1, STAR_POINT, HookDirection.AWAY_FROM_FIRST_BEND)),
            MeasuredFrom.BACK_OF_FIRST_BEND, Problem.TOO_CLOSE_TO_PIPE_END, emptyList(), 900,
        )
        is Bend.BackToBackTight -> layout(
            listOf(Draft(bend.distance.inches - bend.takeUp.inches, 1, ARROW, HookDirection.TOWARD_FIRST_BEND)),
            MeasuredFrom.BACK_OF_FIRST_BEND, Problem.DISTANCE_NOT_ABOVE_TAKE_UP, listOf(takeUp(bend.takeUp)), 900,
        )
        is Bend.Offset -> offset(bend.distance.inches, bend.depth.inches, bend.angle, bend.method)
        is Bend.RollingOffset -> {
            val depth = Fraction.hypotenuse(bend.rise.inches, bend.roll.inches)
            offset(
                bend.distance.inches, depth, bend.angle, bend.method,
                listOf(Working(Working.Name.TRUE_DEPTH, depth.decimal())),
            )
        }
        is Bend.Kick -> kick(bend)
        is Bend.FourPointSaddle -> fourPointSaddle(bend)
        is Bend.Saddle -> saddle(bend)
    }

    /** Works out a bender's real take-up from one test stub. Null if the height is not above the mark. */
    public fun calibrateTakeUp(markFromEnd: Length, finishedHeight: Length, conduit: Conduit): Calibration? {
        val difference = finishedHeight.inches - markFromEnd.inches
        val takeUp = Length.ofInches(difference.numerator, difference.denominator) ?: return null
        return Calibration(takeUp, isUnusualTakeUp(takeUp, conduit))
    }

    /** True when a take-up is more than 2 inches from Klein's value. Also use it for typed-in values. */
    public fun isUnusualTakeUp(takeUp: Length, conduit: Conduit): Boolean {
        val usual = conduit.takeUp.inches
        return takeUp.inches < usual - TAKE_UP_TOLERANCE || takeUp.inches > usual + TAKE_UP_TOLERANCE
    }

    /** Checks every angle, gentlest first. The first one that fits is the suggestion (PRD 4.3). */
    public fun compareAngles(
        distance: Length, depth: Length, firstMarkAtLeast: Length, method: Method = Method.EXACT,
    ): List<AngleOption> = OffsetAngle.entries.map { angle ->
        val result = calculate(Bend.Offset(distance, depth, angle, method))
        val factors = angle.factors(method)
        val near = distance.inches + depth.inches * factors.shrink - depth.inches * factors.multiplier
        val fit = when {
            result is BendResult.Layout && Warning.MARKS_MAY_BE_TOO_CLOSE in result.warnings ->
                AngleOption.Fit.TOO_SHALLOW_FOR_ANGLE
            result is BendResult.Rejected && result.problem == Problem.TOO_SHALLOW -> AngleOption.Fit.TOO_SHALLOW_FOR_ANGLE
            result is BendResult.Rejected || near < firstMarkAtLeast.inches -> AngleOption.Fit.STARTS_TOO_EARLY
            else -> AngleOption.Fit.FITS
        }
        AngleOption(angle, fit, result)
    }

    /** The most pipes [parallelOffsets] handles at once. */
    public const val MAX_PARALLEL: Int = 6

    /**
     * Offsets for pipes stacked in the direction of the bend, so the gap stays even through the slope (PRD 4.6).
     * The first pipe is the one nearest the obstacle. [spacing] runs center to center, with every pipe end level.
     */
    public fun parallelOffsets(
        distance: Length, depth: Length, spacing: Length, count: Int, angle: OffsetAngle, method: Method = Method.EXACT,
    ): List<BendResult> {
        require(count in 2..MAX_PARALLEL) { "Between 2 and $MAX_PARALLEL pipes" }
        // The exact value even with the field table: rounding it would add up from pipe to pipe.
        val step = spacing.inches * angle.exact.shrink
        return List(count) { i -> offset(distance.inches - step * Fraction.of(i.toLong(), 1), depth.inches, angle, method) }
    }

    private fun OffsetAngle.factors(method: Method) = if (method == Method.EXACT) exact else field

    private fun isTooShallow(depth: Fraction, angle: OffsetAngle) =
        depth < Fraction.of(angle.shallowestInGuide, 1)

    private fun offset(
        distance: Fraction, depth: Fraction, angle: OffsetAngle, method: Method, extra: List<Working> = emptyList(),
    ): BendResult {
        val factors = angle.factors(method)
        val shrink = depth * factors.shrink
        val spacing = depth * factors.multiplier
        val far = distance + shrink
        return layout(
            listOf(
                Draft(far - spacing, 2, ARROW, HookDirection.TOWARD_FIRST_BEND),
                Draft(far, 1, ARROW, HookDirection.AWAY_FROM_OTHER_MARK),
            ),
            MeasuredFrom.PIPE_END, Problem.TOO_CLOSE_TO_PIPE_END, extra + working(factors, shrink, spacing),
            2 * angle.tenthsOfDegree, method, isTooShallow(depth, angle) || spacing < MIN_SPACING,
        )
    }

    private fun kick(bend: Bend.Kick): BendResult {
        val factors = bend.angle.factors(bend.method)
        val spacing = bend.depth.inches * factors.multiplier
        return layout(
            listOf(Draft(spacing, 1, ARROW, HookDirection.UNCONFIRMED)),
            MeasuredFrom.BACK_OF_FIRST_BEND, Problem.TOO_SHALLOW,
            listOf(Working(Working.Name.MULTIPLIER, factors.multiplier.decimal())),
            bend.angle.tenthsOfDegree, bend.method,
        )
    }

    private fun fourPointSaddle(bend: Bend.FourPointSaddle): BendResult {
        val factors = bend.angle.factors(bend.method)
        val depth = bend.depth.inches
        val shrink = depth * factors.shrink
        val spacing = depth * factors.multiplier
        val top = bend.distance.inches + shrink
        val topEnd = top + bend.width.inches
        return layout(
            listOf(
                Draft(top - spacing, 2, ARROW, HookDirection.UNCONFIRMED),
                Draft(top, 1, ARROW, HookDirection.UNCONFIRMED),
                Draft(topEnd, 3, ARROW, HookDirection.UNCONFIRMED),
                Draft(topEnd + spacing, 4, ARROW, HookDirection.UNCONFIRMED),
            ),
            MeasuredFrom.PIPE_END, Problem.TOO_CLOSE_TO_PIPE_END, working(factors, shrink, spacing),
            4 * bend.angle.tenthsOfDegree, bend.method,
            isTooShallow(depth, bend.angle) || spacing < MIN_SPACING || bend.width.inches < MIN_SPACING,
        )
    }

    private fun saddle(bend: Bend.Saddle): BendResult {
        val factors = if (bend.method == Method.EXACT) bend.angle.exact else bend.angle.field
        val shrink = bend.height.inches * factors.shrink
        val spacing = bend.height.inches * factors.multiplier
        val center = bend.distance.inches + shrink
        return layout(
            listOf(
                Draft(center - spacing, 2, ARROW, HookDirection.TOWARD_FIRST_BEND),
                Draft(center, 1, CENTER_NOTCH, HookDirection.UNCONFIRMED),
                Draft(center + spacing, 3, ARROW, HookDirection.TOWARD_FIRST_BEND),
            ),
            MeasuredFrom.PIPE_END, Problem.TOO_CLOSE_TO_PIPE_END, working(factors, shrink, spacing),
            2 * bend.angle.centerTenthsOfDegree, bend.method, bend.height.inches < MIN_SADDLE_HEIGHT,
        )
    }

    private class Draft(val position: Fraction, val step: Int, val symbol: BenderSymbol, val hook: HookDirection)

    /** Rounds each mark once and rejects the whole layout if any mark is off the pipe (PRD N2, N5). */
    private fun layout(
        drafts: List<Draft>, from: MeasuredFrom, problem: Problem, working: List<Working>,
        tenthsOfDegree: Int, method: Method? = null, marksTooClose: Boolean = false,
    ): BendResult {
        val marks = drafts.map { Mark(Sixteenths(it.position.toSixteenths()), it.step, it.symbol, it.hook) }
        if (drafts.any { it.position <= Fraction.ZERO } || marks.any { it.position.count <= 0 }) {
            return BendResult.Rejected(problem)
        }
        if (marks.zipWithNext().any { (a, b) -> a.position == b.position }) return BendResult.Rejected(Problem.TOO_SHALLOW)
        val warnings = buildSet {
            if (marksTooClose) add(Warning.MARKS_MAY_BE_TOO_CLOSE)
            if (from == MeasuredFrom.PIPE_END && drafts.first().position < MIN_FROM_END) add(Warning.CLOSE_TO_PIPE_END)
            if (drafts.last().position > STANDARD_PIPE) add(Warning.LONGER_THAN_STANDARD_PIPE)
        }
        return BendResult.Layout(marks, from, method, warnings, working, tenthsOfDegree)
    }

    private fun takeUp(length: Length) = Working(Working.Name.TAKE_UP, length.inches.decimal())

    private fun working(factors: Factors, shrink: Fraction, spacing: Fraction) = listOf(
        Working(Working.Name.MULTIPLIER, factors.multiplier.decimal()),
        Working(Working.Name.SHRINK_PER_INCH, factors.shrink.decimal()),
        Working(Working.Name.TOTAL_SHRINK, shrink.decimal()),
        Working(Working.Name.SPACING, spacing.decimal()),
    )

    /** Every denominator here has only the factors 2 and 5, so the decimal always ends. */
    private fun Fraction.decimal(): String = java.math.BigDecimal(numerator)
        .divide(java.math.BigDecimal(denominator)).stripTrailingZeros().toPlainString()
}
