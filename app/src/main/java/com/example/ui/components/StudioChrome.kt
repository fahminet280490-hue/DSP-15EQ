package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.dsp.EngineStatus
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioModuleElevated
import com.example.ui.theme.StudioModuleSurface
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioRackSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MasterHeaderBar(
  masterEnabled: Boolean,
  engineStatus: EngineStatus,
  peakDb: Float,
  onToggleMaster: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusColor by
    animateColorAsState(
      targetValue =
        when {
          !masterEnabled -> SignalCrimson
          engineStatus.attached -> SignalEmerald
          else -> StudioAmber
        },
      label = "statusColor",
    )

  val toggleBg by
    animateColorAsState(
      targetValue = if (masterEnabled) ElectricCyan else StudioModuleElevated,
      label = "toggleBg",
    )
  val toggleFg by
    animateColorAsState(
      targetValue = if (masterEnabled) StudioObsidian else TextSecondary,
      label = "toggleFg",
    )

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = StudioRackSurface,
    border = BorderStroke(1.dp, StudioBorder),
    shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier.size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                  Brush.linearGradient(
                    listOf(ElectricCyan.copy(alpha = 0.22f), StudioAmber.copy(alpha = 0.16f))
                  )
                )
                .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.GraphicEq,
              contentDescription = null,
              tint = ElectricCyan,
              modifier = Modifier.size(22.dp),
            )
          }

          Spacer(modifier = Modifier.width(12.dp))

          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Box(
                modifier =
                  Modifier.size(8.dp).clip(CircleShape).background(statusColor)
              )
            }
            Text(
              text =
                if (masterEnabled) engineStatus.detailLabel
                else "Global Processing Bypassed",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        val powerCd = stringResource(R.string.toggle_master_dsp)
        Surface(
          modifier =
            Modifier.testTag("master_power_button")
              .height(48.dp)
              .clip(RoundedCornerShape(14.dp))
              .semantics { contentDescription = powerCd }
              .clickable(role = Role.Switch, onClick = onToggleMaster),
          color = toggleBg,
          shape = RoundedCornerShape(14.dp),
          border =
            BorderStroke(
              1.dp,
              if (masterEnabled) ElectricCyan else StudioBorder,
            ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.PowerSettingsNew,
              contentDescription = null,
              tint = toggleFg,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text =
                if (masterEnabled) stringResource(R.string.master_active)
                else stringResource(R.string.master_bypassed),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = toggleFg,
            )
          }
        }
      }

      // Peak Output LED Telemetry Strip
      PeakMeterStrip(peakDb = peakDb, active = masterEnabled)
    }
  }
}

@Composable
fun PeakMeterStrip(peakDb: Float, active: Boolean, modifier: Modifier = Modifier) {
  val normalized = ((peakDb + 60f) / 60f).coerceIn(0f, 1f)
  val animatedLevel by
    animateFloatAsState(
      targetValue = normalized,
      animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f),
      label = "peakMeter",
    )

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "OUT",
      style = MaterialTheme.typography.labelSmall,
      color = TextMuted,
    )
    Canvas(modifier = Modifier.weight(1f).height(8.dp)) {
      val segments = 28
      val gap = 3.dp.toPx()
      val segWidth = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
      val litCount = (animatedLevel * segments).toInt()
      for (i in 0 until segments) {
        val ratio = i.toFloat() / segments
        val litColor =
          when {
            !active -> TextMuted.copy(alpha = 0.45f)
            ratio > 0.86f -> SignalCrimson
            ratio > 0.68f -> StudioAmber
            else -> ElectricCyan
          }
        val color = if (i < litCount) litColor else StudioModuleElevated
        drawRoundRect(
          color = color,
          topLeft = Offset(i * (segWidth + gap), 0f),
          size = Size(segWidth, size.height),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
      }
    }
    Text(
      text = if (peakDb <= -59f) "-∞ dB" else "%.1f dB".format(peakDb),
      style = MaterialTheme.typography.labelSmall,
      color = if (peakDb > -3f && active) StudioAmber else TextSecondary,
    )
  }
}

@Composable
fun StudioModuleCard(
  modifier: Modifier = Modifier,
  borderColor: Color = StudioBorder,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = StudioModuleSurface,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, borderColor),
    tonalElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      content = content,
    )
  }
}

@Composable
fun StudioParameterSlider(
  label: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  accentColor: Color = ElectricCyan,
  enabled: Boolean = true,
  testTag: String? = null,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = if (enabled) TextPrimary else TextMuted,
      )
      Surface(
        color = StudioModuleElevated,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, StudioBorder),
      ) {
        Text(
          text = valueText,
          style = MaterialTheme.typography.labelMedium,
          color = if (enabled) accentColor else TextMuted,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }
    Slider(
      value = value.coerceIn(valueRange.start, valueRange.endInclusive),
      onValueChange = onValueChange,
      valueRange = valueRange,
      enabled = enabled,
      modifier =
        Modifier.fillMaxWidth()
          .let { if (testTag != null) it.testTag(testTag) else it },
      colors =
        SliderDefaults.colors(
          thumbColor = accentColor,
          activeTrackColor = accentColor,
          inactiveTrackColor = StudioModuleElevated,
          disabledThumbColor = TextMuted,
          disabledActiveTrackColor = TextMuted.copy(alpha = 0.4f),
        ),
    )
  }
}
