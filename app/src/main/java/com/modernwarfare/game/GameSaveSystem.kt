package com.modernwarfare.game

import android.content.Context
import org.json.JSONObject

/** Versioned single-slot local campaign save. */
internal data class GameSaveData(
    val playerX: Float,
    val playerZ: Float,
    val playerYaw: Float,
    val playerPitch: Float,
    val cameraMode: String,
    val reserveAmmo: Int,
    val health: Int,
    val equipmentCharges: Int,
    val inCover: Boolean,
    val objectStates: Map<String, Pair<Boolean, Boolean>>,
    val missionIndex: Int,
    val missionStatus: String,
    val weaponMagazine: Int,
    val weaponReserve: Int,
    val experience: Int = 0,
    val completedMissionIds: Set<String> = emptySet()
)

internal class GameSaveStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("modern_warfare_save_v1", Context.MODE_PRIVATE)

    fun save(data: GameSaveData): Boolean = try {
        val objects = JSONObject()
        data.objectStates.forEach { (id, state) ->
            objects.put(id, JSONObject().put("available", state.first).put("open", state.second))
        }
        val json = JSONObject()
            .put("schema", SCHEMA)
            .put("playerX", data.playerX.toDouble())
            .put("playerZ", data.playerZ.toDouble())
            .put("playerYaw", data.playerYaw.toDouble())
            .put("playerPitch", data.playerPitch.toDouble())
            .put("cameraMode", data.cameraMode)
            .put("reserveAmmo", data.reserveAmmo)
            .put("health", data.health)
            .put("equipmentCharges", data.equipmentCharges)
            .put("inCover", data.inCover)
            .put("objects", objects)
            .put("missionIndex", data.missionIndex)
            .put("missionStatus", data.missionStatus)
            .put("weaponMagazine", data.weaponMagazine)
            .put("weaponReserve", data.weaponReserve)
            .put("experience", data.experience)
            .put("completedMissions", org.json.JSONArray(data.completedMissionIds.toList()))
        preferences.edit().putString(KEY_SAVE, json.toString()).commit()
    } catch (_: Exception) {
        false
    }

    fun load(): GameSaveData? {
        return try {
            val raw = preferences.getString(KEY_SAVE, null) ?: return null
            val json = JSONObject(raw)
            if (json.optInt("schema", -1) !in 1..SCHEMA) return null
            val objectsJson = json.optJSONObject("objects") ?: JSONObject()
            val states = mutableMapOf<String, Pair<Boolean, Boolean>>()
            val keys = objectsJson.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val state = objectsJson.optJSONObject(id) ?: continue
                states[id] = state.optBoolean("available", true) to state.optBoolean("open", false)
            }
            GameSaveData(
                json.optDouble("playerX", 0.0).toFloat().coerceIn(-48f, 48f),
                json.optDouble("playerZ", 12.0).toFloat().coerceIn(-48f, 48f),
                json.optDouble("playerYaw", 0.0).toFloat(),
                json.optDouble("playerPitch", -7.0).toFloat().coerceIn(-72f, 58f),
                json.optString("cameraMode", "THIRD_PERSON"),
                json.optInt("reserveAmmo", 60).coerceIn(0, 9999),
                json.optInt("health", 100).coerceIn(0, 100),
                json.optInt("equipmentCharges", 1).coerceIn(0, 999),
                json.optBoolean("inCover", false),
                states,
                json.optInt("missionIndex", 0).coerceIn(0, 2),
                json.optString("missionStatus", "ACTIVE"),
                json.optInt("weaponMagazine", 30).coerceIn(0, 30),
                json.optInt("weaponReserve", 60).coerceIn(0, 120),
                json.optInt("experience", 0).coerceAtLeast(0),
                json.optJSONArray("completedMissions")?.let { array ->
                    buildSet { for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let(::add) }
                } ?: emptySet()
            )
        } catch (_: Exception) {
            null
        }
    }

    fun clear(): Boolean = preferences.edit().remove(KEY_SAVE).commit()

    companion object {
        private const val KEY_SAVE = "campaign_slot_1"
        private const val SCHEMA = 2
    }
}
