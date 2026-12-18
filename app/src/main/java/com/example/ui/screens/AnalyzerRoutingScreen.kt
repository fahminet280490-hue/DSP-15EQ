package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.dsp.EngineBackend
import com.example.dsp.TestSignalMode
import com.example.ui.DspUiState
import com.example.ui.components.StudioModuleCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioModuleElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AnalyzerRoutingScreen(
  uiState: DspUiState,
  onRequestAudioPermission: () -> Unit,
  onSelectTestSignal: (TestSignalMode) -> Unit,
  onToggleBackgroundService: (Boolean) -> Unit,
  onRefreshRouting: () -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onNavigateBack)
  val status = uiState.engineStatus
  val settings = uiState.settings

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Live 30-Band Spectrum & Oscilloscope Card
    StudioModuleCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "30-BAND FFT & OSCILLOSCOPE",
          style = MaterialTheme.typography.labelMedium,
          color = ElectricCyan,
        )
        Surface(
          color = StudioModuleElevated,
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, StudioBorder),
        ) {
          Text(
            text =
              when {
                uiState.testSignalMode != TestSignalMode.OFF -> "SOURCE: REF GEN"
                status.visualizerActive -> "SOURCE: GLOBAL MIX"
                else -> "IDLE"
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (uiState.testSignalMode != TestSignalMode.OFF || status.visualizerActive)
                SignalEmerald
              else TextMuted,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Spectrum Bars Canvas
      Surface(
        modifier = Modifier.fillMaxWidth().height(140.dp),
        color = StudioObsidian,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StudioBorderSubtle),
      ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
          val w = size.width
          val h = size.height
          val bars = uiState.spectrumBars
          val count = bars.size.coerceAtLeast(1)
          val gap = 3.dp.toPx()
          val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(2f)

          for (i in 0 until count) {
            val mag = bars[i].coerceIn(0f, 1f)
            val barH = (mag * h).coerceAtLeast(3.dp.toPx())
            val colorBrush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    if (mag > 0.85f) SignalCrimson else if (mag > 0.65f) StudioAmber else ElectricCyan,
                    ElectricCyan.copy(alpha = 0.25f),
                  ),
                startY = h - barH,
                endY = h,
              )
            drawRoundRect(
              brush = colorBrush,
              topLeft = Offset(i * (barW + gap), h - barH),
              size = Size(barW, barH),
              cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Waveform Scope Canvas
      Surface(
        modifier = Modifier.fillMaxWidth().height(72.dp),
        color = StudioObsidian,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StudioBorderSubtle),
      ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 10.dp)) {
          val w = size.width
          val h = size.height
          val midY = h / 2f
          drawLine(
            color = StudioBorderSubtle,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx(),
          )

          val wave = uiState.waveform
          if (wave.isNotEmpty()) {
            val path = Path()
            for (i in wave.indices) {
              val x = (i.toFloat() / (wave.size - 1).coerceAtLeast(1)) * w
              val y = (midY - wave[i].coerceIn(-1f, 1f) * (h * 0.45f))
              if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
              path = path,
              color = StudioAmber,
              style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
          }
        }
      }

      if (!uiState.hasAudioCapturePermission) {
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
          color = StudioModuleElevated,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Hearing,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = stringResource(R.string.enable_live_spectrum),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
            }
            Text(
              text = stringResource(R.string.spectrum_permission_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
            Button(
              onClick = onRequestAudioPermission,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("enable_spectrum_button"),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = ElectricCyan,
                  contentColor = StudioObsidian,
                ),
            ) {
              Text(
                text = stringResource(R.string.enable_live_spectrum),
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }

    // Built-in Reference Audio Generator for Real-Time EQ Auditioning
    StudioModuleCard {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.GraphicEq,
          contentDescription = null,
          tint = StudioAmber,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.test_signal_title),
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.test_signal_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TestSignalMode.entries.forEach { mode ->
          val active = uiState.testSignalMode == mode
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .testTag("test_signal_${mode.name.lowercase()}")
                .clickable { onSelectTestSignal(mode) },
            color = if (active) ElectricCyan.copy(alpha = 0.16f) else StudioObsidian,
            shape = RoundedCornerShape(12.dp),
            border =
              BorderStroke(
                1.dp,
                if (active) ElectricCyan else StudioBorderSubtle,
              ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = mode.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (active) ElectricCyan else TextPrimary,
                )
                Text(
                  text = mode.description,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                )
              }
              Icon(
                imageVector =
                  if (mode == TestSignalMode.OFF) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = mode.label,
                tint = if (active) ElectricCyan else TextSecondary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }

    // Global Output Routing & Hardware Diagnostics
    StudioModuleCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Speaker,
            contentDescription = null,
            tint = ElectricCyan,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "Global Output Routing",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
        }
        IconButton(
          onClick = onRefreshRouting,
          modifier = Modifier.testTag("refresh_routing_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "Refresh audio output device",
            tint = TextSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      DiagnosticRow("Active Device", status.outputDeviceLabel)
      DiagnosticRow("Native Sample Rate", "${status.sampleRateHz} Hz")
      DiagnosticRow(
        "DSP Backend",
        when (status.backend) {
          EngineBackend.DYNAMICS_PROCESSING -> "DynamicsProcessing (API 28+)"
          EngineBackend.LEGACY_EQUALIZER -> "Hardware Equalizer (Legacy)"
          EngineBackend.UNAVAILABLE -> "Software Audition Only"
        },
      )
      DiagnosticRow("Audio Session", "0 (Global Output Mix)")

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.foreground_service_label),
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
          )
          Text(
            text = stringResource(R.string.foreground_service_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
        Switch(
          checked = settings.keepBackgroundService,
          onCheckedChange = onToggleBackgroundService,
          modifier = Modifier.testTag("background_service_switch"),
          colors =
            SwitchDefaults.colors(
              checkedThumbColor = StudioObsidian,
              checkedTrackColor = SignalEmerald,
            ),
        )
      }
    }
  }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    Text(text = value, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
  }
}
