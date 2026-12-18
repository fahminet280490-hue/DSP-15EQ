package com.example.dsp

import android.content.Context
import com.example.data.DspRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DspEngineHolder private constructor(private val appContext: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  val repository = DspRepository(appContext)
  val globalEngine = GlobalDspEngine(appContext)
  val referencePlayer = ReferenceAudioPlayer()

  private val _settingsState = MutableStateFlow(DspSettingsState())
  val settingsState: StateFlow<DspSettingsState> = _settingsState.asStateFlow()

  @Volatile
  var latestState: DspSettingsState = DspSettingsState()
    private set

  private var started = false

  @Synchronized
  fun ensureStarted() {
    if (started) return
    started = true
    scope.launch {
      val initial = repository.settingsFlow.first()
      latestState = initial
      _settingsState.value = initial
      globalEngine.attach(initial)
      referencePlayer.updateDspState(initial)

      if (initial.keepBackgroundService && initial.masterEnabled) {
        runCatching { DspForegroundService.start(appContext) }
      }

      repository.settingsFlow.collect { updated ->
        latestState = updated
        _settingsState.value = updated
        globalEngine.applyState(updated)
        referencePlayer.updateDspState(updated)
      }
    }
  }

  fun updateSettings(transform: (DspSettingsState) -> DspSettingsState) {
    val next = transform(latestState)
    latestState = next
    _settingsState.value = next
    globalEngine.applyState(next)
    referencePlayer.updateDspState(next)
    scope.launch { repository.saveState(next) }
  }

  fun toggleMasterEnabled() {
    updateSettings { it.copy(masterEnabled = !it.masterEnabled) }
  }

  companion object {
    @Volatile private var instance: DspEngineHolder? = null

    fun getInstance(context: Context): DspEngineHolder =
      instance
        ?: synchronized(this) {
          instance ?: DspEngineHolder(context.applicationContext).also { instance = it }
        }
  }
}
