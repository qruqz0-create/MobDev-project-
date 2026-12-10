package kz.studyflow.campus.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.KeyboardType
import kz.studyflow.campus.StudyViewModel
import kz.studyflow.campus.data.*

@Composable
private fun PointsInput(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
internal fun ScoreEditor(task: Assignment, subject: Subject?, model: StudyViewModel) {
    val limit = task.limit(subject)
    var editing by rememberSaveable(task.id) { mutableStateOf(false) }
    Text("Баллы: ${task.earnedHundredths?.pointsText() ?: "—"} / ${limit?.pointsText() ?: "—"}")
    TextButton({ editing = true }) { Text("Изменить баллы") }
    if (editing) {
        var maximum by rememberSaveable { mutableStateOf(limit?.pointsText().orEmpty()) }
        var earned by rememberSaveable { mutableStateOf(task.earnedHundredths?.pointsText().orEmpty()) }
        val max = parsePoints(maximum)
        val score = parsePoints(earned)
        val valid = max != null && max > 0 && (earned.isBlank() || score != null && score <= max)
        AlertDialog(onDismissRequest = { editing = false }, title = { Text("Баллы за работу") },
            text = { Column {
                PointsInput("Максимум", maximum) { maximum = it }
                PointsInput("Получено", earned) { earned = it }
                Text("Можно вводить сотые, например 2,25. Оставьте оценку пустой, если результат ещё неизвестен.")
                if (!valid && maximum.isNotBlank()) Text("Максимум должен быть положительным, оценка — от нуля до максимума.")
            } },
            confirmButton = { TextButton(enabled = valid, onClick = {
                model.setScore(task.id, requireNotNull(max), score)
                editing = false
            }) { Text("Сохранить") } },
            dismissButton = { TextButton({ editing = false }) { Text("Отмена") } })
    }
}

@Composable
internal fun ScoreMapScreen(subject: Subject, data: StudyData, model: StudyViewModel, openTask: (String) -> Unit) = Screen {
    val tasks = data.assignments.filter { it.subjectId == subject.id }
    val summary = data.scores(tasks)
    var editing by rememberSaveable(subject.id) { mutableStateOf(false) }
    Heading(subject.name)
    Text("Набрано: ${summary.earned.pointsText()}")
    Text("Возможный итог по известным максимумам: ${summary.potential.pointsText()}")
    if (summary.unknown > 0) Text("Работ без максимума: ${summary.unknown}")
    subject.targetHundredths?.let { target ->
        Text("Цель: ${target.pointsText()}")
        when {
            summary.earned >= target -> Text("Цель достигнута")
            summary.potential < target && summary.unknown == 0 ->
                Text("До цели не хватит ${(target - summary.potential).pointsText()} балла")
            else -> Text("Осталось набрать: ${(target - summary.earned).pointsText()}")
        }
    }
    TextButton({ editing = true }) { Text("Изменить цель") }
    if (editing) {
        var value by rememberSaveable { mutableStateOf(subject.targetHundredths?.pointsText().orEmpty()) }
        val target = parsePoints(value)
        AlertDialog(onDismissRequest = { editing = false }, title = { Text("Цель по дисциплине") },
            text = { PointsInput("Баллы (можно оставить пустым)", value) { value = it } },
            confirmButton = { TextButton(enabled = value.isBlank() || target != null, onClick = {
                model.setTarget(subject.id, target)
                editing = false
            }) { Text("Сохранить") } },
            dismissButton = { TextButton({ editing = false }) { Text("Отмена") } })
    }
    if (tasks.isEmpty()) Text("Пока нет работ")
    tasks.forEach { task ->
        HorizontalDivider()
        TextButton({ openTask(task.id) }) { Text(task.title) }
        val status = when {
            task.earnedHundredths != null -> "Оценена"
            task.status == TaskStatus.SUBMITTED -> "Ожидает оценки"
            else -> task.status.label
        }
        Text("$status · ${task.earnedHundredths?.pointsText() ?: "—"} / ${task.limit(subject)?.pointsText() ?: "—"}")
    }
}
