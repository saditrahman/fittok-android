package app.fittok.mobile

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

internal enum class FormKind(val keyboard: KeyboardType) {
    Email(KeyboardType.Email), Password(KeyboardType.Password), Text(KeyboardType.Text),
    Code(KeyboardType.Ascii), Number(KeyboardType.Number), Url(KeyboardType.Uri)
}

@Composable
internal fun FormField(
    label: String, value: String, kind: FormKind = FormKind.Text, error: String? = null,
    last: Boolean = false, enabled: Boolean = true, change: (String) -> Unit
) {
    var reveal by remember(label) { mutableStateOf(false) }
    val icon = when (kind) {
        FormKind.Email -> Icons.Default.Email
        FormKind.Password -> Icons.Default.Lock
        FormKind.Code -> Icons.Default.Key
        FormKind.Number -> Icons.Default.Numbers
        FormKind.Url -> Icons.Default.Link
        FormKind.Text -> Icons.Default.Edit
    }
    OutlinedTextField(
        value = value, onValueChange = change, modifier = Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(16.dp),
        leadingIcon = { Icon(icon, null, Modifier.size(19.dp)) },
        trailingIcon = if (kind == FormKind.Password) {{
            IconButton(onClick = { reveal = !reveal }) {
                Icon(if (reveal) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    if (reveal) "Hide password" else "Show password")
            }
        }} else null,
        isError = error != null, supportingText = error?.let { { Text(it) } },
        visualTransformation = if (kind == FormKind.Password && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = kind.keyboard, imeAction = if (last) ImeAction.Done else ImeAction.Next,
            autoCorrectEnabled = kind == FormKind.Text)
    )
}

private enum class AuthStage(val title: String, val detail: String, val submit: String) {
    Login("Welcome back", "Sign in to pick up where you left off.", "Sign in"),
    Register("Create your account", "Choose a name your training partners will recognise.", "Create account"),
    Verify("Verify your email", "Use the code we sent to your email address.", "Verify email"),
    Forgot("Forgot password?", "Enter your account email to get a reset code.", "Send reset code"),
    Reset("New password", "Enter your reset code and choose a new password.", "Reset password")
}

internal fun authError(error: Throwable): String = when ((error as? HttpException)?.code()) {
    400, 401, 403, 404 -> "Check your details and try again."
    409 -> "That email or username is already in use."
    429 -> "Too many attempts. Please wait a moment and try again."
    else -> "Couldn’t reach FitTok. Check your connection and try again."
}

@Composable
fun AuthRootScreen(
    loading: Boolean, error: String, onLogin: (String, String) -> Unit,
    onRegistered: (AuthResponse) -> Unit
) {
    var stage by remember { mutableStateOf(AuthStage.Login) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var pendingId by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var showLoginError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val busy = loading || working
    val validEmail = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val hasCode = stage == AuthStage.Verify || stage == AuthStage.Reset
    val valid = validEmail && when (stage) {
        AuthStage.Login -> password.isNotBlank()
        AuthStage.Register -> username.isNotBlank() && password.length >= 6
        AuthStage.Verify -> pendingId.isNotEmpty() && code.isNotBlank()
        AuthStage.Forgot -> true
        AuthStage.Reset -> code.isNotBlank() && password.length >= 6
    }
    fun navigate(next: AuthStage) {
        focus.clearFocus()
        password = ""
        code = ""
        failure = ""
        notice = ""
        showLoginError = false
        stage = next
    }
    BackHandler(stage != AuthStage.Login) { if (!busy) navigate(AuthStage.Login) }
    fun submit() {
        if (!valid || busy) return
        focus.clearFocus()
        failure = ""
        notice = ""
        if (stage == AuthStage.Login) {
            showLoginError = true
            onLogin(email.trim(), password)
            return
        }
        working = true
        scope.launch {
            try {
                when (stage) {
                    AuthStage.Register -> {
                        val response = ApiClient.service.register(RegisterRequest(username.trim(), email.trim(), password, displayName.trim()))
                        if (response.token.isNotBlank()) onRegistered(response)
                        else {
                            pendingId = requireNotNull(response.pendingId?.takeIf { it.isNotBlank() })
                            navigate(AuthStage.Verify)
                        }
                    }
                    AuthStage.Verify -> onRegistered(ApiClient.service.verifyEmail(mapOf("pendingId" to pendingId, "code" to code.trim())))
                    AuthStage.Forgot -> {
                        ApiClient.service.forgotPassword(ForgotPasswordRequest(email.trim()))
                        navigate(AuthStage.Reset)
                    }
                    AuthStage.Reset -> {
                        ApiClient.service.resetPassword(ResetPasswordRequest(email.trim(), code.trim(), password))
                        navigate(AuthStage.Login)
                        notice = "Password updated. Sign in with your new password."
                    }
                    AuthStage.Login -> Unit
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { failure = authError(e) }
            finally { working = false }
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF2F6EF)).safeDrawingPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.padding(bottom = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.FitnessCenter, null, Modifier.background(Color(0xFFD5F45B), RoundedCornerShape(14.dp)).padding(10.dp))
            Text("FitTok", Modifier.padding(start = 10.dp), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
        }
        Surface(Modifier.widthIn(max = 480.dp).fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = Color.White) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stage.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stage.detail, color = Color(0xFF516258), style = MaterialTheme.typography.bodyMedium)
                if (stage == AuthStage.Register) {
                    FormField("Username", username, enabled = !busy) { username = it.trim() }
                    FormField("Display name (optional)", displayName, enabled = !busy) { displayName = it }
                }
                if (hasCode) {
                    Text(email.trim(), fontWeight = FontWeight.SemiBold)
                    FormField("Verification code", code, FormKind.Code, last = stage == AuthStage.Verify, enabled = !busy) { code = it.trim() }
                } else FormField("Email address", email, FormKind.Email,
                    error = if (email.contains('@') && email.contains('.') && !validEmail) "Check the email address" else null,
                    last = stage == AuthStage.Forgot, enabled = !busy) { email = it; showLoginError = false }
                if (stage == AuthStage.Login || stage == AuthStage.Register || stage == AuthStage.Reset) {
                    val minimum = stage != AuthStage.Login
                    FormField(if (minimum) "New password" else "Password", password, FormKind.Password,
                        error = if (minimum && password.length in 1..5) "Use at least 6 characters" else null,
                        last = true, enabled = !busy) { password = it; showLoginError = false }
                }
                val problem = if (showLoginError && !busy) error else failure
                if (problem.isNotBlank()) Text(problem, color = MaterialTheme.colorScheme.error)
                if (notice.isNotBlank()) Text(notice, color = Color(0xFF246443))
                Button(onClick = ::submit, enabled = valid && !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text(stage.submit, fontWeight = FontWeight.Bold)
                }
                if (stage == AuthStage.Login) {
                    TextButton(onClick = { navigate(AuthStage.Forgot) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Forgot password?")
                    }
                }
            }
        }
        TextButton(enabled = !busy, onClick = { navigate(if (stage == AuthStage.Login) AuthStage.Register else AuthStage.Login) }) {
            Text(if (stage == AuthStage.Login) "Create an account" else "Back to sign in", fontWeight = FontWeight.Bold)
        }
    }
}
