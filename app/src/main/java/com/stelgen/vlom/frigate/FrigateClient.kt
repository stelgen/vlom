package com.stelgen.vlom.frigate

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * TASK-05: клиент Frigate REST API.
 * Консистентно с WeatherApi — только HttpURLConnection, таймауты, никаких новых зависимостей.
 * Все методы бросают IOException при сетевых/HTTP ошибках — обработка "мягкого экрана"
 * лежит на вызывающей стороне (UI).
 */
object FrigateClient {

    private const val TIMEOUT_MS = 8000

    private fun base(baseUrl: String) = baseUrl.trimEnd('/')

    fun statsPath(baseUrl: String) = "${base(baseUrl)}/api/stats"
    fun snapshotPath(baseUrl: String, camera: String) = "${base(baseUrl)}/api/$camera/latest.jpg"
    fun eventsPath(baseUrl: String, limit: Int) = "${base(baseUrl)}/api/events?limit=$limit"
    fun hlsPath(baseUrl: String, camera: String) = "${base(baseUrl)}/api/$camera/hls/playlist.m3u8"

    /** GET строку (JSON). Бросает IOException при ошибке сети или кода вне 200..299. */
    fun getString(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = TIMEOUT_MS
        conn.readTimeout = TIMEOUT_MS
        conn.setRequestProperty("Accept", "application/json")
        conn.instanceFollowRedirects = true
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code for $url")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** GET байты (снапшот). Бросает IOException при ошибке сети или кода вне 200..299. */
    fun getBytes(url: String): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = TIMEOUT_MS
        conn.readTimeout = TIMEOUT_MS
        conn.instanceFollowRedirects = true
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code for $url")
            return conn.inputStream.readBytes()
        } finally {
            conn.disconnect()
        }
    }
}
