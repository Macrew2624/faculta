package com.movievault.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movievault.app.ui.theme.VaultBackground
import com.movievault.app.ui.theme.VaultMuted
import com.movievault.app.ui.theme.VaultRed
import com.movievault.app.ui.theme.VaultSurface
import com.movievault.app.ui.theme.VaultSurfaceElevated
import com.movievault.app.ui.theme.VaultText
import kotlinx.coroutines.flow.collect

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSucceeded: () -> Unit,
    onRegisterClick: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event == AuthEvent.LoginSucceeded) onLoginSucceeded()
        }
    }

    AuthPage {
        BrandHeader(eyebrow = "YOUR PERSONAL CINEMA", title = "Welcome back", subtitle = "Your collection is right where you left it.")
        Spacer(Modifier.height(28.dp))
        AuthMessage(uiState.errorMessage, isError = true)
        AuthMessage(uiState.noticeMessage, isError = false)
        AuthField(
            value = email,
            onValueChange = {
                email = it
                emailError = null
                viewModel.clearError()
            },
            label = "Email address",
            placeholder = "you@example.com",
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
            keyboardType = KeyboardType.Email,
            error = emailError,
            enabled = !uiState.isLoading,
        )
        Spacer(Modifier.height(14.dp))
        AuthField(
            value = password,
            onValueChange = {
                password = it
                passwordError = null
                viewModel.clearError()
            },
            label = "Password",
            placeholder = "Enter your password",
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            keyboardType = KeyboardType.Password,
            password = true,
            passwordVisible = passwordVisible,
            onTogglePassword = { passwordVisible = !passwordVisible },
            error = passwordError,
            enabled = !uiState.isLoading,
        )
        Spacer(Modifier.height(23.dp))
        PrimaryAuthButton(
            label = "Sign in",
            loading = uiState.isLoading,
            onClick = {
                viewModel.clearMessages()
                emailError = validateEmail(email)
                passwordError = if (password.isBlank()) "Enter your password." else validatePassword(password)
                if (emailError == null && passwordError == null) viewModel.login(email.trim(), password)
            },
        )
        Spacer(Modifier.height(22.dp))
        AuthFooter(prompt = "New to MovieVault?", action = "Create account", onClick = onRegisterClick)
    }
}

@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onRegistrationSucceeded: () -> Unit,
    onLoginClick: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmError by remember { mutableStateOf<String?>(null) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event == AuthEvent.RegistrationSucceeded) onRegistrationSucceeded()
        }
    }

    AuthPage {
        BrandHeader(eyebrow = "START YOUR COLLECTION", title = "Create your vault", subtitle = "Keep every film you love in one place.")
        Spacer(Modifier.height(24.dp))
        AuthMessage(uiState.errorMessage, isError = true)
        AuthField(
            value = username,
            onValueChange = { username = it; usernameError = null; viewModel.clearError() },
            label = "Username",
            placeholder = "movie_fan",
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            error = usernameError,
            enabled = !uiState.isLoading,
        )
        Spacer(Modifier.height(12.dp))
        AuthField(
            value = email,
            onValueChange = { email = it; emailError = null; viewModel.clearError() },
            label = "Email address",
            placeholder = "you@example.com",
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
            keyboardType = KeyboardType.Email,
            error = emailError,
            enabled = !uiState.isLoading,
        )
        Spacer(Modifier.height(12.dp))
        AuthField(
            value = password,
            onValueChange = { password = it; passwordError = null; confirmError = null; viewModel.clearError() },
            label = "Password",
            placeholder = "At least 8 characters",
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            keyboardType = KeyboardType.Password,
            password = true,
            passwordVisible = passwordVisible,
            onTogglePassword = { passwordVisible = !passwordVisible },
            error = passwordError,
            enabled = !uiState.isLoading,
        )
        Spacer(Modifier.height(12.dp))
        AuthField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; confirmError = null; viewModel.clearError() },
            label = "Confirm password",
            placeholder = "Enter your password again",
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            keyboardType = KeyboardType.Password,
            password = true,
            passwordVisible = confirmVisible,
            onTogglePassword = { confirmVisible = !confirmVisible },
            error = confirmError,
            enabled = !uiState.isLoading,
        )
        Spacer(Modifier.height(21.dp))
        PrimaryAuthButton(
            label = "Create account",
            loading = uiState.isLoading,
            onClick = {
                viewModel.clearMessages()
                usernameError = validateUsername(username)
                emailError = validateEmail(email)
                passwordError = validatePassword(password)
                confirmError = when {
                    confirmPassword.isBlank() -> "Confirm your password."
                    confirmPassword != password -> "Passwords do not match."
                    else -> null
                }
                if (usernameError == null && emailError == null && passwordError == null && confirmError == null) {
                    viewModel.register(username.trim(), email.trim(), password)
                }
            },
        )
        Spacer(Modifier.height(18.dp))
        AuthFooter(prompt = "Already have an account?", action = "Sign in", onClick = onLoginClick)
    }
}

@Composable
private fun AuthPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(VaultBackground)) {
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(250.dp)
                .background(Brush.verticalGradient(listOf(VaultRed.copy(alpha = .16f), Color.Transparent))),
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 26.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun BrandHeader(eyebrow: String, title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(color = VaultRed, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text("M", color = Color.White, fontWeight = FontWeight.Black, fontSize = 19.sp)
                }
            }
            Column {
                Text("MOVIEVAULT", color = VaultText, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.3.sp)
                Text("A HOME FOR YOUR FILMS", color = VaultMuted, fontSize = 8.sp, letterSpacing = 1.5.sp)
            }
        }
        Spacer(Modifier.height(35.dp))
        Text(eyebrow, color = VaultRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, color = VaultText, fontSize = 31.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = VaultMuted, fontSize = 14.sp, lineHeight = 21.sp)
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    error: String? = null,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = VaultMuted.copy(alpha = .72f)) },
        leadingIcon = { Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { leadingIcon() } },
        trailingIcon = if (password && onTogglePassword != null) {
            { IconButton(onClick = onTogglePassword) { Icon(if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = if (passwordVisible) "Hide password" else "Show password", tint = VaultMuted) } }
        } else null,
        visualTransformation = if (password && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        isError = error != null,
        supportingText = error?.let { message -> ({ Text(message) }) },
        shape = RoundedCornerShape(15.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VaultRed,
            unfocusedBorderColor = VaultSurfaceElevated,
            errorBorderColor = MaterialTheme.colorScheme.error,
            focusedLabelColor = VaultRed,
            unfocusedLabelColor = VaultMuted,
            focusedTextColor = VaultText,
            unfocusedTextColor = VaultText,
            cursorColor = VaultRed,
            focusedLeadingIconColor = VaultRed,
            unfocusedLeadingIconColor = VaultMuted,
        ),
    )
}

@Composable
private fun PrimaryAuthButton(label: String, loading: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.buttonColors(containerColor = VaultRed, disabledContainerColor = VaultRed.copy(alpha = .65f)),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(21.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun AuthMessage(message: String?, isError: Boolean) {
    if (message == null) return
    val background = if (isError) Color(0xFF3A1C22) else Color(0xFF18352B)
    val foreground = if (isError) Color(0xFFFFB9BD) else Color(0xFF9BE5BE)
    Surface(
        color = background,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
    ) {
        Text(message, color = foreground, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(13.dp))
    }
}

@Composable
private fun AuthFooter(prompt: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(prompt, color = VaultMuted, fontSize = 13.sp)
        androidx.compose.material3.TextButton(onClick = onClick) {
            Text(action, color = VaultText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun validateEmail(value: String): String? = when {
    value.isBlank() -> "Enter your email address."
    !android.util.Patterns.EMAIL_ADDRESS.matcher(value.trim()).matches() -> "Enter a valid email address."
    else -> null
}

private fun validatePassword(value: String): String? = when {
    value.length < 8 -> "Use at least 8 characters."
    value.toByteArray(Charsets.UTF_8).size > 72 -> "Password must be 72 bytes or fewer."
    else -> null
}

private fun validateUsername(value: String): String? = when {
    value.trim().length !in 3..30 -> "Username must be 3–30 characters."
    !value.trim().matches(Regex("^[a-zA-Z0-9_]+$")) -> "Use letters, numbers, or underscores only."
    else -> null
}
