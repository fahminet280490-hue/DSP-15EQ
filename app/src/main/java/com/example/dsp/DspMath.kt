package com.example.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object DspMath {
  const val MIN_EQ_GAIN_DB = -15f
  const val MAX_EQ_GAIN_DB = 15f
  const val MIN_PREAMP_DB = -15f
  const val MAX_PREAMP_DB = 15f

  val ISO_15_BANDS: List<EqBandSpec> =
    listOf(
      EqBandSpec(0, 25f, 31.6f, "25"),
      EqBandSpec(1, 40f, 50.2f, "40"),
      EqBandSpec(2, 63f, 79.4f, "63"),
      EqBandSpec(3, 100f, 126.5f, "100"),
      EqBandSpec(4, 160f, 200.0f, "160"),
      EqBandSpec(5, 250f, 316.2f, "250"),
      EqBandSpec(6, 400f, 502.0f, "400"),
      EqBandSpec(7, 630f, 793.7f, "630"),
      EqBandSpec(8, 1000f, 1264.9f, "1k"),
      EqBandSpec(9, 1600f, 2000.0f, "1.6k"),
      EqBandSpec(10, 2500f, 3162.3f, "2.5k"),
      EqBandSpec(11, 4000f, 5019.9f, "4k"),
      EqBandSpec(12, 6300f, 7937.3f, "6.3k"),
      EqBandSpec(13, 10000f, 12649.1f, "10k"),
      EqBandSpec(14, 16000f, 20000.0f, "16k"),
    )

  /**
   * Computes a smooth composite frequency-response dB value at [freqHz]
   * by combining Gaussian bell envelopes across all 15 ISO 2/3-octave bands.
   */
  fun computeCompositeResponseDb(
    freqHz: Float,
    preAmpDb: Float,
    bandGainsDb: List<Float>,
  ): Float {
    if (bandGainsDb.size != ISO_15_BANDS.size) return preAmpDb
    val logFreq = ln(freqHz.coerceIn(18f, 22000f))
    val firstLog = ln(ISO_15_BANDS.first().centerHz)
    val lastLog = ln(ISO_15_BANDS.last().centerHz)

    val eqDb =
      when {
        logFreq <= firstLog -> bandGainsDb.first()
        logFreq >= lastLog -> bandGainsDb.last()
        else -> {
          var segmentIdx = 0
          for (i in 0 until ISO_15_BANDS.size - 1) {
            val l0 = ln(ISO_15_BANDS[i].centerHz)
            val l1 = ln(ISO_15_BANDS[i + 1].centerHz)
            if (logFreq in l0..l1) {
              segmentIdx = i
              break
            }
          }
          val l0 = ln(ISO_15_BANDS[segmentIdx].centerHz)
          val l1 = ln(ISO_15_BANDS[segmentIdx + 1].centerHz)
          val t = ((logFreq - l0) / (l1 - l0).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
          // Smoothstep / cosine blend so curve hits every band center exactly
          val smoothT = (1f - cos(t * PI.toFloat())) * 0.5f
          bandGainsDb[segmentIdx] * (1f - smoothT) + bandGainsDb[segmentIdx + 1] * smoothT
        }
      }
    return (preAmpDb + eqDb).coerceIn(-18f, 18f)
  }

  /**
   * Converts Android Visualizer FFT bytes (real/imag pairs) into log-spaced normalized [0f..1f] bars.
   */
  fun mapVisualizerFftToBars(
    fft: ByteArray,
    samplingRateHz: Int,
    barCount: Int,
  ): List<Float> {
    if (fft.size < 4 || barCount <= 0) return List(barCount.coerceAtLeast(0)) { 0f }
    val n = fft.size / 2
    val nyquist = (samplingRateHz / 2f).coerceAtLeast(8000f)
    val minFreq = 24f
    val maxFreq = 18000f.coerceAtMost(nyquist)

    val bars = FloatArray(barCount)
    for (b in 0 until barCount) {
      val t0 = b.toFloat() / barCount
      val t1 = (b + 1).toFloat() / barCount
      val f0 = minFreq * (maxFreq / minFreq).pow(t0)
      val f1 = minFreq * (maxFreq / minFreq).pow(t1)

      val bin0 = ((f0 / nyquist) * n).toInt().coerceIn(1, n - 1)
      val bin1 = ((f1 / nyquist) * n).toInt().coerceIn(bin0, n - 1)

      var maxMag = 0f
      for (k in bin0..bin1) {
        val re = fft[2 * k].toFloat()
        val im = fft[2 * k + 1].toFloat()
        val mag = hypot(re, im)
        if (mag > maxMag) maxMag = mag
      }
      // Convert magnitude to dB-like perceptual scale [0..1]
      val db = 20f * kotlin.math.log10((maxMag / 128f).coerceAtLeast(1e-4f))
      val normalized = ((db + 54f) / 54f).coerceIn(0f, 1f)
      bars[b] = normalized
    }
    return bars.toList()
  }

  /**
   * Computes a lightweight Goertzel/DFT spectrum across [barCount] log-spaced frequencies
   * directly from mono/interleaved PCM samples for zero-permission reference signal visualization.
   */
  fun computePcmSpectrumBars(
    samples: ShortArray,
    count: Int,
    samplingRateHz: Int,
    barCount: Int,
  ): List<Float> {
    if (count < 64 || barCount <= 0) return List(barCount.coerceAtLeast(0)) { 0f }
    val step = (count / 256).coerceAtLeast(1)
    val n = (count / step).coerceAtMost(256)
    val minFreq = 25f
    val maxFreq = 16000f
    val bars = FloatArray(barCount)

    for (b in 0 until barCount) {
      val t = (b + 0.5f) / barCount
      val targetHz = minFreq * (maxFreq / minFreq).pow(t)
      val omega = 2.0 * PI * targetHz * step / samplingRateHz
      val coeff = 2.0 * cos(omega)
      var q0 = 0.0
      var q1 = 0.0
      var q2 = 0.0
      for (i in 0 until n) {
        val idx = i * step
        val sample = samples[idx] / 32768.0
        val window = 0.5 - 0.5 * cos(2.0 * PI * i / (n - 1))
        q0 = coeff * q1 - q2 + sample * window
        q2 = q1
        q1 = q0
      }
      val magSq = (q1 * q1 + q2 * q2 - q1 * q2 * coeff).coerceAtLeast(0.0)
      val mag = sqrt(magSq) / (n * 0.5)
      val db = 20.0 * kotlin.math.log10(mag.coerceAtLeast(1e-5))
      bars[b] = ((db + 58.0) / 56.0).toFloat().coerceIn(0f, 1f)
    }
    return bars.toList()
  }

  fun formatDb(db: Float): String {
    val rounded = kotlin.math.round(db * 10f) / 10f
    return when {
      rounded > 0.05f -> "+%.1f".format(rounded)
      rounded < -0.05f -> "%.1f".format(rounded)
      else -> "0.0"
    }
  }
}

/**
 * Real-time 15-band stereo peaking biquad EQ + pre-amp + soft limiter used for
 * the built-in Reference Audio Generator so auditioned audio accurately reflects
 * every slider in real time across all devices and emulators.
 */
class BiquadEqChain(private val sampleRate: Float = 48000f) {
  private class BiquadState {
    var b0 = 1.0
    var b1 = 0.0
    var b2 = 0.0
    var a1 = 0.0
    var a2 = 0.0
    var x1L = 0.0
    var x2L = 0.0
    var y1L = 0.0
    var y2L = 0.0
    var x1R = 0.0
    var x2R = 0.0
    var y1R = 0.0
    var y2R = 0.0
  }

  private val bands = Array(15) { BiquadState() }
  @Volatile private var preAmpLinear = 1.0
  @Volatile private var limiterCeiling = 0.89
  @Volatile private var limiterEnabled = true
  @Volatile private var bypassed = false

  fun update(state: DspSettingsState) {
    bypassed = !state.masterEnabled
    preAmpLinear = 10.0.pow(state.preAmpDb / 20.0)
    limiterEnabled = state.limiter.enabled
    limiterCeiling = 10.0.pow(state.limiter.thresholdDb / 20.0).coerceIn(0.05, 0.99)

    val q = 2.15 // 2/3-octave Q factor
    for (i in 0 until 15) {
      val gainDb = state.bandGainsDb.getOrElse(i) { 0f }.toDouble()
      val freq = DspMath.ISO_15_BANDS[i].centerHz.toDouble().coerceAtMost(sampleRate * 0.45)
      val stateBand = bands[i]
      if (kotlin.math.abs(gainDb) < 0.05) {
        stateBand.b0 = 1.0
        stateBand.b1 = 0.0
        stateBand.b2 = 0.0
        stateBand.a1 = 0.0
        stateBand.a2 = 0.0
      } else {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sampleRate
        val alpha = sin(w0) / (2.0 * q)
        val cosW0 = cos(w0)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a

        stateBand.b0 = b0 / a0
        stateBand.b1 = b1 / a0
        stateBand.b2 = b2 / a0
        stateBand.a1 = a1 / a0
        stateBand.a2 = a2 / a0
      }
    }
  }

  fun processSample(left: Double, right: Double): Pair<Double, Double> {
    if (bypassed) return left to right
    var l = left * preAmpLinear
    var r = right * preAmpLinear

    for (b in bands) {
      if (b.b0 == 1.0 && b.b1 == 0.0 && b.b2 == 0.0) continue
      val outL = b.b0 * l + b.b1 * b.x1L + b.b2 * b.x2L - b.a1 * b.y1L - b.a2 * b.y2L
      b.x2L = b.x1L
      b.x1L = l
      b.y2L = b.y1L
      b.y1L = outL
      l = outL

      val outR = b.b0 * r + b.b1 * b.x1R + b.b2 * b.x2R - b.a1 * b.y1R - b.a2 * b.y2R
      b.x2R = b.x1R
      b.x1R = r
      b.y2R = b.y1R
      b.y1R = outR
      r = outR
    }

    if (limiterEnabled) {
      l = softLimit(l, limiterCeiling)
      r = softLimit(r, limiterCeiling)
    }
    return l.coerceIn(-0.99, 0.99) to r.coerceIn(-0.99, 0.99)
  }

  private fun softLimit(x: Double, ceiling: Double): Double {
    val absX = kotlin.math.abs(x)
    if (absX <= ceiling) return x
    val excess = absX - ceiling
    val compressed = ceiling + (1.0 - ceiling) * kotlin.math.tanh(excess / (1.0 - ceiling).coerceAtLeast(0.05))
    return if (x >= 0) compressed else -compressed
  }
}
