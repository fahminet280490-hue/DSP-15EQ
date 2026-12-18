package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.dsp.DspMath
import com.example.dsp.LimiterConfig
import com.example.dsp.MbcBandConfig
import com.example.ui.DspUiState
import com.example.ui.components.StudioModuleCard
import com.example.ui.components.StudioParameterSlider
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioModuleElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.round

@Composable
fun DynamicsScreen(
  uiState: DspUiState,
  onSetMbcEnabled: (Boolean) -> Unit,
  onUpdateMbcBand: (Int, (MbcBandConfig) -> MbcBandConfig) -> Unit,
  onUpdateLimiter: ((LimiterConfig) -> LimiterConfig) -> Unit,
  onSetBassBoost: (Int) -> Unit,
  onSetStereoWidth: (Int) -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onNavigateBack)
  val settings = uiState.settings
  val status = uiState.engineStatus

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Signal Chain Flow Header
    Surface(
      modifier = Modifier.fillMaxWidth(),
      color = StudioModuleElevated,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, StudioBorder),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = stringResource(R.string.dynamics_title).uppercase(),
          style = MaterialTheme.typography.labelMedium,
          color = ElectricCyan,
        )
        Text(
          text = "PRE-AMP → 15-BAND EQ → 3-BAND MBC → PEAK LIMITER",
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
        )
      }
    }

    // 3-Band Multi-Band Compressor (MBC)
    StudioModuleCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.mbc_title),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Text(
            text = "Independent dynamic compression for Low, Mid, and High bands",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
        Switch(
          checked = settings.mbcEnabled,
          onCheckedChange = onSetMbcEnabled,
          modifier = Modifier.testTag("mbc_master_switch"),
          colors =
            SwitchDefaults.colors(
              checkedThumbColor = StudioObsidian,
              checkedTrackColor = ElectricCyan,
            ),
        )
      }

      AnimatedVisibility(visible = settings.mbcEnabled) {
        Column(
          modifier = Modifier.padding(top = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          settings.mbcBands.forEach { band ->
            Surface(
              color = StudioObsidian,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, StudioBorder),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text(
                      text = band.name,
                      style = MaterialTheme.typography.titleMedium,
                      color = TextPrimary,
                    )
                    Text(
                      text = band.rangeLabel,
                      style = MaterialTheme.typography.labelSmall,
                      color = ElectricCyan,
                    )
                  }
                  Switch(
                    checked = band.enabled,
                    onCheckedChange = { checked ->
                      onUpdateMbcBand(band.id) { it.copy(enabled = checked) }
                    },
                    modifier = Modifier.testTag("mbc_band_switch_${band.id}"),
                    colors =
                      SwitchDefaults.colors(
                        checkedThumbColor = StudioObsidian,
                        checkedTrackColor = SignalEmerald,
                      ),
                  )
                }

                StudioParameterSlider(
                  label = "Threshold",
                  valueText = "${band.thresholdDb.toInt()} dB",
                  value = band.thresholdDb,
                  valueRange = -48f..0f,
                  onValueChange = { v ->
                    onUpdateMbcBand(band.id) { it.copy(thresholdDb = round(v)) }
                  },
                  enabled = settings.masterEnabled && band.enabled,
                  accentColor = StudioAmber,
                )

                StudioParameterSlider(
                  label = "Ratio",
                  valueText = "%.1f:1".format(band.ratio),
                  value = band.ratio,
                  valueRange = 1f..12f,
                  onValueChange = { v ->
                    onUpdateMbcBand(band.id) { it.copy(ratio = round(v * 10f) / 10f) }
                  },
                  enabled = settings.masterEnabled && band.enabled,
                )

                StudioParameterSlider(
                  label = "Make-Up Gain",
                  valueText = "${DspMath.formatDb(band.postGainDb)} dB",
                  value = band.postGainDb,
                  valueRange = -6f..9f,
                  onValueChange = { v ->
                    onUpdateMbcBand(band.id) { it.copy(postGainDb = round(v * 2f) / 2f) }
                  },
                  enabled = settings.masterEnabled && band.enabled,
                  accentColor = SignalEmerald,
                )
              }
            }
          }
        }
      }
    }

    // Master Peak Limiter
    StudioModuleCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.limiter_title),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Text(
            text = "Prevents digital clipping when boosting EQ or Pre-Amp",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
        Switch(
          checked = settings.limiter.enabled,
          onCheckedChange = { checked -> onUpdateLimiter { it.copy(enabled = checked) } },
          modifier = Modifier.testTag("limiter_switch"),
          colors =
            SwitchDefaults.colors(
              checkedThumbColor = StudioObsidian,
              checkedTrackColor = StudioAmber,
            ),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      StudioParameterSlider(
        label = "Ceiling Threshold",
        valueText = "${DspMath.formatDb(settings.limiter.thresholdDb)} dB",
        value = settings.limiter.thresholdDb,
        valueRange = -18f..0f,
        onValueChange = { v -> onUpdateLimiter { it.copy(thresholdDb = round(v * 2f) / 2f) } },
        enabled = settings.masterEnabled && settings.limiter.enabled,
        accentColor = StudioAmber,
        testTag = "limiter_threshold_slider",
      )

      StudioParameterSlider(
        label = "Release Time",
        valueText = "${settings.limiter.releaseMs.toInt()} ms",
        value = settings.limiter.releaseMs,
        valueRange = 15f..300f,
        onValueChange = { v -> onUpdateLimiter { it.copy(releaseMs = round(v)) } },
        enabled = settings.masterEnabled && settings.limiter.enabled,
      )

      StudioParameterSlider(
        label = "Output Post-Gain",
        valueText = "${DspMath.formatDb(settings.limiter.postGainDb)} dB",
        value = settings.limiter.postGainDb,
        valueRange = -6f..6f,
        onValueChange = { v -> onUpdateLimiter { it.copy(postGainDb = round(v * 2f) / 2f) } },
        enabled = settings.masterEnabled && settings.limiter.enabled,
        accentColor = SignalEmerald,
      )
    }

    // Sub-Bass & Stereo Width (Hardware BassBoost & Virtualizer)
    StudioModuleCard {
      Text(
        text = stringResource(R.string.spatial_title),
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
      )
      Text(
        text =
          if (status.supportsBassBoost || status.supportsVirtualizer)
            "Hardware-accelerated global spatial & sub-harmonic stage"
          else
            "Controls ready (hardware effect support varies by audio output HAL)",
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
      )

      Spacer(modifier = Modifier.height(10.dp))

      StudioParameterSlider(
        label = "Sub-Bass Enhancer",
        valueText = "${settings.bassBoostStrength / 10}%",
        value = settings.bassBoostStrength.toFloat(),
        valueRange = 0f..1000f,
        onValueChange = { onSetBassBoost(it.toInt()) },
        enabled = settings.masterEnabled,
        accentColor = StudioAmber,
        testTag = "bass_boost_slider",
      )

      StudioParameterSlider(
        label = "Stereo Stage Width",
        valueText = "${settings.stereoWidthStrength / 10}%",
        value = settings.stereoWidthStrength.toFloat(),
        valueRange = 0f..1000f,
        onValueChange = { onSetStereoWidth(it.toInt()) },
        enabled = settings.masterEnabled,
        testTag = "stereo_width_slider",
      )
    }
  }
}
