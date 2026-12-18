package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.dsp.DspMath
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioModuleElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun EqFrequencyCurveCard(
  bandGainsDb: List<Float>,
  preAmpDb: Float,
  spectrumBars: List<Float>,
  masterEnabled: Boolean,
  modifier: Modifier = Modifier,
) {
  StudioModuleCard(modifier = modifier) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "15-BAND TRANSFER RESPONSE",
        style = MaterialTheme.typography.labelMedium,
        color = TextPrimary,
      )
      Surface(
        color = StudioModuleElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, StudioBorder),
      ) {
        Text(
          text = "PRE ${DspMath.formatDb(preAmpDb)} dB",
          style = MaterialTheme.typography.labelSmall,
          color = if (masterEnabled) StudioAmber else TextMuted,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Surface(
      modifier = Modifier.fillMaxWidth().height(136.dp),
      color = StudioObsidian,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, StudioBorderSubtle),
    ) {
      Canvas(modifier = Modifier.fillMaxWidth().height(136.dp).padding(8.dp)) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val maxDb = 15f

        // Horizontal dB grid lines (-12, -6, 0, +6, +12)
        val gridDbs = listOf(-12f, -6f, 0f, 6f, 12f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        for (db in gridDbs) {
          val y = midY - (db / maxDb) * (h * 0.44f)
          drawLine(
            color = if (db == 0f) StudioBorder else StudioBorderSubtle,
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = if (db == 0f) 1.4.dp.toPx() else 0.8.dp.toPx(),
            pathEffect = if (db == 0f) null else dash,
          )
        }

        // Vertical log-frequency lines (30, 100, 300, 1k, 3k, 10k)
        val minF = 20f
        val maxF = 20000f
        val logRange = ln(maxF / minF)
        val refFreqs = listOf(40f, 100f, 250f, 1000f, 2500f, 6300f, 16000f)
        for (f in refFreqs) {
          val x = (ln(f / minF) / logRange) * w
          drawLine(
            color = StudioBorderSubtle,
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = 0.8.dp.toPx(),
          )
        }

        // Live FFT spectrum underlay bars
        if (spectrumBars.isNotEmpty()) {
          val barCount = spectrumBars.size
          val gap = 2.dp.toPx()
          val barW = ((w - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
          for (i in 0 until barCount) {
            val mag = spectrumBars[i].coerceIn(0f, 1f)
            val barH = mag * h * 0.92f
            if (barH > 1f) {
              drawRoundRect(
                brush =
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        ElectricCyan.copy(alpha = 0.32f),
                        ElectricCyan.copy(alpha = 0.06f),
                      ),
                    startY = h - barH,
                    endY = h,
                  ),
                topLeft = Offset(i * (barW + gap), h - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
              )
            }
          }
        }

        // Composite 15-band frequency response curve
        val curveColor = if (masterEnabled) ElectricCyan else TextMuted
        val curvePath = Path()
        val fillPath = Path()
        val samples = 96
        for (i in 0..samples) {
          val t = i.toFloat() / samples
          val freq = minF * (maxF / minF).pow(t)
          val db =
            DspMath.computeCompositeResponseDb(
              freqHz = freq,
              preAmpDb = preAmpDb,
              bandGainsDb = bandGainsDb,
            )
          val x = t * w
          val y = (midY - (db / maxDb) * (h * 0.44f)).coerceIn(4f, h - 4f)
          if (i == 0) {
            curvePath.moveTo(x, y)
            fillPath.moveTo(x, midY)
            fillPath.lineTo(x, y)
          } else {
            curvePath.lineTo(x, y)
            fillPath.lineTo(x, y)
          }
          if (i == samples) {
            fillPath.lineTo(x, midY)
            fillPath.close()
          }
        }

        drawPath(
          path = fillPath,
          brush =
            Brush.verticalGradient(
              colors =
                listOf(
                  curveColor.copy(alpha = 0.25f),
                  Color.Transparent,
                ),
            ),
        )
        drawPath(
          path = curvePath,
          color = curveColor,
          style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Draw 15 band node dots on the curve
        for (i in DspMath.ISO_15_BANDS.indices) {
          val spec = DspMath.ISO_15_BANDS[i]
          val x = (ln(spec.centerHz / minF) / logRange) * w
          val gain = bandGainsDb.getOrElse(i) { 0f }
          val totalGain = (preAmpDb + gain).coerceIn(-18f, 18f)
          val y = (midY - (totalGain / maxDb) * (h * 0.44f)).coerceIn(4f, h - 4f)
          drawCircle(
            color = if (kotlin.math.abs(gain) > 0.2f && masterEnabled) StudioAmber else curveColor,
            radius = 3.dp.toPx(),
            center = Offset(x, y),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      listOf("25Hz", "100Hz", "400Hz", "1kHz", "4kHz", "16kHz").forEach { tick ->
        Text(
          text = tick,
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
        )
      }
    }
  }
}
