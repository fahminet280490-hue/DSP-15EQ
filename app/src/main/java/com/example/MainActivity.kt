package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.ui.DspTab
import com.example.ui.DspViewModel
import com.example.ui.components.MasterHeaderBar
import com.example.ui.screens.AiTuneScreen
import com.example.ui.screens.AnalyzerRoutingScreen
import com.example.ui.screens.DynamicsScreen
import com.example.ui.screens.EqRackScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.PulseDspTheme
import com.example.ui.theme.StudioModuleElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioRackSurface
import com.example.ui.theme.TextMuted

class MainActivity : ComponentActivity() {

  private val viewModel: DspViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent before any UI, ViewModels, or AI calls
    configureAppCheck(this, intent)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(StudioRackSurface.toArgb()),
      navigationBarStyle = SystemBarStyle.dark(StudioRackSurface.toArgb()),
    )
    setContent {
      PulseDspTheme {
        PulseDspApp(viewModel = viewModel)
      }
    }
  }
}

@Composable
fun PulseDspApp(viewModel: DspViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val aiPresetState by viewModel.aiPresetState.collectAsStateWithLifecycle()
  val aiAnalysisState by viewModel.aiAnalysisState.collectAsStateWithLifecycle()
  var currentTab by rememberSaveable { mutableStateOf(DspTab.EQ_RACK) }

  val audioPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
      onResult = { granted -> viewModel.onAudioCapturePermissionResult(granted) },
    )

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
      onResult = {},
    )

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val navItems =
    listOf(
      Triple(DspTab.EQ_RACK, stringResource(R.string.nav_eq), Icons.Filled.Equalizer to Icons.Outlined.Equalizer),
      Triple(DspTab.DYNAMICS, stringResource(R.string.nav_dynamics), Icons.Filled.Tune to Icons.Outlined.Tune),
      Triple(DspTab.ANALYZER, stringResource(R.string.nav_analyzer), Icons.Filled.Insights to Icons.Outlined.Insights),
      Triple(DspTab.AI_TUNE, stringResource(R.string.nav_ai_tune), Icons.Filled.AutoAwesome to Icons.Outlined.AutoAwesome),
    )

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 720.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = StudioObsidian,
      contentWindowInsets = WindowInsets.safeDrawing,
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = StudioRackSurface) {
            navItems.forEach { (tab, label, icons) ->
              val selected = currentTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = ElectricCyan,
                    selectedTextColor = ElectricCyan,
                    indicatorColor = StudioModuleElevated,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                  ),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(
            containerColor = StudioRackSurface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            navItems.forEach { (tab, label, icons) ->
              val selected = currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = ElectricCyan,
                    selectedTextColor = ElectricCyan,
                    indicatorColor = StudioModuleElevated,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                  ),
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          MasterHeaderBar(
            masterEnabled = uiState.settings.masterEnabled,
            engineStatus = uiState.engineStatus,
            peakDb = uiState.peakDb,
            onToggleMaster = viewModel::toggleMasterEnabled,
          )

          Box(
            modifier = Modifier.weight(1f).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
          ) {
            val contentModifier = Modifier.widthIn(max = 960.dp).fillMaxSize()
            when (currentTab) {
              DspTab.EQ_RACK ->
                EqRackScreen(
                  uiState = uiState,
                  onPreAmpChange = viewModel::setPreAmpDb,
                  onBandChange = viewModel::setBandGain,
                  onApplyPreset = viewModel::applyPreset,
                  onSavePreset = viewModel::saveCustomPreset,
                  onDeleteCustomPreset = viewModel::deleteCustomPreset,
                  onResetFlat = viewModel::resetFlat,
                  modifier = contentModifier,
                )

              DspTab.DYNAMICS ->
                DynamicsScreen(
                  uiState = uiState,
                  onSetMbcEnabled = viewModel::setMbcEnabled,
                  onUpdateMbcBand = viewModel::updateMbcBand,
                  onUpdateLimiter = viewModel::updateLimiter,
                  onSetBassBoost = viewModel::setBassBoost,
                  onSetStereoWidth = viewModel::setStereoWidth,
                  onNavigateBack = { currentTab = DspTab.EQ_RACK },
                  modifier = contentModifier,
                )

              DspTab.ANALYZER ->
                AnalyzerRoutingScreen(
                  uiState = uiState,
                  onRequestAudioPermission = {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  },
                  onSelectTestSignal = viewModel::setTestSignalMode,
                  onToggleBackgroundService = viewModel::setKeepBackgroundService,
                  onRefreshRouting = viewModel::refreshEngine,
                  onNavigateBack = { currentTab = DspTab.EQ_RACK },
                  modifier = contentModifier,
                )

              DspTab.AI_TUNE ->
                AiTuneScreen(
                  aiPresetState = aiPresetState,
                  aiAnalysisState = aiAnalysisState,
                  onGeneratePreset = viewModel::generateAiEqPreset,
                  onApplyRecommendation = viewModel::applyAiRecommendation,
                  onAnalyzeCurrentEq = viewModel::analyzeCurrentEq,
                  onNavigateBack = { currentTab = DspTab.EQ_RACK },
                  modifier = contentModifier,
                )
            }
          }
        }
      }
    }
  }
}
