package kz.studyflow.campus.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import kz.studyflow.campus.StudyViewModel
import kz.studyflow.campus.data.Assignment
import kz.studyflow.campus.data.StudyData
import kz.studyflow.campus.data.TaskStatus
import java.time.LocalDate

@Composable
internal fun BoardScreen(data: StudyData, model: StudyViewModel, openTask: (String) -> Unit) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var semester by rememberSaveable { mutableStateOf<String?>(null) }
    val subjects = data.subjects.filter { semester == null || it.semesterId == semester }
    var status by rememberSaveable { mutableStateOf(TaskStatus.PLANNED) }
    val assignments = data.assignments.filter { task -> subjects.any { it.id == task.subjectId } }
    Screen {
        Button(onClick = { creating = true }, enabled = data.subjects.isNotEmpty(), shape = RectangleShape) {
            Text("Новое задание")
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(semester == null, { semester = null }, label = { Text("Все семестры") }, shape = RectangleShape)
            data.semesters.forEach { option ->
                FilterChip(semester == option.id, { semester = option.id }, label = { Text(option.name) }, shape = RectangleShape)
            }
        }
        Choice("Статус на доске", status.label, TaskStatus.entries, { option ->
            "${option.label} (${assignments.count { it.status == option }})"
        }) { status = it }
        val tasks = assignments.filter { it.status == status }.sortedBy { it.due ?: LocalDate.MAX }
        if (tasks.isEmpty()) Text("Нет заданий с этим статусом")
        tasks.forEach { TaskCard(it, data, openTask) }
    }
    if (creating) {
        AssignmentDialog(data, { creating = false }, save = model::addAssignment)
    }
}

@Composable
private fun AssignmentDialog(
    data: StudyData,
    close: () -> Unit,
    initial: Assignment? = null,
    save: (String, String, LocalDate?) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var dueText by rememberSaveable { mutableStateOf(initial?.due?.toString().orEmpty()) }
    var subjectId by rememberSaveable { mutableStateOf(initial?.subjectId ?: data.subjects.firstOrNull()?.id) }
    val subject = data.subjects.find { it.id == subjectId }
    val due = runCatching { LocalDate.parse(dueText.trim()) }.getOrNull()
    val validDue = dueText.isBlank() || due != null
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (initial == null) "Новое задание" else "Редактировать задание") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    title, { title = it }, label = { Text("Название") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    dueText, { dueText = it }, label = { Text("Срок, если известен") },
                    singleLine = true, isError = !validDue, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("ГГГГ-ММ-ДД") },
                    supportingText = { if (!validDue) Text("Введите дату в формате ГГГГ-ММ-ДД") },
                )
                Choice("Дисциплина", subject?.name ?: "Выбрать", data.subjects, { option ->
                    val semester = data.semesters.find { it.id == option.semesterId }
                    "${option.name} · ${semester?.name.orEmpty()}"
                }) { subjectId = it.id }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && validDue && subject != null,
                onClick = {
                    if (validDue && subject != null) {
                        save(subject.id, title.trim(), due)
                        close()
                    }
                },
            ) { Text(if (initial == null) "Создать" else "Сохранить") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } },
    )
}

@Composable
private fun <T> Choice(label: String, selected: String, options: List<T>, name: (T) -> String, choose: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { expanded = true }, shape = RectangleShape) { Text(selected) }
            DropdownMenu(expanded, { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(name(option)) }, onClick = {
                        choose(option)
                        expanded = false
                    })
                }
            }
        }
    }
}

@Composable
internal fun AssignmentScreen(task: Assignment, data: StudyData, model: StudyViewModel, close: () -> Unit) {
    var addingStep by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    Screen {
        Text(task.title, style = MaterialTheme.typography.headlineMedium)
        ScoreEditor(task, data.subjects.find { it.id == task.subjectId }, model)
        val deadline = task.due?.let { "Срок сдачи: ${it.display()}" } ?: "Срок не указан"
        Panel(data.subjects.find { it.id == task.subjectId }?.name.orEmpty(), deadline)
        OutlinedButton(onClick = { editing = true }, shape = RectangleShape) {
            Text("Редактировать")
        }
        Choice("Статус", task.status.label, TaskStatus.entries, { it.label }) {
            model.changeStatus(task.id, it)
        }
        Heading("Подзадачи")
        if (task.steps.isEmpty()) Text("Разбейте задание на отдельные шаги.")
        task.steps.forEachIndexed { index, step ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(step.title)
                    Text(
                        if (step.done) "Выполнена" else "Открыта",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                TextButton(onClick = { model.toggleStep(task.id, index) }, shape = RectangleShape) {
                    Text(if (step.done) "Вернуть" else "Выполнить")
                }
            }
        }
        OutlinedButton(onClick = { addingStep = true }, shape = RectangleShape) { Text("Добавить подзадачу") }
        HorizontalDivider()
        TextButton(
            onClick = { confirmingDelete = true },
            shape = RectangleShape,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text("Удалить задание") }
    }
    if (editing) {
        AssignmentDialog(data, { editing = false }, initial = task) { subjectId, title, due ->
            model.editAssignment(task.id, subjectId, title, due)
        }
    }
    if (confirmingDelete) {
        DeleteDialog(
            title = "Удалить задание?",
            message = "«${task.title}» и его подзадачи будут удалены.",
            dismiss = { confirmingDelete = false },
        ) {
            confirmingDelete = false
            model.deleteAssignment(task.id)
            close()
        }
    }
    if (addingStep) NameDialog("Новая подзадача", "Название", { addingStep = false }) {
        model.addStep(task.id, it)
    }
}

