package com.zaod.receipt.go.util

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class ParsedVoiceItem(
    val name: String,
    val qty: Double,
    val unit: String,
    val price: Double?
)

data class ParsedVoiceReceipt(
    val items: List<ParsedVoiceItem>,
    val customerName: String?,
    val discount: Double?
)

object VoiceReceiptParser {

    private const val TAG = "VoiceReceiptParser"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Product or item name in the requested receipt language"),
                        "qty" to Schema.double(description = "Numeric quantity, default 1.0"),
                        "unit" to Schema.string(description = "Unit such as Pcs, KG, L, Doz, Pack, Box"),
                        "price" to Schema.double(
                            description = "Unit price if explicitly spoken by the user, otherwise null",
                            nullable = true
                        )
                    ),
                    optionalProperties = listOf("unit", "price")
                ),
                description = "List of receipt line items extracted from the spoken text"
            ),
            "customerName" to Schema.string(
                description = "Customer name if mentioned, otherwise null",
                nullable = true
            ),
            "discount" to Schema.double(
                description = "Discount amount if explicitly mentioned, otherwise null",
                nullable = true
            )
        ),
        optionalProperties = listOf("customerName", "discount")
    )

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    """
                    You are a fast, accurate POS receipt parser for Pakistani and South Asian retail shops.
                    Convert the shopkeeper's spoken transcript (which may be in Urdu, Roman Urdu, English, Hindi, Punjabi, or Pashto) into structured JSON items.
                    Rules:
                    - Translate/normalize item names into the target receipt language specified in the prompt (English or Urdu script).
                    - Convert spoken numbers/words ("ek"=1, "do"=2, "teen"=3, "adha"=0.5, "pao"=0.25, "dedh"=1.5, "dhai"=2.5, "dozen"=12 or unit "Doz" qty 1) accurately.
                    - Use standard short units: Pcs, KG, L, Doz, Pack, Box.
                    - Only populate "price" if the speaker explicitly mentioned a price for that item; otherwise leave "price" null.
                    - If "dozen" is spoken like "ek dozen anday", prefer qty=1, unit="Doz", name="Eggs" (or "انڈے" for Urdu).
                    - Never invent items or prices not present in the transcript.
                    """.trimIndent()
                )
            }
        )

    private val primaryModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary voice model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary voice model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun parseTranscript(
        transcript: String,
        targetReceiptLanguage: String // "EN" or "UR"
    ): ParsedVoiceReceipt {
        val safeText = transcript.trim().take(FeatureGate.VOICE_MAX_CHARS)
        require(safeText.isNotEmpty()) { "Transcript is empty" }

        val targetLangLabel = if (targetReceiptLanguage == "UR") "Urdu script (اردو)" else "English"
        val prompt = """
            Target receipt language: $targetLangLabel
            Spoken transcript: "$safeText"
        """.trimIndent()

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        val json = JSONObject(jsonString)
        val itemsArray = json.optJSONArray("items")
        val items = mutableListOf<ParsedVoiceItem>()
        if (itemsArray != null) {
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                val qty = obj.optDouble("qty", 1.0).let { if (it <= 0.0 || it.isNaN()) 1.0 else it }
                val unit = obj.optString("unit", "Pcs").ifBlank { "Pcs" }
                val price: Double? = if (obj.has("price") && !obj.isNull("price")) {
                    obj.optDouble("price", 0.0).takeIf { !it.isNaN() && it > 0.0 }
                } else null
                items.add(ParsedVoiceItem(name = name, qty = qty, unit = unit, price = price))
            }
        }

        val customerName = if (json.has("customerName") && !json.isNull("customerName")) {
            json.optString("customerName", "").trim().ifBlank { null }
        } else null

        val discount = if (json.has("discount") && !json.isNull("discount")) {
            json.optDouble("discount", 0.0).takeIf { !it.isNaN() && it > 0.0 }
        } else null

        return ParsedVoiceReceipt(
            items = items,
            customerName = customerName,
            discount = discount
        )
    }
}
