package com.example.ai

import android.util.Log
import com.example.dsp.DspMath
import com.example.dsp.DspSettingsState
import com.example.dsp.EngineStatus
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

private const val TAG = "DspAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

data class AiEqRecommendation(
  val presetName: String,
  val rationale: String,
  val preAmpDb: Float,
  val bandGainsDb: List<Float>,
  val limiterThresholdDb: Float,
  val bassBoostPercent: Int,
  val stereoWidthPercent: Int,
)

class DspAiService {

  private val eqSchema =
    Schema.obj(
      properties =
        mapOf(
          "presetName" to Schema.string(description = "Short 2-3 word preset name"),
          "rationale" to
            Schema.string(
              description =
                "Concise 2-sentence acoustic engineering explanation of the curve and headroom"
            ),
          "preAmpDb" to
            Schema.double(
              description = "Recommended master pre-amp gain in dB between -12.0 and 6.0"
            ),
          "bandGainsDb" to
            Schema.array(
              items = Schema.double(),
              description =
                "Exactly 15 gain values in dB (each between -15.0 and +15.0) for ISO bands: 25, 40, 63, 100, 160, 250, 400, 630, 1k, 1.6k, 2.5k, 4k, 6.3k, 10k, 16k Hz",
            ),
          "limiterThresholdDb" to
            Schema.double(description = "Recommended limiter ceiling in dB between -12.0 and -0.2"),
          "bassBoostPercent" to
            Schema.integer(description = "Recommended sub-bass enhancer percentage 0 to 100"),
          "stereoWidthPercent" to
            Schema.integer(description = "Recommended stereo stage width percentage 0 to 100"),
        )
    )

  private val eqSystemInstruction = content {
    text(
      "You are an expert acoustic & mastering DSP engineer for an Android 15-band graphic equalizer " +
        "(25, 40, 63, 100, 160, 250, 400, 630, 1000, 1600, 2500, 4000, 6300, 10000, 16000 Hz). " +
        "Always output exactly 15 bandGainsDb values within [-15.0, 15.0] and keep preAmpDb negative " +
        "when positive EQ boosts are applied to prevent digital clipping."
    )
  }

  private fun structuredConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = eqSchema
    maxOutputTokens = 4096
    thinkingConfig = thinkingConfig { thinkingLevel = level }
  }

  private fun chatConfig(level: ThinkingLevel) = generationConfig {
    maxOutputTokens = 2048
    thinkingConfig = thinkingConfig { thinkingLevel = level }
  }

  private val primaryStructuredModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL,
      generationConfig = structuredConfig(ThinkingLevel.LOW),
      systemInstruction = eqSystemInstruction,
    )
  }

  private val fallbackStructuredModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL,
      generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
      systemInstruction = eqSystemInstruction,
    )
  }

  private val primaryChatModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL,
      generationConfig = chatConfig(ThinkingLevel.LOW),
      systemInstruction =
        content {
          text(
            "You are PulseDSP's concise audio DSP engineer. Give practical, accurate advice on " +
              "15-band EQ curves, gain staging, multi-band compression, and limiting."
          )
        },
    )
  }

  private val fallbackChatModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL,
      generationConfig = chatConfig(ThinkingLevel.MINIMAL),
      systemInstruction =
        content {
          text(
            "You are PulseDSP's concise audio DSP engineer. Give practical, accurate advice on " +
              "15-band EQ curves, gain staging, multi-band compression, and limiting."
          )
        },
    )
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

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun generateEqPreset(
    userRequest: String,
    currentState: DspSettingsState,
    engineStatus: EngineStatus,
  ): AiEqRecommendation {
    val prompt =
      """
      Create an optimal 15-band equalizer and dynamics profile for this user request:
      "$userRequest"

      Device context:
      - Active audio output: ${engineStatus.outputDeviceLabel}
      - Sample rate: ${engineStatus.sampleRateHz} Hz
      - Current Pre-Amp: ${DspMath.formatDb(currentState.preAmpDb)} dB
      """
        .trimIndent()

    val jsonString =
      runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
      }

    if (jsonString.isBlank()) {
      throw IllegalStateException("Gemini returned an empty response.")
    }

    val obj = JSONObject(jsonString)
    val rawBands = obj.getJSONArray("bandGainsDb")
    val normalizedBands =
      List(15) { i ->
        val value = if (i < rawBands.length()) rawBands.getDouble(i).toFloat() else 0f
        (kotlin.math.round(value * 2f) / 2f).coerceIn(DspMath.MIN_EQ_GAIN_DB, DspMath.MAX_EQ_GAIN_DB)
      }

    return AiEqRecommendation(
      presetName = obj.getString("presetName").trim().take(24).ifBlank { "AI Custom" },
      rationale = obj.getString("rationale").trim(),
      preAmpDb =
        (kotlin.math.round(obj.getDouble("preAmpDb").toFloat() * 2f) / 2f).coerceIn(
          DspMath.MIN_PREAMP_DB,
          DspMath.MAX_PREAMP_DB,
        ),
      bandGainsDb = normalizedBands,
      limiterThresholdDb =
        (kotlin.math.round(obj.getDouble("limiterThresholdDb").toFloat() * 2f) / 2f).coerceIn(
          -18f,
          0f,
        ),
      bassBoostPercent = obj.optInt("bassBoostPercent", 0).coerceIn(0, 100),
      stereoWidthPercent = obj.optInt("stereoWidthPercent", 0).coerceIn(0, 100),
    )
  }

  suspend fun streamAcousticAnalysis(
    question: String,
    currentState: DspSettingsState,
    engineStatus: EngineStatus,
    onChunk: (String) -> Unit,
  ): String {
    val bandSummary =
      DspMath.ISO_15_BANDS.indices.joinToString(", ") { i ->
        "${DspMath.ISO_15_BANDS[i].label}Hz:${DspMath.formatDb(currentState.bandGainsDb.getOrElse(i) { 0f })}"
      }
    val prompt =
      """
      User question: $question

      Current PulseDSP telemetry:
      - Output device: ${engineStatus.outputDeviceLabel} (${engineStatus.sampleRateHz} Hz)
      - Pre-Amp: ${DspMath.formatDb(currentState.preAmpDb)} dB
      - 15-Band EQ (dB): [$bandSummary]
      - 3-Band MBC: ${if (currentState.mbcEnabled) "Enabled" else "Off"}
      - Limiter: ${if (currentState.limiter.enabled) "${DspMath.formatDb(currentState.limiter.thresholdDb)} dB ceiling" else "Off"}
      """
        .trimIndent()

    val fullText =
      runWithFallback(primaryChatModel, fallbackChatModel) { model ->
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulated.append(delta)
            onChunk(accumulated.toString())
          }
        }
        accumulated.toString()
      }

    if (fullText.isBlank()) {
      throw IllegalStateException("Gemini returned an empty analysis.")
    }
    return fullText
  }
}
