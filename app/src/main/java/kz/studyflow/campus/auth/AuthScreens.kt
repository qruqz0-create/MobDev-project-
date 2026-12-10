package kz.studyflow.campus.auth

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kz.studyflow.campus.ui.DataScreen

@Composable
fun AuthFlow(model: AuthViewModel = viewModel()) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model) {
        model.events.collect { event ->
            when (event) {
                is AuthEvent.Navigate -> model.open(event.page)
                is AuthEvent.Notice -> launch { snackbar.showSnackbar(event.text) }
            }
        }
    }
    BackHandler(state.page != AuthPage.Login) { model.navigate(AuthPage.Login) }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { insets ->
        Box(Modifier.padding(insets).consumeWindowInsets(insets)) {
            key(state.page) { AuthScreen(state, model::edit, model::navigate, model::submit) }
        }
    }
}

@Composable
private fun AuthScreen(
    state: AuthUiState,
    edit: (Field, String) -> Unit,
    navigate: (AuthPage) -> Unit,
    submit: () -> Unit,
) {
    val page = state.page
    val register = page == AuthPage.Register
    val reset = page == AuthPage.ForgotPassword
    val focus = LocalFocusManager.current
    val send = { focus.clearFocus(); submit() }
    var showTerms by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Задания", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(when (page) {
            AuthPage.Login -> "Вход"
            AuthPage.Register -> "Регистрация"
            AuthPage.ForgotPassword -> "Восстановление пароля"
        }, style = MaterialTheme.typography.headlineMedium)
        if (reset && state.isSuccess) {
            Text("Инструкция отправлена", style = MaterialTheme.typography.titleMedium)
            Text("Если аккаунт с почтой ${state.email} существует, на этот адрес придёт ссылка для смены пароля.")
        } else {
            if (reset) Text("Введите почту, с которой вы зарегистрировались.")
            @Composable fun input(field: Field, label: String, value: String, last: Boolean) {
                val secret = field != Field.Email
                var visible by remember { mutableStateOf(false) }
                val error = state.errors[field]
                OutlinedTextField(
                    value = value, onValueChange = { edit(field, it) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text(label) }, enabled = !state.isLoading, singleLine = true,
                    isError = error != null, supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (secret) KeyboardType.Password else KeyboardType.Email,
                        imeAction = if (last) ImeAction.Done else ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) }, onDone = { send() }),
                    visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
                    trailingIcon = if (secret) { {
                        IconButton(onClick = { visible = !visible }, enabled = !state.isLoading) {
                            EyeIcon(visible)
                        }
                    } } else null,
                )
            }
            input(Field.Email, "Электронная почта", state.email, reset)
            if (!reset) input(Field.Password, "Пароль", state.password, !register)
            if (register) {
                input(Field.Confirmation, "Повторите пароль", state.confirmation, true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(state.consent, { edit(Field.Consent, "") }, enabled = !state.isLoading)
                    Text("Я принимаю условия использования и политику конфиденциальности")
                }
                state.errors[Field.Consent]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = { showTerms = true }) { Text("Условия и конфиденциальность") }
            }
            state.generalError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = send, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) {
                if (state.isLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(when (page) {
                    AuthPage.Login -> "Войти"
                    AuthPage.Register -> "Создать аккаунт"
                    AuthPage.ForgotPassword -> "Отправить инструкцию"
                })
            }
        }
        if (page == AuthPage.Login) {
            TextButton({ navigate(AuthPage.ForgotPassword) }, enabled = !state.isLoading) { Text("Забыли пароль?") }
            TextButton({ navigate(AuthPage.Register) }, enabled = !state.isLoading) { Text("Создать аккаунт") }
        } else TextButton({ navigate(AuthPage.Login) }, enabled = !state.isLoading) { Text("Вернуться ко входу") }
    }
    if (showTerms) AlertDialog(
        onDismissRequest = { showTerms = false },
        title = { Text("Условия и конфиденциальность") },
        text = { Column {
            Text("Firebase Authentication обрабатывает электронную почту для входа и восстановления доступа.")
            DataScreen(true)
        } },
        confirmButton = { TextButton({ showTerms = false }) { Text("Закрыть") } },
    )
}

@Composable
private fun EyeIcon(visible: Boolean) {
    val ink = LocalContentColor.current
    Canvas(Modifier.size(24.dp), contentDescription = if (visible) "Скрыть пароль" else "Показать пароль") {
        val w = size.width
        val h = size.height
        val outline = Path().apply {
            moveTo(w * .06f, h / 2)
            quadraticTo(w / 2, -h * .13f, w * .94f, h / 2)
            quadraticTo(w / 2, h * 1.13f, w * .06f, h / 2)
            close()
        }
        drawPath(outline, ink, style = Stroke(1.6.dp.toPx()))
        drawCircle(ink, w * .12f)
        if (visible) drawLine(ink, Offset(w * .12f, h * .12f), Offset(w * .88f, h * .88f), 2.dp.toPx())
    }
}

@Composable
private fun Sample(state: AuthUiState) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF315B4C))) {
        Surface { AuthScreen(state, { _, _ -> }, {}, {}) }
    }
}

@Preview(name = "Вход")
@Preview(name = "Вход, ночь", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable private fun LoginPreview() = Sample(AuthUiState(generalError = "Проверьте почту и пароль."))

@Preview(name = "Регистрация")
@Preview(name = "Регистрация, ночь", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable private fun RegisterPreview() = Sample(AuthUiState(page = AuthPage.Register, consent = true, isLoading = true))

@Preview(name = "Восстановление")
@Preview(name = "Восстановление, ночь", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable private fun ResetPreview() = Sample(AuthUiState(page = AuthPage.ForgotPassword, email = "student@example.org", isSuccess = true))
