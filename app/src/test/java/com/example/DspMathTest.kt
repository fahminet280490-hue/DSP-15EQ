package com.example

import com.example.dsp.BiquadEqChain
import com.example.dsp.DspMath
import com.example.dsp.DspSettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class DspMathTest {

  @Test
  fun `iso 15 bands have valid monotonic frequencies and cutoffs`() {
    assertEquals(15, DspMath.ISO_15_BANDS.size)
    for (i in 1 until DspMath.ISO_15_BANDS.size) {
      val prev = DspMath.ISO_15_BANDS[i - 1]
      val curr = DspMath.ISO_15_BANDS[i]
      assertTrue(curr.centerHz > prev.centerHz)
      assertTrue(curr.upperCutoffHz > prev.upperCutoffHz)
      assertTrue(curr.upperCutoffHz >= curr.centerHz)
    }
    assertEquals(25f, DspMath.ISO_15_BANDS.first().centerHz, 0.01f)
    assertEquals(16000f, DspMath.ISO_15_BANDS.last().centerHz, 0.01f)
  }

  @Test
  fun `composite response reflects band boost at center frequency`() {
    val gains = MutableList(15) { 0f }
    gains[8] = 6.0f // 1 kHz band
    val responseAt1k = DspMath.computeCompositeResponseDb(1000f, 0f, gains)
    val responseAt40 = DspMath.computeCompositeResponseDb(40f, 0f, gains)
    assertTrue("Expected significant boost at 1kHz, got $responseAt1k", responseAt1k > 4.0f)
    assertTrue("Expected near-flat response at 40Hz, got $responseAt40", responseAt40 < 0.5f)
  }

  @Test
  fun `biquad eq chain amplifies boosted 1khz sine wave and limits peaks`() {
    val sampleRate = 48000f
    val chain = BiquadEqChain(sampleRate)
    val gains = MutableList(15) { 0f }.apply { this[8] = 9.0f } // +9 dB at 1 kHz
    chain.update(DspSettingsState(masterEnabled = true, preAmpDb = 0f, bandGainsDb = gains))

    var peakOut = 0.0
    for (i in 0 until 2000) {
      val x = 0.2 * sin(2.0 * PI * 1000.0 * i / sampleRate)
      val (outL, _) = chain.processSample(x, x)
      assertTrue(!outL.isNaN() && !outL.isInfinite())
      if (i > 500) {
        peakOut = maxOf(peakOut, kotlin.math.abs(outL))
      }
    }
    assertTrue("Expected boosted 1kHz output > 0.35, got $peakOut", peakOut > 0.35)
    assertTrue("Expected limiter to keep output < 1.0, got $peakOut", peakOut < 1.0)
  }

  @Test
  fun `fft bar mapper returns requested bar count in normalized range`() {
    val fft = ByteArray(128) { idx -> if (idx % 2 == 0) 40 else 20 }
    val bars = DspMath.mapVisualizerFftToBars(fft, 48000, 30)
    assertEquals(30, bars.size)
    bars.forEach { b ->
      assertTrue(b in 0f..1f)
    }
  }
}
