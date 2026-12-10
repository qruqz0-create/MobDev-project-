package kz.studyflow.campus.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

fun interface AuthService {
    suspend fun submit(page: AuthPage, email: String, password: String)
}

class FirebaseAuthService : AuthService {
    override suspend fun submit(page: AuthPage, email: String, password: String) {
        val auth = FirebaseAuth.getInstance()
        when (page) {
            AuthPage.Login -> auth.signInWithEmailAndPassword(email, password).await()
            AuthPage.Register -> auth.createUserWithEmailAndPassword(email, password).await()
            AuthPage.ForgotPassword -> try {
                auth.sendPasswordResetEmail(email).await()
            } catch (_: FirebaseAuthInvalidUserException) {
                // Ответ одинаков для существующего и неизвестного адреса.
            }
        }
    }
}

class AuthViewModel(private val service: AuthService = FirebaseAuthService()) : ViewModel() {
    private val state = MutableStateFlow(AuthUiState())
    val uiState = state.asStateFlow()
    private val channel = Channel<AuthEvent>(Channel.BUFFERED)
    val events = channel.receiveAsFlow()

    fun navigate(page: AuthPage) {
        if (!state.value.isLoading) channel.trySend(AuthEvent.Navigate(page))
    }

    fun open(page: AuthPage) {
        state.value = AuthUiState(page = page, email = state.value.email)
    }

    fun edit(field: Field, value: String) {
        val s = state.value
        if (s.isLoading) return
        val next = when (field) {
            Field.Email -> s.copy(email = value)
            Field.Password -> s.copy(password = value)
            Field.Confirmation -> s.copy(confirmation = value)
            Field.Consent -> s.copy(consent = !s.consent)
        }
        state.value = next.copy(errors = s.errors - field, generalError = null)
    }

    fun submit() {
        val s = state.value
        if (s.isLoading || s.isSuccess) return
        val email = s.email.trim()
        val errors = buildMap {
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) put(Field.Email, "Введите адрес электронной почты")
            if (s.page != AuthPage.ForgotPassword && s.password.isEmpty()) put(Field.Password, "Введите пароль")
            if (s.page == AuthPage.Register) {
                if (s.password.length < 6) put(Field.Password, "Нужно минимум 6 символов")
                if (s.confirmation.isEmpty() || s.confirmation != s.password) put(Field.Confirmation, "Повторите тот же пароль")
                if (!s.consent) put(Field.Consent, "Подтвердите согласие")
            }
        }
        state.value = s.copy(errors = errors, generalError = null, isLoading = errors.isEmpty())
        if (errors.isNotEmpty()) return
        viewModelScope.launch {
            try {
                service.submit(s.page, email, s.password)
                if (s.page == AuthPage.ForgotPassword) {
                    state.value = AuthUiState(page = s.page, email = email, isSuccess = true)
                    channel.send(AuthEvent.Notice("Запрос на восстановление отправлен"))
                } else {
                    // Корневой экран открывает задания по событию FirebaseAuth.
                    state.value = AuthUiState()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message = when (error) {
                    is FirebaseNetworkException -> "Проверьте подключение к интернету и повторите попытку."
                    is FirebaseTooManyRequestsException -> "Слишком много попыток. Попробуйте позже."
                    is FirebaseAuthWeakPasswordException -> "Этот пароль не соответствует требованиям. Выберите более сложный."
                    is FirebaseAuthUserCollisionException -> "Не удалось зарегистрировать этот адрес. Попробуйте войти или восстановить пароль."
                    is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException -> "Проверьте почту и пароль."
                    else -> "Не удалось выполнить запрос. Попробуйте ещё раз."
                }
                state.value = s.copy(generalError = message, isLoading = false)
            }
        }
    }
}
