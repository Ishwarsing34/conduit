package conduit.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Compares the engine with results from a separate program, tools/generate_cross_check.py. */
class CrossCheckTest {
    private fun length(text: String): Length? = text.split("/").let { (n, d) -> Length.ofInches(n.toLong(), d.toLong()) }

    @Test fun `matches the separate calculator`() {
        val lines = checkNotNull(javaClass.getResource("/cross-check.txt")).readText().trim().lines()
        assertEquals(1400, lines.size)
        assertEquals(8, lines.map { it.substringBefore("|") }.toSet().size)
        val wrong = lines.filter { line ->
            val (kind, method, inputs, expected) = line.split("|")
            (bend(kind, method, inputs.split(";"))?.let { BendEngine.calculate(it).summary() } ?: "ERROR") != expected
        }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Null when an input is outside the allowed range. */
    private fun bend(kind: String, method: String, input: List<String>): Bend? {
        val m = if (method == "FIELD") Method.FIELD_TABLE else Method.EXACT
        val l = input.filter { "/" in it }.map { length(it) ?: return null }
        return when (kind) {
            "STUB" -> Bend.StubUp(l[0], l[1])
            "BACK" -> Bend.BackToBack(l[0])
            "TIGHT" -> Bend.BackToBackTight(l[0], l[1])
            "OFFSET" -> Bend.Offset(l[0], l[1], angle(input.last()), m)
            "ROLLING" -> Bend.RollingOffset(l[0], l[1], l[2], angle(input.last()), m)
            "KICK" -> Bend.Kick(l[0], angle(input.last()), m)
            "FOURSADDLE" -> Bend.FourPointSaddle(l[0], l[1], l[2], angle(input.last()), m)
            "SADDLE" -> Bend.Saddle(l[0], l[1], center(input.last()), m)
            else -> error(kind)
        }
    }
}
