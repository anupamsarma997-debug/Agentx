package com.example.data.remote.agents

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AgentOrchestratorClient(
    private val baseUrl: String = BuildConfig.AGENT_BACKEND_URL,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://", ignoreCase = true)

    suspend fun runTeam(
        firebaseIdToken: String,
        geminiApiKey: String,
        language: String,
        locationFocus: String,
        previousCampaigns: List<JSONObject>,
        performanceMetrics: JSONObject,
        socialAccountStatus: String
    ): JSONObject = withContext(Dispatchers.IO) {
        if (!isConfigured) throw AgentBackendException("Secure agent backend URL is not configured.")
        if (firebaseIdToken.isBlank()) throw AgentBackendException("Please sign in before starting the agent team.")

        val payload = JSONObject().apply {
            put("language", language)
            put("locationFocus", locationFocus)
            put("previousCampaigns", JSONArray().apply {
                previousCampaigns.take(8).forEach { put(it) }
            })
            put("performanceMetrics", performanceMetrics)
            put("socialAccountStatus", socialAccountStatus)
        }
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/api/agents/run")
            .header("Authorization", "Bearer $firebaseIdToken")
            .header("X-Gemini-Api-Key", geminiApiKey)
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            val json = try { JSONObject(responseText) } catch (_: Exception) {
                JSONObject().put("error", "Agent backend returned an unreadable response.")
            }
            if (!response.isSuccessful && response.code != 207) {
                throw AgentBackendException(
                    json.optString("error").ifBlank { "Agent backend failed (HTTP ${response.code})." },
                    response.code
                )
            }
            json
        }
    }

    suspend fun healthCheck(): JSONObject = withContext(Dispatchers.IO) {
        if (!isConfigured) throw AgentBackendException("Agent backend URL is not configured.")
        val request = Request.Builder().url("${baseUrl.trimEnd('/')}/api/health").get().build()
        httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw AgentBackendException("Agent backend health check failed.")
            JSONObject(text)
        }
    }
}

class AgentBackendException(
    message: String,
    val httpCode: Int = -1
) : Exception(message)
