package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiEqRecommendation
import com.example.dsp.DspMath
import com.example.ui.AiAnalysisUiState
import com.example.ui.AiPresetUiState
import com.example.ui.components.EqFrequencyCurveCard
import com.example.ui.components.StudioModuleCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioModuleElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AiTuneScreen(
  aiPresetState: AiPresetUiState,
  aiAnalysisState: AiAnalysisUiState,
  onGeneratePreset: (String) -> Unit,
  onApplyRecommendation: (AiEqRecommendation, Boolean) -> Unit,
  onAnalyzeCurrentEq: (String) -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onNavigateBack)

  var promptText by rememberSaveable { mutableStateOf("") }
  var questionText by rememberSaveable { mutableStateOf("") }
  var appliedFeedback by rememberSaveable { mutableStateOf<String?>(null) }

  val quickPrompts =
    listOf(
      "Harman IEM" to "Clean Harman target curve for balanced in-ear monitors with tight sub-bass",
      "Car Audio" to "Compensate road noise for car speakers with punchy 60Hz bass and clear vocals",
      "Warm Vinyl" to "Warm analog vinyl signature with smooth highs and zero 6kHz harshness",
      "Podcast Voice" to "Crisp spoken word clarity, cut rumble below 100Hz and boost vocal presence",
      "Live Stadium" to "Wide immersive concert hall soundstage with energetic kick and sparkling air",
    )

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    StudioModuleCard {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.AutoAwesome,
          contentDescription = null,
          tint = ElectricCyan,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.ai_tune_title),
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.ai_tune_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        quickPrompts.forEach { (chipLabel, fullPrompt) ->
          Surface(
            modifier =
              Modifier.height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  promptText = fullPrompt
                  appliedFeedback = null
                },
            color = StudioModuleElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StudioBorder),
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 12.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = chipLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = promptText,
        onValueChange = {
          promptText = it
          appliedFeedback = null
        },
        modifier = Modifier.fillMaxWidth().testTag("ai_eq_prompt_input"),
        label = { Text(stringResource(R.string.ai_prompt_hint)) },
        minLines = 2,
        maxLines = 4,
      )

      Spacer(modifier = Modifier.height(10.dp))

      Button(
        onClick = {
          appliedFeedback = null
          onGeneratePreset(promptText)
        },
        enabled = promptText.isNotBlank() && aiPresetState !is AiPresetUiState.Loading,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_generate_button"),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = ElectricCyan,
            contentColor = StudioObsidian,
          ),
      ) {
        if (aiPresetState is AiPresetUiState.Loading) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            color = StudioObsidian,
            strokeWidth = 2.dp,
          )
        } else {
          Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = stringResource(R.string.ai_generate_eq),
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    when (aiPresetState) {
      is AiPresetUiState.Error -> {
        AiErrorBanner(message = aiPresetState.message)
      }

      is AiPresetUiState.Success -> {
        val rec = aiPresetState.recommendation
        StudioModuleCard(borderColor = ElectricCyan.copy(alpha = 0.55f)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = rec.presetName,
              style = MaterialTheme.typography.titleLarge,
              color = ElectricCyan,
            )
            Surface(
              color = StudioModuleElevated,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, StudioBorder),
            ) {
              Text(
                text = "LIM ${DspMath.formatDb(rec.limiterThresholdDb)} dB",
                style = MaterialTheme.typography.labelSmall,
                color = StudioAmber,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = rec.rationale,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
          )

          Spacer(modifier = Modifier.height(10.dp))

          EqFrequencyCurveCard(
            bandGainsDb = rec.bandGainsDb,
            preAmpDb = rec.preAmpDb,
            spectrumBars = emptyList(),
            masterEnabled = true,
          )

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              color = StudioObsidian,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, StudioBorder),
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = "BASS ${rec.bassBoostPercent}%",
                style = MaterialTheme.typography.labelMedium,
                color = StudioAmber,
                modifier = Modifier.padding(10.dp),
              )
            }
            Surface(
              color = StudioObsidian,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, StudioBorder),
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = "WIDTH ${rec.stereoWidthPercent}%",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
                modifier = Modifier.padding(10.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                onApplyRecommendation(rec, false)
                appliedFeedback = "Applied \"${rec.presetName}\" to Global Output"
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("ai_apply_live_button"),
              border = BorderStroke(1.dp, ElectricCyan),
            ) {
              Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.size(4.dp))
              Text(
                text = stringResource(R.string.ai_apply_live),
                color = ElectricCyan,
                maxLines = 1,
              )
            }

            Button(
              onClick = {
                onApplyRecommendation(rec, true)
                appliedFeedback = "Applied & saved \"${rec.presetName}\""
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("ai_apply_save_button"),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = SignalEmerald,
                  contentColor = StudioObsidian,
                ),
            ) {
              Icon(
                imageVector = Icons.Filled.BookmarkAdd,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.size(4.dp))
              Text(
                text = stringResource(R.string.ai_apply_save),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
              )
            }
          }

          appliedFeedback?.let { feedback ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = feedback,
              style = MaterialTheme.typography.labelMedium,
              color = SignalEmerald,
            )
          }
        }
      }

      else -> Unit
    }

    // Streaming Acoustic Curve Diagnostics & Q&A
    StudioModuleCard {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Psychology,
          contentDescription = null,
          tint = StudioAmber,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "DSP Curve Engineer",
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Ask a question or analyze your active 15-band EQ, Pre-Amp, and Limiter settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = questionText,
        onValueChange = { questionText = it },
        modifier = Modifier.fillMaxWidth().testTag("ai_question_input"),
        label = { Text("Optional question (leave blank to audit current EQ)") },
        singleLine = true,
      )

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedButton(
        onClick = { onAnalyzeCurrentEq(questionText) },
        enabled = aiAnalysisState !is AiAnalysisUiState.Loading,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_analyze_button"),
        border = BorderStroke(1.dp, StudioAmber),
      ) {
        if (aiAnalysisState is AiAnalysisUiState.Loading) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            color = StudioAmber,
            strokeWidth = 2.dp,
          )
        } else {
          Text(
            text = stringResource(R.string.ai_analyze_curve),
            color = StudioAmber,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      when (aiAnalysisState) {
        is AiAnalysisUiState.Streaming -> {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            color = StudioObsidian,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StudioBorder),
          ) {
            Text(
              text = aiAnalysisState.text,
              style = MaterialTheme.typography.bodyMedium,
              color = TextPrimary,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        is AiAnalysisUiState.Success -> {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            color = StudioObsidian,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StudioBorder),
          ) {
            Text(
              text = aiAnalysisState.text,
              style = MaterialTheme.typography.bodyMedium,
              color = TextPrimary,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        is AiAnalysisUiState.Error -> {
          Spacer(modifier = Modifier.height(10.dp))
          AiErrorBanner(message = aiAnalysisState.message)
        }

        else -> {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Powered by Firebase AI Logic",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
          )
        }
      }
    }
  }
}

@Composable
private fun AiErrorBanner(message: String) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    color = SignalCrimson.copy(alpha = 0.14f),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.6f)),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.ErrorOutline,
        contentDescription = null,
        tint = SignalCrimson,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary,
      )
    }
  }
}
