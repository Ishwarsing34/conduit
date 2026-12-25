package conduit.engine

/** Klein take-up values (PRD 4.2). The number on the user's own bender always wins. */
public enum class Conduit(public val takeUp: Length) {
    EMT_1_2(inches(5)),
    EMT_3_4(inches(6)),
    EMT_1(inches(8)),
    EMT_1_1_4(inches(11)),
    RIGID_1_2(inches(6)),
    RIGID_3_4(inches(8)),
    RIGID_1(inches(11)),
}

private fun inches(n: Long): Length = checkNotNull(Length.ofInches(n))

public enum class Method { EXACT, FIELD_TABLE }

/** Multiplier and shrink per inch of depth. */
internal class Factors(val multiplier: Fraction, val shrink: Fraction)

private fun f(n: Long, d: Long): Fraction = Fraction.of(n, d)
private fun exact(multiplier: Long, shrink: Long) = Factors(f(multiplier, 10_000), f(shrink, 10_000))

public enum class OffsetAngle(
    internal val field: Factors,
    internal val exact: Factors,
    /** Klein's guide leaves shallower offsets blank at this angle. */
    internal val shallowestInGuide: Long,
    /** Degrees times ten, so 22.5 stays a whole number. */
    public val tenthsOfDegree: Int,
) {
    DEG_10(Factors(f(6, 1), f(1, 16)), exact(57_588, 875), 0, 100),
    DEG_22_5(Factors(f(26, 10), f(3, 16)), exact(26_131, 1_989), 2, 225),
    DEG_30(Factors(f(2, 1), f(1, 4)), exact(20_000, 2_679), 3, 300),
    DEG_45(Factors(f(14, 10), f(3, 8)), exact(14_142, 4_142), 5, 450),
    DEG_60(Factors(f(12, 10), f(1, 2)), exact(11_547, 5_774), 6, 600),
}

/** Named by the center bend. Each outer bend is half that angle. */
public enum class SaddleAngle(internal val field: Factors, internal val exact: Factors, public val centerTenthsOfDegree: Int) {
    CENTER_45(Factors(f(5, 2), f(3, 16)), OffsetAngle.DEG_22_5.exact, 450),
    CENTER_60(Factors(f(2, 1), f(1, 4)), OffsetAngle.DEG_30.exact, 600),
}

public sealed interface Bend {
    public data class StubUp(val height: Length, val takeUp: Length) : Bend

    /** [distance] is measured between the outside faces of the two 90 degree bends. */
    public data class BackToBack(val distance: Length) : Bend
    public data class BackToBackTight(val distance: Length, val takeUp: Length) : Bend

    /** [distance] runs from the pipe end to where the pipe must be fully raised. */
    public data class Offset(
        val distance: Length, val depth: Length, val angle: OffsetAngle, val method: Method = Method.EXACT,
    ) : Bend

    /** An offset that rises and moves sideways together. */
    public data class RollingOffset(
        val distance: Length, val rise: Length, val roll: Length, val angle: OffsetAngle,
        val method: Method = Method.EXACT,
    ) : Bend

    /** Lifts an existing 90 degree bend by [depth]. */
    public data class Kick(val depth: Length, val angle: OffsetAngle, val method: Method = Method.EXACT) : Bend

    /** [distance] runs from the pipe end to the near edge of the obstacle. */
    public data class FourPointSaddle(
        val distance: Length, val width: Length, val depth: Length, val angle: OffsetAngle,
        val method: Method = Method.EXACT,
    ) : Bend

    /** [distance] runs from the pipe end to the center of the obstacle. */
    public data class Saddle(
        val distance: Length, val height: Length, val angle: SaddleAngle, val method: Method = Method.EXACT,
    ) : Bend
}

public enum class MeasuredFrom { PIPE_END, BACK_OF_FIRST_BEND }

/** Bender markings as named in Klein's guide. Other brands differ (PRD ACC-2). */
public enum class BenderSymbol { ARROW, STAR_POINT, CENTER_NOTCH }

public enum class HookDirection {
    TOWARD_BENT_END,
    TOWARD_FIRST_BEND,
    AWAY_FROM_FIRST_BEND,
    AWAY_FROM_OTHER_MARK,

    /** Klein shows this only as a picture, or not at all. An electrician must confirm it before the app draws it (PRD ACC-1). */
    UNCONFIRMED,
}

public data class Mark(
    val position: Sixteenths,
    /** Order in which the bends are made, starting at 1. */
    val step: Int,
    val symbol: BenderSymbol,
    val hook: HookDirection,
)

/** Prompts to check on scrap pipe first. The limits are provisional until an electrician confirms them. */
public enum class Warning { MARKS_MAY_BE_TOO_CLOSE, CLOSE_TO_PIPE_END, LONGER_THAN_STANDARD_PIPE }

/** [differsFromUsual] means the numbers were probably mistyped, so the app must ask before saving them. */
public data class Calibration(val takeUp: Length, val differsFromUsual: Boolean)

public enum class Problem {
    HEIGHT_NOT_ABOVE_TAKE_UP,
    DISTANCE_NOT_ABOVE_TAKE_UP,
    TOO_CLOSE_TO_PIPE_END,
    TOO_SHALLOW,
}

/** The numbers behind a result, for "Show the maths", as exact decimals. */
public data class Working(val name: Name, val value: String) {
    public enum class Name { TAKE_UP, TRUE_DEPTH, MULTIPLIER, SHRINK_PER_INCH, TOTAL_SHRINK, SPACING }
}

public sealed interface BendResult {
    /** [marks] are in order along the pipe. */
    public data class Layout(
        val marks: List<Mark>,
        val measuredFrom: MeasuredFrom,
        val method: Method?,
        val warnings: Set<Warning>,
        val working: List<Working>,
        /** Total bending this adds to a pipe run, in tenths of a degree. */
        val tenthsOfDegree: Int,
    ) : BendResult

    public data class Rejected(val problem: Problem) : BendResult
}

/** One angle considered by the angle helper. */
public data class AngleOption(val angle: OffsetAngle, val fit: Fit, val result: BendResult) {
    public enum class Fit { FITS, TOO_SHALLOW_FOR_ANGLE, STARTS_TOO_EARLY }
}
