package conduit.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import conduit.engine.BendEngine
import conduit.engine.BendResult
import conduit.engine.Method

@Composable
fun HistoryScreen(state: AppState, model: AppModel, open: (String) -> Unit) = Page {
    var asking by rememberSaveable { mutableStateOf(false) }
    if (state.history.isEmpty()) Quiet("No saved bends yet. Open a bend and tap \"Save to history\". The last ${Store.MAX_HISTORY} are kept on this phone, plus any you give a job name.")
    val context = LocalContext.current
    for (h in state.history) Panel(onClick = { open("saved:${h.id}") }) {
        if (h.job.isNotEmpty()) Text(h.job, style = MaterialTheme.typography.titleLarge)
        Text(h.bend.title(), style = MaterialTheme.typography.titleMedium)
        (BendEngine.calculate(h.bend) as? BendResult.Layout)?.let { l ->
            Text("Marks at " + l.marks.joinToString(", ") { "${it.position}\"" }, style = MaterialTheme.typography.bodyLarge)
        }
        h.bend.parts().method?.let { Quiet("Values used: ${it.label}") }
        Quiet(DateUtils.formatDateTime(context, h.savedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME))
    }
    if (state.history.isNotEmpty()) TextButton({ asking = true }) { Text("Delete all history") }
    if (asking) Confirm("Delete all history?", "This removes ${state.history.size} saved bends from this phone, including any with job names. It cannot be undone. Bends in the bend counter stay until you start a new run.", "Delete all", { asking = false }, model::clearHistory)
}

@Composable
fun SavedScreen(saved: SavedBend?, state: AppState, model: AppModel, back: () -> Unit) = Page {
    if (saved == null) { Quiet("This saved bend was deleted."); return@Page }
    Panel { for ((name, value) in saved.bend.measurements()) NameValue(name, value) }
    if (saved.engineVersion != BendEngine.VERSION) Alert("The calculation rules have changed since you saved this. These marks use the new rules.")
    Heading("Job name")
    var job by rememberSaveable { mutableStateOf(saved.job) }
    OutlinedTextField(job, { job = it.take(Store.MAX_NAME) }, Modifier.fillMaxWidth(), label = { Text("For example: Shop, north wall") }, singleLine = true)
    val unchanged = cleanJob(job) == saved.job
    OutlinedButton({ model.saveJob(saved.id, job) }, enabled = !unchanged) { Text(if (unchanged && job.isNotEmpty()) "Name saved" else "Save job name") }
    Result(saved.bend, state, model, saved = true, job)
    var deleting by rememberSaveable { mutableStateOf(false) }
    fun delete() { model.deleteSaved(saved.id); back() }
    TextButton({ if (saved.job.isEmpty()) delete() else deleting = true }) { Text("Delete from history") }
    if (deleting) Confirm("Delete ${saved.job}?", "This removes the saved bend and its job name from this phone. It cannot be undone.", "Delete", { deleting = false }, ::delete)
}

@Composable
fun SettingsScreen(state: AppState, model: AppModel) = Page {
    Heading("Appearance")
    Choices(Theme.entries, state.theme, { it.label }, model::setTheme)
    Heading("Calculation")
    Choices(Method.entries, state.method, { it.label }, model::setMethod)
    Quiet(if (state.method == Method.EXACT) "Exact uses true geometry. Marks can differ slightly from the numbers printed on your bender." else "Field table uses the rounded numbers printed on Klein benders. At 60° a 6\" offset can finish about 0.6\" early.")
    Heading("Safety")
    Quiet("Always check your bender's take-up and test on scrap pipe first. This app does not check whether your work meets the electrical code.")
    Heading("Privacy")
    Quiet("This version works offline. It has no account, ads or tracking. Your benders and history stay on this phone, unless you tap Share or copy them to a new phone with Android's phone-to-phone transfer (Android 12 or newer). There is no cloud backup. The angle finder reads the tilt sensor only while it is open, and keeps nothing.")
    if (BuildConfig.SUPPORT_EMAIL.isNotEmpty()) {
        val context = LocalContext.current
        var failed by rememberSaveable { mutableStateOf(false) }
        OutlinedButton({
            val body = "What did you enter?\n\nWhat did the app show?\n\nWhat should it be?\n\nApp ${BuildConfig.VERSION_NAME}, rules ${BendEngine.VERSION}"
            val uri = Uri.parse("mailto:${BuildConfig.SUPPORT_EMAIL}?subject=${Uri.encode("Wrong result")}&body=${Uri.encode(body)}")
            try { context.startActivity(Intent(Intent.ACTION_SENDTO, uri)) } catch (_: ActivityNotFoundException) { failed = true }
        }) { Text("Report a wrong result") }
        if (failed) Quiet("No email app found. Write to ${BuildConfig.SUPPORT_EMAIL}.")
    }
    Quiet("Version ${BuildConfig.VERSION_NAME}")
}
