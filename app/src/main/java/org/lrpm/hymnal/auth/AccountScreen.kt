package org.lrpm.hymnal.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
    onRegistrationSubmitted: () -> Unit
) {
    LaunchedEffect(authCallbackVersion) {
        if (authCallbackVersion > 0 && LrpmAccountService.isSignedIn()) onSignedIn()
    }
    var mode by remember { mutableStateOf("register") }
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().background(AuthNavy).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = AuthGold) }
        Text("WELCOME TO LRPM HYMNAL", color = AuthGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(if (mode == "register") "Create your account" else "Welcome back", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Your account keeps your worship profile and favourites with you.", color = Color(0xFFD7DFE9), fontSize = 13.sp)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("register" to "Register", "signin" to "Sign in").forEach { (key, label) ->
                if (mode == key) Button(onClick = { mode = key; message = null }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AuthGold, contentColor = AuthNavy)) { Text(label) }
                else OutlinedButton(onClick = { mode = key; message = null }, modifier = Modifier.weight(1f)) {
                    Text(label, color = AuthGold)
                }
            }
        }

        if (mode == "register") {
            OutlinedTextField(fullName, { fullName = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Full name") }, singleLine = true)
            OutlinedTextField(username, { username = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Username") }, singleLine = true)
            OutlinedTextField(phoneNumber, { phoneNumber = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Phone number (optional)") }, singleLine = true)
        }
        OutlinedTextField(email, { email = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Email address") }, singleLine = true)
        OutlinedTextField(password, { password = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        if (mode == "register") {
            OutlinedTextField(confirmPassword, { confirmPassword = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Confirm password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        }

        message?.let { Text(it, color = Color(0xFFFFDFA0), fontSize = 12.sp) }

        Button(
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    try {
                        if (mode == "register") {
                            if (password != confirmPassword) error("The passwords do not match.")
                            LrpmAccountService.register(fullName, username, phoneNumber, email, password)
                            onRegistrationSubmitted()
                            message = "Registration received. Please verify your email before signing in."
                        } else {
                            LrpmAccountService.signIn(email, password)
                            onSignedIn()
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
                else -> "Sign in"
            }, fontWeight = FontWeight.Bold)
        }

        if (mode == "signin") {
            TextButton(onClick = {
                scope.launch {
                    busy = true
                    message = null
                    try {
                        LrpmAccountService.sendPasswordReset(email)
                        message = "If the address is registered, a password reset email will arrive shortly."
                    } catch (e: Exception) {
                        message = e.message ?: "Could not send the reset email."
                    } finally {
                        busy = false
                    }
                }
            }, enabled = !busy) { Text("Forgot password?", color = AuthGold) }
        }

        OutlinedButton(
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    try {
                        LrpmAccountService.signInWithGoogle()
                        message = "Continue in the Google sign-in window. Return here after approval."
                    } catch (e: Exception) {
                        message = e.message ?: "Google sign-in is not available yet."
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)
        ) {
            Icon(Icons.Default.Person, contentDescription = null, tint = AuthGold)
            Spacer(Modifier.width(8.dp))
            Text("Continue with Google", color = Color.White)
        }

        Spacer(Modifier.weight(1f))
        TextButton(onClick = onGuest, modifier = Modifier.fillMaxWidth()) {
            Text("Continue as guest", color = AuthGold, fontWeight = FontWeight.SemiBold)
        }
        Text("You can browse without an account. Your guest profile stays on this phone until you register.", color = Color(0xFFD7DFE9), fontSize = 11.sp)
        Text("LIFE RESTORATION POWER MINISTRY", color = AuthGold, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
    }
}
