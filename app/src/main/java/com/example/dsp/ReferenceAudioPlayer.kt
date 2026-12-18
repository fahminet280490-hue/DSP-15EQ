package com.example.dsp

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class ReferenceAudioPlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var playbackJob: Job? = null

  private val sampleRate = 48000
  private val biquadChain = BiquadEqChain(sampleRate.toFloat())

  private val _mode = MutableStateFlow(TestSignalMode.OFF)
  val mode: StateFlow<TestSignalMode> = _mode.asStateFlow()

  private val _spectrumBars = MutableStateFlow(List(30) { 0f })
  val spectrumBars: StateFlow<List<Float>> = _spectrumBars.asStateFlow()

  private val _waveform = MutableStateFlow(FloatArray(64))
  val waveform: StateFlow<FloatArray> = _waveform.asStateFlow()

  private val _peakDb = MutableStateFlow(-60f)
  val peakDb: StateFlow<Float> = _peakDb.asStateFlow()

  fun updateDspState(state: DspSettingsState) {
    biquadChain.update(state)
  }

  fun setMode(newMode: TestSignalMode) {
    if (newMode == _mode.value) return
    _mode.value = newMode
    playbackJob?.cancel()
    playbackJob = null

    if (newMode == TestSignalMode.OFF) {
      _spectrumBars.value = List(30) { 0f }
      _waveform.value = FloatArray(64)
      _peakDb.value = -60f
      return
    }

    playbackJob =
      scope.launch {
        runAudioLoop(newMode)
      }
  }

  private fun CoroutineScope.runAudioLoop(activeMode: TestSignalMode) {
    val minBufferBytes =
      AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_STEREO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    val bufferFrames = (minBufferBytes / 4).coerceAtLeast(1024)
    val pcm = ShortArray(bufferFrames * 2)
    val monoAnalysis = ShortArray(bufferFrames)

    val track =
      runCatching {
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()
            )
            .setBufferSizeInBytes(bufferFrames * 4)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        }
        .getOrNull() ?: return

    // Voss-McCartney / Paul Kellet pink noise state
    var b0L = 0.0
    var b1L = 0.0
    var b2L = 0.0
    var b3L = 0.0
    var b4L = 0.0
    var b5L = 0.0
    var b6L = 0.0
    var b0R = 0.0
    var b1R = 0.0
    var b2R = 0.0
    var b3R = 0.0
    var b4R = 0.0
    var b5R = 0.0
    var b6R = 0.0

    var sampleIndex = 0L

    try {
      track.play()
      while (isActive) {
        var maxPeak = 0f
        for (i in 0 until bufferFrames) {
          val t = sampleIndex.toDouble() / sampleRate
          sampleIndex++

          val (rawL, rawR) =
            when (activeMode) {
              TestSignalMode.PINK_NOISE -> {
                val whiteL = Random.nextDouble() * 2.0 - 1.0
                val whiteR = Random.nextDouble() * 2.0 - 1.0
                b0L = 0.99886 * b0L + whiteL * 0.0555179
                b1L = 0.99332 * b1L + whiteL * 0.0750759
                b2L = 0.96900 * b2L + whiteL * 0.1538520
                b3L = 0.86650 * b3L + whiteL * 0.3104856
                b4L = 0.55000 * b4L + whiteL * 0.5329522
                b5L = -0.7616 * b5L - whiteL * 0.0168980
                val pinkL = (b0L + b1L + b2L + b3L + b4L + b5L + b6L + whiteL * 0.5362) * 0.055
                b6L = whiteL * 0.115926

                b0R = 0.99886 * b0R + whiteR * 0.0555179
                b1R = 0.99332 * b1R + whiteR * 0.0750759
                b2R = 0.96900 * b2R + whiteR * 0.1538520
                b3R = 0.86650 * b3R + whiteR * 0.3104856
                b4R = 0.55000 * b4R + whiteR * 0.5329522
                b5R = -0.7616 * b5R - whiteR * 0.0168980
                val pinkR = (b0R + b1R + b2R + b3R + b4R + b5R + b6R + whiteR * 0.5362) * 0.055
                b6R = whiteR * 0.115926
                pinkL to pinkR
              }

              TestSignalMode.WARM_CHORD -> {
                // Am9 studio synth chord (110 Hz, 220 Hz, 261.63 Hz, 329.63 Hz, 493.88 Hz + gentle stereo detune)
                val lfo = 0.85 + 0.15 * sin(2.0 * PI * 0.35 * t)
                val sL =
                  (0.28 * sin(2.0 * PI * 110.0 * t) +
                    0.22 * sin(2.0 * PI * 220.0 * t) +
                    0.18 * sin(2.0 * PI * 261.63 * t) +
                    0.16 * sin(2.0 * PI * 329.63 * t) +
                    0.12 * sin(2.0 * PI * 493.88 * t) +
                    0.06 * sin(2.0 * PI * 1975.5 * t)) * 0.35 * lfo
                val sR =
                  (0.28 * sin(2.0 * PI * 110.4 * t) +
                    0.22 * sin(2.0 * PI * 220.5 * t) +
                    0.18 * sin(2.0 * PI * 262.1 * t) +
                    0.16 * sin(2.0 * PI * 330.1 * t) +
                    0.12 * sin(2.0 * PI * 494.4 * t) +
                    0.06 * sin(2.0 * PI * 1978.0 * t)) * 0.35 * lfo
                sL to sR
              }

              TestSignalMode.BASS_SWEEP -> {
                // 120 BPM sub kick pulse + logarithmic harmonic sweep
                val beatPhase = (t * 2.0) % 1.0
                val kickEnv = kotlin.math.exp(-beatPhase * 7.5)
                val kickFreq = 42.0 + 95.0 * kotlin.math.exp(-beatPhase * 22.0)
                val kick = sin(2.0 * PI * kickFreq * beatPhase * 0.5) * kickEnv * 0.55
                val sweepPos = (t / 4.0) % 1.0
                val sweepHz = 60.0 * (120.0).pow(sweepPos)
                val sweep = sin(2.0 * PI * sweepHz * t) * 0.14
                val total = kick + sweep
                total to total
              }

              TestSignalMode.OFF -> 0.0 to 0.0
            }

          val (procL, procR) = biquadChain.processSample(rawL, rawR)
          val shortL = (procL * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
          val shortR = (procR * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
          pcm[2 * i] = shortL
          pcm[2 * i + 1] = shortR
          monoAnalysis[i] = ((shortL + shortR) / 2).toShort()

          val p = abs(((procL + procR) * 0.5).toFloat())
          if (p > maxPeak) maxPeak = p
        }

        track.write(pcm, 0, pcm.size)

        // Emit real-time spectrum + waveform from processed signal
        val waveOut = FloatArray(64)
        val step = (bufferFrames / 64).coerceAtLeast(1)
        for (k in 0 until 64) {
          waveOut[k] = monoAnalysis[(k * step).coerceAtMost(bufferFrames - 1)] / 32768f
        }
        _waveform.value = waveOut
        _peakDb.value = (20f * log10(maxPeak.coerceAtLeast(1e-4f))).coerceIn(-60f, 0f)

        val bars = DspMath.computePcmSpectrumBars(monoAnalysis, bufferFrames, sampleRate, 30)
        val prev = _spectrumBars.value
        _spectrumBars.value =
          bars.mapIndexed { idx, target ->
            val old = prev.getOrElse(idx) { 0f }
            if (target >= old) target * 0.85f + old * 0.15f else old * 0.72f + target * 0.28f
          }
      }
    } finally {
      runCatching {
        track.stop()
        track.release()
      }
    }
  }

  fun release() {
    setMode(TestSignalMode.OFF)
  }
}
