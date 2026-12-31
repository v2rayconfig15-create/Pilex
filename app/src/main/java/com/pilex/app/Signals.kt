package com.pilex.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

object Engine {
    fun candles(code: String, res: String, count: Int): List<K> {
        val sec = if (res == "D") 86400L else res.toLong() * 60
        val now = System.currentTimeMillis() / 1000
        val con = URL("https://apiv2.nobitex.ir/market/udf/history?symbol=${code.uppercase()}IRT&resolution=$res&from=${now - sec * count}&to=$now").openConnection()
        con.connectTimeout = 10000
        con.readTimeout = 10000
        val j = JSONObject(con.getInputStream().bufferedReader().readText())
        fun v(k: String, i: Int) = j.getJSONArray(k).getDouble(i).toFloat()
        val t = j.getJSONArray("t")
        return List(t.length()) { K(t.getLong(it), v("o", it), v("h", it), v("l", it), v("c", it), v("v", it)) }
            .filter { it.t + sec <= now }
    }

    private fun ema(x: FloatArray, n: Int): FloatArray {
        val r = x.copyOf()
        for (i in 1 until x.size) r[i] = r[i - 1] + (x[i] - r[i - 1]) * 2f / (n + 1)
        return r
    }

    class Series(val k: List<K>) {
        private val close = FloatArray(k.size) { k[it].c }
        val e20 = ema(close, 20)
        val e50 = ema(close, 50)
        private val macd = ema(close, 12).let { f -> val s = ema(close, 26); FloatArray(k.size) { f[it] - s[it] } }
        val hist = ema(macd, 9).let { s -> FloatArray(k.size) { macd[it] - s[it] } }
        val rsi = FloatArray(k.size) { 50f }
        val atr = FloatArray(k.size)

        init {
            var up = 0f
            var down = 0f
            for (i in 1 until k.size) {
                val n = min(i, 14)
                val d = close[i] - close[i - 1]
                up = (up * (n - 1) + max(d, 0f)) / n
                down = (down * (n - 1) + max(-d, 0f)) / n
                if (up + down > 0) rsi[i] = 100 * up / (up + down)
                val tr = max(k[i].h - k[i].l, max(abs(k[i].h - close[i - 1]), abs(k[i].l - close[i - 1])))
                atr[i] = (atr[i - 1] * (n - 1) + tr) / n
            }
        }

        fun trend(i: Int = k.lastIndex) = when {
            k[i].c > e50[i] && e20[i] > e50[i] -> 1
            k[i].c < e50[i] && e20[i] < e50[i] -> -1
            else -> 0
        }

        fun ready(i: Int) = trend(i) == 1 && hist[i] > 0 && rsi[i] in 45f..68f && atr[i] > 0

        fun levels(i: Int): Pair<Float?, Float?> {
            val price = k[i].c
            var sup: Float? = null
            var res: Float? = null
            for (j in max(3, i - 150)..i - 3) {
                val w = k.subList(j - 3, j + 4)
                val h = k[j].h
                val l = k[j].l
                if (w.all { it.h <= h } && h > price && (res == null || h < res)) res = h
                if (w.all { it.l >= l } && l < price && (sup == null || l > sup)) sup = l
            }
            return sup to res
        }

        fun stop(i: Int): Float {
            val s = levels(i).first
            return if (s != null && k[i].c - s < 3 * atr[i]) s - 0.2f * atr[i] else k[i].c - 1.5f * atr[i]
        }
    }

    fun backtest(s: Series): String {
        var stop = 0f
        var target = 0f
        var cost = 0f
        var open = false
        val results = mutableListOf<Float>()
        for (i in 60 until s.k.size) {
            val c = s.k[i]
            if (open) {
                if (c.l <= stop) { results.add(-1 - cost); open = false }
                else if (c.h >= target) { results.add(2 - cost); open = false }
            } else if (s.ready(i)) {
                stop = s.stop(i)
                val risk = c.c - stop
                if (risk > 0) {
                    target = c.c + 2 * risk
                    cost = 0.005f * c.c / risk
                    open = true
                }
            }
        }
        if (results.isEmpty()) return "معامله‌ای پیدا نشد"
        return "${results.size} معامله، برد ${results.count { it > 0 } * 100 / results.size}٪، جمع ${String.format("%.1f", results.sum())}R"
    }
}

class HubActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.layoutDirection = View.LAYOUT_DIRECTION_RTL
        box.setPadding(48, 96, 48, 48)
        listOf(
            "بازار ایران" to IranActivity::class.java,
            "بازار رمزارز و نمودار" to MainActivity::class.java,
            "تحلیل و سیگنال" to SignalActivity::class.java,
            "ابزار معامله‌گری" to ToolsActivity::class.java
        ).forEach { (name, target) ->
            val b = Button(this)
            b.text = name
            b.textSize = 18f
            b.setOnClickListener { startActivity(Intent(this, target)) }
            box.addView(b, LinearLayout.LayoutParams(-1, 200))
        }
        setContentView(box)
    }
}

class SignalActivity : Activity() {
    private lateinit var out: LinearLayout
    private var busy = false
    private val codes = listOf("btc", "eth", "usdt", "bnb", "sol", "xrp", "ada", "doge", "trx", "ltc")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.setPadding(32, 32, 32, 32)
        fun button(s: String, action: () -> Unit) {
            val b = Button(this)
            b.text = s
            b.setOnClickListener { if (!busy) action() }
            root.addView(b)
        }
        button("اسکن همه ارزها (اسکالپ ۱۵ دقیقه)") { scan() }
        button("تاریخچه و عملکرد واقعی") { history() }
        out = LinearLayout(this)
        out.orientation = LinearLayout.VERTICAL
        root.addView(out)
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
        add("تحلیل قاعده‌محور است (مدل هوش مصنوعی نیست) و تضمین سود یا توصیه‌ی سرمایه‌گذاری نیست.")
    }

    private fun add(s: String) {
        val t = TextView(this)
        t.text = s
        t.textSize = 15f
        t.setPadding(0, 24, 0, 24)
        t.setTextIsSelectable(true)
        out.addView(t)
    }

    private fun money(v: Float?) = if (v == null) "—" else String.format(Locale("fa"), "%,.0f", v)

    private fun work(block: () -> Unit) {
        busy = true
        out.removeAllViews()
        add("در حال بررسی…")
        Thread {
            block()
            runOnUiThread { busy = false; add("پایان") }
        }.start()
    }

    private fun scan() = work {
        for (code in codes) {
            val text = runCatching { analyze(code) }.getOrElse { "${code.uppercase()}: داده در دسترس نیست" }
            runOnUiThread { add(text) }
        }
    }

    private fun analyze(code: String): String {
        val s = Engine.Series(Engine.candles(code, "15", 500))
        val i = s.k.lastIndex
        val higher = listOf("۱س" to "60", "۴س" to "240", "روز" to "D")
            .map { it.first to Engine.Series(Engine.candles(code, it.second, 200)).trend() }
        check(i > 60 && System.currentTimeMillis() / 1000 - s.k[i].t < 3600)
        val price = s.k[i].c
        val (sup, res) = s.levels(i)
        val stop = s.stop(i)
        val risk = price - stop
        val word = mapOf(1 to "صعودی", 0 to "خنثی", -1 to "نزولی")
        val frames = "۱۵د ${word[s.trend()]}، " + higher.joinToString("، ") { "${it.first} ${word[it.second]}" }
        val near = res != null && res - price < risk
        val signal = s.ready(i) && higher[0].second >= 0 && higher[1].second >= 0 && risk > 0 && !near
        var text = "◆ ${code.uppercase()}  قیمت ${money(price)}\nروند: $frames\n" +
            "حمایت ${money(sup)} | مقاومت ${money(res)}\n" +
            "RSI ${s.rsi[i].toInt()} | MACD ${if (s.hist[i] > 0) "مثبت" else "منفی"} | EMA20 ${if (s.e20[i] > s.e50[i]) "بالای" else "زیر"} EMA50\n" +
            "بک‌تست همین قاعده (۱۵د، کارمزد ۰٫۵٪، بدون فیلتر تایم بالاتر):\n${Engine.backtest(s)}\n"
        if (!signal) return text + "بدون سیگنال" + if (near) " (مقاومت خیلی نزدیک است)" else ""
        val score = 40 + 15 * higher.count { it.second == 1 } + if (res == null || res - price >= 2 * risk) 15 else 0
        val tp = (1..3).map { price + it * risk }
        text += "✅ احتمال خرید\nورود: ${money(price - 0.3f * s.atr[i])} تا ${money(price)}\nحد ضرر: ${money(stop)}\n" +
            "اهداف: ${tp.joinToString(" / ") { money(it) }}\nریسک به بازده: ۱:۱ / ۱:۲ / ۱:۳\n" +
            "هم‌خوانی شرایط: $score از ۱۰۰ (احتمال برد نیست)\n" +
            "دلیل: قیمت و EMA20 بالای EMA50، MACD مثبت، RSI متعادل، ۱س و ۴س نزولی نیست\n" +
            "ابطال: رسیدن به حد ضرر، نزولی‌شدن ۱س، یا وارد محدوده نشدن تا ۸ کندل"
        Store.edit(this, "signals") { l ->
            if (l.none { it.getString("code") == code && it.getString("status") == "open" })
                l.add(JSONObject().put("code", code).put("time", s.k[i].t + 900).put("entry", price.toDouble())
                    .put("stop", stop.toDouble()).put("target", tp[1].toDouble()).put("score", score).put("status", "open"))
        }
        return text
    }

    private fun history() = work {
        for (x in Store.list(this, "signals").filter { it.getString("status") == "open" }) {
            val candles = runCatching { Engine.candles(x.getString("code"), "60", 720) }.getOrNull() ?: continue
            val after = candles.filter { it.t >= x.getLong("time") }
            val hit = after.firstOrNull { it.l <= x.getDouble("stop") || it.h >= x.getDouble("target") } ?: continue
            val status = if (hit.l <= x.getDouble("stop")) "loss" else "win"
            Store.edit(this, "signals") { l ->
                l.filter { it.getString("code") == x.getString("code") && it.getLong("time") == x.getLong("time") }
                    .forEach { it.put("status", status) }
            }
        }
        val all = Store.list(this, "signals")
        val win = all.count { it.getString("status") == "win" }
        val loss = all.count { it.getString("status") == "loss" }
        val format = SimpleDateFormat("MM/dd HH:mm", Locale.US)
        val names = mapOf("open" to "باز", "win" to "به هدف ۲ رسید", "loss" to "حد ضرر")
        val lines = all.reversed().map {
            "${it.getString("code").uppercase()} ${format.format(Date(it.getLong("time") * 1000))}  ورود ${money(it.getDouble("entry").toFloat())}: ${names[it.getString("status")]}"
        }
        runOnUiThread {
            add("عملکرد واقعی سیگنال‌های ثبت‌شده (تقریبی، با کندل ۱ساعته، بدون کارمزد):\nبرد $win | باخت $loss | جمع ${2 * win - loss}R")
            lines.forEach { add(it) }
        }
    }
}
