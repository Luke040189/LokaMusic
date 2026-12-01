package com.lokamusic.player.data

import android.content.Context
import android.content.SharedPreferences
import com.lokamusic.player.model.AppSettings
import com.lokamusic.player.model.AudioOutputMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object AppSettingsManager {

    private const val PREFS_NAME = "lokamusic_settings"
    private const val KEY_SETTINGS_JSON = "settings_json"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        _settings.value = loadFromPrefs(sp)
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs?.let { saveToPrefs(it, next) }
    }

    private fun loadFromPrefs(sp: SharedPreferences): AppSettings {
        val raw = sp.getString(KEY_SETTINGS_JSON, null) ?: return AppSettings()
        return try {
            val obj = JSONObject(raw)
            val includedArr = obj.optJSONArray("includedFolderPaths") ?: JSONArray()
            val excludedArr = obj.optJSONArray("excludedFolderPaths") ?: JSONArray()
            val included = buildSet {
                for (i in 0 until includedArr.length()) {
                    add(includedArr.getString(i))
                }
            }
            val excluded = buildSet {
                for (i in 0 until excludedArr.length()) {
                    add(excludedArr.getString(i))
                }
            }
            val modeName = obj.optString("audioOutputMode", AudioOutputMode.HI_RES_AUTO.name)
            val outputMode = AudioOutputMode.entries.firstOrNull { it.name == modeName }
                ?: AudioOutputMode.HI_RES_AUTO

            AppSettings(
                scanAllFolders = obj.optBoolean("scanAllFolders", true),
                includedFolderPaths = included,
                excludedFolderPaths = excluded,
                minDurationSeconds = obj.optInt("minDurationSeconds", 5).coerceIn(0, 600),
                audioOutputMode = outputMode,
                preferFfmpegDecoder = obj.optBoolean("preferFfmpegDecoder", true),
                audioOffloadEnabled = obj.optBoolean("audioOffloadEnabled", false),
                skipSilenceEnabled = obj.optBoolean("skipSilenceEnabled", false),
                bitPerfectUsbDac = obj.optBoolean("bitPerfectUsbDac", true),
                customLyricsFolderUri = obj.optString("customLyricsFolderUri", "").ifBlank { null }
            )
        } catch (_: Exception) {
            AppSettings()
        }
    }

    private fun saveToPrefs(sp: SharedPreferences, settings: AppSettings) {
        val obj = JSONObject().apply {
            put("scanAllFolders", settings.scanAllFolders)
            put("includedFolderPaths", JSONArray(settings.includedFolderPaths.toList()))
            put("excludedFolderPaths", JSONArray(settings.excludedFolderPaths.toList()))
            put("minDurationSeconds", settings.minDurationSeconds)
            put("audioOutputMode", settings.audioOutputMode.name)
            put("preferFfmpegDecoder", settings.preferFfmpegDecoder)
            put("audioOffloadEnabled", settings.audioOffloadEnabled)
            put("skipSilenceEnabled", settings.skipSilenceEnabled)
            put("bitPerfectUsbDac", settings.bitPerfectUsbDac)
            put("customLyricsFolderUri", settings.customLyricsFolderUri ?: "")
        }
        sp.edit().putString(KEY_SETTINGS_JSON, obj.toString()).apply()
    }
}
