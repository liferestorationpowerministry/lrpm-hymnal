package org.lrpm.hymnal.auth

import org.lrpm.hymnal.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * LRPM HYMNAL account service.
 *
 * Supabase Auth replaces Firebase for this app. The publishable key is safe for
 * mobile-client use; never place a Supabase secret/service-role key in the APK.
 */
object LrpmAccountService {
    private const val AUTH_REDIRECT = "lrpmhymnal://auth-callback"

    private val client by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        ) {
            install(Auth) {
                scheme = "lrpmhymnal"
                host = "auth-callback"
                // Session persistence and automatic token refresh use the SDK defaults.
            }
        }
    }

    suspend fun register(fullName: String, username: String, email: String, password: String) {
        require(fullName.isNotBlank()) { "Enter your full name." }
        require(username.matches(Regex("^[A-Za-z0-9_]{3,24}$"))) {
            "Username must be 3–24 characters and use letters, numbers or underscores."
        }
        require(email.contains("@")) { "Enter a valid email address." }
        require(password.length >= 8) { "Use a password with at least 8 characters." }

        client.auth.signUpWith(Email, redirectUrl = AUTH_REDIRECT) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject {
                put("full_name", fullName.trim())
                put("username", username.trim())
            }
        }
    }

    suspend fun signIn(email: String, password: String) {
        require(email.contains("@")) { "Enter your email address." }
        require(password.isNotEmpty()) { "Enter your password." }
        client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun sendPasswordReset(email: String) {
        require(email.contains("@")) { "Enter the email address on your account." }
        client.auth.resetPasswordForEmail(email.trim(), redirectUrl = AUTH_REDIRECT)
    }

    suspend fun signInWithGoogle() {
        client.auth.signInWith(Google, redirectUrl = AUTH_REDIRECT)
    }

    fun isSignedIn(): Boolean = client.auth.currentSessionOrNull() != null

    fun currentEmail(): String? = client.auth.currentUserOrNull()?.email

    suspend fun signOut() {
        client.auth.signOut()
    }

    fun handleDeepLink(intent: android.content.Intent) {
        client.handleDeeplinks(intent)
    }
}
