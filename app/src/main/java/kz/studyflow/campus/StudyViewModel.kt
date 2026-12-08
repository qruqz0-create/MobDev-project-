package kz.studyflow.campus

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kz.studyflow.campus.data.Assignment
import kz.studyflow.campus.data.LocalStudyRepository
import kz.studyflow.campus.data.Semester
import kz.studyflow.campus.data.Step
import kz.studyflow.campus.data.StudyData
import kz.studyflow.campus.data.Subject
import kz.studyflow.campus.data.TaskStatus
import kz.studyflow.campus.data.isDemo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.util.UUID

class StudyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LocalStudyRepository(application)
    private val mutableData = MutableStateFlow(repository.load())
    val data = mutableData.asStateFlow()

    fun addSemester(name: String) = update { copy(semesters = semesters + Semester(id(), name)) }

    fun addSubject(semesterId: String, name: String) = update {
        copy(subjects = subjects + Subject(id(), semesterId, name))
    }

    fun addAssignment(subjectId: String, title: String, due: LocalDate?) = update {
        copy(assignments = assignments + Assignment(id(), subjectId, title, due))
    }

    fun editAssignment(taskId: String, subjectId: String, title: String, due: LocalDate?) =
        changeTask(taskId) { copy(subjectId = subjectId, title = title, due = due) }

    fun deleteAssignment(taskId: String) = update {
        copy(assignments = assignments.filterNot { it.id == taskId })
    }

    fun removeDemoAssignments() = update {
        copy(assignments = assignments.filterNot { it.isDemo })
    }

    fun changeStatus(taskId: String, status: TaskStatus) =
        changeTask(taskId) { copy(status = status) }

    fun addStep(taskId: String, title: String) =
        changeTask(taskId) { copy(steps = steps + Step(title)) }

    fun toggleStep(taskId: String, index: Int) = changeTask(taskId) {
        copy(steps = steps.mapIndexed { position, step ->
            if (position == index) step.copy(done = !step.done) else step
        })
    }

    private fun changeTask(taskId: String, change: Assignment.() -> Assignment) = update {
        copy(assignments = assignments.map { if (it.id == taskId) it.change() else it })
    }

    private fun update(change: StudyData.() -> StudyData) {
        val next = mutableData.value.change()
        repository.save(next)
        mutableData.value = next
    }

    private fun id() = UUID.randomUUID().toString()
}
