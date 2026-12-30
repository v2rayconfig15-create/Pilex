package com.pilex.app

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.view.View
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class Coin(val code: String, val name: String) {
    var price: Double? = null
    var change: Double? = null
    var volume: Double? = null
    var cap: Double? = null
    var spark = floatArrayOf()
}

object Market {
    var coins = listOf<Coin>()
    var updated = ""

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "pilex")
        return try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
    }

    fun prices(): List<Coin> {
        val list = listOf("btc" to "بیت‌کوین", "eth" to "اتریوم", "usdt" to "تتر",
            "bnb" to "بایننس‌کوین", "sol" to "سولانا", "xrp" to "ریپل", "ada" to "کاردانو",
            "doge" to "دوج‌کوین", "trx" to "ترون", "ltc" to "لایت‌کوین")
            .map { Coin(it.first, it.second) }
        val codes = list.joinToString(",") { it.code }
        val stats = JSONObject(get("https://apiv2.nobitex.ir/market/stats?srcCurrency=$codes&dstCurrency=rls"))
            .getJSONObject("stats")
        for (x in list) {
            val o = stats.optJSONObject("${x.code}-rls") ?: continue
            x.price = o.optString("latest").toDoubleOrNull()?.div(10)
            x.change = o.optString("dayChange").toDoubleOrNull()
            x.volume = o.optString("volumeDst").toDoubleOrNull()?.div(10)
        }
        check(list.any { it.price != null })
        return list
    }

    fun details(list: List<Coin>) {
        try {
            val a = JSONObject(get("https://api.coinlore.net/api/tickers/?start=0&limit=100")).getJSONArray("data")
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val x = list.find { it.code.uppercase() == o.optString("symbol") } ?: continue
                if (x.cap == null) x.cap = o.optString("market_cap_usd").toDoubleOrNull()
            }
        } catch (e: Exception) { }
        val now = System.currentTimeMillis() / 1000
        for (x in list) {
            try {
                val a = JSONObject(get("https://apiv2.nobitex.ir/market/udf/history?symbol=${x.code.uppercase()}IRT&resolution=60&from=${now - 86400}&to=$now"))
                    .getJSONArray("c")
                x.spark = FloatArray(a.length()) { a.getDouble(it).toFloat() }
            } catch (e: Exception) { }
        }
    }
}

class Chart(context: Context, private val data: FloatArray, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    init {
        setOnClickListener {
            val code = Market.coins.find { it.spark === data }?.code ?: "btc"
            context.startActivity(Intent(context, ChartActivity::class.java).putExtra("code", code))
        }
    }

    override fun onDraw(c: Canvas) {
        if (data.size < 2) {
            paint.style = Paint.Style.FILL
            paint.textSize = 28f
            c.drawText("نمودار ›", 4f, height / 2f, paint)
            return
        }
        paint.style = Paint.Style.STROKE
        val min = data.minOf { it }
        val range = (data.maxOf { it } - min).coerceAtLeast(0.0001f)
        val p = Path()
        data.forEachIndexed { i, v ->
            val x = i * width / (data.size - 1f)
            val y = 4f + (height - 8f) * (1 - (v - min) / range)
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        c.drawPath(p, paint)
    }
}
