package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.dsp.DspSettingsState
import com.example.dsp.EqPreset
import com.example.dsp.LimiterConfig
import com.example.dsp.MbcBandConfig
import com.example.dsp.defaultMbcBands
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dspDataStore: DataStore<Preferences> by preferencesDataStore(name = "pulsedsp_settings")

class DspRepository(private val context: Context) {

  private object Keys {
    val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
    val PREAMP_DB = floatPreferencesKey("preamp_db")
    val BAND_GAINS = stringPreferencesKey("band_gains_json")
    val ACTIVE_PRESET_ID = stringPreferencesKey("active_preset_id")
    val MBC_ENABLED = booleanPreferencesKey("mbc_enabled")
    val MBC_BANDS = stringPreferencesKey("mbc_bands_json")
    val LIMITER_JSON = stringPreferencesKey("limiter_json")
    val BASS_BOOST = intPreferencesKey("bass_boost_strength")
    val STEREO_WIDTH = intPreferencesKey("stereo_width_strength")
    val KEEP_BG_SERVICE = booleanPreferencesKey("keep_background_service")
    val CUSTOM_PRESETS = stringPreferencesKey("custom_presets_json")
  }

  val settingsFlow: Flow<DspSettingsState> =
    context.dspDataStore.data.map { prefs ->
      DspSettingsState(
        masterEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
        preAmpDb = prefs[Keys.PREAMP_DB] ?: 0f,
        bandGainsDb = decodeFloatList(prefs[Keys.BAND_GAINS], 15),
        activePresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: "flat",
        mbcEnabled = prefs[Keys.MBC_ENABLED] ?: false,
        mbcBands = decodeMbcBands(prefs[Keys.MBC_BANDS]),
        limiter = decodeLimiter(prefs[Keys.LIMITER_JSON]),
        bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 0,
        stereoWidthStrength = prefs[Keys.STEREO_WIDTH] ?: 0,
        keepBackgroundService = prefs[Keys.KEEP_BG_SERVICE] ?: true,
        customPresets = decodeCustomPresets(prefs[Keys.CUSTOM_PRESETS]),
      )
    }

  suspend fun saveState(state: DspSettingsState) {
    context.dspDataStore.edit { prefs ->
      prefs[Keys.MASTER_ENABLED] = state.masterEnabled
      prefs[Keys.PREAMP_DB] = state.preAmpDb
      prefs[Keys.BAND_GAINS] = encodeFloatList(state.bandGainsDb)
      prefs[Keys.ACTIVE_PRESET_ID] = state.activePresetId
      prefs[Keys.MBC_ENABLED] = state.mbcEnabled
      prefs[Keys.MBC_BANDS] = encodeMbcBands(state.mbcBands)
      prefs[Keys.LIMITER_JSON] = encodeLimiter(state.limiter)
      prefs[Keys.BASS_BOOST] = state.bassBoostStrength
      prefs[Keys.STEREO_WIDTH] = state.stereoWidthStrength
      prefs[Keys.KEEP_BG_SERVICE] = state.keepBackgroundService
      prefs[Keys.CUSTOM_PRESETS] = encodeCustomPresets(state.customPresets)
    }
  }

  private fun encodeFloatList(values: List<Float>): String {
    val arr = JSONArray()
    values.forEach { arr.put(it.toDouble()) }
    return arr.toString()
  }

  private fun decodeFloatList(json: String?, size: Int): List<Float> {
    if (json.isNullOrBlank()) return List(size) { 0f }
    return runCatching {
      val arr = JSONArray(json)
      List(size) { i -> if (i < arr.length()) arr.getDouble(i).toFloat() else 0f }
    }.getOrElse { List(size) { 0f } }
  }

  private fun encodeMbcBands(bands: List<MbcBandConfig>): String {
    val arr = JSONArray()
    bands.forEach { b ->
      arr.put(
        JSONObject().apply {
          put("id", b.id)
          put("name", b.name)
          put("rangeLabel", b.rangeLabel)
          put("cutoffHz", b.cutoffHz.toDouble())
          put("enabled", b.enabled)
          put("thresholdDb", b.thresholdDb.toDouble())
          put("ratio", b.ratio.toDouble())
          put("attackMs", b.attackMs.toDouble())
          put("releaseMs", b.releaseMs.toDouble())
          put("kneeWidthDb", b.kneeWidthDb.toDouble())
          put("postGainDb", b.postGainDb.toDouble())
        }
      )
    }
    return arr.toString()
  }

  private fun decodeMbcBands(json: String?): List<MbcBandConfig> {
    if (json.isNullOrBlank()) return defaultMbcBands()
    return runCatching {
      val arr = JSONArray(json)
      val defaults = defaultMbcBands()
      List(defaults.size) { i ->
        if (i < arr.length()) {
          val obj = arr.getJSONObject(i)
          defaults[i].copy(
            enabled = obj.optBoolean("enabled", defaults[i].enabled),
            thresholdDb = obj.optDouble("thresholdDb", defaults[i].thresholdDb.toDouble()).toFloat(),
            ratio = obj.optDouble("ratio", defaults[i].ratio.toDouble()).toFloat(),
            attackMs = obj.optDouble("attackMs", defaults[i].attackMs.toDouble()).toFloat(),
            releaseMs = obj.optDouble("releaseMs", defaults[i].releaseMs.toDouble()).toFloat(),
            kneeWidthDb = obj.optDouble("kneeWidthDb", defaults[i].kneeWidthDb.toDouble()).toFloat(),
            postGainDb = obj.optDouble("postGainDb", defaults[i].postGainDb.toDouble()).toFloat(),
          )
        } else {
          defaults[i]
        }
      }
    }.getOrElse { defaultMbcBands() }
  }

  private fun encodeLimiter(l: LimiterConfig): String =
    JSONObject()
      .apply {
        put("enabled", l.enabled)
        put("thresholdDb", l.thresholdDb.toDouble())
        put("ratio", l.ratio.toDouble())
        put("attackMs", l.attackMs.toDouble())
        put("releaseMs", l.releaseMs.toDouble())
        put("postGainDb", l.postGainDb.toDouble())
      }
      .toString()

  private fun decodeLimiter(json: String?): LimiterConfig {
    if (json.isNullOrBlank()) return LimiterConfig()
    return runCatching {
      val obj = JSONObject(json)
      LimiterConfig(
        enabled = obj.optBoolean("enabled", true),
        thresholdDb = obj.optDouble("thresholdDb", -1.0).toFloat(),
        ratio = obj.optDouble("ratio", 10.0).toFloat(),
        attackMs = obj.optDouble("attackMs", 2.0).toFloat(),
        releaseMs = obj.optDouble("releaseMs", 60.0).toFloat(),
        postGainDb = obj.optDouble("postGainDb", 0.0).toFloat(),
      )
    }.getOrElse { LimiterConfig() }
  }

  private fun encodeCustomPresets(presets: List<EqPreset>): String {
    val arr = JSONArray()
    presets.forEach { p ->
      arr.put(
        JSONObject().apply {
          put("id", p.id)
          put("name", p.name)
          put("preAmpDb", p.preAmpDb.toDouble())
          put("bandGains", encodeFloatList(p.bandGainsDb))
        }
      )
    }
    return arr.toString()
  }

  private fun decodeCustomPresets(json: String?): List<EqPreset> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(json)
      List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        EqPreset(
          id = obj.getString("id"),
          name = obj.getString("name"),
          isBuiltIn = false,
          preAmpDb = obj.optDouble("preAmpDb", 0.0).toFloat(),
          bandGainsDb = decodeFloatList(obj.optString("bandGains"), 15),
        )
      }
    }.getOrElse { emptyList() }
  }
}
