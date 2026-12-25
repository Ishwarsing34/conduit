package conduit.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import conduit.engine.Bend
import conduit.engine.BendEngine
import conduit.engine.BendResult
import conduit.engine.MeasuredFrom
import conduit.engine.OffsetAngle
import conduit.engine.SaddleAngle

@Composable
fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
    Arrangement.spacedBy(12.dp), content = content,
)

@Composable
fun BendsScreen(state: AppState, open: (String) -> Unit) = Page {
    Panel(onClick = { open("benders") }) {
        Quiet("Your bender")
        Text(state.bender.name, style = MaterialTheme.typography.titleLarge)
        Quiet("${state.bender.conduit.label}, take-up ${state.bender.takeUp.inches()}. Tap to change.")
    }
    for (kind in Kind.entries) Panel(onClick = { open("bend:${kind.name}") }) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            BendShape(kind, Modifier.size(84.dp, 44.dp))
            Column(Modifier.weight(1f)) {
                Text(kind.title, style = MaterialTheme.typography.titleMedium)
                Quiet(kind.summary)
            }
        }
    }
}

/** Measurement boxes plus the number pad. [below] is shown under the boxes. */
@Composable
fun MeasureForm(
    fields: List<Field>, texts: List<String>, onChange: (Int, String) -> Unit,
    above: @Composable ColumnScope.() -> Unit = {}, below: @Composable ColumnScope.() -> Unit,
) {
    var active by rememberSaveable { mutableStateOf(if (texts.all { it.isEmpty() }) 0 else -1) }
    BackHandler(active >= 0) { active = -1 }
    Column {
        Page(Modifier.weight(1f)) {
            above()
            fields.forEachIndexed { i, f -> MeasureBox(f, texts[i], active == i) { active = i } }
            below()
        }
        AnimatedVisibility(active >= 0) {
            val i = active.coerceAtLeast(0)
            NumberPad(fields[i].label, texts[i], if (i < fields.lastIndex) "Next" else "Done", { active = if (i < fields.lastIndex) i + 1 else -1 }) { onChange(i, it) }
        }
    }
}

private const val SPLIT = ";"

/** Typed measurements that survive rotation and the app being closed in the background. */
@Composable
fun rememberTexts(count: Int): Pair<List<String>, (Int, String) -> Unit> {
    var joined by rememberSaveable { mutableStateOf(List(count) { "" }.joinToString(SPLIT)) }
    val list = joined.split(SPLIT)
    return list to { i, t -> joined = joined.split(SPLIT).mapIndexed { j, old -> if (i == j) t else old }.joinToString(SPLIT) }
}

@Composable
fun BendScreen(kind: Kind, state: AppState, model: AppModel, open: (String) -> Unit) {
    val (texts, onChange) = rememberTexts(kind.fields.size)
    var offset by rememberSaveable(stateSaver = enumSaver()) { mutableStateOf(OffsetAngle.DEG_30) }
    var saddle by rememberSaveable(stateSaver = enumSaver()) { mutableStateOf(SaddleAngle.CENTER_45) }
    val lengths = texts.mapNotNull(::readLength)
    val bend = if (lengths.size == kind.fields.size) kind.build(lengths, state.bender.takeUp, offset, saddle, state.method) else null
    MeasureForm(kind.fields, texts, onChange, above = {
        BendShape(kind, Modifier.fillMaxWidth().height(72.dp))
    }) {
        if (kind.angle == AngleChoice.OFFSET) {
            Heading(if (kind == Kind.KICK) "Kick angle" else "Bend angle")
            Choices(OffsetAngle.entries, offset, { it.label }) { offset = it }
        }
        if (kind.angle == AngleChoice.SADDLE) {
            Heading("Center bend angle")
            Choices(SaddleAngle.entries, saddle, { it.label }) { saddle = it }
        }
        if (kind.usesTakeUp) TextButton({ open("benders") }) {
            Text("Bender: ${state.bender.name}, take-up ${state.bender.takeUp.inches()}")
        }
        if (bend == null) Quiet("Enter the measurements to see where to mark the pipe.") else Result(bend, state, model)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.Result(bend: Bend, state: AppState, model: AppModel, saved: Boolean = false, job: String = "") {
    val result = BendEngine.calculate(bend)
    if (result !is BendResult.Layout) {
        Alert((result as BendResult.Rejected).problem.message())
        return
    }
    val marks = result.marks
    KeepScreenOn()
    Heading(if (marks.size == 1) "Mark the pipe here" else "Mark the pipe here (${marks.size} marks)")
    Panel {
        val spoken = marks.withIndex().joinToString { (i, m) -> "mark ${i + 1} at ${m.position} inches" }
        PipeWithMarks(marks, Modifier.fillMaxWidth().height(92.dp).semantics { contentDescription = "Pipe with $spoken" })
        marks.forEachIndexed { i, m ->
            Row(Modifier.fillMaxWidth().semantics(true) {}, Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Mark ${i + 1}", style = MaterialTheme.typography.bodyLarge)
                Text("${m.position}\"", style = MaterialTheme.typography.headlineMedium)
            }
        }
        Quiet(if (result.measuredFrom == MeasuredFrom.PIPE_END) "Measure every mark from the same end of the pipe (left in the picture)." else "Measure from the back of the 90° bend you already made (left in the picture).")
        result.method?.let { Quiet("Values used: ${it.label}. Change this in Settings.") }
    }
    for (w in result.warnings) Alert(w.message())
    Quiet("Check your bender's take-up and test on scrap pipe first. This does not check the electrical code.")

    Heading("How to bend it")
    for (step in steps(bend, result)) Panel {
        Text("Bend ${step.mark.step}: mark ${marks.indexOf(step.mark) + 1}, at ${step.mark.position}\"", style = MaterialTheme.typography.titleMedium)
        val side = hookSide(marks, step.mark)
        if (side != null) BenderOnMark(side, Modifier.fillMaxWidth().height(84.dp).semantics { contentDescription = "Bender on the pipe, hook pointing ${side.name.lowercase()}" })
        for (line in step.lines) Text(line, style = MaterialTheme.typography.bodyLarge)
    }
    Quiet("Symbols are named as on Klein benders. Other brands differ, so check your bender's guide.")

    var maths by rememberSaveable { mutableStateOf(false) }
    TextButton({ maths = !maths }) { Text(if (maths) "Hide the maths" else "Show the maths") }
    if (maths) Panel {
        Text(bend.formula(), style = MaterialTheme.typography.bodyLarge)
        for (w in result.working) NameValue(w.label(), w.value)
        NameValue("Total bend", degrees(result.tenthsOfDegree))
        Quiet(bend.source() + " Marks are rounded once, to the nearest 1/16\".")
    }

    val isSaved = state.history.firstOrNull()?.bend == bend
    val full = state.run.size >= AppModel.MAX_RUN
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!saved) Button({ model.saveBend(bend) }, enabled = !isSaved) {
            Text(if (isSaved) "Saved" else "Save to history", Modifier.padding(vertical = 8.dp))
        }
        ShareButton { shareText(bend, result, cleanJob(job)) }
        OutlinedButton({ model.addToRun(bend) }, enabled = !full) { Text("Add to bend counter", Modifier.padding(vertical = 8.dp)) }
    }
    if (state.run.isNotEmpty()) {
        val count = if (state.run.size == 1) "1 bend" else "${state.run.size} bends"
        Quiet("Bend counter: ${degrees(state.runTenths)} from $count." + if (full) " It is full. Start a new run in Tools." else "")
    }
    if (state.runTenths > BendEngine.RUN_LIMIT_TENTHS) Alert(OVER_LIMIT)
}

const val OVER_LIMIT = "This run is over 360°. Plan another pull point, such as a box."

/** Saves a choice by name. Class names change between releases, so saving the object itself could crash after an update. */
inline fun <reified T : Enum<T>> enumSaver(): Saver<T, String> = Saver({ it.name }, { name -> enumValues<T>().find { it.name == name } })
