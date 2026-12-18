package com.example.ui

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiEqRecommendation
import com.example.ai.DspAiService
import com.example.dsp.DspEngineHolder
import com.example.dsp.DspForegroundService
import com.example.dsp.DspMath
import com.example.dsp.DspSettingsState
import com.example.dsp.EngineStatus
import com.example.dsp.EqPreset
import com.example.dsp.LimiterConfig
import com.example.dsp.MbcBandConfig
import com.example.dsp.TestSignalMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "DspViewModel"

enum class DspTab {
  EQ_RACK,
  DYNAMICS,
  ANALYZER,
  AI_TUNE,
}

sealed interface AiPresetUiState {
  data object Idle : AiPresetUiState
  data object Loading : AiPresetUiState
  data class Success(val recommendation: AiEqRecommendation) : AiPresetUiState
  data class Error(val message: String) : AiPresetUiState
}

sealed interface AiAnalysisUiState {
  data object Idle : AiAnalysisUiState
  data object Loading : AiAnalysisUiState
  data class Streaming(val text: String) : AiAnalysisUiState
  data class Success(val text: String) : AiAnalysisUiState
  data class Error(val message: String) : AiAnalysisUiState
}

data class DspUiState(
  val settings: DspSettingsState = DspSettingsState(),
  val engineStatus: EngineStatus = EngineStatus(),
  val spectrumBars: List<Float> = List(30) { 0f },
  val waveform: FloatArray = FloatArray(64),
  val peakDb: Float = -60f,
  val testSignalMode: TestSignalMode = TestSignalMode.OFF,
  val hasAudioCapturePermission: Boolean = false,
)

class DspViewModel(application: Application) : AndroidViewModel(application) {

  private val holder = DspEngineHolder.getInstance(application)
  private val aiService = DspAiService()

  private val _aiPresetState = MutableStateFlow<AiPresetUiState>(AiPresetUiState.Idle)
  val aiPresetState: StateFlow<AiPresetUiState> = _aiPresetState.asStateFlow()

  private val _aiAnalysisState = MutableStateFlow<AiAnalysisUiState>(AiAnalysisUiState.Idle)
  val aiAnalysisState: StateFlow<AiAnalysisUiState> = _aiAnalysisState.asStateFlow()

  init {
    holder.ensureStarted()
  }

  private val telemetryFlow =
    combine(
      holder.globalEngine.spectrumBars,
      holder.globalEngine.waveform,
      holder.globalEngine.peakDb,
      holder.referencePlayer.mode,
      holder.referencePlayer.spectrumBars,
      holder.referencePlayer.waveform,
      holder.referencePlayer.peakDb,
    ) { values ->
      @Suppress("UNCHECKED_CAST")
      val globalSpec = values[0] as List<Float>
      val globalWave = values[1] as FloatArray
      val globalPeak = values[2] as Float
      val refMode = values[3] as TestSignalMode
      @Suppress("UNCHECKED_CAST")
      val refSpec = values[4] as List<Float>
      val refWave = values[5] as FloatArray
      val refPeak = values[6] as Float

      if (refMode != TestSignalMode.OFF) {
        QuadTelemetry(refSpec, refWave, refPeak, refMode)
      } else {
        QuadTelemetry(globalSpec, globalWave, globalPeak, refMode)
      }
    }

  val uiState: StateFlow<DspUiState> =
    combine(
        holder.settingsState,
        holder.globalEngine.engineStatus,
        telemetryFlow,
      ) { settings, status, telemetry ->
        DspUiState(
          settings = settings,
          engineStatus = status,
          spectrumBars = telemetry.spectrum,
          waveform = telemetry.waveform,
          peakDb = telemetry.peakDb,
          testSignalMode = telemetry.mode,
          hasAudioCapturePermission = holder.globalEngine.hasAudioCapturePermission(),
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue =
          DspUiState(
            hasAudioCapturePermission = holder.globalEngine.hasAudioCapturePermission()
          ),
      )

  private data class QuadTelemetry(
    val spectrum: List<Float>,
    val waveform: FloatArray,
    val peakDb: Float,
    val mode: TestSignalMode,
  )

  fun generateAiEqPreset(userRequest: String) {
    val trimmed = userRequest.trim()
    if (trimmed.isBlank()) return
    viewModelScope.launch {
      _aiPresetState.value = AiPresetUiState.Loading
      try {
        val recommendation =
          aiService.generateEqPreset(
            userRequest = trimmed,
            currentState = holder.latestState,
            engineStatus = holder.globalEngine.engineStatus.value,
          )
        _aiPresetState.value = AiPresetUiState.Success(recommendation)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI EQ generation timed out", e)
        _aiPresetState.value =
          AiPresetUiState.Error("Request timed out. Please check your connection and try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI EQ generation failed", e)
        _aiPresetState.value =
          AiPresetUiState.Error(e.localizedMessage ?: "Failed to generate AI EQ profile.")
      }
    }
  }

  fun analyzeCurrentEq(question: String) {
    val query =
      question.trim().ifBlank {
        "Analyze my current 15-band EQ curve, headroom, and limiter settings for balance and clipping risk."
      }
    viewModelScope.launch {
      _aiAnalysisState.value = AiAnalysisUiState.Loading
      try {
        val fullText =
          aiService.streamAcousticAnalysis(
            question = query,
            currentState = holder.latestState,
            engineStatus = holder.globalEngine.engineStatus.value,
            onChunk = { streamed -> _aiAnalysisState.value = AiAnalysisUiState.Streaming(streamed) },
          )
        _aiAnalysisState.value = AiAnalysisUiState.Success(fullText)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI acoustic analysis timed out", e)
        _aiAnalysisState.value =
          AiAnalysisUiState.Error("Analysis timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI acoustic analysis failed", e)
        _aiAnalysisState.value =
          AiAnalysisUiState.Error(e.localizedMessage ?: "Failed to analyze current DSP settings.")
      }
    }
  }

  fun applyAiRecommendation(rec: AiEqRecommendation, saveAsPreset: Boolean) {
    val newId = if (saveAsPreset) "ai_${System.currentTimeMillis()}" else "custom"
    holder.updateSettings { state ->
      val updatedPresets =
        if (saveAsPreset) {
          state.customPresets +
            EqPreset(
              id = newId,
              name = rec.presetName,
              isBuiltIn = false,
              preAmpDb = rec.preAmpDb,
              bandGainsDb = rec.bandGainsDb,
            )
        } else {
          state.customPresets
        }
      state.copy(
        masterEnabled = true,
        preAmpDb = rec.preAmpDb,
        bandGainsDb = rec.bandGainsDb,
        activePresetId = newId,
        limiter = state.limiter.copy(enabled = true, thresholdDb = rec.limiterThresholdDb),
        bassBoostStrength = (rec.bassBoostPercent * 10).coerceIn(0, 1000),
        stereoWidthStrength = (rec.stereoWidthPercent * 10).coerceIn(0, 1000),
        customPresets = updatedPresets,
      )
    }
  }

  fun toggleMasterEnabled() {
    holder.toggleMasterEnabled()
  }

  fun setPreAmpDb(db: Float) {
    val clamped = db.coerceIn(DspMath.MIN_PREAMP_DB, DspMath.MAX_PREAMP_DB)
    holder.updateSettings { it.copy(preAmpDb = clamped, activePresetId = "custom") }
  }

  fun setBandGain(index: Int, db: Float) {
    if (index !in 0 until 15) return
    val clamped = db.coerceIn(DspMath.MIN_EQ_GAIN_DB, DspMath.MAX_EQ_GAIN_DB)
    holder.updateSettings { state ->
      val updated = state.bandGainsDb.toMutableList()
      updated[index] = clamped
      state.copy(bandGainsDb = updated, activePresetId = "custom")
    }
  }

  fun applyPreset(preset: EqPreset) {
    holder.updateSettings { state ->
      state.copy(
        preAmpDb = preset.preAmpDb,
        bandGainsDb = preset.bandGainsDb,
        activePresetId = preset.id,
      )
    }
  }

  fun resetFlat() {
    holder.updateSettings { state ->
      state.copy(
        preAmpDb = 0f,
        bandGainsDb = List(15) { 0f },
        activePresetId = "flat",
      )
    }
  }

  fun saveCustomPreset(rawName: String) {
    val trimmed = rawName.trim()
    if (trimmed.isBlank()) return
    val id = "custom_${System.currentTimeMillis()}"
    holder.updateSettings { state ->
      val newPreset =
        EqPreset(
          id = id,
          name = trimmed.take(24),
          isBuiltIn = false,
          preAmpDb = state.preAmpDb,
          bandGainsDb = state.bandGainsDb,
        )
      state.copy(
        customPresets = state.customPresets + newPreset,
        activePresetId = id,
      )
    }
  }

  fun deleteCustomPreset(id: String) {
    holder.updateSettings { state ->
      val filtered = state.customPresets.filterNot { it.id == id }
      val nextActive = if (state.activePresetId == id) "custom" else state.activePresetId
      state.copy(customPresets = filtered, activePresetId = nextActive)
    }
  }

  fun setMbcEnabled(enabled: Boolean) {
    holder.updateSettings { it.copy(mbcEnabled = enabled) }
  }

  fun updateMbcBand(bandId: Int, transform: (MbcBandConfig) -> MbcBandConfig) {
    holder.updateSettings { state ->
      val nextBands =
        state.mbcBands.map { band -> if (band.id == bandId) transform(band) else band }
      state.copy(mbcBands = nextBands)
    }
  }

  fun updateLimiter(transform: (LimiterConfig) -> LimiterConfig) {
    holder.updateSettings { state -> state.copy(limiter = transform(state.limiter)) }
  }

  fun setBassBoost(strength: Int) {
    holder.updateSettings { it.copy(bassBoostStrength = strength.coerceIn(0, 1000)) }
  }

  fun setStereoWidth(strength: Int) {
    holder.updateSettings { it.copy(stereoWidthStrength = strength.coerceIn(0, 1000)) }
  }

  fun setKeepBackgroundService(enabled: Boolean) {
    holder.updateSettings { it.copy(keepBackgroundService = enabled) }
    val ctx = getApplication<Application>()
    if (enabled) {
      runCatching { DspForegroundService.start(ctx) }
    } else {
      runCatching {
        ctx.stopService(Intent(ctx, DspForegroundService::class.java))
      }
    }
  }

  fun setTestSignalMode(mode: TestSignalMode) {
    holder.referencePlayer.setMode(mode)
  }

  fun onAudioCapturePermissionResult(granted: Boolean) {
    if (granted) {
      holder.globalEngine.refreshVisualizerAttachment()
    }
  }

  fun refreshEngine() {
    holder.globalEngine.refreshOutputDeviceInfo()
    holder.globalEngine.refreshVisualizerAttachment()
  }
}
