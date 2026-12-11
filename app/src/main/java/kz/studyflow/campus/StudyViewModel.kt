package kz.studyflow.campus

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import org.json.JSONObject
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
import java.time.Instant
import java.time.ZoneId
import kz.studyflow.campus.data.FocusPeriod
import java.util.UUID

class StudyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LocalStudyRepository(application)
    private val auth = if (FirebaseApp.getApps(application).any { it.name == FirebaseApp.DEFAULT_APP_NAME }) FirebaseAuth.getInstance() else null
    val configured = auth != null
    private val empty = StudyData(listOf(Semester("first", "Семестр 1"), Semester("second", "Семестр 2")), emptyList(), emptyList())
    private val mutableData = MutableStateFlow(if (configured) empty else repository.load())
    var uid by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    private var subscription: ListenerRegistration? = null
    private var generation = 0
    private var loaded by mutableStateOf(false)
    private var missingWorkspace by mutableStateOf(false)
    val canImportPersonal get() = loaded && missingWorkspace && uid == kz.studyflow.campus.BuildConfig.LEGACY_OWNER_UID
    fun importPersonal() {
        if (canImportPersonal) {
            val personal = repository.load()
            update { personal }
        }
    }
    private val authListener = FirebaseAuth.AuthStateListener { bind(it.currentUser?.uid) }

    init { auth?.addAuthStateListener(authListener) }

    fun clearMessage() { message = null }
    fun signOut() { auth?.signOut(); bind(null) }
    fun retry() { bind(auth?.currentUser?.uid) }

    private fun workspace(user: String) = FirebaseFirestore.getInstance()
        .collection("users").document(user).collection("study").document("workspace")

    private fun bind(user: String?) {
        val current = ++generation
        subscription?.remove()
        mutableData.value = empty
        loaded = false
        uid = user
        message = null
        loading = user != null
        if (user == null) return
        subscription = workspace(user).addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snap, error ->
            if (current != generation) return@addSnapshotListener
            if (error != null || snap == null) {
                loading = false
                loaded = false
                mutableData.value = empty
                message = "Не удалось прочитать работы. Проверьте интернет и правила Firestore."
                return@addSnapshotListener
            }
            if (!snap.exists() && snap.metadata.isFromCache) return@addSnapshotListener
            val result = runCatching {
                if (snap.exists()) repository.decode(JSONObject(requireNotNull(snap.getString("json"))))
                else empty
            }
            missingWorkspace = !snap.exists()
            loaded = result.isSuccess
            mutableData.value = result.getOrDefault(empty)
            loading = false
            if (!loaded) message = "Не удалось прочитать формат сохранённых данных."
        }
    }
    val workspaceReady get() = !configured || loaded

    override fun onCleared() {
        generation++
        subscription?.remove()
        auth?.removeAuthStateListener(authListener)
        super.onCleared()
    }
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

    fun setScore(id: String, maximum: Int, earned: Int?) {
        require(maximum > 0 && (earned == null || earned in 0..maximum))
        changeTask(id) { copy(maxHundredths = maximum, earnedHundredths = earned) }
    }

    fun setTarget(id: String, target: Int?) = update {
        copy(subjects = subjects.map { if (it.id == id) it.copy(targetHundredths = target) else it })
    }

    fun deleteAssignment(taskId: String) = update {
        copy(assignments = assignments.filterNot { it.id == taskId })
    }

    fun removeDemoAssignments() = update {
        copy(assignments = assignments.filterNot { it.isDemo })
    }

    fun changeStatus(taskId: String, status: TaskStatus) = update {
        val task = assignments.find { it.id == taskId } ?: return@update this
        val firstSubmission = status == TaskStatus.SUBMITTED && task.status != status && taskId !in progress.submissions
        copy(assignments = assignments.map { if (it.id == taskId) it.copy(status = status) else it },
            progress = if (firstSubmission) progress.copy(submissions = progress.submissions + (taskId to LocalDate.now())) else progress)
    }

    fun startFocus(minutes: Int) = update {
        require(minutes in 1..120)
        if (progress.timer != null) return@update this
        val end = System.currentTimeMillis() + minutes * 60_000L
        val day = Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault()).toLocalDate()
        copy(progress = progress.copy(timer = FocusPeriod(end, minutes, day)))
    }

    fun cancelFocus(expected: FocusPeriod) = update {
        if (progress.timer == expected) copy(progress = progress.copy(timer = null)) else this
    }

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
        val before = mutableData.value
        val next = before.copy(progress = before.progress.settled(System.currentTimeMillis())).change()
        if (next == before) return
        if (!configured) {
            repository.save(next)
            mutableData.value = next
            return
        }
        val user = uid ?: return
        if (!loaded || auth?.currentUser?.uid != user) return
        val current = generation
        val ref = workspace(user)
        FirebaseFirestore.getInstance().runTransaction { tx ->
            val snap = tx.get(ref)
            val remote = if (snap.exists()) repository.decode(JSONObject(requireNotNull(snap.getString("json")))) else empty
            check(remote == before) { "conflict" }
            tx.set(ref, mapOf("json" to repository.encode(next).toString()))
            true
        }.addOnFailureListener {
            if (current == generation) message = "Изменение не сохранено. Проверьте подключение и повторите действие с актуальными данными."
        }
    }

    private fun id() = UUID.randomUUID().toString()
}


