package kz.studyflow.campus.auth

enum class AuthPage { Login, Register, ForgotPassword }
enum class Field { Email, Password, Confirmation, Consent }

data class AuthUiState(
    val page: AuthPage = AuthPage.Login,
    val email: String = "",
    val password: String = "",
    val confirmation: String = "",
    val consent: Boolean = false,
    val errors: Map<Field, String> = emptyMap(),
    val generalError: String? = null,
    val isLoading: Boolean = false,
    val isSuccess: Boolean = false,
)

sealed interface AuthEvent {
    data class Navigate(val page: AuthPage) : AuthEvent
    data class Notice(val text: String) : AuthEvent
}
