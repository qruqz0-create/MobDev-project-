package kz.studyflow.campus.data

import java.math.BigDecimal

// Баллы хранятся в сотых долях, чтобы суммы дробных оценок были точными.
fun parsePoints(text: String): Int? {
    val number = text.trim().replace(',', '.')
    if (!number.matches(Regex("[0-9]+(?:\\.[0-9]{1,2})?"))) return null
    return runCatching { BigDecimal(number).movePointRight(2).intValueExact() }.getOrNull()
}

fun Number.pointsText(): String = BigDecimal.valueOf(toLong(), 2)
    .stripTrailingZeros().toPlainString().replace('.', ',')

fun Assignment.limit(subject: Subject?): Int? {
    maxHundredths?.let { return it }
    val name = subject?.name.orEmpty().trim().lowercase()
    val work = title.trim().lowercase()
    val lab = work.contains("лаборатор") || Regex("""\bлаб\b""").containsMatchIn(work)
    val practice = work.contains("практи")
    val generic = Regex("""работа\s*№?\s*\d+""").matches(work)
    return when {
        name == "компьютерные сети" && lab -> 230
        name == "компьютерные сети" && practice -> 100
        name in setOf("разработка мобильных приложений", "мобильная разработка") && (lab || practice) -> 150
        (name.startsWith("информационная безопасность") || name == "численные методы") && (lab || generic) -> 400
        name == "облачные вычисления" && (work.contains("рубежн") || work.startsWith("рк") || id == "local-cloud-work-1" && generic) -> 3000
        else -> null
    }
}

data class ScoreSummary(val earned: Long, val potential: Long, val unknown: Int)

fun StudyData.scores(tasks: List<Assignment>): ScoreSummary {
    val subjectsById = subjects.associateBy { it.id }
    val remaining = tasks.filter { it.earnedHundredths == null }
    val limits = remaining.map { it.limit(subjectsById[it.subjectId]) }
    val earned = tasks.sumOf { it.earnedHundredths?.toLong() ?: 0L }
    return ScoreSummary(earned, earned + limits.filterNotNull().sumOf { it.toLong() }, limits.count { it == null })
}
