package com.example.chessassist

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** محرك Stockfish عبر خدمة chess-api.com (يحتاج إنترنت) */
object Engine {
    class Move(val from: String, val to: String, val text: String)

    fun best(fen: String): Move? {
        val c = URL("https://chess-api.com/v1").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 20000
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(JSONObject().put("fen", fen).put("depth", 12).toString().toByteArray()) }
        val j = JSONObject(c.inputStream.bufferedReader().readText())
        val f = j.optString("from"); val t = j.optString("to")
        return if (f.length == 2 && t.length == 2) Move(f, t, j.optString("text")) else null
    }
}
