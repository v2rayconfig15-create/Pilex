package com.pilex.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class IranActivity : Activity() {
    private var dark = true
    private var fg = 0
    private var surface = 0
    private val gold = Color.parseColor("#D4A23C")
    private lateinit var prices: LinearLayout
    private lateinit var history: LinearLayout
    private lateinit var status: TextView
    private lateinit var gramPrice: EditText
    private var usdt: Double? = null

    private val items = listOf(
        "GOLD_18K_IRR" to "طلای ۱۸ عیار (گرم)", "GOLD_24K_IRR" to "طلای ۲۴ عیار (گرم)",
        "GOLD_MESGHAL_IRR" to "مثقال طلا", "COIN_EMAMI_IRR" to "سکه امامی",
        "COIN_HALF_IRR" to "نیم‌سکه", "COIN_QUARTER_IRR" to "ربع‌سکه",
        "USD_IRR_FREE" to "دلار آزاد", "EUR_IRR_FREE" to "یورو", "USDT_IRR" to "تتر (TGJU)"
    )
    private val bases = listOf(
        "https://iran-market.github.io/data/",
        "https://cdn.jsdelivr.net/gh/iran-market/iran-market.github.io@main/data/"
    )

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        dark = getSharedPreferences("pilex", MODE_PRIVATE).getBoolean("dark", true)
        fg = if (dark) Color.WHITE else Color.parseColor("#0D1630")
        surface = if (dark) Color.parseColor("#101A33") else Color.WHITE
        val root = column()
        root.setPadding(32, 32, 32, 32)
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.parseColor(if (dark) "#05070D" else "#F4F5F9"))
        scroll.addView(root)

        root.addView(text("بازار ایران", 26f, gold))
        root.addView(button("بازار رمزارز و نمودار حرفه‌ای ›") { startActivity(Intent(this, MainActivity::class.java)) })
        status = text("", 12f)
        root.addView(status)
        root.addView(button("به‌روزرسانی") { load() })
        prices = column()
        root.addView(prices)
        history = column()
        root.addView(history)
        calculator(root)
        setContentView(scroll)
        load()
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "pilex")
        return try {
            check(c.responseCode == 200)
            c.inputStream.bufferedReader().readText()
        } finally { c.disconnect() }
    }

    private fun data(path: String) =
        runCatching { get(bases[0] + path) }.getOrElse { get(bases[1] + path) }

    private fun load() {
        status.text = "در حال دریافت…"
        Thread {
            val live = runCatching {
                JSONObject(get("https://apiv2.nobitex.ir/market/stats?srcCurrency=usdt&dstCurrency=rls"))
                    .getJSONObject("stats").getJSONObject("usdt-rls").getString("latest").toDouble() / 10
            }.getOrNull()
            val result = runCatching {
                val d = JSONObject(data("latest-toman.json")).getJSONObject("data")
                val map = mutableMapOf<String, JSONObject>()
                val cats = d.getJSONObject("categories")
                for (key in cats.keys()) {
                    val a = cats.getJSONArray(key)
                    for (i in 0 until a.length()) a.getJSONObject(i).let { map[it.getString("symbol")] = it }
                }
                d.optString("generated_at_jalali") to map
            }.getOrNull()
            runOnUiThread { show(result, live) }
        }.start()
    }

    private fun show(result: Pair<String, Map<String, JSONObject>>?, live: Double?) {
        usdt = live
        prices.removeAllViews()
        prices.addView(card("تتر لحظه‌ای (نوبیتکس)", usdt?.let { "${money(it)} تومان" } ?: "در دسترس نیست"))
        if (result == null) {
            status.text = "منبع طلا و ارز در دسترس نیست."
            return
        }
        val (time, map) = result
        status.text = "آخرین به‌روزرسانی منبع: $time"
        for ((symbol, name) in items) {
            val o = map[symbol]
            val price = o?.optDouble("price", Double.NaN) ?: Double.NaN
            if (o == null || price.isNaN()) {
                prices.addView(card(name, "در دسترس نیست"))
                continue
            }
            val change = o.optDouble("change_pct", 0.0)
            val old = if (o.optBoolean("stale")) " (قدیمی)" else ""
            val c = card(name, "${money(price)} تومان   \u200E${String.format(Locale("fa"), "%+.2f٪", change)}\n${o.optString("timestamp_jalali")}$old")
            c.setOnClickListener { loadHistory(symbol, name, price) }
            prices.addView(c)
            if (symbol == "GOLD_18K_IRR" && gramPrice.text.isEmpty()) gramPrice.setText(price.toLong().toString())
        }
    }

    private fun loadHistory(symbol: String, name: String, now: Double) {
        history.removeAllViews()
        history.addView(text("در حال دریافت تاریخچه‌ی $name…", 14f))
        Thread {
            val rows = runCatching {
                val a = JSONObject(data("history/$symbol.json")).getJSONArray("data")
                (maxOf(0, a.length() - 90) until a.length()).map {
                    val o = a.getJSONObject(it)
                    o.getString("date_jalali") to o.getDouble("close")
                }
            }.getOrNull()
            runOnUiThread {
                history.removeAllViews()
                if (rows.isNullOrEmpty()) {
                    history.addView(text("تاریخچه در دسترس نیست.", 14f))
                } else {
                    val scale = if (rows.last().second / now > 5) 10.0 else 1.0
                    history.addView(text("نمودار $name (حداکثر ۹۰ روز)", 18f, gold))
                    val values = rows.map { (it.second / scale).toFloat() }.toFloatArray()
                    val chart = Chart(this, values, gold)
                    chart.setOnClickListener(null)
                    history.addView(chart, LinearLayout.LayoutParams(-1, 400))
                    history.addView(text("کمترین ${money(values.minOf { it }.toDouble())}  |  بیشترین ${money(values.maxOf { it }.toDouble())}", 13f))
                    for ((date, close) in rows.takeLast(10).reversed()) history.addView(text("$date : ${money(close / scale)}", 14f))
                }
            }
        }.start()
    }

    private fun calculator(root: LinearLayout) {
        root.addView(text("ماشین‌حساب طلا", 20f, gold))
        val weight = input(root, "وزن (گرم)", "")
        gramPrice = input(root, "قیمت هر گرم (تومان)", "")
        val wage = input(root, "اجرت (٪)", "")
        val profit = input(root, "سود فروشنده (٪)", "7")
        val tax = input(root, "مالیات روی اجرت و سود (٪)", "10")
        val out = text("", 16f, gold)
        root.addView(out)
        watch(listOf(weight, gramPrice, wage, profit, tax)) {
            val base = num(weight) * num(gramPrice)
            val w = base * num(wage) / 100
            val p = (base + w) * num(profit) / 100
            val t = (w + p) * num(tax) / 100
            out.text = "طلای خام: ${money(base)}\nاجرت: ${money(w)}\nسود: ${money(p)}\nمالیات: ${money(t)}\nجمع: ${money(base + w + p + t)} تومان"
        }
        root.addView(text("تبدیل گرم به مثقال", 20f, gold))
        val grams = input(root, "گرم", "")
        val result = text("", 16f)
        root.addView(result)
        watch(listOf(grams)) {
            result.text = String.format(Locale("fa"), "%.4f مثقال", num(grams) / 4.6083)
        }
    }

    private fun input(root: LinearLayout, hint: String, value: String): EditText {
        root.addView(text(hint, 13f))
        val e = EditText(this)
        e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        e.setText(value)
        e.setTextColor(fg)
        root.addView(e)
        return e
    }

    private fun watch(list: List<EditText>, update: () -> Unit) {
        for (e in list) e.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = update()
        })
    }

    private fun num(e: EditText) = e.text.toString()
        .map { if (it.isDigit()) Character.digit(it, 10).toString() else if (it == '٫') "." else it.toString() }
        .joinToString("").toDoubleOrNull() ?: 0.0

    private fun money(v: Double) = String.format(Locale("fa"), "%,.0f", v)

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun text(s: String, size: Float, color: Int = fg) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        setPadding(0, 12, 0, 12)
    }

    private fun card(title: String, body: String): LinearLayout {
        val c = column()
        c.background = GradientDrawable().apply { setColor(surface); cornerRadius = 48f }
        c.setPadding(40, 24, 40, 24)
        c.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 }
        c.addView(text(title, 14f, gold))
        c.addView(text(body, 17f))
        return c
    }

    private fun button(title: String, action: () -> Unit) =
        card(title, "").apply { removeViewAt(1); setOnClickListener { action() } }
}
