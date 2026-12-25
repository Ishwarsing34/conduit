package conduit.app

import conduit.engine.Bend
import conduit.engine.Conduit
import conduit.engine.Length
import conduit.engine.Method
import conduit.engine.OffsetAngle
import conduit.engine.SaddleAngle

enum class AngleChoice { NONE, OFFSET, SADDLE }

class Field(val label: String, val help: String)

private val distanceToObstacle = Field("Distance to obstacle", "From the pipe end to where the pipe must be fully raised")

/** The bends a user can choose, and what each one asks for. */
enum class Kind(
    val title: String, val summary: String, val fields: List<Field>, val angle: AngleChoice, val usesTakeUp: Boolean = false,
) {
    STUB("90° stub-up", "Turn the pipe straight up", listOf(Field("Finished height", "From the floor to the top of the pipe")), AngleChoice.NONE, true),
    BACK("Back-to-back 90°", "A second 90° to make a U", listOf(Field("Outside distance", "Between the outside faces of the two bends")), AngleChoice.NONE),
    OFFSET("Offset", "Step the pipe over or around something", listOf(distanceToObstacle, Field("Offset depth", "How far the pipe must move over")), AngleChoice.OFFSET),
    SADDLE("Three-point saddle", "Hop over a pipe and come back down", listOf(Field("Distance to center", "From the pipe end to the middle of the obstacle"), Field("Obstacle height", "How high the pipe must rise")), AngleChoice.SADDLE),
    ROLLING("Rolling offset", "Rise and move sideways together", listOf(distanceToObstacle, Field("Rise", "How far up"), Field("Roll", "How far sideways")), AngleChoice.OFFSET),
    FOUR_POINT("Four-point saddle", "Go over something wide and flat", listOf(Field("Distance to near edge", "From the pipe end to the obstacle"), Field("Obstacle width", "Edge to edge"), Field("Obstacle height", "How high the pipe must rise")), AngleChoice.OFFSET),
    KICK("Kick", "Lift a 90° bend off the line", listOf(Field("Kick depth", "How far the 90° bend must lift")), AngleChoice.OFFSET),
    TIGHT("Back-to-back, tight space", "When the bender will not fit between the bends", listOf(Field("Outside distance", "Between the outside faces of the two bends")), AngleChoice.NONE, true);

    fun build(l: List<Length>, takeUp: Length, offset: OffsetAngle, saddle: SaddleAngle, method: Method): Bend = when (this) {
        STUB -> Bend.StubUp(l[0], takeUp)
        BACK -> Bend.BackToBack(l[0])
        TIGHT -> Bend.BackToBackTight(l[0], takeUp)
        OFFSET -> Bend.Offset(l[0], l[1], offset, method)
        ROLLING -> Bend.RollingOffset(l[0], l[1], l[2], offset, method)
        KICK -> Bend.Kick(l[0], offset, method)
        FOUR_POINT -> Bend.FourPointSaddle(l[0], l[1], l[2], offset, method)
        SADDLE -> Bend.Saddle(l[0], l[1], saddle, method)
    }
}

/** The measurements behind a bend, for storing and showing it. */
class Parts(val kind: Kind, val lengths: List<Length>, val takeUp: Length? = null, val angle: Enum<*>? = null, val method: Method? = null)

fun Bend.parts(): Parts = when (this) {
    is Bend.StubUp -> Parts(Kind.STUB, listOf(height), takeUp)
    is Bend.BackToBack -> Parts(Kind.BACK, listOf(distance))
    is Bend.BackToBackTight -> Parts(Kind.TIGHT, listOf(distance), takeUp)
    is Bend.Offset -> Parts(Kind.OFFSET, listOf(distance, depth), null, angle, method)
    is Bend.RollingOffset -> Parts(Kind.ROLLING, listOf(distance, rise, roll), null, angle, method)
    is Bend.Kick -> Parts(Kind.KICK, listOf(depth), null, angle, method)
    is Bend.FourPointSaddle -> Parts(Kind.FOUR_POINT, listOf(distance, width, depth), null, angle, method)
    is Bend.Saddle -> Parts(Kind.SADDLE, listOf(distance, height), null, angle, method)
}

/** Text form used in the database, for example "OFFSET|20/1;6/1||DEG_45|EXACT". */
fun Bend.encode(): String = parts().let { p ->
    listOf(p.kind.name, p.lengths.joinToString(";") { it.code() }, p.takeUp?.code().orEmpty(), p.angle?.name.orEmpty(), p.method?.name.orEmpty())
        .joinToString("|")
}

/** Returns null for anything that is not a valid stored bend. Stored text is never trusted. */
fun decodeBend(text: String): Bend? {
    val p = text.split("|")
    if (p.size != 5) return null
    val kind = Kind.entries.find { it.name == p[0] } ?: return null
    val lengths = p[1].split(";").map { decodeLength(it) ?: return null }
    if (lengths.size != kind.fields.size) return null
    val takeUp = if (kind.usesTakeUp) decodeLength(p[2]) ?: return null else Conduit.EMT_1_2.takeUp
    val offset = OffsetAngle.entries.find { it.name == p[3] }
    val saddle = SaddleAngle.entries.find { it.name == p[3] }
    val method = Method.entries.find { it.name == p[4] }
    if (kind.angle == AngleChoice.OFFSET && offset == null || kind.angle == AngleChoice.SADDLE && saddle == null) return null
    if (kind.angle != AngleChoice.NONE && method == null) return null
    return kind.build(lengths, takeUp, offset ?: OffsetAngle.DEG_30, saddle ?: SaddleAngle.CENTER_45, method ?: Method.EXACT)
}

fun Length.code(): String = "$numerator/$denominator"

fun decodeLength(text: String): Length? {
    val p = text.split("/")
    if (p.size != 2) return null
    return Length.ofInches(p[0].toLongOrNull() ?: return null, p[1].toLongOrNull() ?: return null)
}
