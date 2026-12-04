package com.example.data.remote.meta

import com.example.data.local.security.SecureTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Reads first-party Facebook Page performance metrics using the connected Page token.
 * Requires the user to grant Meta's read_insights permission during OAuth.
 */
class MetaInsightsClient(
    private val tokenStore: SecureTokenStore
) {
    companion object {
        private const val GRAPH_VERSION = "v20.0"
        private val METRICS = listOf(
            "page_impressions",
            "page_engaged_users",
            "page_post_engagements"
        )
    }

    suspend fun fetchLastSevenDays(pageId: String): JSONObject = withContext(Dispatchers.IO) {
        val token = tokenStore.getToken("meta_page_access_token_$pageId")
            ?: tokenStore.getToken("meta_page_access_token")
            ?: tokenStore.getToken("meta_connected_page_token")

        if (pageId.isBlank() || token.isNullOrBlank()) {
            return@withContext noData("Facebook Page is not connected with a usable Page token.")
        }

        val encodedMetrics = URLEncoder.encode(METRICS.joinToString(","), "UTF-8")
        val encodedToken = URLEncoder.encode(token, "UTF-8")
        val endpoint = "https://graph.facebook.com/$GRAPH_VERSION/$pageId/insights" +
            "?metric=$encodedMetrics&period=day&date_preset=last_7d&access_token=$encodedToken"

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 18_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "MyThikana-Agent/1.0")
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val root = JSONObject(responseText)
            if (code !in 200..299 || root.has("error")) {
                val error = root.optJSONObject("error")
                val codeValue = error?.optInt("code", code) ?: code
                val safeMessage = when (codeValue) {
                    10, 200 -> "Meta read_insights permission is missing. Reconnect Facebook and grant insights access."
                    190 -> "Facebook Page token expired. Reconnect the Page."
                    else -> "Meta insights are unavailable (API error $codeValue)."
                }
                return@withContext noData(safeMessage)
            }

            val metricsObject = JSONObject()
            val data = root.optJSONArray("data") ?: JSONArray()
            for (index in 0 until data.length()) {
                val metric = data.optJSONObject(index) ?: continue
                val name = metric.optString("name")
                if (name !in METRICS) continue
                val values = metric.optJSONArray("values") ?: JSONArray()
                var total = 0.0
                var hasNumericValue = false
                for (valueIndex in 0 until values.length()) {
                    val value = values.optJSONObject(valueIndex)?.opt("value")
                    val number = when (value) {
                        is Number -> value.toDouble()
                        is JSONObject -> {
                            val keys = value.keys()
                            var sum = 0.0
                            var found = false
                            while (keys.hasNext()) {
                                val item = value.opt(keys.next())
                                if (item is Number) { sum += item.toDouble(); found = true }
                            }
                            if (found) sum else null
                        }
                        else -> null
                    }
                    if (number != null) {
                        total += number
                        hasNumericValue = true
                    }
                }
                if (hasNumericValue) metricsObject.put(name, total)
            }

            if (metricsObject.length() == 0) {
                noData("Meta returned no usable Page insight values for the last seven days.")
            } else {
                JSONObject().apply {
                    put("status", "AVAILABLE")
                    put("source", "Meta Graph API")
                    put("period", "last_7d")
                    put("pageId", pageId)
                    put("fetchedAt", System.currentTimeMillis())
                    put("metrics", metricsObject)
                }
            }
        } catch (_: Exception) {
            noData("Could not retrieve live Meta insights. Check connection and permissions.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun noData(reason: String) = JSONObject().apply {
        put("status", "NO_DATA")
        put("source", "Meta Graph API")
        put("period", "last_7d")
        put("reason", reason)
        put("metrics", JSONObject())
    }
}
