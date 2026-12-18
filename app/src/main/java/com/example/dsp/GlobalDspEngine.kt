package com.example.dsp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.media.audiofx.Visualizer
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10

class GlobalDspEngine(private val context: Context) {

  private var dynamicsProcessing: DynamicsProcessing? = null
  private var legacyEqualizer: Equalizer? = null
  private var legacyLoudness: LoudnessEnhancer? = null
  private var bassBoost: BassBoost? = null
  private var virtualizer: Virtualizer? = null
  private var visualizer: Visualizer? = null

  private val _engineStatus = MutableStateFlow(EngineStatus())
  val engineStatus: StateFlow<EngineStatus> = _engineStatus.asStateFlow()

  private val _spectrumBars = MutableStateFlow(List(30) { 0f })
  val spectrumBars: StateFlow<List<Float>> = _spectrumBars.asStateFlow()

  private val _waveform = MutableStateFlow(FloatArray(64))
  val waveform: StateFlow<FloatArray> = _waveform.asStateFlow()

  private val _peakDb = MutableStateFlow(-60f)
  val peakDb: StateFlow<Float> = _peakDb.asStateFlow()

  private var lastAppliedState: DspSettingsState = DspSettingsState()

  @Synchronized
  fun attach(initialState: DspSettingsState) {
    lastAppliedState = initialState
    releaseEffectsOnly()

    var backend = EngineBackend.UNAVAILABLE
    var statusLabel = "Hardware DSP unavailable"
    var detailLabel = "Session 0 • Software audition ready"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val attachedDp = attachDynamicsProcessing()
      if (attachedDp) {
        backend = EngineBackend.DYNAMICS_PROCESSING
        statusLabel = "Global DynamicsProcessing Active"
        detailLabel = "Session 0 • 15-Band Pre-EQ + 3-Band MBC + Limiter"
      }
    }

    if (backend == EngineBackend.UNAVAILABLE) {
      val attachedLegacy = attachLegacyEqualizer()
      if (attachedLegacy) {
        backend = EngineBackend.LEGACY_EQUALIZER
        statusLabel = "Global Hardware Equalizer Active"
        detailLabel = "Session 0 • Mapped 15-Band -> Hardware EQ"
      }
    }

    val supportsBass = attachBassBoost()
    val supportsVirt = attachVirtualizer()

    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val sampleRate =
      audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000

    _engineStatus.value =
      EngineStatus(
        attached = backend != EngineBackend.UNAVAILABLE,
        backend = backend,
        statusLabel = statusLabel,
        detailLabel = detailLabel,
        supportsBassBoost = supportsBass,
        supportsVirtualizer = supportsVirt,
        visualizerActive = visualizer?.enabled == true,
        outputDeviceLabel = queryActiveOutputDevice(audioManager),
        sampleRateHz = sampleRate,
      )

    applyState(initialState)
    refreshVisualizerAttachment()
  }

  @RequiresApi(Build.VERSION_CODES.P)
  private fun attachDynamicsProcessing(): Boolean {
    return runCatching {
        val config =
          DynamicsProcessing.Config.Builder(
              DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
              2,
              true,
              15,
              true,
              3,
              false,
              0,
              true,
            )
            .build()
        dynamicsProcessing = DynamicsProcessing(0, 0, config)
        true
      }
      .getOrElse {
        dynamicsProcessing = null
        false
      }
  }

  private fun attachLegacyEqualizer(): Boolean {
    return runCatching {
        legacyEqualizer = Equalizer(0, 0)
        legacyLoudness = runCatching { LoudnessEnhancer(0) }.getOrNull()
        true
      }
      .getOrElse {
        legacyEqualizer = null
        false
      }
  }

  private fun attachBassBoost(): Boolean {
    return runCatching {
        val bb = BassBoost(0, 0)
        bassBoost = bb
        bb.strengthSupported
      }
      .getOrElse {
        bassBoost = null
        false
      }
  }

  private fun attachVirtualizer(): Boolean {
    return runCatching {
        val virt = Virtualizer(0, 0)
        virtualizer = virt
        virt.strengthSupported
      }
      .getOrElse {
        virtualizer = null
        false
      }
  }

  @Synchronized
  fun applyState(state: DspSettingsState) {
    lastAppliedState = state

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      applyDynamicsProcessingState(state)
    }
    applyLegacyEqualizerState(state)
    applyBassAndVirtualizer(state)
    refreshOutputDeviceInfo()
  }

  @RequiresApi(Build.VERSION_CODES.P)
  private fun applyDynamicsProcessingState(state: DspSettingsState) {
    val dp = dynamicsProcessing ?: return
    runCatching {
      dp.enabled = state.masterEnabled
      dp.setInputGainAllChannelsTo(state.preAmpDb.coerceIn(-15f, 15f))

      val preEq = DynamicsProcessing.Eq(true, true, 15)
      for (i in 0 until 15) {
        val spec = DspMath.ISO_15_BANDS[i]
        val gainDb = state.bandGainsDb.getOrElse(i) { 0f }.coerceIn(-15f, 15f)
        preEq.setBand(i, DynamicsProcessing.EqBand(true, spec.upperCutoffHz, gainDb))
      }
      dp.setPreEqAllChannelsTo(preEq)

      val mbc = DynamicsProcessing.Mbc(true, state.mbcEnabled, 3)
      for (i in 0 until 3) {
        val cfg = state.mbcBands.getOrElse(i) { defaultMbcBands()[i] }
        mbc.setBand(
          i,
          DynamicsProcessing.MbcBand(
            cfg.enabled,
            cfg.cutoffHz,
            cfg.attackMs.coerceIn(1f, 200f),
            cfg.releaseMs.coerceIn(10f, 1000f),
            cfg.ratio.coerceIn(1f, 20f),
            cfg.thresholdDb.coerceIn(-60f, 0f),
            cfg.kneeWidthDb.coerceIn(0f, 24f),
            -90f,
            1.0f,
            0.0f,
            cfg.postGainDb.coerceIn(-12f, 12f),
          ),
        )
      }
      dp.setMbcAllChannelsTo(mbc)

      val lim = state.limiter
      val limiter =
        DynamicsProcessing.Limiter(
          true,
          lim.enabled,
          0,
          lim.attackMs.coerceIn(0.5f, 50f),
          lim.releaseMs.coerceIn(10f, 500f),
          lim.ratio.coerceIn(1f, 20f),
          lim.thresholdDb.coerceIn(-24f, 0f),
          lim.postGainDb.coerceIn(-6f, 6f),
        )
      dp.setLimiterAllChannelsTo(limiter)
    }
  }

  private fun applyLegacyEqualizerState(state: DspSettingsState) {
    val eq = legacyEqualizer ?: return
    runCatching {
      eq.enabled = state.masterEnabled
      val numBands = eq.numberOfBands.toInt()
      val range = eq.bandLevelRange
      val minMb = range[0].toInt()
      val maxMb = range[1].toInt()

      for (b in 0 until numBands) {
        val centerHz = eq.getCenterFreq(b.toShort()) / 1000f
        val responseDb =
          DspMath.computeCompositeResponseDb(
            freqHz = centerHz,
            preAmpDb = 0f,
            bandGainsDb = state.bandGainsDb,
          )
        val millibels = (responseDb * 100f).toInt().coerceIn(minMb, maxMb)
        eq.setBandLevel(b.toShort(), millibels.toShort())
      }

      legacyLoudness?.let { enhancer ->
        enhancer.enabled = state.masterEnabled && state.preAmpDb > 0.1f
        val gainMb = (state.preAmpDb * 100f).toInt().coerceIn(0, 1500)
        enhancer.setTargetGain(gainMb)
      }
    }
  }

  private fun applyBassAndVirtualizer(state: DspSettingsState) {
    runCatching {
      bassBoost?.let { bb ->
        bb.enabled = state.masterEnabled && state.bassBoostStrength > 0
        if (bb.strengthSupported) {
          bb.setStrength(state.bassBoostStrength.coerceIn(0, 1000).toShort())
        }
      }
    }
    runCatching {
      virtualizer?.let { virt ->
        virt.enabled = state.masterEnabled && state.stereoWidthStrength > 0
        if (virt.strengthSupported) {
          virt.setStrength(state.stereoWidthStrength.coerceIn(0, 1000).toShort())
        }
      }
    }
  }

  fun refreshOutputDeviceInfo() {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val deviceLabel = queryActiveOutputDevice(audioManager)
    if (deviceLabel != _engineStatus.value.outputDeviceLabel) {
      _engineStatus.value = _engineStatus.value.copy(outputDeviceLabel = deviceLabel)
    }
  }

  fun hasAudioCapturePermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED

  @Synchronized
  fun refreshVisualizerAttachment() {
    if (!hasAudioCapturePermission()) {
      stopVisualizerInternal()
      return
    }
    if (visualizer != null) return

    runCatching {
      val maxCapture = Visualizer.getCaptureSizeRange()[1].coerceIn(256, 1024)
      val vis =
        Visualizer(0).apply {
          captureSize = maxCapture
          setDataCaptureListener(
            object : Visualizer.OnDataCaptureListener {
              override fun onWaveFormDataCapture(
                v: Visualizer?,
                waveformBytes: ByteArray?,
                samplingRate: Int,
              ) {
                if (waveformBytes == null || waveformBytes.isEmpty()) return
                val out = FloatArray(64)
                var maxAmp = 0f
                val step = (waveformBytes.size / 64).coerceAtLeast(1)
                for (i in 0 until 64) {
                  val idx = (i * step).coerceAtMost(waveformBytes.lastIndex)
                  val normalized = ((waveformBytes[idx].toInt() and 0xFF) - 128) / 128f
                  out[i] = normalized
                  val a = abs(normalized)
                  if (a > maxAmp) maxAmp = a
                }
                if (maxAmp > 0.004f) {
                  _waveform.value = out
                  val db = (20f * log10(maxAmp.coerceAtLeast(1e-4f))).coerceIn(-60f, 0f)
                  _peakDb.value = db
                }
              }

              override fun onFftDataCapture(
                v: Visualizer?,
                fftBytes: ByteArray?,
                samplingRate: Int,
              ) {
                if (fftBytes == null || fftBytes.isEmpty()) return
                val bars =
                  DspMath.mapVisualizerFftToBars(
                    fft = fftBytes,
                    samplingRateHz = samplingRate / 1000,
                    barCount = 30,
                  )
                val maxEnergy = bars.maxOrNull() ?: 0f
                if (maxEnergy > 0.01f) {
                  val prev = _spectrumBars.value
                  _spectrumBars.value =
                    bars.mapIndexed { idx, target ->
                      val old = prev.getOrElse(idx) { 0f }
                      if (target >= old) target * 0.85f + old * 0.15f
                      else old * 0.72f + target * 0.28f
                    }
                }
              }
            },
            Visualizer.getMaxCaptureRate() / 2,
            true,
            true,
          )
          enabled = true
        }
      visualizer = vis
      _engineStatus.value = _engineStatus.value.copy(visualizerActive = true)
    }.onFailure {
      stopVisualizerInternal()
    }
  }

  private fun stopVisualizerInternal() {
    runCatching {
      visualizer?.enabled = false
      visualizer?.release()
    }
    visualizer = null
    _engineStatus.value = _engineStatus.value.copy(visualizerActive = false)
  }

  private fun queryActiveOutputDevice(audioManager: AudioManager?): String {
    if (audioManager == null) return "System Default Output"
    val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val preferred =
      devices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
          it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
          it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
          (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
      } ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        ?: devices.firstOrNull()

    return when (preferred?.type) {
      AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP (${preferred.productName})"
      AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
      AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headphones (3.5mm)"
      AudioDeviceInfo.TYPE_USB_HEADSET,
      AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio DAC (${preferred.productName})"
      AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Internal Speaker"
      else -> preferred?.productName?.toString()?.ifBlank { "System Output Mix" } ?: "System Output Mix"
    }
  }

  private fun releaseEffectsOnly() {
    stopVisualizerInternal()
    runCatching { dynamicsProcessing?.release() }
    runCatching { legacyEqualizer?.release() }
    runCatching { legacyLoudness?.release() }
    runCatching { bassBoost?.release() }
    runCatching { virtualizer?.release() }
    dynamicsProcessing = null
    legacyEqualizer = null
    legacyLoudness = null
    bassBoost = null
    virtualizer = null
  }

  @Synchronized
  fun release() {
    releaseEffectsOnly()
    _engineStatus.value = _engineStatus.value.copy(attached = false)
  }
}
