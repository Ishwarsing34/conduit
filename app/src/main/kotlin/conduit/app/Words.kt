package conduit.app

import conduit.engine.Bend
import conduit.engine.BendResult
import conduit.engine.BenderSymbol
import conduit.engine.Conduit
import conduit.engine.HookDirection
import conduit.engine.Length
import conduit.engine.Mark
import conduit.engine.MeasuredFrom
import conduit.engine.Method
import conduit.engine.OffsetAngle
import conduit.engine.PipeSize
import conduit.engine.PipeType
import conduit.engine.Problem
import conduit.engine.SaddleAngle
import conduit.engine.Warning
import conduit.engine.Wire
import conduit.engine.Working

fun degrees(tenths: Int): String = if (tenths % 10 == 0) "${tenths / 10}°" else "${tenths / 10}.${tenths % 10}°"

val OffsetAngle.label: String get() = degrees(tenthsOfDegree)
val SaddleAngle.label: String get() = degrees(centerTenthsOfDegree)

val Conduit.label: String get() = when (this) {
    Conduit.EMT_1_2 -> "1/2\" EMT"
    Conduit.EMT_3_4 -> "3/4\" EMT"
    Conduit.EMT_1 -> "1\" EMT"
    Conduit.EMT_1_1_4 -> "1-1/4\" EMT"
    Conduit.RIGID_1_2 -> "1/2\" rigid"
    Conduit.RIGID_3_4 -> "3/4\" rigid"
    Conduit.RIGID_1 -> "1\" rigid"
}

val PipeType.label: String get() = if (this == PipeType.EMT) "EMT" else "Rigid"

val PipeSize.label: String get() = when (this) {
    PipeSize.HALF -> "1/2\""
    PipeSize.THREE_QUARTER -> "3/4\""
    PipeSize.ONE -> "1\""
    PipeSize.ONE_AND_QUARTER -> "1-1/4\""
    PipeSize.ONE_AND_HALF -> "1-1/2\""
    PipeSize.TWO -> "2\""
}

/** AWG_12 is "#12"; AWG_1_0 is "1/0". */
val Wire.label: String get() = name.removePrefix("AWG_").let { if ("_" in it) it.replace("_", "/") else "#$it" }

/** 99/8 becomes 12-3/8. Decimals that are not tape fractions stay decimals. */
fun Length.text(): String {
    val whole = numerator / denominator
    val rest = numerator % denominator
    if (rest == 0L) return "$whole"
    if (denominator <= 64 && denominator.countOneBits() == 1) return if (whole == 0L) "$rest/$denominator" else "$whole-$rest/$denominator"
    return java.math.BigDecimal(numerator).divide(java.math.BigDecimal(denominator)).toPlainString()
}

fun Length.inches(): String = text() + "\""

fun Bend.title(): String = parts().let { p -> p.kind.title + angleText(p)?.let { ", $it" }.orEmpty() }

private fun angleText(p: Parts): String? = when (val a = p.angle) {
    is OffsetAngle -> a.label
    is SaddleAngle -> a.label
    else -> null
}

/** Each measurement with its name, for example "Offset depth" to 6". */
fun Bend.measurements(): List<Pair<String, String>> = parts().let { p ->
    p.kind.fields.map { it.label }.zip(p.lengths.map { it.inches() }) + listOfNotNull(p.takeUp?.let { "Take-up" to it.inches() })
}

val Method.label: String get() = if (this == Method.EXACT) "Exact" else "Field table"

fun Problem.message(): String = when (this) {
    Problem.HEIGHT_NOT_ABOVE_TAKE_UP -> "The finished height must be more than the bender's take-up. Make the stub taller."
    Problem.DISTANCE_NOT_ABOVE_TAKE_UP -> "The distance must be more than the bender's take-up. This bend will not fit."
    Problem.TOO_CLOSE_TO_PIPE_END -> "A mark would fall off the end of the pipe. Use a steeper angle, or start further from the obstacle."
    Problem.TOO_SHALLOW -> "This is too small to bend. The marks would land in the same place."
}

fun Warning.message(): String = when (this) {
    Warning.MARKS_MAY_BE_TOO_CLOSE -> "The marks may be too close together for your bender. Try a gentler angle, and test on scrap first."
    Warning.CLOSE_TO_PIPE_END -> "The first mark is very close to the pipe end. Your bender may not grip it. Test on scrap first."
    Warning.LONGER_THAN_STANDARD_PIPE -> "The last mark is past 10 feet, longer than a standard length of pipe."
}

fun Working.label(): String = when (name) {
    Working.Name.TAKE_UP -> "Take-up"
    Working.Name.TRUE_DEPTH -> "True depth: √(rise² + roll²)"
    Working.Name.MULTIPLIER -> "Multiplier"
    Working.Name.SHRINK_PER_INCH -> "Shrink per inch"
    Working.Name.TOTAL_SHRINK -> "Total shrink"
    Working.Name.SPACING -> "Distance between bends"
}

fun Bend.formula(): String = when (this) {
    is Bend.StubUp -> "Mark = finished height − take-up"
    is Bend.BackToBack -> "Mark = outside distance"
    is Bend.BackToBackTight -> "Mark = outside distance − take-up"
    is Bend.Offset, is Bend.RollingOffset -> "Far mark = distance + (depth × shrink)\nNear mark = far mark − (depth × multiplier)"
    is Bend.Kick -> "Mark = kick depth × multiplier"
    is Bend.Saddle -> "Center mark = distance + (height × shrink)\nOuter marks = center mark ± (height × multiplier)"
    is Bend.FourPointSaddle -> "Mark 2 = distance + (height × shrink)\nMark 1 = mark 2 − (height × multiplier)\nMark 3 = mark 2 + width\nMark 4 = mark 3 + (height × multiplier)"
}

fun Bend.source(): String = when (this) {
    is Bend.Kick, is Bend.FourPointSaddle -> "Worked out from geometry. Not taken from a bender maker's guide."
    is Bend.StubUp, is Bend.BackToBack, is Bend.BackToBackTight -> "Klein Tools' conduit bender guide."
    is Bend.Offset, is Bend.RollingOffset, is Bend.Saddle ->
        if (parts().method == Method.EXACT) "Klein Tools' method, with exact values from geometry instead of its rounded table."
        else "Klein Tools' method and table."
}

enum class Side { LEFT, RIGHT }

/** Which way the hook points when the pipe is drawn with its measured end on the left. Null if unconfirmed. */
fun hookSide(marks: List<Mark>, mark: Mark): Side? = when (mark.hook) {
    HookDirection.TOWARD_BENT_END -> Side.LEFT
    HookDirection.AWAY_FROM_FIRST_BEND -> Side.RIGHT
    HookDirection.AWAY_FROM_OTHER_MARK -> if (marks.any { it.position.count < mark.position.count }) Side.RIGHT else Side.LEFT
    HookDirection.TOWARD_FIRST_BEND -> {
        val first = marks.first { it.step == 1 }
        // With a single mark, the first bend already exists at the left end of the drawing.
        if (first === mark || first.position.count < mark.position.count) Side.LEFT else Side.RIGHT
    }
    HookDirection.UNCONFIRMED -> null
}

/** Degrees to bend at this mark, in tenths. */
fun Bend.turnAt(mark: Mark): Int = when (this) {
    is Bend.StubUp, is Bend.BackToBack, is Bend.BackToBackTight -> 900
    is Bend.Offset -> angle.tenthsOfDegree
    is Bend.RollingOffset -> angle.tenthsOfDegree
    is Bend.Kick -> angle.tenthsOfDegree
    is Bend.FourPointSaddle -> angle.tenthsOfDegree
    is Bend.Saddle -> if (mark.step == 1) angle.centerTenthsOfDegree else angle.centerTenthsOfDegree / 2
}

private val BenderSymbol.label get() = when (this) {
    BenderSymbol.ARROW -> "arrow"
    BenderSymbol.STAR_POINT -> "star point"
    BenderSymbol.CENTER_NOTCH -> "center-of-bend notch"
}

private fun HookDirection.instruction(): String = when (this) {
    HookDirection.TOWARD_BENT_END -> "Point the hook toward the end you are bending up."
    HookDirection.TOWARD_FIRST_BEND -> "Point the hook toward the first bend."
    HookDirection.AWAY_FROM_FIRST_BEND -> "Point the hook away from the first bend."
    HookDirection.AWAY_FROM_OTHER_MARK -> "Point the hook away from the other mark."
    HookDirection.UNCONFIRMED -> "Check your bender's guide for which way the hook faces."
}

class Step(val mark: Mark, val lines: List<String>)

/** Bending instructions in the order they are done. */
fun steps(bend: Bend, layout: BendResult.Layout): List<Step> = layout.marks.sortedBy { it.step }.map { mark ->
    Step(
        mark,
        listOfNotNull(
            "Line up the ${mark.symbol.label} with the mark at ${mark.position}\".",
            mark.hook.instruction(),
            // Always relative to the step before, so following each line in turn gives the right shape.
            when {
                mark.step == 1 -> null
                mark.step == 2 -> "Turn the pipe over, so this bends the opposite way to bend 1. Keep it in line."
                bend is Bend.FourPointSaddle && mark.step == 3 -> "Turn the pipe back, so this bends the same way as bend 1. Keep it in line."
                bend is Bend.FourPointSaddle -> "Turn the pipe over again, so this bends the same way as bend 2. Keep it in line."
                else -> "Do not turn the pipe again. This bends the same way as bend 2. Keep it in line."
            },
            "Bend to ${degrees(bend.turnAt(mark))}. The pipe springs back a little, so check the angle after letting go.",
        ),
    )
}

/** Plain text for sending to someone. Always carries the warnings and the safety note. */
fun shareText(bend: Bend, layout: BendResult.Layout, job: String): String = buildList {
    if (job.isNotEmpty()) add("Job: $job")
    add(bend.title())
    for ((name, value) in bend.measurements()) add("$name: $value")
    add("")
    add(if (layout.measuredFrom == MeasuredFrom.PIPE_END) "Marks, all measured from the same pipe end:" else "Mark, measured from the back of the first 90° bend:")
    layout.marks.forEachIndexed { i, m -> add("Mark ${i + 1}: ${m.position}\" (bend ${m.step}, ${degrees(bend.turnAt(m))}). Line up the ${m.symbol.label}. ${m.hook.instruction()}") }
    layout.method?.let { add("Values used: ${it.label}") }
    for (w in layout.warnings) add("Warning: ${w.message()}")
    add("")
    add("Symbols are named as on Klein benders. Other brands differ.")
    add("Check your own bender's take-up and test on scrap pipe first.")
}.joinToString("\n")

/** The form in which a job name is stored. */
fun cleanJob(text: String): String = text.replace(Regex("\\s+"), " ").trim().take(Store.MAX_NAME).trim()
