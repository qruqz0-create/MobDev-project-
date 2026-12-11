package kz.studyflow.campus.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import kz.studyflow.campus.data.Priority
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import kz.studyflow.campus.R
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kz.studyflow.campus.BuildConfig
import kz.studyflow.campus.StudyViewModel
import kz.studyflow.campus.data.Assignment
import kz.studyflow.campus.data.StudyData
import kz.studyflow.campus.data.TaskStatus
import kz.studyflow.campus.data.isDemo
import kz.studyflow.campus.data.pointsText
import kz.studyflow.campus.data.scores
import kz.studyflow.campus.data.priority
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val russian = Locale.forLanguageTag("ru")
internal fun LocalDate.display(): String = format(DateTimeFormatter.ofPattern("d MMMM", russian))

@Composable
internal fun Screen(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
internal fun Heading(title: String) = Text(title, style = MaterialTheme.typography.titleLarge)

@Composable
internal fun Panel(title: String, supportingText: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(supportingText, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun TaskCard(task: Assignment, data: StudyData, openTask: (String) -> Unit) {
    val subject = data.subjects.find { it.id == task.subjectId }
    val overdue = task.due?.isBefore(LocalDate.now()) == true && task.status != TaskStatus.SUBMITTED
    val deadline = task.due?.display() ?: "Срок не указан"
    Column(Modifier.fillMaxWidth().clickable { openTask(task.id) }) {
        HorizontalDivider()
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(task.title, style = MaterialTheme.typography.titleMedium)
            Text(subject?.name.orEmpty(), style = MaterialTheme.typography.bodyMedium)
            Text(
                if (overdue) "Просрочено: $deadline" else deadline,
                style = MaterialTheme.typography.labelLarge,
                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            val colors = MaterialTheme.colorScheme
            val (background, ink) = when (task.status) {
                TaskStatus.PLANNED -> colors.surfaceVariant to colors.onSurfaceVariant
                TaskStatus.ACTIVE -> colors.secondaryContainer to colors.onSecondaryContainer
                TaskStatus.READY -> colors.tertiaryContainer to colors.onTertiaryContainer
                TaskStatus.SUBMITTED -> colors.primaryContainer to colors.onPrimaryContainer
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(color = background, contentColor = ink) {
                    Text(task.status.label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium)
                }
                task.priority(LocalDate.now())?.let { priority ->
                    Text("Приоритет: ${priority.label}", Modifier.padding(vertical = 4.dp),
                        color = if (priority == Priority.HIGH) colors.error else colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun NameDialog(
    title: String,
    label: String,
    close: () -> Unit,
    initialValue: String = "",
    save: (String) -> Unit,
) {
    var value by rememberSaveable { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value, { value = it }, label = { Text(label) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = value.isNotBlank(), onClick = { save(value.trim()); close() }) {
                Text("Сохранить")
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } },
    )
}

@Composable
internal fun HomeScreen(data: StudyData, openTask: (String) -> Unit, openAnalytics: () -> Unit, openProgress: () -> Unit) {
    val count = data.assignments.size
    val submitted = data.assignments.count { it.status == TaskStatus.SUBMITTED }
    val progress = if (count == 0) 0f else submitted.toFloat() / count
    val animatedProgress by animateFloatAsState(progress, tween(280), label = "Доля сданных работ")
    Screen {
        Text(LocalDate.now().display(), color = MaterialTheme.colorScheme.primary)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Учебный прогресс", style = MaterialTheme.typography.titleMedium)
                Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.displaySmall)
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.3f),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Butt,
                )
                Text("Сдано $submitted из $count")
                TextButton(
                    onClick = openAnalytics,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    shape = RectangleShape,
                ) { Text("Открыть аналитику") }
            }
        }
        OutlinedButton(onClick = openProgress) { Text("Активность и планирование") }
        Heading("Ближайшие дедлайны")
        val open = data.assignments.filter { it.status != TaskStatus.SUBMITTED }
        val today = LocalDate.now()
        val upcoming = open.filter { it.due?.isBefore(today) == false }.sortedBy { it.due }
        val overdue = open.filter { it.due?.isBefore(today) == true }.sortedByDescending { it.due }
        if (upcoming.isEmpty()) Text("Открытых заданий со сроком пока нет")
        upcoming.forEach { TaskCard(it, data, openTask) }
        if (overdue.isNotEmpty()) {
            Heading("Просроченные задания")
            overdue.forEach { TaskCard(it, data, openTask) }
        }
        val undated = open.filter { it.due == null }
        if (undated.isNotEmpty()) {
            Heading("Задания без срока")
            undated.forEach { TaskCard(it, data, openTask) }
        }
    }
}

@Composable
internal fun StudyScreen(data: StudyData, model: StudyViewModel, openSubject: (String) -> Unit) {
    var addingSemester by rememberSaveable { mutableStateOf(false) }
    var addingSubject by rememberSaveable { mutableStateOf<String?>(null) }
    Screen {
        Button(onClick = { addingSemester = true }, shape = RectangleShape) { Text("Добавить семестр") }
        data.semesters.forEach { semester ->
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Heading(semester.name)
                    val subjects = data.subjects.filter { it.semesterId == semester.id }
                    if (subjects.isEmpty()) Text("В этом семестре пока нет дисциплин")
                    subjects.forEach { subject ->
                        Column(
                            Modifier.fillMaxWidth().clickable { openSubject(subject.id) }
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(subject.name, style = MaterialTheme.typography.titleMedium)
                            val tasks = data.assignments.filter { it.subjectId == subject.id }
                            val submitted = tasks.count { it.status == TaskStatus.SUBMITTED }
                            Text("Сдано $submitted из ${tasks.size}", style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider()
                    }
                    TextButton(onClick = { addingSubject = semester.id }) { Text("Добавить дисциплину") }
                }
            }
        }
    }
    if (addingSemester) {
        NameDialog("Новый семестр", "Название", { addingSemester = false }, save = model::addSemester)
    }
    addingSubject?.let { semester ->
        NameDialog("Новая дисциплина", "Название", { addingSubject = null }) {
            model.addSubject(semester, it)
        }
    }
}

@Composable
internal fun AnalyticsScreen(data: StudyData) = Screen {
    Heading("Полученные баллы")
    Text("Набрано: ${data.scores(data.assignments).earned.pointsText()}")
    Heading("Задания по статусам")
    val total = data.assignments.size
    TaskStatus.entries.forEach { status ->
        val count = data.assignments.count { it.status == status }
        Text("${status.label} · $count")
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else count.toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Heading("Сдано по дисциплинам")
    data.subjects.forEach { subject ->
        val tasks = data.assignments.filter { it.subjectId == subject.id }
        Panel(subject.name, "${tasks.count { it.status == TaskStatus.SUBMITTED }} из ${tasks.size}")
    }
}

@Composable
internal fun AboutScreen(data: StudyData, model: StudyViewModel, openData: () -> Unit) {
    var confirmingDemoRemoval by rememberSaveable { mutableStateOf(false) }
    val hasDemoAssignments = data.assignments.any { it.isDemo }
    Screen {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Text("Версия ${BuildConfig.VERSION_NAME}")
        Panel("О проекте", "Учебный органайзер для дисциплин, заданий и дедлайнов.")
        if (model.canImportPersonal) Button(onClick = model::importPersonal) { Text("Импортировать мои прежние работы") }
        Panel("Авторы", stringResource(R.string.app_authors))
        TextButton(onClick = openData, shape = RectangleShape) { Text("Данные и условия использования") }
        if (hasDemoAssignments) {
            HorizontalDivider()
            TextButton(onClick = { confirmingDemoRemoval = true }, shape = RectangleShape) {
                Text("Убрать демонстрационные задания")
            }
        }
    }
    if (confirmingDemoRemoval && hasDemoAssignments) {
        DeleteDialog(
            title = "Убрать демонстрационные задания?",
            message = "Будут удалены примеры, добавленные при первом запуске. Ваши задания, дисциплины и семестры сохранятся.",
            dismiss = { confirmingDemoRemoval = false },
        ) {
            confirmingDemoRemoval = false
            model.removeDemoAssignments()
        }
    }
}

@Composable
internal fun DeleteDialog(title: String, message: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = confirm,
                shape = RectangleShape,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Удалить") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } },
    )
}

@Composable
internal fun DataScreen(cloud: Boolean) = Screen {
    if (cloud) {
        Panel("Хранение в аккаунте", "Задания, дисциплины и баллы сохраняются в Cloud Firestore под вашим UID. Для сохранения изменений нужен интернет.")
        Panel("Удаление записи", "Откройте карточку задания и подтвердите удаление. Изменение относится к текущему аккаунту.")
    } else {
    Panel(
        "Локальное хранение",
        "Семестры, дисциплины, задания и подзадачи хранятся на этом устройстве. Эта версия приложения не отправляет их на сервер.",
    )
    Panel(
        "Удаление данных",
        "Данные можно удалить в настройках Android, очистив хранилище приложения или удалив приложение.",
    )
    }
    Panel(
        "Условия использования",
        "Приложение предназначено для личного планирования учёбы. Отметка «Сдано» меняет статус задания в приложении. Саму работу нужно отправить преподавателю отдельно.",
    )
}


