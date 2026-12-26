package br.alexandre.medidor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import java.util.Calendar

// Today's scores over the hours of the day.
class TodayChart(c: Context) : View(c) {
    var points: List<Pair<Long, Double>> = emptyList()
        set(v) { field = v.sortedBy { it.first }; invalidate() }
    var startHour = 6
    var endHour = 22

    private val dn = resources.displayMetrics.density
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D8DFE5"); strokeWidth = dn }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5B6976"); textSize = 11 * dn }
    private val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2B5F8A"); strokeWidth = 2.4f * dn; style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 1.5f * dn }

    private fun hue(v: Double) = Color.HSVToColor(floatArrayOf((4 + v * 16).toFloat(), 0.62f, 0.78f))

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (230 * dn).toInt())
    }

    override fun onDraw(cv: Canvas) {
        super.onDraw(cv)
        val l = 30 * dn; val r = 8 * dn; val t = 10 * dn; val b = 24 * dn
        val w = width.toFloat(); val h = height.toFloat()

        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val day0 = cal.timeInMillis
        var h0 = startHour; var h1 = if (endHour > startHour) endHour else 24
        points.forEach {
            val ph = ((it.first - day0) / 3_600_000L).toInt()
            if (ph < h0) h0 = ph
            if (ph + 1 > h1) h1 = minOf(24, ph + 1)
        }
        val t0 = day0 + h0 * 3_600_000L
        val span = maxOf(1L, (h1 - h0) * 3_600_000L)
        fun x(ts: Long) = l + (ts - t0).toFloat() / span * (w - l - r)
        fun y(v: Double) = t + (1 - v / 10).toFloat() * (h - t - b)

        // horizontal grid 0..10
        txt.textAlign = Paint.Align.RIGHT
        listOf(0.0, 2.5, 5.0, 7.5, 10.0).forEach { v ->
            cv.drawLine(l, y(v), w - r, y(v), grid)
            val s = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')
            cv.drawText(s, l - 6 * dn, y(v) + 4 * dn, txt)
        }
        // hour labels every few hours
        txt.textAlign = Paint.Align.CENTER
        val step = if (h1 - h0 > 12) 4 else 2
        var hh = h0
        while (hh <= h1) {
            cv.drawText("${hh}h", x(day0 + hh * 3_600_000L), h - 6 * dn, txt)
            hh += step
        }

        if (points.isEmpty()) {
            cv.drawText("Nenhum registro hoje ainda", w / 2, h / 2, txt)
            return
        }
        if (points.size > 1) {
            val p = Path()
            points.forEachIndexed { i, pt ->
                if (i == 0) p.moveTo(x(pt.first), y(pt.second)) else p.lineTo(x(pt.first), y(pt.second))
            }
            cv.drawPath(p, lineP)
        }
        points.forEach { pt ->
            dot.color = hue(pt.second)
            cv.drawCircle(x(pt.first), y(pt.second), 4.5f * dn, dot)
            cv.drawCircle(x(pt.first), y(pt.second), 4.5f * dn, ring)
        }
    }
}
