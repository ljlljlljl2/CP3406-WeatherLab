package au.edu.jcu.assessment.weatherlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = getSharedPreferences("settings", MODE_PRIVATE)
        val factory = viewModelFactory {
            initializer { LabViewModel((application as WeatherLabApp).repository, preferences) }
        }
        val model = ViewModelProvider(this, factory)[LabViewModel::class.java]
        setContent {
            val colors = if (isSystemInDarkTheme()) {
                darkColorScheme(primary = Color(0xFF85D7C6))
            } else {
                lightColorScheme(
                    primary = Color(0xFF006858),
                    primaryContainer = Color(0xFFACF2E1),
                    onPrimaryContainer = Color(0xFF00201A)
                )
            }
            MaterialTheme(colorScheme = colors) { WeatherLab(model) }
        }
    }
}

private enum class Page(val route: String, val label: String, val symbol: String) {
    HOME("home", "Home", "⌂"),
    PRACTICE("practice", "Practice", "◇"),
    STATS("stats", "Progress", "▤"),
    SETTINGS("settings", "Settings", "⚙")
}

@Composable
private fun WeatherLab(model: LabViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val state by model.state.collectAsStateWithLifecycle()
    fun open(page: Page) {
        nav.navigate(page.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(bottomBar = {
        NavigationBar {
            Page.entries.forEach { page ->
                NavigationBarItem(
                    selected = entry?.destination?.route == page.route,
                    onClick = { open(page) },
                    icon = { Text(page.symbol, style = MaterialTheme.typography.titleLarge) },
                    label = { Text(page.label, maxLines = 1) }
                )
            }
        }
    }) { padding ->
        NavHost(nav, Page.HOME.route, Modifier.padding(padding)) {
            composable(Page.HOME.route) {
                HomeScreen(state.busy) { metric ->
                    model.next(metric)
                    open(Page.PRACTICE)
                }
            }
            composable(Page.PRACTICE.route) { PracticeScreen(state, model) }
            composable(Page.STATS.route) {
                val stats by model.stats.collectAsStateWithLifecycle()
                ProgressScreen(stats, state.saveProgress)
            }
            composable(Page.SETTINGS.route) { SettingsScreen(state, model) }
        }
    }
}

@Composable
private fun Screen(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyLarge)
            content()
        }
    }
}

@Composable
private fun HomeScreen(busy: Boolean, start: (Metric) -> Unit) {
    Screen("Weather Lab", "Compare weather data and learn to read temperature, wind and humidity.") {
        Metric.entries.forEach { metric ->
            OutlinedButton(
                onClick = { start(metric) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) {
                Text(metric.label)
            }
        }
        Text("Sample data works offline. You can request current data in Practice.")
    }
}

@Composable
private fun PracticeScreen(state: LabState, model: LabViewModel) {
    val question = state.question
    var networkNotice by rememberSaveable { mutableStateOf(false) }
    Screen(question.metric.label, question.metric.prompt) {
        Text(if (state.live) "Current model readings from Open-Meteo" else "Example readings • offline")
        listOf(question.first, question.second).forEach { reading ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(reading.city.label, style = MaterialTheme.typography.titleMedium)
                    Metric.entries.forEach { metric ->
                        Text("${metric.label}: ${metric.format(reading.value(metric))}")
                    }
                }
            }
        }
        if (state.hints && state.choice == null) {
            Text("Hint: Compare only the values in ${question.metric.unit}.")
        }
        if (state.choice == null) {
            Answer.entries.forEach { answer ->
                OutlinedButton(
                    onClick = { model.answer(answer) },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(question.label(answer))
                }
            }
        }
        state.choice?.let { answer ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(if (answer == question.correct) "Correct" else "Try this comparison", style = MaterialTheme.typography.titleMedium)
                    Text(question.explanation())
                }
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.message?.let { message -> Status(message) }
        Button(onClick = { model.next(state.metric, rotate = true) }, enabled = !state.busy) {
            Text("Next sample")
        }
        OutlinedButton(onClick = { networkNotice = true }, enabled = !state.busy) {
            Text("Load live weather")
        }
    }
    if (networkNotice) {
        AlertDialog(
            onDismissRequest = { networkNotice = false },
            title = { Text("Fetch current weather?") },
            text = { Text("Open-Meteo receives the two preset city coordinates and may receive your IP address. Your location and answer history are not sent.") },
            confirmButton = {
                TextButton(onClick = { networkNotice = false; model.loadLive() }) { Text("Fetch") }
            },
            dismissButton = { TextButton(onClick = { networkNotice = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ProgressScreen(stats: List<TopicStats>, saving: Boolean) {
    Screen("Your progress", if (saving) "Answer summaries saved on this device." else "Progress saving is off. Previously saved results appear here.") {
        if (stats.isEmpty()) Text("No saved attempts yet.")
        Metric.entries.forEach { metric ->
            val topic = stats.firstOrNull { it.metric == metric.name }
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(metric.label, style = MaterialTheme.typography.titleMedium)
                    if (topic == null) Text("No attempts") else Text("${topic.correct} of ${topic.attempts} correct")
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(state: LabState, model: LabViewModel) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    Screen("Settings", "Choose how you practise and what you keep.") {
        Toggle("Show hints", state.hints, model::showHints)
        Toggle("Save progress on this device", state.saveProgress, model::saveProgress)
        Text("Saving is off by default. When enabled, the app saves a question identifier, topic and whether the answer was correct. Turning saving off keeps existing results until you clear them.")
        OutlinedButton(onClick = { confirmClear = true }, enabled = !state.busy) {
            Text("Clear learning history")
        }
        state.message?.let { message -> Status(message) }
        Text("Live weather is optional. Requests use preset cities. Weather data is provided by Open-Meteo under CC BY 4.0.")
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear learning history?") },
            text = { Text("This will delete all saved answer results from this app.") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; model.clearProgress() }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, change, modifier = Modifier.semantics {
            contentDescription = label
        })
    }
}

@Composable
private fun Status(message: String) {
    Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
