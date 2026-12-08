package kz.studyflow.campus.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kz.studyflow.campus.data.StudyData
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
internal fun CalendarScreen(data: StudyData, openTask: (String) -> Unit) {
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var dateKey by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val month = YearMonth.parse(monthKey)
    val date = LocalDate.parse(dateKey)
    val byDate = data.assignments.mapNotNull { task -> task.due?.let { it to task } }
        .groupBy({ it.first }, { it.second })
    val offset = month.atDay(1).dayOfWeek.value - 1
    val weeks = (offset + month.lengthOfMonth() + 6) / 7

    fun changeMonth(next: YearMonth) {
        monthKey = next.toString()
        dateKey = next.atDay(1).toString()
    }

    Screen {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { changeMonth(month.minusMonths(1)) }, modifier = Modifier.semantics {
                contentDescription = "Предыдущий месяц"
            }) { Text("‹") }
            Heading(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", russian)).replaceFirstChar { it.titlecase(russian) })
            TextButton(onClick = { changeMonth(month.plusMonths(1)) }, modifier = Modifier.semantics {
                contentDescription = "Следующий месяц"
            }) { Text("›") }
        }
        Row {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(it) }
            }
        }
        repeat(weeks) { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(7) { column ->
                    val day = week * 7 + column - offset + 1
                    if (day in 1..month.lengthOfMonth()) {
                        val cell = month.atDay(day)
                        val hasTasks = cell in byDate
                        Surface(
                            modifier = Modifier.weight(1f).height(48.dp).clickable { dateKey = cell.toString() }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = cell.display() + if (hasTasks) ", есть задания" else ""
                                    selected = cell == date
                                },
                            shape = MaterialTheme.shapes.small,
                            color = if (cell == date) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(day.toString(), style = MaterialTheme.typography.bodyMedium)
                                if (hasTasks) HorizontalDivider(Modifier.width(12.dp), thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f).height(48.dp))
                    }
                }
            }
        }
        Heading("Дедлайны · ${date.display()}")
        val tasks = byDate[date].orEmpty()
        if (tasks.isEmpty()) Text("На эту дату заданий нет")
        tasks.forEach { TaskCard(it, data, openTask) }
    }
}
