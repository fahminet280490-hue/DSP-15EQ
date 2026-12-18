package com.example.dsp

data class EqBandSpec(
  val index: Int,
  val centerHz: Float,
  val upperCutoffHz: Float,
  val label: String,
)

data class MbcBandConfig(
  val id: Int,
  val name: String,
  val rangeLabel: String,
  val cutoffHz: Float,
  val enabled: Boolean = true,
  val thresholdDb: Float = -18f,
  val ratio: Float = 2.5f,
  val attackMs: Float = 15f,
  val releaseMs: Float = 120f,
  val kneeWidthDb: Float = 6f,
  val postGainDb: Float = 0f,
)

data class LimiterConfig(
  val enabled: Boolean = true,
  val thresholdDb: Float = -1.0f,
  val ratio: Float = 10.0f,
  val attackMs: Float = 2.0f,
  val releaseMs: Float = 60.0f,
  val postGainDb: Float = 0.0f,
)

data class EqPreset(
  val id: String,
  val name: String,
  val isBuiltIn: Boolean,
  val preAmpDb: Float,
  val bandGainsDb: List<Float>,
)

enum class EngineBackend {
  DYNAMICS_PROCESSING,
  LEGACY_EQUALIZER,
  UNAVAILABLE,
}

data class EngineStatus(
  val attached: Boolean = false,
  val backend: EngineBackend = EngineBackend.UNAVAILABLE,
  val statusLabel: String = "Initializing DSP...",
  val detailLabel: String = "Session 0 Global Mix",
  val supportsBassBoost: Boolean = false,
  val supportsVirtualizer: Boolean = false,
  val visualizerActive: Boolean = false,
  val outputDeviceLabel: String = "System Default Output",
  val sampleRateHz: Int = 48000,
)

enum class TestSignalMode(val label: String, val description: String) {
  OFF("Off", "Silent"),
  PINK_NOISE("Pink Noise", "Full-spectrum -3 dB/oct calibration noise"),
  WARM_CHORD("Studio Chord", "Rich harmonic pad for midrange & air tuning"),
  BASS_SWEEP("Sub & Kick", "Deep 35–120 Hz bass pulse + transient snap"),
}

data class DspSettingsState(
  val masterEnabled: Boolean = true,
  val preAmpDb: Float = 0f,
  val bandGainsDb: List<Float> = List(15) { 0f },
  val activePresetId: String = "flat",
  val mbcEnabled: Boolean = false,
  val mbcBands: List<MbcBandConfig> = defaultMbcBands(),
  val limiter: LimiterConfig = LimiterConfig(),
  val bassBoostStrength: Int = 0, // 0..1000
  val stereoWidthStrength: Int = 0, // 0..1000
  val keepBackgroundService: Boolean = true,
  val customPresets: List<EqPreset> = emptyList(),
)

fun defaultMbcBands(): List<MbcBandConfig> =
  listOf(
    MbcBandConfig(
      id = 0,
      name = "Low Band",
      rangeLabel = "20 Hz – 250 Hz",
      cutoffHz = 250f,
      enabled = true,
      thresholdDb = -16f,
      ratio = 2.8f,
      attackMs = 20f,
      releaseMs = 140f,
      kneeWidthDb = 6f,
      postGainDb = 0.5f,
    ),
    MbcBandConfig(
      id = 1,
      name = "Mid Band",
      rangeLabel = "250 Hz – 4.0 kHz",
      cutoffHz = 4000f,
      enabled = true,
      thresholdDb = -18f,
      ratio = 2.2f,
      attackMs = 12f,
      releaseMs = 110f,
      kneeWidthDb = 6f,
      postGainDb = 0.0f,
    ),
    MbcBandConfig(
      id = 2,
      name = "High Band",
      rangeLabel = "4.0 kHz – 20 kHz",
      cutoffHz = 20000f,
      enabled = true,
      thresholdDb = -20f,
      ratio = 2.5f,
      attackMs = 6f,
      releaseMs = 80f,
      kneeWidthDb = 4f,
      postGainDb = 0.5f,
    ),
  )

object BuiltInPresets {
  val all: List<EqPreset> =
    listOf(
      EqPreset(
        id = "flat",
        name = "Flat",
        isBuiltIn = true,
        preAmpDb = 0f,
        bandGainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
      ),
      EqPreset(
        id = "studio_ref",
        name = "Studio Ref",
        isBuiltIn = true,
        preAmpDb = -1.0f,
        bandGainsDb = listOf(1.5f, 2.0f, 1.5f, 0.5f, 0f, -0.5f, -0.5f, 0f, 0.5f, 1.0f, 1.5f, 2.0f, 1.5f, 1.5f, 1.0f),
      ),
      EqPreset(
        id = "deep_bass",
        name = "Sub Punch",
        isBuiltIn = true,
        preAmpDb = -3.5f,
        bandGainsDb = listOf(5.5f, 6.0f, 5.0f, 3.5f, 1.5f, 0f, -1.0f, -0.5f, 0f, 0.5f, 1.5f, 2.5f, 3.0f, 2.5f, 1.5f),
      ),
      EqPreset(
        id = "vocal_clarity",
        name = "Vocal Air",
        isBuiltIn = true,
        preAmpDb = -1.5f,
        bandGainsDb = listOf(-2.0f, -1.5f, -1.0f, 0f, 0.5f, 1.0f, 1.5f, 2.5f, 3.5f, 4.0f, 3.5f, 3.0f, 2.0f, 2.5f, 2.0f),
      ),
      EqPreset(
        id = "electronic",
        name = "EDM / Club",
        isBuiltIn = true,
        preAmpDb = -3.0f,
        bandGainsDb = listOf(4.5f, 5.0f, 4.0f, 2.0f, 0.5f, -1.5f, -2.0f, -1.0f, 0.5f, 1.5f, 2.5f, 3.5f, 4.5f, 4.0f, 3.0f),
      ),
      EqPreset(
        id = "acoustic",
        name = "Warm Hi-Fi",
        isBuiltIn = true,
        preAmpDb = -1.5f,
        bandGainsDb = listOf(2.0f, 3.0f, 2.5f, 1.5f, 1.0f, 0.5f, 0f, 0.5f, 1.0f, 1.5f, 2.0f, 2.0f, 1.5f, 1.0f, 0.5f),
      ),
      EqPreset(
        id = "late_night",
        name = "Late Night",
        isBuiltIn = true,
        preAmpDb = 1.0f,
        bandGainsDb = listOf(-3.0f, -1.5f, 0.5f, 1.5f, 1.5f, 1.0f, 0.5f, 1.0f, 1.5f, 2.0f, 2.0f, 1.5f, 0.5f, 0f, -1.0f),
      ),
    )
}
