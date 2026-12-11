package kz.studyflow.campus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kz.studyflow.campus.StudyViewModel
import kz.studyflow.campus.data.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun ProgressScreen(data: StudyData, model: StudyViewModel, openTask: (String) -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(data.progress.timer) {
        while (true) {
            now = System.currentTimeMillis()
            delay(if (data.progress.timer?.endMillis?.let { it > now } == true) 1000L else 60000L)
        }
    }
    val today = LocalDate.now()
    val progress = data.progress.settled(now)
    val open = data.assignments.filter { it.status != TaskStatus.SUBMITTED }
    Screen {
        Heading("Таймер концентрации")
        val period = progress.timer
        if (period == null) {
            Text("Выберите длительность занятия")
            Row {
                listOf(1, 15, 25, 50).forEach { minutes ->
                    TextButton({ model.startFocus(minutes) }) { Text("$minutes мин") }
                }
            }
        } else {
            val seconds = ((period.endMillis - now + 999) / 1000).coerceAtLeast(0)
            Text(String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60),
                style = MaterialTheme.typography.displaySmall)
            TextButton({ model.cancelFocus(period) }) { Text("Отменить занятие") }
        }
        Heading("Активность за 28 дней")
        ActivityMap(progress, today)
        Heading("Достижения")
        val sessions = progress.focusDays.values.sumOf { it.sessions }
        val activeDays = (progress.submissions.values + progress.focusDays.keys).distinct().size
        listOf(Triple("Первая сдача", progress.submissions.size, 1),
            Triple("Пять занятий", sessions, 5), Triple("Семь активных дней", activeDays, 7)).forEach { (name, value, goal) ->
            Text(if (value >= goal) "$name · Получено" else "$name · ${value}/$goal")
        }
        Heading("Нагрузка на 7 дней")
        val week = (0L..6L).associate { offset ->
            val day = today.plusDays(offset)
            day to open.count { it.due == day }
        }
        Text("Предстоит сдать: ${week.values.sum()}. Просрочено: ${open.count { it.due?.isBefore(today) == true }}. Без срока: ${open.count { it.due == null }}.")
        week.filterValues { it > 0 }.forEach { (day, count) -> Text("${day.display()} · работ к сдаче: $count") }
        val peak = week.values.maxOrNull() ?: 0
        if (peak > 0) Text("Наибольшая нагрузка: " + week.filterValues { it == peak }.keys.joinToString { it.display() })
        Heading("Приоритет заданий")
        Text("Просроченные и задания до завтра включительно имеют высокий приоритет. Со сроком через 2–3 дня — средний.")
        if (open.isEmpty()) Text("Открытых заданий пока нет")
        open.sortedWith(compareBy<Assignment> { it.priority(today) }.thenBy { it.due ?: LocalDate.MAX }.thenBy { it.title })
            .forEach { TaskCard(it, data, openTask) }
    }
}

@Composable
private fun ActivityMap(progress: StudyProgress, today: LocalDate) {
    var selected by rememberSaveable(today.toString()) { mutableStateOf(today.toString()) }
    val counts = progress.submissions.values.groupingBy { it }.eachCount()
    val colors = MaterialTheme.colorScheme
    Text("Первый день сдачи каждой работы и завершённые занятия. Чем темнее ячейка, тем больше событий.")
    (0..3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            (0..6).forEach { col ->
                val day = today.minusDays((27 - row * 7 - col).toLong())
                val n = (counts[day] ?: 0) + (progress.focusDays[day]?.sessions ?: 0)
                val bg = when (n) { 0 -> colors.surfaceVariant; 1 -> colors.primaryContainer; else -> colors.primary }
                val fg = when (n) { 0 -> colors.onSurfaceVariant; 1 -> colors.onPrimaryContainer; else -> colors.onPrimary }
                Box(Modifier.weight(1f).heightIn(min = 48.dp).background(bg)
                    .clickable { selected = day.toString() }.semantics { contentDescription = "${day.display()}, событий: $n" },
                    contentAlignment = Alignment.Center) { Text(day.dayOfMonth.toString(), color = fg) }
            }
        }
    }
    val day = LocalDate.parse(selected)
    val focus = progress.focusDays[day]
    Text("${day.display()}: сдано работ — ${counts[day] ?: 0}, занятий — ${focus?.sessions ?: 0}, минут — ${focus?.minutes ?: 0}.")
}
