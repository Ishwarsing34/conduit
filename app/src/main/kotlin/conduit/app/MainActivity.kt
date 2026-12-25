package conduit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isDark(model.state.theme)
            LaunchedEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val bars = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(bars, bars)
            }
            ConduitTheme(model.state.theme) { App(model) }
        }
    }
}

private class Tab(val route: String, val label: String, val icon: Int)

private val tabs = listOf(
    Tab("bends", "Bends", R.drawable.ic_bends), Tab("tools", "Tools", R.drawable.ic_tools),
    Tab("history", "History", R.drawable.ic_history), Tab("settings", "Settings", R.drawable.ic_settings),
)

private fun titleOf(route: String, state: AppState): String = when (route.substringBefore(":")) {
    "bends" -> "Conduit Bending"
    "bend" -> Kind.valueOf(route.substringAfter(":")).title
    "saved" -> state.history.find { "${it.id}" == route.substringAfter(":") }?.bend?.title() ?: "Saved bend"
    "angles" -> "Angle helper"
    "finder" -> "Angle finder"
    "fill" -> "Conduit fill"
    "parallel" -> "Parallel offsets"
    "run" -> "Bend counter"
    "benders" -> "My benders"
    "bender" -> if (route == "bender:0") "Add a bender" else "Edit bender"
    "calibrate" -> "Calibrate bender"
    else -> tabs.find { it.route == route }?.label.orEmpty()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(model: AppModel) {
    // Open screens, oldest first, separated by "/". The first one is always a tab.
    var stack by rememberSaveable { mutableStateOf("bends") }
    val route = stack.substringAfterLast("/")
    val root = stack.substringBefore("/")
    val holder = rememberSaveableStateHolder()
    val back = {
        // Forget what was typed on a closed screen, so old numbers cannot come back and be saved by mistake.
        if ("/" in stack) holder.removeState(stack)
        stack = if ("/" in stack) stack.substringBeforeLast("/") else "bends"
    }
    val open = { next: String -> stack = "$stack/$next" }
    BackHandler(stack != "bends", back)
    val state = model.state

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titleOf(route, state), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    if (route != root) IconButton(back) { Icon(painterResource(R.drawable.ic_back), "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            if (route == root) NavigationBar {
                for (t in tabs) NavigationBarItem(
                    selected = t.route == root, onClick = { stack = t.route },
                    icon = { Icon(painterResource(t.icon), null) }, label = { Text(t.label) },
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            if (state.storageFailed) Box(Modifier.padding(horizontal = 16.dp)) {
                Alert("Could not read or save on this phone. Check that it has free space. The calculator still works.")
            }
            if (state.loaded) holder.SaveableStateProvider(stack) {
                val arg = route.substringAfter(":")
                when (route.substringBefore(":")) {
                    "bends" -> BendsScreen(state, open)
                    "tools" -> ToolsScreen(state, open)
                    "history" -> HistoryScreen(state, model, open)
                    "settings" -> SettingsScreen(state, model)
                    "bend" -> BendScreen(Kind.valueOf(arg), state, model, open)
                    "saved" -> SavedScreen(state.history.find { "${it.id}" == arg }, state, model, back)
                    "angles" -> AnglesScreen(state)
                    "finder" -> AngleFinderScreen()
                    "fill" -> FillScreen(state)
                    "parallel" -> ParallelScreen(state)
                    "run" -> RunScreen(state, model)
                    "benders" -> BendersScreen(state, model, open)
                    "bender" -> BenderScreen(state.benders.find { "${it.id}" == arg }, state, model, back)
                    "calibrate" -> CalibrateScreen(state, model, back)
                }
            }
        }
    }
}
