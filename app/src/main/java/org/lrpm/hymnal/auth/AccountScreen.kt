package org.lrpm.hymnal.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val AuthNavy = Color(0xFF08172C)
private val AuthGold = Color(0xFFD8B56D)
private val AuthIvory = Color(0xFFFFFCF5)

@Composable
fun AccountScreen(
    authCallbackVersion: Int,
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    onGuest: () -> Unit,
    onRegistrationSubmitted: () -> Unit,
    isPasswordRecovery: Boolean,
    onPasswordResetCompleted: () -> Unit
) {
    LaunchedEffect(authCallbackVersion, isPasswordRecovery) {
        if (authCallbackVersion > 0 && !isPasswordRecovery && LrpmAccountService.isSignedIn()) onSignedIn()
    }
    var mode by remember { mutableStateOf(if (isPasswordRecovery) "reset" else "register") }
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var registrationPending by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val termsPrefs = remember { context.getSharedPreferences("lrpm_hymnal_legal", android.content.Context.MODE_PRIVATE) }
    var termsAccepted by remember { mutableStateOf(termsPrefs.getBoolean("terms_accepted_v1", false)) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(isPasswordRecovery) {
        if (isPasswordRecovery) {
            mode = "reset"
            message = "Choose a new password for your account."
        }
    }

    Column(
        Modifier.fillMaxSize().background(AuthNavy).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = AuthGold) }
        Text("WELCOME TO LRPM HYMNAL", color = AuthGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(when (mode) {
            "register" -> "Create your account"
            "reset" -> "Set a new password"
            else -> "Welcome back"
        }, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text(
            if (mode == "reset") "Choose a strong new password for your LRPM HYMNAL account."
            else "Your account keeps your worship profile and favourites with you.",
            color = Color(0xFFD7DFE9), fontSize = 13.sp
        )

        if (mode != "reset") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("register" to "Register", "signin" to "Sign in").forEach { (key, label) ->
                    if (mode == key) Button(onClick = { mode = key; message = null }, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AuthGold, contentColor = AuthNavy)) { Text(label) }
                    else OutlinedButton(onClick = { mode = key; message = null }, modifier = Modifier.weight(1f)) {
                        Text(label, color = AuthGold)
                    }
                }
            }
        }

        if (mode == "register") {
            OutlinedTextField(fullName, { fullName = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Full name") }, singleLine = true)
            OutlinedTextField(username, { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24) }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Username (3–24 letters, numbers or _)") }, singleLine = true)
        }
        if (mode != "reset") {
            OutlinedTextField(email, { email = it.trim().lowercase() }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Email address") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        }
        OutlinedTextField(password, { password = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text(if (mode == "reset") "New password" else "Password") }, singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { IconButton(onClick = { showPassword = !showPassword }) { Icon(if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Toggle password visibility") } })
        if (mode == "register" || mode == "reset") {
            OutlinedTextField(confirmPassword, { confirmPassword = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text(if (mode == "reset") "Confirm new password" else "Confirm password") }, singleLine = true,
                visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) { Icon(if (showConfirmPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Toggle confirmation visibility") } })
        }

        message?.let { Text(it, color = Color(0xFFFFDFA0), fontSize = 12.sp) }

        Button(
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    try {
                        when (mode) {
                            "register" -> {
                                if (fullName.trim().length < 2) error("Enter your full name.")
                                if (!username.matches(Regex("^[a-z0-9_]{3,24}$"))) error("Username must be 3–24 characters using letters, numbers or underscores.")
                                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) error("Enter a valid email address.")
                                if (password.length < 8) error("Use a password with at least 8 characters.")
                                if (password != confirmPassword) error("The passwords do not match.")
                                LrpmAccountService.register(fullName.trim(), username.trim().lowercase(), email.trim().lowercase(), password)
                                if (LrpmAccountService.isSignedIn()) {
                                    onSignedIn()
                                } else {
                                    onRegistrationSubmitted()
                                    registrationPending = true
                                    message = "Your account has been created. Open the verification email sent to $email, then return here to sign in."
                                }
                            }
                            "reset" -> {
                                if (password.length < 8) error("Use a password with at least 8 characters.")
                                if (password != confirmPassword) error("The passwords do not match.")
                                LrpmAccountService.updatePassword(password)
                                password = ""
                                confirmPassword = ""
                                message = "Your password has been updated."
                                onPasswordResetCompleted()
                            }
                            else -> {
                                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) error("Enter a valid email address.")
                                if (password.isBlank()) error("Enter your password.")
                                LrpmAccountService.signIn(email.trim().lowercase(), password)
                                onSignedIn()
                            }
                        }
                    } catch (e: Exception) {
                        message = e.message ?: "We could not complete that request. Please try again."
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AuthGold, contentColor = AuthNavy)
        ) {
            Text(when {
                busy -> "Please wait…"
                mode == "register" -> "Create account"
                mode == "reset" -> "Save new password"
                else -> "Sign in"
            }, fontWeight = FontWeight.Bold)
        }

        if (mode != "reset") {
            OutlinedButton(onClick = {
                scope.launch {
                    busy = true
                    message = null
                    try { LrpmAccountService.signInWithGoogle() }
                    catch (e: Exception) { message = e.message ?: "Google sign-in could not start." }
                    finally { busy = false }
                }
            }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Filled.Login, null); Spacer(Modifier.width(8.dp)); Text("Continue with Google")
            }
        }

        if (mode == "register" && registrationPending) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        busy = true
                        message = null
                        try {
                            LrpmAccountService.resendSignupConfirmation(email)
                            message = "A new verification email has been requested. Check your inbox and spam folder."
                        } catch (e: Exception) {
                            message = e.message ?: "We could not resend the verification email. Please try again later."
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && email.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "Please wait…" else "Resend verification email", color = AuthGold) }
        }

        if (mode == "signin") {
            TextButton(onClick = {
                scope.launch {
                    busy = true
                    message = null
                    try {
                        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) error("Enter a valid email address first.")
                        LrpmAccountService.sendPasswordReset(email.trim().lowercase())
                        message = "If the address is registered, a password reset email will arrive shortly."
                    } catch (e: Exception) {
                        message = e.message ?: "Could not send the reset email."
                    } finally {
                        busy = false
                    }
                }
            }, enabled = !busy) { Text("Forgot password?", color = AuthGold) }
        }

        if (mode != "reset") {
            Text("Google sign-in requires the ministry's Google provider to be enabled in Supabase Auth.", color = Color(0xFFD7DFE9), fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onGuest, modifier = Modifier.fillMaxWidth()) {
                Text("Continue as guest", color = AuthGold, fontWeight = FontWeight.SemiBold)
            }
            Text("You can browse without an account. Your guest profile stays on this phone until you register.", color = Color(0xFFD7DFE9), fontSize = 11.sp)
        }
        Text("LIFE RESTORATION POWER MINISTRY", color = AuthGold, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
    }
    if (!termsAccepted) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Welcome to LRPM HYMNAL") },
            text = { Text("By continuing, you agree to use LRPM HYMNAL respectfully and lawfully. Hymn texts and ministry materials must not be redistributed in ways that violate their rights. Your account details are used to provide sign-in, profile and worship features. Local notes and guest information remain on this device unless you choose a connected account feature. You can stop using the app at any time.") },
            confirmButton = {
                Button(onClick = { termsPrefs.edit().putBoolean("terms_accepted_v1", true).apply(); termsAccepted = true }, colors = ButtonDefaults.buttonColors(containerColor = AuthGold, contentColor = AuthNavy)) {
                    Text("I agree and continue", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
