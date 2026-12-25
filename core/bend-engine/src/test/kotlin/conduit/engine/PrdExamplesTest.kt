package conduit.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.io.File

/** Reads the worked examples straight from the PRD, so the plan and the code cannot drift apart. */
class PrdExamplesTest {
    private val row = Regex("""^\| ([A-Z]\d)(?: K)? \| (\w+) \| ([^|]+) \| ([^|]+) \|$""")
    private val rows = File(System.getProperty("prd")).readLines().mapNotNull { row.matchEntire(it.trim()) }

    @Test fun `every example is found`() = assertEquals(30, rows.size)

    @TestFactory fun examples(): List<DynamicTest> = rows.map { m ->
        val (id, kind, input, expected) = m.destructured
        dynamicTest("$id $kind") { assertEquals(expected.trim(), show(BendEngine.calculate(bend(kind, input)))) }
    }

    private fun bend(kind: String, input: String): Bend {
        val method = if ("exact" in input) Method.EXACT else Method.FIELD_TABLE
        val v = Regex("""([a-z-]+) ([\d.]+)""").findAll(input).associate { it.groupValues[1] to it.groupValues[2] }
        fun l(name: String) = len(v.getValue(name))
        fun a() = angle(v.getValue("angle"))
        return when (kind) {
            "stub" -> Bend.StubUp(l("height"), l("take-up"))
            "back" -> Bend.BackToBack(l("distance"))
            "tight" -> Bend.BackToBackTight(l("distance"), l("take-up"))
            "offset" -> Bend.Offset(l("distance"), l("depth"), a(), method)
            "rolling" -> Bend.RollingOffset(l("distance"), l("rise"), l("roll"), a(), method)
            "kick" -> Bend.Kick(l("depth"), a(), method)
            "foursaddle" -> Bend.FourPointSaddle(l("distance"), l("width"), l("depth"), a(), method)
            "saddle" -> Bend.Saddle(l("distance"), l("depth"), center(v.getValue("angle")), method)
            else -> error(kind)
        }
    }

    private fun show(result: BendResult) = when (result) {
        is BendResult.Rejected -> "error"
        is BendResult.Layout ->
            result.marks.joinToString(", ") { it.position.toString() } + if (result.warnings.isEmpty()) "" else ", warning"
    }
}
