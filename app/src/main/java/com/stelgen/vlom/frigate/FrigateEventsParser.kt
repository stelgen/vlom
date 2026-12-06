package com.stelgen.vlom.frigate

import org.json.JSONArray
import org.json.JSONObject

/**
 * TASK-05: чистый парсер ответа GET /api/events Frigate.
 * Ответ Frigate — массив событий напрямую (или объект с полем \"events\").
 * Не зависит от Android — легко тестируется на JVM.
 */
object FrigateEventsParser {

    fun parse(json: String): List<FrigateEvent> {
        val trimmed = json.trimStart()
        val arr: JSONArray
        if (trimmed.startsWith("[")) {
            arr = JSONArray(json)
        } else {
            val root = JSONObject(json)
            arr = root.optJSONArray("events") ?: JSONArray()
        }
        return (0 until arr.length()).mapNotNull { i ->
            parseEvent(arr.getJSONObject(i))
        }
    }

    private fun parseEvent(obj: JSONObject): FrigateEvent {
        return FrigateEvent(
            id = obj.optString("id", ""),
            camera = obj.optString("camera", ""),
            label = obj.optString("label", null).takeIf { it.isNotEmpty() },
            startTime = optLong(obj, "start_time"),
            score = obj.optDouble("score").takeIf { it.isFinite() && it >= 0.0 },
        )
    }

    private fun optLong(obj: JSONObject, key: String): Long? =
        if (obj.has(key) && !obj.isNull(key)) obj.optLong(key) else null
}
