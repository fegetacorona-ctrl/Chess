package com.example.chessassist

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View

/** سهم شفاف باهت فوق الرقعة */
class ArrowView(c: Context) : View(c) {
    private var a: PointF? = null
    private var b: PointF? = null
    private var w = 20f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 30, 144, 255); strokeCap = Paint.Cap.ROUND }

    fun show(from: String, to: String, r: RectF, whiteBottom: Boolean) {
        val sq = r.width() / 8
        fun pt(s: String): PointF {
            val f = s[0] - 'a'; val k = s[1] - '1'
            val col = if (whiteBottom) f else 7 - f
            val row = if (whiteBottom) 7 - k else k
            return PointF(r.left + (col + .5f) * sq, r.top + (row + .5f) * sq)
        }
        a = pt(from); b = pt(to); w = sq * 0.14f; visibility = VISIBLE; invalidate()
    }

    fun clear() { a = null; b = null; invalidate() }

    override fun onDraw(c: Canvas) {
        val s = a ?: return; val e = b ?: return
        val dx = e.x - s.x; val dy = e.y - s.y
        val len = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val ux = dx / len; val uy = dy / len
        val head = w * 3f
        val bx = e.x - ux * head; val by = e.y - uy * head
        p.style = Paint.Style.STROKE; p.strokeWidth = w
        c.drawLine(s.x, s.y, bx, by, p)
        p.style = Paint.Style.FILL
        val path = Path().apply {
            moveTo(e.x, e.y)
            lineTo(bx - uy * w * 1.4f, by + ux * w * 1.4f)
            lineTo(bx + uy * w * 1.4f, by - ux * w * 1.4f); close()
        }
        c.drawPath(path, p)
    }
}

/** طبقة لتحديد الرقعة بالسحب */
class SelectView(c: Context, private val done: (RectF) -> Unit) : View(c) {
    private var x0 = 0f; private var y0 = 0f; private var x1 = 0f; private var y1 = 0f
    private val p = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.GREEN }

    private fun rect(): RectF {
        val s = maxOf(Math.abs(x1 - x0), Math.abs(y1 - y0))
        val l = if (x1 >= x0) x0 else x0 - s; val t = if (y1 >= y0) y0 else y0 - s
        return RectF(l, t, l + s, t + s)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; x1 = x0; y1 = y0 }
            MotionEvent.ACTION_MOVE -> { x1 = e.rawX; y1 = e.rawY; invalidate() }
            MotionEvent.ACTION_UP -> { x1 = e.rawX; y1 = e.rawY; done(rect()) }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.argb(40, 0, 0, 0)); c.drawRect(rect(), p)
    }
}
