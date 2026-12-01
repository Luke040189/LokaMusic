package com.lokamusic.player.data

import android.content.Context
import com.lokamusic.player.model.UserPlaylist
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class PlaylistStorage(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadFavoriteIds(): Set<Long> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptySet()
        return try {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) {
                    add(array.getLong(i))
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun saveFavoriteIds(ids: Set<Long>) {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        prefs.edit().putString(KEY_FAVORITES, array.toString()).apply()
    }

    fun loadRecentIds(): List<Long> {
        val raw = prefs.getString(KEY_RECENT, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    add(array.getLong(i))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRecentIds(ids: List<Long>) {
        val array = JSONArray()
        ids.take(MAX_RECENT).forEach { array.put(it) }
        prefs.edit().putString(KEY_RECENT, array.toString()).apply()
    }

    fun loadPlaylists(): List<UserPlaylist> {
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return emptyList()
        return try {
            val root = JSONArray(raw)
            buildList {
                for (i in 0 until root.length()) {
                    val obj = root.getJSONObject(i)
                    val trackArr = obj.optJSONArray("trackIds") ?: JSONArray()
                    val trackIds = buildList {
                        for (j in 0 until trackArr.length()) {
                            add(trackArr.getLong(j))
                        }
                    }
                    add(
                        UserPlaylist(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            trackIds = trackIds,
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun savePlaylists(playlists: List<UserPlaylist>) {
        val root = JSONArray()
        playlists.forEach { playlist ->
            val obj = JSONObject().apply {
                put("id", playlist.id)
                put("name", playlist.name)
                put("createdAtMs", playlist.createdAtMs)
                val trackArr = JSONArray()
                playlist.trackIds.forEach { trackArr.put(it) }
                put("trackIds", trackArr)
            }
            root.put(obj)
        }
        prefs.edit().putString(KEY_PLAYLISTS, root.toString()).apply()
    }

    fun createPlaylist(name: String, initialTrackIds: List<Long> = emptyList()): UserPlaylist {
        return UserPlaylist(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            trackIds = initialTrackIds.distinct(),
            createdAtMs = System.currentTimeMillis()
        )
    }

    fun loadAudioEffects(): SavedAudioEffects {
        val raw = prefs.getString(KEY_AUDIO_EFFECTS, null) ?: return SavedAudioEffects()
        return try {
            val obj = JSONObject(raw)
            val bandsArr = obj.optJSONArray("bandLevelsMb") ?: JSONArray()
            val bands = buildList {
                for (i in 0 until bandsArr.length()) {
                    add(bandsArr.getInt(i).toShort())
                }
            }
            SavedAudioEffects(
                isEnabled = obj.optBoolean("isEnabled", false),
                currentPreset = obj.optInt("currentPreset", -1),
                bandLevelsMb = bands,
                bassBoostStrength = obj.optInt("bassBoostStrength", 0)
            )
        } catch (_: Exception) {
            SavedAudioEffects()
        }
    }

    fun saveAudioEffects(effects: SavedAudioEffects) {
        val obj = JSONObject().apply {
            put("isEnabled", effects.isEnabled)
            put("currentPreset", effects.currentPreset)
            put("bassBoostStrength", effects.bassBoostStrength)
            val arr = JSONArray()
            effects.bandLevelsMb.forEach { arr.put(it.toInt()) }
            put("bandLevelsMb", arr)
        }
        prefs.edit().putString(KEY_AUDIO_EFFECTS, obj.toString()).apply()
    }

    data class SavedAudioEffects(
        val isEnabled: Boolean = false,
        val currentPreset: Int = -1,
        val bandLevelsMb: List<Short> = emptyList(),
        val bassBoostStrength: Int = 0
    )

    companion object {
        private const val PREFS_NAME = "lokamusic_storage"
        private const val KEY_FAVORITES = "favorite_track_ids"
        private const val KEY_RECENT = "recent_track_ids"
        private const val KEY_PLAYLISTS = "user_playlists"
        private const val KEY_AUDIO_EFFECTS = "audio_effects"
        private const val MAX_RECENT = 30
    }
}
