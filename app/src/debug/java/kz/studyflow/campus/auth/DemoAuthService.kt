package kz.studyflow.campus.auth

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import kotlinx.coroutines.delay

/** Только для интерактивного Preview. Адреса и пароли живут до закрытия предпросмотра. */
internal class DemoAuthService : AuthService {
    private val accounts = mutableMapOf<String, String>()

    override suspend fun submit(page: AuthPage, email: String, password: String) {
        delay(750)
        val address = email.lowercase()
        when (page) {
            AuthPage.Register -> {
                if (address in accounts) throw FirebaseAuthUserCollisionException("duplicate", "Duplicate email")
                accounts[address] = password
            }
            AuthPage.Login -> if (accounts[address] != password) {
                throw FirebaseAuthInvalidCredentialsException("credentials", "Invalid credentials")
            }
            AuthPage.ForgotPassword -> Unit
        }
    }
}

@Preview(showSystemUi = true)
@Composable
private fun InteractiveAuthPreview() {
    val service = remember { DemoAuthService() }
    val model = viewModel<AuthViewModel> { AuthViewModel(service) }
    MaterialTheme { AuthFlow(model) }
}
