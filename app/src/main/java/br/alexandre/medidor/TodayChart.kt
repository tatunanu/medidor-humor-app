package br.alexandre.medidor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

// Today's scores. Pinch to zoom (sideways and up/down separately), drag to move, double tap to reset.
// Dots and lines keep the same size at any zoom.
class TodayChart(c: Context) : View(c) {
    var points: List<Pair<Long, Double>> = emptyList()
        set(v) {
            val changed = v.size != field.size
            field = v.sortedBy { it.first }
            if (changed || !touched) fit()
            invalidate()
        }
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
    private val hm = SimpleDateFormat("HH:mm", Locale("pt", "BR"))

    // visible window
    private var x0 = 0.0; private var x1 = 1.0
    private var y0 = 0.0; private var y1 = 10.0
    private var touched = false

    private val padL get() = 36 * dn
    private val padR get() = 10 * dn
    private val padT get() = 10 * dn
    private val padB get() = 24 * dn
    private fun plotW() = maxOf(1f, width - padL - padR)
    private fun plotH() = maxOf(1f, height - padT - padB)

    private fun hue(v: Double) = Color.HSVToColor(floatArrayOf((4 + v.coerceIn(0.0, 10.0) * 16).toFloat(), 0.62f, 0.78f))

    // Frames today's points: from the first to the last entry, and from the lowest to the highest score.
    fun fit() {
        touched = false
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val day0 = cal.timeInMillis.toDouble()
        if (points.size < 2) {
            x0 = day0 + startHour * 3_600_000.0
            x1 = day0 + (if (endHour > startHour) endHour else 24) * 3_600_000.0
            y0 = 0.0; y1 = 10.0
            return
        }
        val a = points.first().first.toDouble(); val b = points.last().first.toDouble()
        val padX = maxOf((b - a) * 0.06, 5 * 60_000.0)
        x0 = a - padX; x1 = b + padX
        val lo = points.minOf { it.second }; val hi = points.maxOf { it.second }
        val padY = maxOf((hi - lo) * 0.15, 0.25)
        y0 = maxOf(0.0, lo - padY); y1 = minOf(10.0, hi + padY)
        if (y1 - y0 < 0.5) { val m = (y0 + y1) / 2; y0 = maxOf(0.0, m - 0.25); y1 = minOf(10.0, y0 + 0.5) }
    }

    private fun clampView() {
        val sx = (x1 - x0).coerceIn(10 * 60_000.0, 24 * 3_600_000.0)
        val cx = (x0 + x1) / 2
        x0 = cx - sx / 2; x1 = cx + sx / 2
        val sy = (y1 - y0).coerceIn(0.1, 12.0)
        val cy = (y0 + y1) / 2
        y0 = cy - sy / 2; y1 = cy + sy / 2
        if (y0 < -1.0) { y1 += -1.0 - y0; y0 = -1.0 }
        if (y1 > 11.0) { y0 -= y1 - 11.0; y1 = 11.0 }
    }

    private val scaler = ScaleGestureDetector(c, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            touched = true
            val fx = if (d.previousSpanX > 20 * dn && d.currentSpanX > 0) d.previousSpanX / d.currentSpanX else 1f
            val fy = if (d.previousSpanY > 20 * dn && d.currentSpanY > 0) d.previousSpanY / d.currentSpanY else 1f
            val px = x0 + (d.focusX - padL) / plotW() * (x1 - x0)
            val py = y1 - (d.focusY - padT) / plotH() * (y1 - y0)
            x0 = px - (px - x0) * fx; x1 = px + (x1 - px) * fx
            y0 = py - (py - y0) * fy; y1 = py + (y1 - py) * fy
            clampView(); invalidate()
            return true
        }
    })

    private val gestures = GestureDetector(c, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            touched = true
            val mx = dx / plotW() * (x1 - x0); val my = dy / plotH() * (y1 - y0)
            x0 += mx; x1 += mx; y0 -= my; y1 -= my
            clampView(); invalidate()
            return true
        }
        override fun onDoubleTap(e: MotionEvent): Boolean {
            fit(); invalidate(); return true
        }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) parent?.requestDisallowInterceptTouchEvent(false)
        scaler.onTouchEvent(e)
        if (!scaler.isInProgress) gestures.onTouchEvent(e)
        return true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (260 * dn).toInt())
    }

    private fun niceStep(span: Double, target: Int, steps: DoubleArray): Double {
        for (s in steps) if (span / s <= target) return s
        return steps.last()
    }

    private fun num(v: Double): String {
        val s = String.format(Locale("pt", "BR"), "%.2f", v).trimEnd('0').trimEnd(',')
        return if (s == "-0") "0" else s
    }

    override fun onDraw(cv: Canvas) {
        super.onDraw(cv)
        val l = padL; val t = padT; val r = width - padR; val bt = height - padB
        fun x(ts: Double) = (l + (ts - x0) / (x1 - x0) * plotW()).toFloat()
        fun y(v: Double) = (t + (y1 - v) / (y1 - y0) * plotH()).toFloat()

        // score grid
        txt.textAlign = Paint.Align.RIGHT
        val ys = niceStep(y1 - y0, 6, doubleArrayOf(0.05, 0.1, 0.2, 0.25, 0.5, 1.0, 2.0, 2.5, 5.0))
        var gv = ceil(y0 / ys) * ys
        while (gv <= y1 + 1e-9) {
            if (gv >= -1e-9 && gv <= 10 + 1e-9) {
                cv.drawLine(l, y(gv), r, y(gv), grid)
                cv.drawText(num(gv), l - 6 * dn, y(gv) + 4 * dn, txt)
            }
            gv += ys
        }
        // time labels
        txt.textAlign = Paint.Align.CENTER
        val minute = 60_000.0
        val xs = niceStep(x1 - x0, 5, doubleArrayOf(5 * minute, 10 * minute, 15 * minute, 30 * minute, 60 * minute, 120 * minute, 240 * minute, 480 * minute))
        val offset = Calendar.getInstance().timeZone.getOffset(x0.toLong()).toDouble()
        var tv = ceil((x0 + offset) / xs) * xs - offset
        while (tv <= x1) {
            val px = x(tv)
            cv.drawLine(px, t, px, bt, grid.apply { alpha = 90 })
            grid.alpha = 255
            cv.drawText(hm.format(Date(tv.toLong())), px, height - 6 * dn, txt)
            tv += xs
        }

        if (points.isEmpty()) {
            cv.drawText("Nenhum registro hoje ainda", (l + r) / 2, (t + bt) / 2, txt)
            return
        }
        cv.save()
        cv.clipRect(l - 6 * dn, t - 6 * dn, r + 6 * dn, bt + 6 * dn)
        if (points.size > 1) {
            val p = Path()
            points.forEachIndexed { i, pt ->
                val px = x(pt.first.toDouble()); val py = y(pt.second)
                if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
            }
            cv.drawPath(p, lineP)
        }
        points.forEach { pt ->
            val px = x(pt.first.toDouble()); val py = y(pt.second)
            dot.color = hue(pt.second)
            cv.drawCircle(px, py, 4.5f * dn, dot)
            cv.drawCircle(px, py, 4.5f * dn, ring)
        }
        cv.restore()
    }
}
