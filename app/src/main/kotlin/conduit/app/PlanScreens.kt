package conduit.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import conduit.engine.BendEngine
import conduit.engine.BendResult
import conduit.engine.Conduit
import conduit.engine.ConduitFill
import conduit.engine.FillResult
import conduit.engine.OffsetAngle
import conduit.engine.PipeType
import conduit.engine.Wire

private fun percent(tenths: Int) = "${tenths / 10}.${tenths % 10}%"

@Composable
fun FillScreen(state: AppState) = Page {
    val startsRigid = state.bender.conduit in listOf(Conduit.RIGID_1_2, Conduit.RIGID_3_4, Conduit.RIGID_1)
    var type by rememberSaveable(stateSaver = enumSaver()) { mutableStateOf(if (startsRigid) PipeType.RIGID else PipeType.EMT) }
    var joined by rememberSaveable { mutableStateOf(Wire.entries.joinToString(";") { "0" }) }
    val counts = joined.split(";").map { it.toIntOrNull() ?: 0 }
    val result = ConduitFill.check(type, Wire.entries.zip(counts).toMap())

    Text("Copper THHN or THWN-2 wire. Count every wire, including grounds.", style = MaterialTheme.typography.bodyLarge)
    Choices(PipeType.entries, type, { it.label }) { type = it }
    if (result == null) Quiet("Add your wires below to see the smallest pipe that fits.") else FillAnswer(type, result)

    Heading("Wires")
    Wire.entries.forEachIndexed { i, wire ->
        fun add(n: Int) { joined = counts.mapIndexed { j, c -> if (i == j) (c + n).coerceIn(0, ConduitFill.MAX_PER_SIZE) else c }.joinToString(";") }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(wire.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            OutlinedButton({ add(-1) }, Modifier.semantics { contentDescription = "One less ${wire.label}" }, enabled = counts[i] > 0) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text("${counts[i]}", Modifier.widthIn(min = 40.dp).semantics { contentDescription = "${counts[i]} of ${wire.label}" }, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
            OutlinedButton({ add(1) }, Modifier.semantics { contentDescription = "One more ${wire.label}" }, enabled = counts[i] < ConduitFill.MAX_PER_SIZE) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
    }
    if (result != null) TextButton({ joined = Wire.entries.joinToString(";") { "0" } }) { Text("Clear all wires") }
    Quiet("Wire and pipe sizes follow NEC Chapter 9 (Tables 1, 4 and 5). Short nipples, other wire types, PVC, flexible pipe and local rules differ. More than three current-carrying wires can also lower how much current each may carry. Check your local code.")
}

@Composable
private fun FillAnswer(type: PipeType, result: FillResult) {
    val smallest = result.smallest
    val wires = if (result.wires == 1) "1 wire" else "${result.wires} wires"
    if (smallest == null) Alert("$wires will not fit in 2\" ${type.label}, the largest size here. Use a bigger pipe or split the run.")
    Panel {
        if (smallest != null) {
            Quiet("Smallest pipe for $wires")
            Text("${smallest.label} ${type.label}", style = MaterialTheme.typography.headlineMedium)
        }
        Quiet("Limit for $wires: ${result.limitPercent}% full. This is only for EMT and rigid pipe, and is not a full code check. Three large wires can also jam, so consider the next size up.")
        for (s in result.sizes) NameValue(s.size.label, percent(s.percentTenths) + if (s.fits) ", fits" else ", too full")
    }
}

private val parallelFields = listOf(
    Field("Distance to obstacle", "From the pipe end to where pipe 1 must be fully moved over"),
    Field("Offset depth", "How far the pipes must move over"),
    Field("Pipe spacing", "From the center of one pipe to the center of the next"),
)

@Composable
fun ParallelScreen(state: AppState) {
    val (texts, onChange) = rememberTexts(3)
    var angle by rememberSaveable(stateSaver = enumSaver()) { mutableStateOf(OffsetAngle.DEG_30) }
    var count by rememberSaveable { mutableStateOf(3) }
    MeasureForm(parallelFields, texts, onChange, above = {
        Quiet("For pipes stacked one above another that all step over the same thing. Pipes lying side by side that rise together all use the same marks, so use Offset for those.")
    }) {
        Heading("Bend angle")
        Choices(OffsetAngle.entries, angle, { it.label }) { angle = it }
        Heading("Number of pipes")
        Choices((2..BendEngine.MAX_PARALLEL).toList(), count, { "$it" }) { count = it }
        val (distance, depth, spacing) = texts.map(::readLength)
        if (distance == null || depth == null || spacing == null) {
            Quiet("Enter the measurements to see the marks for every pipe.")
            return@MeasureForm
        }
        val results = BendEngine.parallelOffsets(distance, depth, spacing, count, angle, state.method)
        KeepScreenOn()
        Heading("Mark the pipes here")
        Text("Line up all the pipe ends first. Pipe 1 is on the side the pipes move away from: the bottom pipe when they rise, the top pipe when they drop.", style = MaterialTheme.typography.bodyLarge)
        if (results.any { it is BendResult.Rejected }) Alert("At least one pipe will not work. Change the measurements before bending any of them.")
        results.forEachIndexed { i, r ->
            Panel {
                Text("Pipe ${i + 1}", style = MaterialTheme.typography.titleMedium)
                when (r) {
                    is BendResult.Rejected -> Text(r.problem.message(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                    is BendResult.Layout -> {
                        r.marks.forEachIndexed { m, mark ->
                            Row(Modifier.fillMaxWidth().semantics(true) {}, Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("Mark ${m + 1}", style = MaterialTheme.typography.bodyLarge)
                                Text("${mark.position}\"", style = MaterialTheme.typography.headlineMedium)
                            }
                        }
                        for (w in r.warnings) Alert(w.message())
                    }
                }
            }
        }
        Quiet("Values used: ${state.method.label}. Each pipe's marks move back by spacing × tan(half the angle). Bend each pipe with the steps in Offset.")
        Quiet("Check your bender's take-up and test on scrap pipe first. This does not check the electrical code.")
    }
}
