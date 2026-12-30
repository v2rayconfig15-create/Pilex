package com.pilex.app

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.widget.*
import org.json.JSONObject
import java.net.URL
import kotlin.math.*

class K(val t: Long, val o: Float, val h: Float, val l: Float, var c: Float, val v: Float)

private fun sma(x: FloatArray, n: Int) = FloatArray(x.size) { i ->
    if (i < n - 1) Float.NaN else { var s = 0f; for (j in i - n + 1..i) s += x[j]; s / n }
}

private fun ema(x: FloatArray, n: Int): FloatArray {
    val r = x.copyOf()
    for (i in 1 until x.size) r[i] = r[i - 1] + (x[i] - r[i - 1]) * 2f / (n + 1)
    return r
}

class ProView(context: Context, private val dark: Boolean) : View(context) {
    var data = listOf<K>()
        set(value) { field = value; offset = 0f; lines.clear(); invalidate() }
    var type = 0
    var pane = 1
    val overlays = mutableSetOf<String>()
    private var count = 80f
    private var offset = 0f
    private val lines = mutableListOf<Float>()
    private var top = 0f
    private var bottom = 1f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val green = Color.parseColor("#22C55E")
    private val red = Color.parseColor("#EF4444")
    private val gold = Color.parseColor("#E8B84B")

    private val zoom = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            count = (count / d.scaleFactor).coerceIn(20f, 300f)
            invalidate()
            return true
        }
    })
    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(a: MotionEvent?, b: MotionEvent, dx: Float, dy: Float): Boolean {
            if (!zoom.isInProgress) offset = (offset - dx / width * count).coerceIn(0f, max(0f, data.size - count))
            invalidate()
            return true
        }
        override fun onLongPress(e: MotionEvent) {
            val h = height * 0.6f
            if (e.y < h) lines.add(top - e.y / h * (top - bottom))
            invalidate()
        }
        override fun onDoubleTap(e: MotionEvent): Boolean { lines.clear(); invalidate(); return true }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        zoom.onTouchEvent(e)
        gestures.onTouchEvent(e)
        return true
    }

    override fun onDraw(cv: Canvas) {
        if (data.isEmpty()) return
        val n = data.size
        val end = (n - offset.toInt()).coerceIn(1, n)
        val start = max(0, end - count.toInt())
        val step = width / count
        val close = FloatArray(n) { data[it].c }
        fun x(i: Int) = (i - start + 0.5f) * step

        val extra = mutableListOf<Pair<FloatArray, Int>>()
        if ("SMA" in overlays) extra.add(sma(close, 20) to Color.CYAN)
        if ("EMA" in overlays) extra.add(ema(close, 50) to Color.MAGENTA)
        if ("BB" in overlays) {
            val mid = sma(close, 20)
            val sd = FloatArray(n) { i ->
                if (i < 19) Float.NaN else { var s = 0f; for (j in i - 19..i) s += (close[j] - mid[i]).pow(2); sqrt(s / 20) }
            }
            extra.add(FloatArray(n) { mid[it] + 2 * sd[it] } to gold)
            extra.add(FloatArray(n) { mid[it] - 2 * sd[it] } to gold)
        }
        if ("VWAP" in overlays) {
            var day = -1L
            var pv = 0f
            var vol = 0f
            extra.add(FloatArray(n) {
                val k = data[it]
                if (k.t / 86400 != day) { day = k.t / 86400; pv = 0f; vol = 0f }
                pv += (k.h + k.l + k.c) / 3 * k.v
                vol += k.v
                if (vol > 0) pv / vol else k.c
            } to Color.parseColor("#3B82F6"))
        }

        top = -Float.MAX_VALUE
        bottom = Float.MAX_VALUE
        for (i in start until end) {
            top = max(top, data[i].h)
            bottom = min(bottom, data[i].l)
            for ((s, _) in extra) if (!s[i].isNaN()) { top = max(top, s[i]); bottom = min(bottom, s[i]) }
        }
        if (top <= bottom) top = bottom + 1
        val ph = height * 0.6f
        fun y(v: Float) = (top - v) / (top - bottom) * ph

        fun series(s: FloatArray, color: Int, fy: (Float) -> Float) {
            val path = Path()
            var open = false
            for (i in start until end) {
                if (s[i].isNaN()) continue
                if (open) path.lineTo(x(i), fy(s[i])) else path.moveTo(x(i), fy(s[i]))
                open = true
            }
            p.color = color
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f
            cv.drawPath(path, p)
        }

        var vmax = 0.000001f
        for (i in start until end) vmax = max(vmax, data[i].v)
        for (i in start until end) {
            val k = data[i]
            p.color = if (k.c >= k.o) green else red
            p.style = Paint.Style.FILL
            p.strokeWidth = 2f
            val w = step * 0.35f
            if (type == 0) {
                cv.drawLine(x(i), y(k.h), x(i), y(k.l), p)
                cv.drawRect(x(i) - w, y(max(k.o, k.c)), x(i) + w, y(min(k.o, k.c)) + 1, p)
            } else if (type == 2) {
                cv.drawRect(x(i) - w, y(k.c), x(i) + w, ph, p)
            }
            cv.drawRect(x(i) - w, height * (0.76f - 0.14f * k.v / vmax), x(i) + w, height * 0.76f, p)
        }
        if (type == 1) series(close, gold, ::y)
        for ((s, color) in extra) series(s, color, ::y)

        val base = height * 0.79f
        val hh = height - base
        fun osc(v: Float) = base + (100 - v) / 100 * hh
        var title = ""
        if (pane == 1) {
            var up = 0f
            var down = 0f
            val r = FloatArray(n) { Float.NaN }
            for (i in 1 until n) {
                val d = close[i] - close[i - 1]
                val m = min(i, 14)
                up = (up * (m - 1) + max(d, 0f)) / m
                down = (down * (m - 1) + max(-d, 0f)) / m
                if (i >= 14) r[i] = if (up + down == 0f) 50f else 100 * up / (up + down)
            }
            series(r, gold, ::osc)
            title = "RSI 14"
        } else if (pane == 2) {
            val fast = ema(close, 12)
            val slow = ema(close, 26)
            val macd = FloatArray(n) { fast[it] - slow[it] }
            val signal = ema(macd, 9)
            var m = 0.000001f
            for (i in start until end) m = max(m, max(abs(macd[i]), abs(signal[i])))
            val fy = { v: Float -> base + hh / 2 - v / m * hh / 2 }
            series(macd, Color.CYAN, fy)
            series(signal, gold, fy)
            title = "MACD 12,26,9"
        } else if (pane == 3) {
            val k = FloatArray(n) { i ->
                if (i < 13) Float.NaN else {
                    var hi = data[i].h
                    var lo = data[i].l
                    for (j in i - 13..i) { hi = max(hi, data[j].h); lo = min(lo, data[j].l) }
                    if (hi == lo) 50f else 100 * (close[i] - lo) / (hi - lo)
                }
            }
            series(k, Color.CYAN, ::osc)
            series(sma(k, 3), gold, ::osc)
            title = "Stochastic 14,3"
        }

        p.style = Paint.Style.FILL
        p.textSize = 12 * resources.displayMetrics.scaledDensity
        p.color = if (dark) Color.WHITE else Color.BLACK
        cv.drawText(title, 8f, base + p.textSize, p)
        cv.drawText(String.format("%,.0f", top), 8f, p.textSize, p)
        cv.drawText(String.format("%,.0f", bottom), 8f, ph, p)
        p.strokeWidth = 2f
        for (v in lines) if (v in bottom..top) {
            p.color = gold
            cv.drawLine(0f, y(v), width.toFloat(), y(v), p)
            cv.drawText(String.format("%,.0f", v), width * 0.75f, y(v) - 4, p)
        }
    }
}

class ChartActivity : Activity() {
    private lateinit var view: ProView
    private lateinit var info: TextView
    private var code = "btc"
    private var frame = "60"
    private var request = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val dark = getSharedPreferences("pilex", MODE_PRIVATE).getBoolean("dark", true)
        code = intent.getStringExtra("code") ?: "btc"
        val fg = if (dark) Color.WHITE else Color.BLACK
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor(if (dark) "#05070D" else "#F4F5F9"))
        info = TextView(this)
        info.setTextColor(fg)
        info.setPadding(24, 16, 24, 16)
        view = ProView(this, dark)

        fun bar(names: List<String>, on: (Int) -> Boolean, tap: (Int) -> Unit) {
            val row = LinearLayout(this)
            val chips = names.map { TextView(this).apply { text = it; textSize = 15f; setPadding(32, 20, 32, 20) } }
            fun paint() = chips.forEachIndexed { i, t -> t.setTextColor(if (on(i)) Color.parseColor("#E8B84B") else fg) }
            chips.forEachIndexed { i, t -> t.setOnClickListener { tap(i); paint(); view.invalidate() }; row.addView(t) }
            paint()
            val scroll = HorizontalScrollView(this)
            scroll.addView(row)
            root.addView(scroll)
        }

        val frames = listOf("1", "5", "15", "30", "60", "240", "D", "W")
        bar(listOf("۱د", "۵د", "۱۵د", "۳۰د", "۱س", "۴س", "روز", "هفته"), { frames[it] == frame }) { frame = frames[it]; load() }
        bar(listOf("کندل", "خطی", "میله‌ای"), { view.type == it }) { view.type = it }
        val names = listOf("SMA", "EMA", "BB", "VWAP")
        bar(names, { names[it] in view.overlays }) { if (!view.overlays.remove(names[it])) view.overlays.add(names[it]) }
        bar(listOf("بدون اندیکاتور", "RSI", "MACD", "Stoch"), { view.pane == it }) { view.pane = it }
        root.addView(info)
        root.addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        load()
    }

    private fun load() {
        val id = ++request
        val f = frame
        view.data = listOf()
        info.text = "در حال دریافت…"
        Thread {
            val result = runCatching { fetch(f) }
            runOnUiThread {
                if (id == request) {
                    view.data = result.getOrDefault(listOf())
                    info.text = if (view.data.isEmpty()) "داده‌ای از نوبیتکس دریافت نشد."
                    else "${code.uppercase()} تومان. نگه‌داشتن: خط افقی، دو ضربه: حذف"
                }
            }
        }.start()
    }

    private fun fetch(f: String): List<K> {
        val weekly = f == "W"
        val seconds = if (weekly || f == "D") 86400L else f.toLong() * 60
        val now = System.currentTimeMillis() / 1000
        val c = URL("https://apiv2.nobitex.ir/market/udf/history?symbol=${code.uppercase()}IRT&resolution=${if (weekly) "D" else f}&from=${now - seconds * 500}&to=$now").openConnection()
        c.connectTimeout = 10000
        c.readTimeout = 10000
        val j = JSONObject(c.getInputStream().bufferedReader().readText())
        val t = j.getJSONArray("t")
        fun value(key: String, i: Int) = j.getJSONArray(key).getDouble(i).toFloat()
        val list = List(t.length()) { K(t.getLong(it), value("o", it), value("h", it), value("l", it), value("c", it), value("v", it)) }
        if (!weekly) return list
        return list.groupBy { (it.t / 86400 + 5) / 7 }.values.map { w ->
            K(w[0].t, w[0].o, w.maxOf { it.h }, w.minOf { it.l }, w.last().c, w.sumOf { it.v.toDouble() }.toFloat())
        }
    }
}
