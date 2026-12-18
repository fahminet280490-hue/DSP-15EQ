package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.dsp.BuiltInPresets
import com.example.dsp.DspMath
import com.example.dsp.EqPreset
import com.example.ui.DspUiState
import com.example.ui.components.EqFrequencyCurveCard
import com.example.ui.components.FifteenBandRack
import com.example.ui.components.PresetCarousel
import com.example.ui.components.SavePresetDialog
import com.example.ui.components.StudioModuleCard
import com.example.ui.components.StudioParameterSlider
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.TextMuted
import kotlin.math.round

@Composable
fun EqRackScreen(
  uiState: DspUiState,
  onPreAmpChange: (Float) -> Unit,
  onBandChange: (Int, Float) -> Unit,
  onApplyPreset: (EqPreset) -> Unit,
  onSavePreset: (String) -> Unit,
  onDeleteCustomPreset: (String) -> Unit,
  onResetFlat: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSaveDialog by remember { mutableStateOf(false) }
  val settings = uiState.settings

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    EqFrequencyCurveCard(
      bandGainsDb = settings.bandGainsDb,
      preAmpDb = settings.preAmpDb,
      spectrumBars = uiState.spectrumBars,
      masterEnabled = settings.masterEnabled,
    )

    PresetCarousel(
      builtInPresets = BuiltInPresets.all,
      customPresets = settings.customPresets,
      activePresetId = settings.activePresetId,
      onApplyPreset = onApplyPreset,
      onDeleteCustomPreset = onDeleteCustomPreset,
      onResetFlat = onResetFlat,
      onOpenSaveDialog = { showSaveDialog = true },
    )

    StudioModuleCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.preamp_label),
          style = MaterialTheme.typography.labelMedium,
          color = TextMuted,
        )
        Text(
          text = "Headroom Trim",
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
        )
      }
      StudioParameterSlider(
        label = "Master Input Gain",
        valueText = "${DspMath.formatDb(settings.preAmpDb)} dB",
        value = settings.preAmpDb,
        valueRange = DspMath.MIN_PREAMP_DB..DspMath.MAX_PREAMP_DB,
        onValueChange = { onPreAmpChange(round(it * 2f) / 2f) },
        accentColor = if (settings.preAmpDb > 3f) StudioAmber else ElectricCyan,
        enabled = settings.masterEnabled,
        testTag = "preamp_slider",
      )
    }

    FifteenBandRack(
      bandGainsDb = settings.bandGainsDb,
      masterEnabled = settings.masterEnabled,
      onBandChange = onBandChange,
    )
  }

  if (showSaveDialog) {
    SavePresetDialog(
      onDismiss = { showSaveDialog = false },
      onConfirm = onSavePreset,
    )
  }
}
