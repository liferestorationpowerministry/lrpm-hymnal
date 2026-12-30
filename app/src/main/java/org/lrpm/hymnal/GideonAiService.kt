package org.lrpm.hymnal

import org.lrpm.hymnal.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object GideonAiService {
    suspend fun ask(message: String, hymnContext: String = "", language: String = "English"): String =
        withContext(Dispatchers.IO) {
            require(message.isNotBlank()) { "Enter a question for Gideon." }
            val connection = (URL(BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/lrpm-hymnal-ai").openConnection() as HttpURLConnection)
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 20_000
                connection.readTimeout = 60_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                connection.setRequestProperty("Authorization", "Bearer " + BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                val body = JSONObject()
                    .put("message", message.take(6000))
                    .put("hymnContext", hymnContext.take(24000))
                    .put("language", language)
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val result = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(result) }.getOrElse { JSONObject() }
                if (status !in 200..299) {
                    throw IllegalStateException(json.optString("error").ifBlank { "Gideon could not answer right now. Please try again." })
                }
                json.optString("reply").takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Gideon returned an empty answer. Please try again.")
            } finally {
                connection.disconnect()
            }
        }
}
