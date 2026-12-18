package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.dsp.DspMath
import com.example.dsp.EqBandSpec
import com.example.dsp.EqPreset
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioModuleElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.round

@Composable
fun PresetCarousel(
  builtInPresets: List<EqPreset>,
  customPresets: List<EqPreset>,
  activePresetId: String,
  onApplyPreset: (EqPreset) -> Unit,
  onDeleteCustomPreset: (String) -> Unit,
  onResetFlat: () -> Unit,
  onOpenSaveDialog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val allPresets = remember(builtInPresets, customPresets) { builtInPresets + customPresets }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "EQ PRESETS",
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
          modifier =
            Modifier.testTag("reset_flat_button")
              .height(48.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable(onClick = onResetFlat),
          color = StudioModuleElevated,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, StudioBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.RestartAlt,
              contentDescription = null,
              tint = TextSecondary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.reset_flat),
              style = MaterialTheme.typography.labelLarge,
              color = TextPrimary,
            )
          }
        }

        Surface(
          modifier =
            Modifier.testTag("save_preset_button")
              .height(48.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable(onClick = onOpenSaveDialog),
          color = ElectricCyan.copy(alpha = 0.14f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = null,
              tint = ElectricCyan,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.save_preset),
              style = MaterialTheme.typography.labelLarge,
              color = ElectricCyan,
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      allPresets.forEach { preset ->
        val selected = preset.id == activePresetId
        Surface(
          modifier =
            Modifier.testTag("preset_chip_${preset.id}")
              .height(48.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable { onApplyPreset(preset) },
          color = if (selected) ElectricCyan else StudioModuleElevated,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, if (selected) ElectricCyan else StudioBorder),
        ) {
          Row(
            modifier = Modifier.padding(start = 14.dp, end = if (preset.isBuiltIn) 14.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = preset.name,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              color = if (selected) StudioObsidian else TextPrimary,
            )
            if (!preset.isBuiltIn) {
              IconButton(
                onClick = { onDeleteCustomPreset(preset.id) },
                modifier = Modifier.testTag("delete_preset_${preset.id}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = stringResource(R.string.delete),
                  tint = if (selected) StudioObsidian else SignalCrimson,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun FifteenBandRack(
  bandGainsDb: List<Float>,
  masterEnabled: Boolean,
  onBandChange: (Int, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()
  val scope = rememberCoroutineScope()

  StudioModuleCard(modifier = modifier) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text(
          text = "15-BAND GRAPHIC EQUALIZER",
          style = MaterialTheme.typography.labelMedium,
          color = TextPrimary,
        )
        Text(
          text = "25 Hz – 16 kHz • Double-tap fader to zero",
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val fitsAll = maxWidth >= 680.dp
      val faderWidth = if (fitsAll) ((maxWidth - 28.dp) / 15f) else 48.dp

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!fitsAll) {
          // Quick jump pills for compact phone screens so users can jump immediately between Sub/Mid/Air
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf("SUB / LOW (25–160)" to 0, "MID (250–2.5k)" to 380, "HIGH / AIR (4k–16k)" to 900)
              .forEach { (title, targetPx) ->
                Surface(
                  modifier =
                    Modifier.weight(1f)
                      .height(48.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .clickable {
                        scope.launch { scrollState.animateScrollTo(targetPx) }
                      },
                  color = StudioModuleElevated,
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(1.dp, StudioBorderSubtle),
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                      text = title,
                      style = MaterialTheme.typography.labelSmall,
                      color = TextSecondary,
                      maxLines = 1,
                    )
                  }
                }
              }
          }
        }

        val rowModifier =
          if (fitsAll) Modifier.fillMaxWidth()
          else Modifier.fillMaxWidth().horizontalScroll(scrollState)

        Row(
          modifier = rowModifier,
          horizontalArrangement = if (fitsAll) Arrangement.SpaceBetween else Arrangement.spacedBy(4.dp),
        ) {
          DspMath.ISO_15_BANDS.forEach { spec ->
            val gain = bandGainsDb.getOrElse(spec.index) { 0f }
            EqVerticalFader(
              spec = spec,
              gainDb = gain,
              enabled = masterEnabled,
              onGainChange = { newGain -> onBandChange(spec.index, newGain) },
              modifier = Modifier.width(faderWidth),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun EqVerticalFader(
  spec: EqBandSpec,
  gainDb: Float,
  enabled: Boolean,
  onGainChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val latestGain by rememberUpdatedState(gainDb)
  val latestOnChange by rememberUpdatedState(onGainChange)
  var trackHeightPx by remember { mutableStateOf(1f) }
  val formattedGain = DspMath.formatDb(gainDb)
  val cd = stringResource(R.string.eq_band_cd, spec.label, formattedGain)

  val accentColor =
    when {
      !enabled -> TextMuted
      abs(gainDb) < 0.1f -> ElectricCyan
      gainDb > 0f -> ElectricCyan
      else -> StudioAmber
    }

  Column(
    modifier =
      modifier
        .testTag("eq_fader_${spec.index}")
        .semantics { contentDescription = cd },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Numeric dB pill
    Surface(
      color = StudioObsidian,
      shape = RoundedCornerShape(6.dp),
      border =
        BorderStroke(
          1.dp,
          if (abs(gainDb) > 0.2f && enabled) accentColor.copy(alpha = 0.5f) else StudioBorderSubtle,
        ),
    ) {
      Text(
        text = formattedGain,
        style = MaterialTheme.typography.labelSmall,
        color = if (abs(gainDb) > 0.2f && enabled) accentColor else TextSecondary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
      )
    }

    // Precision Fader Track
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(210.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(StudioObsidian.copy(alpha = 0.65f))
          .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
          .pointerInput(spec.index) {
            detectTapGestures(
              onDoubleTap = { latestOnChange(0f) },
              onTap = { offset ->
                val pad = 18.dp.toPx()
                val usable = (trackHeightPx - pad * 2f).coerceAtLeast(1f)
                val norm = 1f - ((offset.y - pad) / usable).coerceIn(0f, 1f)
                val mapped =
                  DspMath.MIN_EQ_GAIN_DB +
                    norm * (DspMath.MAX_EQ_GAIN_DB - DspMath.MIN_EQ_GAIN_DB)
                latestOnChange(round(mapped * 2f) / 2f)
              },
            )
          }
          .pointerInput(spec.index) {
            detectVerticalDragGestures { change, dragAmount ->
              change.consume()
              val pad = 18.dp.toPx()
              val usable = (trackHeightPx - pad * 2f).coerceAtLeast(1f)
              val dbPerPx = (DspMath.MAX_EQ_GAIN_DB - DspMath.MIN_EQ_GAIN_DB) / usable
              val next =
                (latestGain - dragAmount * dbPerPx).coerceIn(
                  DspMath.MIN_EQ_GAIN_DB,
                  DspMath.MAX_EQ_GAIN_DB,
                )
              latestOnChange(round(next * 2f) / 2f)
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 18.dp)) {
        val cx = size.width / 2f
        val h = size.height
        val midY = h / 2f
        val norm =
          ((gainDb - DspMath.MIN_EQ_GAIN_DB) /
              (DspMath.MAX_EQ_GAIN_DB - DspMath.MIN_EQ_GAIN_DB))
            .coerceIn(0f, 1f)
        val thumbY = h * (1f - norm)

        // Center 0 dB tick
        drawLine(
          color = StudioBorder,
          start = Offset(cx - 12.dp.toPx(), midY),
          end = Offset(cx + 12.dp.toPx(), midY),
          strokeWidth = 1.5.dp.toPx(),
        )

        // Track slot
        drawRoundRect(
          color = StudioModuleElevated,
          topLeft = Offset(cx - 3.dp.toPx(), 0f),
          size = Size(6.dp.toPx(), h),
          cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )

        // Active fill from 0 dB to thumb
        val topFill = minOf(midY, thumbY)
        val fillHeight = abs(thumbY - midY)
        if (fillHeight > 1f) {
          drawRoundRect(
            brush =
              Brush.verticalGradient(
                listOf(accentColor.copy(alpha = 0.9f), accentColor.copy(alpha = 0.45f))
              ),
            topLeft = Offset(cx - 3.dp.toPx(), topFill),
            size = Size(6.dp.toPx(), fillHeight),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
          )
        }

        // Studio fader cap
        val capW = 24.dp.toPx()
        val capH = 14.dp.toPx()
        drawRoundRect(
          color = StudioModuleElevated,
          topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
          size = Size(capW, capH),
          cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
        drawLine(
          color = accentColor,
          start = Offset(cx - capW / 2f + 4.dp.toPx(), thumbY),
          end = Offset(cx + capW / 2f - 4.dp.toPx(), thumbY),
          strokeWidth = 2.dp.toPx(),
        )
      }
    }

    // Center Frequency label
    Text(
      text = spec.label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = TextPrimary,
    )
  }
}

@Composable
fun SavePresetDialog(
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = StudioModuleElevated,
    title = {
      Text(
        text = stringResource(R.string.save_preset_title),
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
      )
    },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        singleLine = true,
        label = { Text(stringResource(R.string.preset_name_hint)) },
        modifier = Modifier.fillMaxWidth().testTag("preset_name_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm(name)
          onDismiss()
        },
        enabled = name.trim().isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioObsidian),
        modifier = Modifier.testTag("confirm_save_preset_button"),
      ) {
        Text(stringResource(R.string.save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel), color = TextSecondary)
      }
    },
  )
}
