package kz.studyflow.campus.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

enum class TaskStatus(val label: String) {
    PLANNED("Запланировано"),
    ACTIVE("В процессе"),
    READY("Готово к сдаче"),
    SUBMITTED("Сдано")
}

data class Semester(val id: String, val name: String)
data class Subject(val id: String, val semesterId: String, val name: String, val targetHundredths: Int? = null)
data class Step(val title: String, val done: Boolean = false)

data class Assignment(
    val id: String,
    val subjectId: String,
    val title: String,
    val due: LocalDate?,
    val status: TaskStatus = TaskStatus.PLANNED,
    val steps: List<Step> = emptyList(),
    val maxHundredths: Int? = null,
    val earnedHundredths: Int? = null,
)

// Keep the original seed IDs so examples from older installs are recognized.
internal val Assignment.isDemo: Boolean
    get() = id == "a1" || id == "a2" || id == "a3" || id == "a4"

data class StudyData(
    val semesters: List<Semester>,
    val subjects: List<Subject>,
    val assignments: List<Assignment>,
    val progress: StudyProgress = StudyProgress(),
)

private fun JSONObject.optionalInt(key: String) = if (isNull(key)) null else getInt(key)

internal interface StudyRepository {
    fun load(): StudyData
    fun save(data: StudyData)
}

internal class LocalStudyRepository(private val context: Context) : StudyRepository {
    private val prefs = context.getSharedPreferences("studyflow", Context.MODE_PRIVATE)

    override fun load(): StudyData {
        val saved = prefs.getString("workspace_v1", null)
        val savedJson = saved?.let(::JSONObject)
        val current = savedJson?.let(::decode)
        if (prefs.getInt("local_workspace_revision", 0) < LOCAL_WORKSPACE_REVISION &&
            context.assets.list("").orEmpty().contains("local_workspace.json")
        ) {
            val localData = context.assets.open("local_workspace.json").bufferedReader().use {
                decode(JSONObject(it.readText()))
            }
            if (current != null && prefs.getBoolean("local_workspace_applied", false)) {
                val defaults = localData.assignments.associateBy { it.id }
                val updated = current.copy(assignments = current.assignments.map { task ->
                    val planned = defaults[task.id] ?: return@map task
                    val oldNumber = task.id.removePrefix("local-numerics-work-")
                    val title = if (task.subjectId == "numerics" && task.title == "Работа № $oldNumber") {
                        planned.title
                    } else {
                        task.title
                    }
                    task.copy(title = title, due = task.due ?: planned.due)
                })
                write(updated, localWorkspaceApplied = true)
                return updated
            }
            val personalTasks = current?.assignments.orEmpty().filterNot { it.isDemo }
            val subjectsInUse = personalTasks.map { it.subjectId }.toSet()
            val retainedSubjects = current?.subjects.orEmpty().filter { subject ->
                subject.id !in starterSubjectIds || subject.id in subjectsInUse
            }
            val merged = localData.copy(
                semesters = (localData.semesters + current?.semesters.orEmpty()).distinctBy { it.id },
                subjects = (localData.subjects + retainedSubjects).distinctBy { it.id },
                assignments = (personalTasks + localData.assignments).distinctBy { it.id },
            )
            write(merged, localWorkspaceApplied = true)
            return merged
        }
        if (current != null && savedJson?.has("student") == true) write(current)
        return current ?: demo()
    }

    fun decode(json: JSONObject): StudyData = StudyData(
            progress = StudyProgress(
                submissions = json.optJSONArray("submissions")?.objects {
                    getString("task") to LocalDate.parse(getString("date"))
                }.orEmpty().toMap(),
                focusDays = json.optJSONArray("focusDays")?.objects {
                    LocalDate.parse(getString("date")) to FocusTotal(getInt("sessions"), getInt("minutes"))
                }.orEmpty().toMap(),
                timer = json.optJSONObject("timer")?.run {
                    FocusPeriod(getLong("end"), getInt("minutes"), LocalDate.parse(getString("date")))
                },
            ),
            semesters = json.getJSONArray("semesters").objects {
                Semester(getString("id"), getString("name"))
            },
            subjects = json.getJSONArray("subjects").objects {
                Subject(getString("id"), getString("semester"), getString("name"), optionalInt("targetHundredths"))
            },
            assignments = json.getJSONArray("assignments").objects {
                Assignment(
                    getString("id"), getString("subject"), getString("title"),
                    if (isNull("due")) null else LocalDate.parse(getString("due")),
                    TaskStatus.valueOf(getString("status")),
                    getJSONArray("steps").objects { Step(getString("title"), getBoolean("done")) },
                    optionalInt("maxHundredths"), optionalInt("earnedHundredths"),
                )
            },
        )

    override fun save(data: StudyData) = write(data)

    fun encode(data: StudyData): JSONObject = JSONObject()
            .put("submissions", JSONArray(data.progress.submissions.map { (id, day) ->
                JSONObject().put("task", id).put("date", day.toString())
            }))
            .put("focusDays", JSONArray(data.progress.focusDays.map { (day, total) ->
                JSONObject().put("date", day.toString()).put("sessions", total.sessions).put("minutes", total.minutes)
            }))
            .put("timer", data.progress.timer?.run {
                JSONObject().put("end", endMillis).put("minutes", minutes).put("date", endDay.toString())
            })
            .put("semesters", JSONArray(data.semesters.map {
                JSONObject().put("id", it.id).put("name", it.name)
            }))
            .put("subjects", JSONArray(data.subjects.map {
                JSONObject().put("id", it.id).put("semester", it.semesterId).put("name", it.name).put("targetHundredths", it.targetHundredths)
            }))
            .put("assignments", JSONArray(data.assignments.map { task ->
                JSONObject().put("id", task.id).put("subject", task.subjectId)
                    .put("title", task.title).put("due", task.due?.toString() ?: JSONObject.NULL)
                    .put("status", task.status.name).put("maxHundredths", task.maxHundredths).put("earnedHundredths", task.earnedHundredths)
                    .put("steps", JSONArray(task.steps.map {
                        JSONObject().put("title", it.title).put("done", it.done)
                    }))
            }))

    private fun write(data: StudyData, localWorkspaceApplied: Boolean = false) {
        val json = encode(data)
        val editor = prefs.edit().putString("workspace_v1", json.toString())
        if (localWorkspaceApplied) {
            editor.putBoolean("local_workspace_applied", true)
                .putInt("local_workspace_revision", LOCAL_WORKSPACE_REVISION)
        }
        editor.apply()
    }

    private val starterSubjectIds = setOf("mobile", "design", "database")

    private fun demo(): StudyData {
        val today = LocalDate.now()
        return StudyData(
            semesters = listOf(Semester("first", "Семестр 1"), Semester("second", "Семестр 2")),
            subjects = listOf(
                Subject("mobile", "first", "Мобильная разработка"),
                Subject("design", "first", "Дизайн интерфейсов"),
                Subject("database", "second", "Базы данных"),
            ),
            assignments = listOf(
                Assignment("a1", "mobile", "Настроить навигацию", today.plusDays(2), TaskStatus.ACTIVE,
                    listOf(Step("Создать маршруты", true), Step("Проверить переходы"))),
                Assignment("a2", "design", "Подготовить макеты", today.plusDays(4)),
                Assignment("a3", "mobile", "Сдать лабораторную № 1", today.plusDays(1), TaskStatus.READY),
                Assignment("a4", "design", "Разобрать референсы", today.minusDays(2), TaskStatus.SUBMITTED),
            ),
        ).also(::save)
    }
}

private const val LOCAL_WORKSPACE_REVISION = 2

private fun <T> JSONArray.objects(read: JSONObject.() -> T): List<T> =
    List(length()) { getJSONObject(it).read() }

