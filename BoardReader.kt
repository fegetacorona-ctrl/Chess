package com.example.chessassist

import android.graphics.Bitmap
import android.graphics.RectF

/** يقرأ الرقعة بمقارنة أشكال القطع (silhouette) مع قوالب وضع البداية */
object BoardReader {
    private const val S = 16
    private const val THR = 50f
    private const val MIN_PIXELS = 25

    class Templates(val empty: Array<FloatArray>, val masks: List<Pair<Char, BooleanArray>>, val split: Float)

    private fun thumbs(bmp: Bitmap, r: RectF): Array<FloatArray> {
        val sq = r.width() / 8
        return Array(64) { k ->
            val x = (r.left + (k % 8) * sq + sq * .1f).toInt().coerceIn(0, bmp.width - 2)
            val y = (r.top + (k / 8) * sq + sq * .1f).toInt().coerceIn(0, bmp.height - 2)
            val s = (sq * .8f).toInt().coerceAtLeast(2)
            val w = minOf(s, bmp.width - x); val h = minOf(s, bmp.height - y)
            val t = Bitmap.createScaledBitmap(Bitmap.createBitmap(bmp, x, y, w, h), S, S, true)
            val px = IntArray(S * S); t.getPixels(px, 0, S, 0, 0, S, S)
            FloatArray(S * S) { i -> val c = px[i]
                0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255) }
        }
    }

    private fun rank(k: Int, wb: Boolean) = if (wb) 7 - k / 8 else k / 8
    private fun file(k: Int, wb: Boolean) = if (wb) k % 8 else 7 - k % 8
    private fun parity(k: Int, wb: Boolean) = (file(k, wb) + rank(k, wb)) % 2

    fun calibrate(bmp: Bitmap, r: RectF, wb: Boolean): Templates {
        val t = thumbs(bmp, r)
        val sum = Array(2) { FloatArray(S * S) }; val cnt = IntArray(2)
        for (k in 0 until 64) if (rank(k, wb) in 2..5) {
            val p = parity(k, wb); cnt[p]++
            for (i in 0 until S * S) sum[p][i] += t[k][i]
        }
        for (p in 0..1) for (i in 0 until S * S) sum[p][i] /= cnt[p].coerceAtLeast(1)
        val masks = ArrayList<Pair<Char, BooleanArray>>()
        var ws = 0f; var wn = 0; var bs = 0f; var bn = 0
        val back = "rnbqkbnr"
        for (k in 0 until 64) {
            val rk = rank(k, wb)
            if (rk in 2..5) continue
            val type = if (rk == 0 || rk == 7) back[file(k, wb)] else 'p'
            val e = sum[parity(k, wb)]
            val m = BooleanArray(S * S) { Math.abs(t[k][it] - e[it]) > THR }
            masks.add(type to m)
            var s = 0f; var n = 0
            for (i in m.indices) if (m[i]) { s += t[k][i]; n++ }
            if (n > 0) { if (rk < 2) { ws += s / n; wn++ } else { bs += s / n; bn++ } }
        }
        val split = (ws / wn.coerceAtLeast(1) + bs / bn.coerceAtLeast(1)) / 2
        return Templates(sum, masks, split)
    }

    fun fen(bmp: Bitmap, r: RectF, wb: Boolean, tp: Templates): String {
        val t = thumbs(bmp, r)
        val board = Array(8) { CharArray(8) { ' ' } }
        for (k in 0 until 64) {
            val e = tp.empty[parity(k, wb)]
            val m = BooleanArray(S * S) { Math.abs(t[k][it] - e[it]) > THR }
            if (m.count { it } < MIN_PIXELS) continue
            var best = 'p'; var bd = Int.MAX_VALUE
            for ((c, tm) in tp.masks) {
                var d = 0; for (i in m.indices) if (m[i] != tm[i]) d++
                if (d < bd) { bd = d; best = c }
            }
            var s = 0f; var n = 0
            for (i in m.indices) if (m[i]) { s += t[k][i]; n++ }
            board[rank(k, wb)][file(k, wb)] = if (s / n > tp.split) best.uppercaseChar() else best
        }
        val sb = StringBuilder()
        for (rk in 7 downTo 0) {
            var empty = 0
            for (f in 0..7) {
                val c = board[rk][f]
                if (c == ' ') empty++ else { if (empty > 0) sb.append(empty); empty = 0; sb.append(c) }
            }
            if (empty > 0) sb.append(empty)
            if (rk > 0) sb.append('/')
        }
        return sb.toString()
    }
}
