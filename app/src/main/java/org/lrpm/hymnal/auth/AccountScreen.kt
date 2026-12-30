package org.lrpm.hymnal.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
fun AccountScreen(authCallbackVersion: Int, onBack: () -> Unit, onSignedIn: () -> Unit) {
    LaunchedEffect(authCallbackVersion) {
        if (authCallbackVersion > 0 && LrpmAccountService.isSignedIn()) onSignedIn()
    }
    var mode by remember { mutableStateOf("signin") }
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().background(AuthIvory).padding(horizontal = 22.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = AuthNavy) }
        Text("Your LRPM HYMNAL account", color = AuthNavy, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(
            "Keep your favourites and personal playlists with your account. You can always continue browsing as a guest.",
            color = Color(0xFF718096), fontSize = 13.sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("signin" to "Sign in", "register" to "Create account").forEach { (key, label) ->
                if (mode == key) {
                    Button(onClick = { mode = key; message = null }, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AuthNavy, contentColor = AuthIvory)) { Text(label) }
                } else {
                    OutlinedButton(onClick = { mode = key; message = null }, modifier = Modifier.weight(1f)) { Text(label, color = AuthNavy) }
                }
            }
        }

        if (mode == "register") {
            OutlinedTextField(fullName, { fullName = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Full name") }, singleLine = true)
            OutlinedTextField(username, { username = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Username") }, singleLine = true)
        }
        OutlinedTextField(email, { email = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Email address") }, singleLine = true)
        OutlinedTextField(password, { password = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        if (mode == "register") {
            OutlinedTextField(confirmPassword, { confirmPassword = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Confirm password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        }

        message?.let { Text(it, color = AuthNavy, fontSize = 12.sp) }

        Button(
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    try {
                        if (mode == "register") {
                            if (password != confirmPassword) {
                                error("The passwords do not match.")
                            }
                            LrpmAccountService.register(fullName, username, email, password)
                            message = "Your account request is received. Check your email and verify it before signing in."
                        } else {
                            LrpmAccountService.signIn(email, password)
                            message = "You are signed in."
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
            Text(
                when {
                    busy -> "Please wait…"
                    mode == "register" -> "Create account"
                    else -> "Sign in"
                },
                fontWeight = FontWeight.Bold
            )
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
            }, enabled = !busy) {
                Text("Forgot password?", color = AuthNavy)
            }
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
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(15.dp)
        ) {
            Icon(Icons.Default.Person, contentDescription = null)
            Spacer(Modifier.height(1.dp))
            Text("Continue with Google")
        }
        Spacer(Modifier.weight(1f))
        Text("You can use the hymnal without registering. An account is optional.", color = Color(0xFF718096), fontSize = 11.sp)
        Text("LIFE RESTORATION POWER MINISTRY", color = AuthNavy, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
    }
}
