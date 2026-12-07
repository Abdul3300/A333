package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

data class VisualSearchQuery(
    val detectedItem: String,
    val categorySlug: String,
    val keywords: List<String>,
    val color: String,
    val summary: String
)

object VisualSearchService {
    private const val TAG = "VisualSearchService"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

    private val visualSearchSchema = Schema.obj(
        mapOf(
            "detectedItem" to Schema.string("Short product name visible in the image"),
            "categorySlug" to Schema.enumeration(
                listOf(
                    "electronics",
                    "mobile_products",
                    "grocery",
                    "dairy",
                    "fruits_vegetables",
                    "fashion",
                    "home_kitchen",
                    "beauty_personal_care",
                    "other_categories"
                ),
                "Best matching ZENVIOCO marketplace category slug"
            ),
            "keywords" to Schema.array(
                Schema.string("Search keyword or synonym for matching marketplace catalog products")
            ),
            "color" to Schema.string("Primary color or material"),
            "summary" to Schema.string("One short sentence describing what was identified for shopping")
        )
    )

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = visualSearchSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = visualSearchSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun analyzeProductImage(bitmap: Bitmap): Result<VisualSearchQuery> = withContext(Dispatchers.IO) {
        val scaled = scaleDownBitmap(bitmap, maxSide = 1024)
        val prompt = content {
            image(scaled)
            text(
                "Identify the primary retail product in this photo for an e-commerce visual search engine. " +
                    "Return structured JSON with detectedItem, best matching categorySlug, " +
                    "4-6 helpful shopping keywords (including product type, subtype, brand if visible, and use-case), " +
                    "color, and a brief 1-sentence shopping summary."
            )
        }

        val rawJson = try {
            withTimeout(25_000L) {
                collectStreamText(primaryModel.generateContentStream(prompt))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (primaryErr: Exception) {
            Log.w(TAG, "Primary visual search model failed; attempting fallback", primaryErr)
            try {
                withTimeout(35_000L) {
                    collectStreamText(fallbackModel.generateContentStream(prompt))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (fallbackErr: Exception) {
                Log.e(TAG, "Both primary and fallback visual search models failed", fallbackErr)
                return@withContext Result.failure(
                    IllegalStateException(
                        "AI Visual Search could not analyze this photo right now (${fallbackErr.localizedMessage ?: "network error"})."
                    )
                )
            }
        }

        if (rawJson.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("AI Visual Search returned an empty response. Please try a clearer product photo.")
            )
        }

        try {
            val parsed = parseVisualSearchJson(rawJson)
            Result.success(parsed)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse AI Visual Search JSON: $rawJson", e)
            Result.failure(IllegalStateException("Could not interpret visual search result. Please try again."))
        }
    }

    private suspend fun collectStreamText(stream: kotlinx.coroutines.flow.Flow<com.google.firebase.ai.type.GenerateContentResponse>): String {
        val builder = StringBuilder()
        stream.collect { chunk ->
            chunk.text?.let { builder.append(it) }
        }
        return builder.toString().trim()
    }

    private fun parseVisualSearchJson(raw: String): VisualSearchQuery {
        val clean = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val obj = JSONObject(clean)
        val detectedItem = obj.optString("detectedItem", "").trim().ifBlank { "Product" }
        val categorySlug = obj.optString("categorySlug", "other_categories").trim().ifBlank { "other_categories" }
        val color = obj.optString("color", "").trim()
        val summary = obj.optString("summary", "Matched visually similar products on ZENVIOCO.").trim()
        val keywordsJson = obj.optJSONArray("keywords")
        val keywords = buildList {
            if (keywordsJson != null) {
                for (i in 0 until keywordsJson.length()) {
                    val kw = keywordsJson.optString(i, "").trim()
                    if (kw.isNotBlank()) add(kw)
                }
            }
            if (isEmpty()) add(detectedItem)
        }
        return VisualSearchQuery(
            detectedItem = detectedItem,
            categorySlug = categorySlug,
            keywords = keywords,
            color = color,
            summary = summary
        )
    }

    private fun scaleDownBitmap(source: Bitmap, maxSide: Int): Bitmap {
        val maxDim = max(source.width, source.height)
        if (maxDim <= maxSide) return source
        val scale = maxSide.toFloat() / maxDim.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
