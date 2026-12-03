package com.example.ic_jumper

import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ApiClient {

    private const val SEND_URL = "https://foolstack.ru/ic-students/send-data/"
    private const val PROJECT_NAME = "testProject"

    private const val TAG = "ApiClient"

    fun submitScore(name: String, score: Int, onResult: (Boolean) -> Unit = {}) {
        Thread {
            var ok = false
            var conn: HttpURLConnection? = null
            try {
                conn = URL(SEND_URL).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 7000
                conn.readTimeout = 7000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")

                val body = JSONObject()
                    .put("project", PROJECT_NAME)
                    .put("userName", name)
                    .put("userResult", score)
                    .toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val answer = stream?.bufferedReader()?.use { it.readText() } ?: ""
                ok = code in 200..299
                
                Log.d(TAG, "POST $SEND_URL $body -> HTTP $code $answer")
            } catch (e: Exception) {
                Log.w(TAG, "Не удалось отправить результат: ${e.message}")
            } finally {
                conn?.disconnect()
            }
            onResult(ok)
        }.start()
    }
}