package com.stelgen.vlom.frigate

import org.json.JSONObject

/**
 * TASK-05: чистый парсер ответа GET /api/stats Frigate.
 * Не зависит от Android — легко тестируется на JVM.
 */
object FrigateStatsParser {

    fun parse(json: String, baseUrl: String): FrigateStats {
        val root = JSONObject(json)
        val camerasObj = root.optJSONObject("cameras")
            ?: return FrigateStats(emptyList())
        val names = camerasObj.names()
        val cameras = mutableListOf<FrigateCamera>()
        if (names != null) {
            val sorted = (0 until names.length()).map { names.getString(it) }.sorted()
            for (name in sorted) {
                val cam = camerasObj.getJSONObject(name)
                val latestEvent = cam.optJSONObject("latest_event")?.let {
                    parseEvent(it, name)
                }
                val fps = cam.optJSONObject("process")?.optDouble("fps", 0.0) ?: 0.0
                cameras += FrigateCamera(
                    name = name,
                    fps = fps,
                    latestEvent = latestEvent,
                    snapshotUrl = FrigateClient.snapshotPath(baseUrl, name),
                )
            }
        }
        return FrigateStats(cameras)
    }

    private fun parseEvent(obj: JSONObject, camera: String): FrigateEvent {
        return FrigateEvent(
            id = obj.optString("id", ""),
            camera = camera,
            label = obj.optString("label", null).takeIf { it.isNotEmpty() },
            startTime = optLong(obj, "start_time"),
            score = obj.optDouble("score").takeIf { it.isFinite() && it >= 0.0 },
        )
    }

    private fun optLong(obj: JSONObject, key: String): Long? =
        if (obj.has(key) && !obj.isNull(key)) obj.optLong(key) else null
}

data class FrigateStats(val cameras: List<FrigateCamera>)

data class FrigateCamera(
    val name: String,
    val fps: Double,
    val latestEvent: FrigateEvent?,
    val snapshotUrl: String,
)

data class FrigateEvent(
    val id: String,
    val camera: String,
    val label: String?,
    val startTime: Long?,
    val score: Double?,
)
