package conduit.app

import android.app.Application
import android.database.SQLException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import conduit.engine.Bend
import conduit.engine.BendEngine
import conduit.engine.BendResult
import conduit.engine.Conduit
import conduit.engine.Length
import conduit.engine.Method
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

enum class Theme(val label: String) { SYSTEM("Phone setting"), LIGHT("Light"), DARK("Dark") }

data class AppState(
    val loaded: Boolean = false,
    val benders: List<Bender> = emptyList(),
    val selectedBender: Long = 0,
    val history: List<SavedBend> = emptyList(),
    val theme: Theme = Theme.SYSTEM,
    val method: Method = Method.EXACT,
    /** Bends in the current pipe run, for the bend counter. */
    val run: List<Bend> = emptyList(),
    /** The last read or save did not work. */
    val storageFailed: Boolean = false,
) {
    val bender: Bender
        get() = benders.find { it.id == selectedBender } ?: benders.firstOrNull()
            ?: Bender(0, Conduit.EMT_1_2.label, Conduit.EMT_1_2, Conduit.EMT_1_2.takeUp)
    val runTenths: Int get() = run.sumOf { (BendEngine.calculate(it) as? BendResult.Layout)?.tenthsOfDegree ?: 0 }
}

class AppModel(app: Application) : AndroidViewModel(app) {
    private val store = Store.shared(app)

    var state by mutableStateOf(AppState())
        private set

    init { change { } }

    /** Saves in the background, then shows exactly what was stored. A save finishes even if the app is closed. */
    private fun change(write: Store.() -> Unit) {
        val result = saving.async {
            store.write()
            AppState(
                loaded = true,
                benders = store.benders(),
                selectedBender = store.setting("bender")?.toLongOrNull() ?: 0,
                history = store.history(),
                theme = Theme.entries.find { it.name == store.setting("theme") } ?: Theme.SYSTEM,
                method = Method.entries.find { it.name == store.setting("method") } ?: Method.EXACT,
                run = store.run(),
            )
        }
        viewModelScope.launch {
            state = try {
                result.await()
            } catch (_: SQLException) {
                state.copy(loaded = true, storageFailed = true)
            }
        }
    }

    private fun Store.run(): List<Bend> = setting("run").orEmpty().lines().mapNotNull(::decodeBend).take(MAX_RUN)

    fun selectBender(id: Long) = change { saveSetting("bender", "$id") }
    fun saveBender(id: Long, name: String, conduit: Conduit, takeUp: Length) = change {
        saveSetting("bender", "${saveBender(id, name, conduit, takeUp)}")
    }
    fun deleteBender(id: Long) = change { if (benders().size > 1) deleteBender(id) }
    fun saveBend(bend: Bend) = change { if (history().firstOrNull()?.bend != bend) addHistory(bend, System.currentTimeMillis()) }
    fun deleteSaved(id: Long) = change { deleteHistory(id) }
    fun saveJob(id: Long, job: String) = change { saveJob(id, job) }
    fun clearHistory() = change { clearHistory() }
    fun setTheme(theme: Theme) = change { saveSetting("theme", theme.name) }
    fun setMethod(method: Method) = change { saveSetting("method", method.name) }
    fun addToRun(bend: Bend) = changeRun { if (it.size < MAX_RUN) it + bend else it }
    fun removeFromRun(index: Int) = changeRun { it.filterIndexed { i, _ -> i != index } }
    fun clearRun() = changeRun { emptyList() }

    private fun changeRun(edit: (List<Bend>) -> List<Bend>) = change {
        saveSetting("run", edit(run()).joinToString("\n") { it.encode() })
    }

    companion object {
        const val MAX_RUN = 30

        // One thread for the whole app, so changes are saved in the order they were made.
        private val saving = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    }
}
