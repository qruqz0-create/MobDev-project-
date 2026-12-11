package kz.studyflow.campus

import android.os.Bundle
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import kz.studyflow.campus.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val scheme = if (isSystemInDarkTheme()) {
                darkColorScheme(
                    primary = Color(0xFF83DCC3),
                    onPrimary = Color(0xFF003829),
                    secondaryContainer = Color(0xFF22485C),
                    onSecondaryContainer = Color(0xFFC9EBFF),
                    tertiaryContainer = Color(0xFF573E18),
                    onTertiaryContainer = Color(0xFFFFDF9E),
                    primaryContainer = Color(0xFF164F41),
                    onPrimaryContainer = Color(0xFFC1F8E6),
                    background = Color(0xFF1C211F),
                    surface = Color(0xFF242A27),
                    surfaceVariant = Color(0xFF303934),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF006B56),
                    primaryContainer = Color(0xFF005646),
                    onPrimaryContainer = Color(0xFFF7F1E5),
                    secondaryContainer = Color(0xFFD4EBF9),
                    onSecondaryContainer = Color(0xFF143E53),
                    tertiaryContainer = Color(0xFFFFE3A9),
                    onTertiaryContainer = Color(0xFF513700),
                    background = Color(0xFFF7F4EA),
                    surface = Color(0xFFF3EFE5),
                    surfaceVariant = Color(0xFFE7E0D2),
                )
            }
            val square = CutCornerShape(0.dp)
            MaterialTheme(
                colorScheme = scheme,
                shapes = Shapes(
                    extraSmall = square,
                    small = square,
                    medium = square,
                    large = square,
                    extraLarge = square,
                ),
            ) { AccountRoot() }
        }
    }
}

private enum class Section(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    HOME("home", "Главная", Icons.Filled.Home),
    STUDY("study", "Учёба", Icons.AutoMirrored.Filled.List),
    BOARD("board", "Доска", Icons.Filled.Menu),
    CALENDAR("calendar", "Календарь", Icons.Filled.DateRange),
    ABOUT("about", "О приложении", Icons.Filled.Info)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignmentsApp(model: StudyViewModel) {
    val data by model.data.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val section = Section.entries.firstOrNull { it.route == route }
    val title = when (route) {
        Section.HOME.route, null -> stringResource(R.string.app_name)
        "assignment/{id}" -> "Задание"
        "scores/{id}" -> "Карта баллов"
        "subject/{id}" -> "Дисциплина"
        "progress" -> "Активность и планирование"
        "analytics" -> "Аналитика"
        "data" -> "Данные и условия"
        else -> section?.title.orEmpty()
    }
    val openTask: (String) -> Unit = { nav.navigate("assignment/$it") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(title = { Text(title) }, actions = {
                if (model.uid != null) TextButton(onClick = model::signOut) { Text("Выйти") }
            }, navigationIcon = {
                if (section == null && route != null) {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                }
            })
        },
        bottomBar = {
            if (section != null) {
                Surface {
                    Column {
                        HorizontalDivider()
                        Row(
                            Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup(),
                        ) {
                            Section.entries.forEach { tab ->
                                val active = section == tab
                                val colors = MaterialTheme.colorScheme
                                val ink = if (active) colors.onPrimaryContainer else colors.onSurface
                                Column(
                                    Modifier.weight(1f)
                                        .background(if (active) colors.primaryContainer else colors.surface)
                                        .selectable(active, role = Role.Tab) {
                                            if (!active) nav.navigate(tab.route) {
                                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                        .heightIn(min = 56.dp)
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                                ) {
                                    Icon(tab.icon, contentDescription = null, tint = ink)
                                    Text(tab.title, color = ink, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, Section.HOME.route, Modifier.padding(padding),
            enterTransition = { fadeIn(tween(160)) },
            exitTransition = { fadeOut(tween(100)) },
        ) {
            composable(Section.HOME.route) {
                HomeScreen(data, openTask, { nav.navigate("analytics") }, { nav.navigate("progress") })
            }
            composable(Section.STUDY.route) {
                StudyScreen(data, model) { nav.navigate("subject/$it") }
            }
            composable("subject/{id}") { subjectEntry ->
                val subject = data.subjects.find { it.id == subjectEntry.arguments?.getString("id") }
                Screen {
                    if (subject == null) {
                        Text("Дисциплина не найдена")
                    } else {
                        Heading(subject.name)
                        TextButton({ nav.navigate("scores/${subject.id}") }) { Text("Карта баллов") }
                        val tasks = data.assignments.filter { it.subjectId == subject.id }
                        if (tasks.isEmpty()) Text("Заданий пока нет")
                        tasks.forEach { TaskCard(it, data, openTask) }
                    }
                }
            }
            composable(Section.BOARD.route) { BoardScreen(data, model, openTask) }
            composable(Section.CALENDAR.route) { CalendarScreen(data, openTask) }
            composable(Section.ABOUT.route) {
                AboutScreen(data, model) { nav.navigate("data") }
            }
            composable("assignment/{id}") { taskEntry ->
                val assignment = data.assignments.find { it.id == taskEntry.arguments?.getString("id") }
                if (assignment == null) {
                    Screen { Text("Задание не найдено") }
                } else {
                    AssignmentScreen(assignment, data, model) { nav.popBackStack() }
                }
            }
            composable("scores/{id}") { entry ->
                val subject = data.subjects.find { it.id == entry.arguments?.getString("id") }
                if (subject != null) ScoreMapScreen(subject, data, model, openTask)
            }
            composable("progress") { ProgressScreen(data, model, openTask) }
            composable("analytics") { AnalyticsScreen(data) }
            composable("data") { DataScreen(model.configured) }
        }
    }
}

@Composable
private fun AccountRoot(model: StudyViewModel = viewModel()) {
    if (!model.configured) {
        AssignmentsApp(model)
        return
    }
    val user = model.uid
    if (user == null) {
        kz.studyflow.campus.auth.AuthFlow()
    } else if (model.loading || !model.workspaceReady) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text(model.message ?: "Загрузка заданий…")
            TextButton(onClick = model::retry) { Text("Повторить") }
            TextButton(onClick = model::signOut) { Text("Выйти") }
        }
    } else key(user) {
        AssignmentsApp(model)
        model.message?.let {
            AlertDialog(onDismissRequest = model::clearMessage, text = { Text(it) },
                confirmButton = { TextButton(onClick = model::clearMessage) { Text("Закрыть") } })
        }
    }
}

