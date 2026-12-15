package com.shortsmaker.app.data.ai

import android.util.Base64
import com.shortsmaker.app.domain.model.ResearchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class GroundedJsonResponse(
    val jsonText: String,
    val citations: List<ResearchSource>
)

@Singleton
class GeminiInteractionsClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    companion object {
        private const val INTERACTIONS_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/interactions"
        private const val API_REVISION = "2026-05-20"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    suspend fun generateStructuredJson(
        apiKey: String,
        model: String,
        prompt: String,
        schema: JsonObject
    ): String = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("model", model)
            put("input", prompt)
            put("response_format", buildJsonObject {
                put("type", "text")
                put("mime_type", "application/json")
                put("schema", schema)
            })
        }

        val responseBody = executePost(apiKey, payload.toString())
        val root = json.parseToJsonElement(responseBody).jsonObject

        // Extract text from steps[].content[] where step.type == "model_output"
        val steps = root["steps"]?.jsonArray
            ?: throw IOException("Gemini 응답에 steps 필드가 없습니다.")

        for (stepElem in steps) {
            val step = stepElem.jsonObject
            if (step["type"]?.jsonPrimitive?.contentOrNull == "model_output") {
                val contentArray = step["content"]?.jsonArray ?: continue
                for (blockElem in contentArray) {
                    val block = blockElem.jsonObject
                    if (block["type"]?.jsonPrimitive?.contentOrNull == "text") {
                        val text = block["text"]?.jsonPrimitive?.contentOrNull
                        if (!text.isNullOrBlank()) {
                            return@withContext text.trim()
                        }
                    }
                }
            }
        }
        throw IOException("Gemini 응답에서 JSON 텍스트를 찾지 못했습니다.")
    }

    /**
     * Runs Gemini Interactions API with real-time Google Search grounding (`google_search` tool)
     * plus Structured JSON output, extracting both the JSON payload and URL citations.
     */
    suspend fun generateStructuredJsonWithSearch(
        apiKey: String,
        model: String,
        prompt: String,
        schema: JsonObject
    ): GroundedJsonResponse = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("model", model)
            put("input", prompt)
            put("tools", buildJsonArray {
                add(buildJsonObject { put("type", "google_search") })
            })
            put("response_format", buildJsonObject {
                put("type", "text")
                put("mime_type", "application/json")
                put("schema", schema)
            })
        }

        val responseBody = executePost(apiKey, payload.toString())
        val root = json.parseToJsonElement(responseBody).jsonObject
        val steps = root["steps"]?.jsonArray
            ?: throw IOException("Gemini 리써치 응답에 steps 필드가 없습니다.")

        var extractedText: String? = null
        val citations = linkedMapOf<String, ResearchSource>()

        for (stepElem in steps) {
            val step = stepElem.jsonObject
            if (step["type"]?.jsonPrimitive?.contentOrNull == "model_output") {
                val contentArray = step["content"]?.jsonArray ?: continue
                for (blockElem in contentArray) {
                    val block = blockElem.jsonObject
                    if (block["type"]?.jsonPrimitive?.contentOrNull == "text") {
                        val text = block["text"]?.jsonPrimitive?.contentOrNull
                        if (!text.isNullOrBlank()) {
                            extractedText = text.trim()
                        }
                        val annotations = block["annotations"]?.jsonArray ?: continue
                        for (annElem in annotations) {
                            val ann = annElem.jsonObject
                            if (ann["type"]?.jsonPrimitive?.contentOrNull == "url_citation") {
                                val url = ann["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                                val title = ann["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                                if (url.isNotEmpty() && url !in citations) {
                                    citations[url] = ResearchSource(
                                        title = title.ifBlank { url },
                                        url = url
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val finalJson = extractedText
            ?: throw IOException("Gemini 리써치 응답에서 JSON 텍스트를 찾지 못했습니다.")
        GroundedJsonResponse(
            jsonText = finalJson,
            citations = citations.values.toList()
        )
    }

    suspend fun generatePortraitImageBytes(
        apiKey: String,
        model: String,
        prompt: String
    ): ByteArray = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("model", model)
            put("input", prompt)
            put("response_format", buildJsonObject {
                put("type", "image")
                put("aspect_ratio", "9:16")
                put("image_size", "1K")
            })
        }

        val responseBody = executePost(apiKey, payload.toString())
        val root = json.parseToJsonElement(responseBody).jsonObject
        val steps = root["steps"]?.jsonArray
            ?: throw IOException("Gemini 이미지 응답에 steps 필드가 없습니다.")

        for (stepElem in steps) {
            val step = stepElem.jsonObject
            if (step["type"]?.jsonPrimitive?.contentOrNull == "model_output") {
                val contentArray = step["content"]?.jsonArray ?: continue
                for (blockElem in contentArray) {
                    val block = blockElem.jsonObject
                    if (block["type"]?.jsonPrimitive?.contentOrNull == "image") {
                        val base64Data = block["data"]?.jsonPrimitive?.contentOrNull
                        if (!base64Data.isNullOrBlank()) {
                            return@withContext Base64.decode(base64Data, Base64.DEFAULT)
                        }
                    }
                }
            }
        }
        throw IOException("Gemini 응답에서 생성된 이미지 데이터를 찾지 못했습니다.")
    }

    private fun executePost(apiKey: String, bodyJson: String): String {
        val request = Request.Builder()
            .url(INTERACTIONS_ENDPOINT)
            .header("x-goog-api-key", apiKey.trim())
            .header("Content-Type", "application/json")
            .header("Api-Revision", API_REVISION)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Gemini API 오류 (${response.code}): ${rawBody.take(300)}")
            }
            return rawBody
        }
    }
}
