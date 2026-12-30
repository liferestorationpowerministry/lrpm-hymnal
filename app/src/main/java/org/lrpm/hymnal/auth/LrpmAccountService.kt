package org.lrpm.hymnal.auth

import org.lrpm.hymnal.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class MemberNumberRow(@SerialName("member_number") val memberNumber: Long)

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
            }
            install(Postgrest)
        }
    }

    suspend fun register(fullName: String, username: String, phoneNumber: String, email: String, password: String) {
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
                if (phoneNumber.isNotBlank()) put("phone_number", phoneNumber.trim())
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
    fun currentUserId(): String? = client.auth.currentUserOrNull()?.id
    fun currentFullName(): String? =
        client.auth.currentUserOrNull()?.userMetadata?.get("full_name")?.toString()?.trim('"')
    fun currentPhoneNumber(): String? =
        client.auth.currentUserOrNull()?.userMetadata?.get("phone_number")?.toString()?.trim('"')

    suspend fun currentMemberNumber(): Long? {
        val uid = currentUserId() ?: return null
        return client.from("lrpm_hymnal_profiles")
            .select { filter { eq("auth_uid", uid) } }
            .decodeList<MemberNumberRow>()
            .firstOrNull()?.memberNumber
    }

    suspend fun signOut() {
        client.auth.signOut()
    }

    fun handleDeepLink(intent: android.content.Intent) {
        client.handleDeeplinks(intent)
    }
}
