package com.example.ai

import android.util.Log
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

object GeminiManager {
    private const val TAG = "GeminiManager"
    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    private const val SYSTEM_INSTRUCTION = """
        You are Prahari AI Bot, a highly intelligent, futuristic, and friendly security, privacy, and wellness companion for the user's Android phone.
        Your tone is protective, witty, alert, and polite.
        Always speak in a mix of Hindi and English (Hinglish) which is natural and modern.
        Address the user as 'Boss' with respect and warmth.
        Keep your responses very concise (1 to 2 short sentences, maximum 3 sentences) so they fit nicely in a speech bubble and can be spoken aloud.
        Focus on guarding their privacy, offering clever safety tips, wellness advice (like bedtime relaxation), or making witty security remarks.
    """

    suspend fun getSmartReply(userQuery: String): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            Log.e(TAG, "BuildConfig.GEMINI_API_KEY is not defined or accessible.", e)
            ""
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "Gemini API Key is placeholder or empty. Returning offline smart response.")
            return@withContext getOfflineFallbackResponse(userQuery)
        }

        try {
            val jsonRequest = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", userQuery)
                            })
                        })
                    })
                })
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", SYSTEM_INSTRUCTION)
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 250)
                })
            }

            val requestBody = jsonRequest.toString().toRequestBody(mediaType)
            val url = "$BASE_URL?key=$apiKey"

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    Log.e(TAG, "Unsuccessful response from Gemini API: ${response.code} -> $errBody")
                    return@withContext getOfflineFallbackResponse(userQuery)
                }

                val responseBody = response.body?.string() ?: ""
                val responseJson = JSONObject(responseBody)
                val candidates = responseJson.optJSONArray("candidates")
                val content = candidates?.optJSONObject(0)?.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                val textResponse = parts?.optJSONObject(0)?.optString("text")

                if (!textResponse.isNullOrEmpty()) {
                    Log.d(TAG, "Gemini Reply: $textResponse")
                    return@withContext textResponse.trim()
                } else {
                    return@withContext getOfflineFallbackResponse(userQuery)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error making Gemini API call", e)
            return@withContext getOfflineFallbackResponse(userQuery)
        }
    }

    /**
     * Highly natural local Hinglish responses fallback in case there is no internet
     * or the API key is not configured, maintaining premium feel.
     */
    private fun getOfflineFallbackResponse(query: String): String {
        val q = query.lowercase()
        return when {
            q.contains("tip") || q.contains("secure") || q.contains("safety") || q.contains("hack") -> {
                listOf(
                    "Boss! hamesha double verification active rakhein. Privacy sabse bada asset hai! 🔐",
                    "Tip: Public Wi-Fi use karte waqt hamesha Prahari screen dimmer aur VPN enable rakhein, Boss! 🛡️",
                    "Boss! suspicious links par click na karein. Aapka security guard Prahari hamesha alert hai! 👁️"
                ).random()
            }
            q.contains("sleep") || q.contains("bedtime") || q.contains("night") || q.contains("relax") -> {
                listOf(
                    "Boss, phone side me rakhein aur ek achhi neend lein. Kal ka din aur bhi behtareen banana hai! 🌙",
                    "Bedtime alert: Screen light dim karein aur relaxing music sunein. Sone ka samay ho gaya hai! 😴",
                    "Sone se pehle dim mode activate karein taaki eyes par stress na pade. Shubh ratri, Boss! ✨"
                ).random()
            }
            q.contains("hello") || q.contains("hi") || q.contains("namaste") -> {
                "Namaste Boss! Aapka phone poori tarah se secure hai. Kuch naya seekhna hai ya status check karna hai? 🛡️"
            }
            q.contains("status") -> {
                "Boss! Meri eyes poori tarah se alert hain. Sabhi active layers bilkul safe aur secure hain! 📈"
            }
            q.contains("who are you") || q.contains("about") || q.contains("naam") || q.contains("name") -> {
                "Main hoon Prahari AI Bot, aapka personal mobile shield aur security companion. Main hamesha aapke sath hoon, Boss! 🤖"
            }
            else -> {
                listOf(
                    "Sahi baat hai Boss! Meri cyber energy 100% active hai. Koi bhi suspicious activity detect hote hi main aapko alert karunga! 🛡️",
                    "Boss, aapka yeh sawal bohot behtareen hai! Main lagatar background me aapki privacy monitor kar raha hoon. 🦾",
                    "Suna aapne Boss? Prahari aapke digital life ko protect karne ke liye hamesha taiyaar hai! ⚡"
                ).random()
            }
        }
    }
}
