package conduit.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import conduit.engine.AngleOption
import conduit.engine.BendEngine
import conduit.engine.BendResult
import conduit.engine.Conduit
import conduit.engine.Length

@Composable
fun ToolsScreen(state: AppState, open: (String) -> Unit) = Page {
    @Composable fun tool(title: String, text: String, route: String) = Panel(onClick = { open(route) }) {
        Text(title, style = MaterialTheme.typography.titleMedium); Quiet(text)
    }
    tool("Angle finder", "Measure a real bend with your phone", "finder")
    tool("Conduit fill", "Find the smallest pipe for your wires", "fill")
    tool("Parallel offsets", "Marks for 2 to ${BendEngine.MAX_PARALLEL} pipes with an even gap", "parallel")
    tool("Angle helper", "Find the gentlest angle that fits your space", "angles")
    tool("Calibrate bender", "Bend one test piece to find your bender's real take-up", "calibrate")
    tool("My benders", "Using ${state.bender.name}", "benders")
    tool("Bend counter", if (state.run.isEmpty()) "Add up the bends in one pipe run" else "${degrees(state.runTenths)} in this run", "run")
}

private val angleFields = listOf(
    Field("Distance to obstacle", "From the pipe end to where the pipe must be fully raised"),
    Field("Offset depth", "How far the pipe must move over"),
    Field("Keep first mark at least", "This far from the pipe end, so the bender fits"),
)

@Composable
fun AnglesScreen(state: AppState) {
    val (texts, onChange) = rememberTexts(3)
    val l = texts.map(::readLength)
    MeasureForm(angleFields, texts, onChange) {
        val (distance, depth, start) = l
        if (distance == null || depth == null || start == null) {
            Quiet("Enter all three to compare the angles. Gentler bends make wire easier to pull.")
            return@MeasureForm
        }
        val options = BendEngine.compareAngles(distance, depth, start, state.method)
        val best = options.find { it.fit == AngleOption.Fit.FITS }
        if (best == null) Alert("No angle fits. Start further from the obstacle, or allow the first mark closer to the pipe end.")
        else Heading("Best fit: ${best.angle.label}")
        for (o in options) Panel {
            Text(o.angle.label + if (o === best) " (suggested)" else "", style = MaterialTheme.typography.titleMedium)
            when (o.fit) {
                AngleOption.Fit.FITS -> Text(
                    "Marks at " + (o.result as BendResult.Layout).marks.joinToString(" and ") { "${it.position}\"" }, style = MaterialTheme.typography.bodyLarge,
                )
                AngleOption.Fit.STARTS_TOO_EARLY -> Quiet("Does not fit: the first mark would be too close to the pipe end.")
                AngleOption.Fit.TOO_SHALLOW_FOR_ANGLE -> Quiet("Does not fit: the two marks would be too close together.")
            }
        }
    }
}

@Composable
fun RunScreen(state: AppState, model: AppModel) = Page {
    Panel {
        Quiet("Total in this run")
        Text(degrees(state.runTenths), style = MaterialTheme.typography.headlineMedium)
        Quiet("The usual limit is 360° between two pull points. This is a reminder, not a code check.")
    }
    if (state.runTenths > BendEngine.RUN_LIMIT_TENTHS) Alert(OVER_LIMIT)
    if (state.run.isEmpty()) Quiet("Nothing added yet. Open a bend and tap \"Add to bend counter\".")
    state.run.forEachIndexed { i, bend ->
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(bend.title(), style = MaterialTheme.typography.titleMedium)
                    Quiet(degrees((BendEngine.calculate(bend) as? BendResult.Layout)?.tenthsOfDegree ?: 0))
                }
                TextButton({ model.removeFromRun(i) }, Modifier.semantics { contentDescription = "Remove ${bend.title()}" }) { Text("Remove") }
            }
        }
    }
    if (state.run.isNotEmpty()) TextButton(model::clearRun) { Text("Start a new run") }
}

@Composable
fun BendersScreen(state: AppState, model: AppModel, open: (String) -> Unit) = Page {
    Quiet("Tap a bender to use it.")
    for (b in state.benders) Panel(onClick = { model.selectBender(b.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(b.id == state.bender.id, { model.selectBender(b.id) })
            Column(Modifier.weight(1f)) {
                Text(b.name, style = MaterialTheme.typography.titleMedium)
                Quiet("${b.conduit.label}, take-up ${b.takeUp.inches()}")
            }
            TextButton({ open("bender:${b.id}") }, Modifier.semantics { contentDescription = "Edit ${b.name}" }) { Text("Edit") }
        }
    }
    Button({ open("bender:0") }) { Text("Add a bender", Modifier.padding(vertical = 8.dp)) }
}

private fun unusual(takeUp: Length, conduit: Conduit) =
    "A take-up of ${takeUp.inches()} is unusual for ${conduit.label}. Klein lists ${conduit.takeUp.inches()}. Only save it if you have checked it."

@Composable
fun BenderScreen(bender: Bender?, state: AppState, model: AppModel, back: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(bender?.name.orEmpty()) }
    var conduit by rememberSaveable(stateSaver = enumSaver()) { mutableStateOf(bender?.conduit ?: Conduit.EMT_1_2) }
    var takeUp by rememberSaveable { mutableStateOf((bender?.takeUp ?: conduit.takeUp).text()) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val length = readLength(takeUp)
    fun save() { if (length != null) { model.saveBender(bender?.id ?: 0, name, conduit, length); back() } }
    MeasureForm(listOf(Field("Take-up", "The number stamped on your bender always wins")), listOf(takeUp), { _, t -> takeUp = t }, above = {
        OutlinedTextField(name, { name = it.take(Store.MAX_NAME) }, Modifier.fillMaxWidth(), label = { Text("Name (optional)") }, singleLine = true)
        Heading("Conduit")
        Choices(Conduit.entries, conduit, { it.label }) {
            // Tapping the same choice again must not wipe a calibrated take-up.
            if (it != conduit) { conduit = it; takeUp = it.takeUp.text() }
        }
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button({ if (length != null && BendEngine.isUnusualTakeUp(length, conduit)) asking = true else save() }, enabled = length != null) {
                Text("Save bender", Modifier.padding(vertical = 8.dp))
            }
            if (bender != null && state.benders.size > 1) TextButton({ deleting = true }) { Text("Delete", Modifier.padding(vertical = 8.dp)) }
        }
    }
    if (asking && length != null) Confirm("Check the take-up", unusual(length, conduit), "Save anyway", { asking = false }, ::save)
    if (deleting && bender != null) Confirm("Delete ${bender.name}?", "Saved bends keep the take-up they used.", "Delete", { deleting = false }) { model.deleteBender(bender.id); back() }
}

private val calibrateFields = listOf(
    Field("Mark distance", "From the pipe end to your mark"),
    Field("Finished height", "From the floor to the top of the bent pipe"),
)

@Composable
fun CalibrateScreen(state: AppState, model: AppModel, back: () -> Unit) {
    val (texts, onChange) = rememberTexts(2)
    var asking by rememberSaveable { mutableStateOf(false) }
    val bender = state.bender
    val (mark, height) = texts.map(::readLength)
    MeasureForm(calibrateFields, texts, onChange, above = {
        Text("Take a scrap piece of ${bender.conduit.label}. Mark it, line up the arrow with the mark, and bend it to 90°. Then measure the finished height.", style = MaterialTheme.typography.bodyLarge)
        Quiet("This changes ${bender.name}.")
    }) {
        if (mark == null || height == null) return@MeasureForm
        val found = BendEngine.calibrateTakeUp(mark, height, bender.conduit)
        if (found == null) { Alert("The finished height must be more than the mark distance. Check both measurements."); return@MeasureForm }
        fun save() { model.saveBender(bender.id, bender.name, bender.conduit, found.takeUp); back() }
        Panel {
            Quiet("Your bender's take-up")
            Text(found.takeUp.inches(), style = MaterialTheme.typography.headlineMedium)
            Quiet("It was set to ${bender.takeUp.inches()}.")
        }
        if (found.differsFromUsual) Alert(unusual(found.takeUp, bender.conduit))
        Button({ if (found.differsFromUsual) asking = true else save() }) { Text("Use this take-up", Modifier.padding(vertical = 8.dp)) }
        if (asking) Confirm("Check the take-up", unusual(found.takeUp, bender.conduit), "Save anyway", { asking = false }, ::save)
    }
}
