package kz.studyflow.campus.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class FocusPeriod(val endMillis: Long, val minutes: Int, val endDay: LocalDate)
data class FocusTotal(val sessions: Int, val minutes: Int)
data class StudyProgress(
    val submissions: Map<String, LocalDate> = emptyMap(),
    val focusDays: Map<LocalDate, FocusTotal> = emptyMap(),
    val timer: FocusPeriod? = null,
) {
    fun settled(now: Long): StudyProgress {
        val period = timer ?: return this
        if (now < period.endMillis) return this
        val old = focusDays[period.endDay] ?: FocusTotal(0, 0)
        val total = FocusTotal(old.sessions + 1, old.minutes + period.minutes)
        return copy(focusDays = focusDays + (period.endDay to total), timer = null)
    }
}

enum class Priority(val label: String) {
    HIGH("Высокий"), MEDIUM("Средний"), LOW("Обычный")
}

fun Assignment.priority(today: LocalDate): Priority? {
    if (status == TaskStatus.SUBMITTED) return null
    val days = due?.let { ChronoUnit.DAYS.between(today, it) } ?: return Priority.LOW
    return when {
        days <= 1 -> Priority.HIGH
        days <= 3 -> Priority.MEDIUM
        else -> Priority.LOW
    }
}
