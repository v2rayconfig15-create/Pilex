package com.pilex.app

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.URL
import java.util.Locale

class HubActivity : Activity() {
    private val gold = Color.parseColor("#E8B84B")
    private val muted = Color.parseColor("#8C96B0")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val root = column()
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.setPadding(dp(16), dp(24), dp(16), dp(24))

        val hero = card("#1B2A5C", "#0B1228")
        hero.addView(text("PILEX", 34f, gold))
        hero.addView(text("دیده‌بان بازار طلا، ارز و رمزارز", 13f, muted))
        root.addView(hero, params(-1))

        val stats = LinearLayout(this)
        val btc = stat(stats, "بیت‌کوین")
        val usdt = stat(stats, "تتر")
        val fear = stat(stats, "ترس و طمع")
        root.addView(stats)

        val menu = listOf(
            Triple("بازار ایران", "طلا، سکه، دلار", IranActivity::class.java),
            Triple("بازار رمزارز", "قیمت و نمودار", MainActivity::class.java),
            Triple("تحلیل و سیگنال", "چند تایم‌فریم", SignalActivity::class.java),
            Triple("ابزار معامله", "هشدار و ژورنال", ToolsActivity::class.java)
        )
        var line = LinearLayout(this)
        menu.forEachIndexed { i, (name, sub, target) ->
            if (i % 2 == 0) { line = LinearLayout(this); root.addView(line) }
            val c = card("#16234A", "#0C1228")
            c.addView(Icon(this, i, gold), LinearLayout.LayoutParams(dp(34), dp(34)))
            c.addView(text(name, 17f, Color.WHITE))
            c.addView(text(sub, 12f, muted))
            c.setOnClickListener { startActivity(Intent(this, target)) }
            line.addView(c, params(0))
            c.alpha = 0f
            c.animate().alpha(1f).setStartDelay(i * 80L).setDuration(300).start()
        }
        button(root, "مقایسه استراتژی‌ها (بیت‌کوین ۱ ساعته)") { compare() }
        button(root, "انتخاب دارایی‌های ویجت") { pickAssets() }
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        Thread {
            val q = runCatching { Store.quotes(listOf("btc", "usdt")) }.getOrNull()
            val f = runCatching {
                val c = URL("https://api.alternative.me/fng/").openConnection()
                c.connectTimeout = 8000
                c.readTimeout = 8000
                JSONObject(c.getInputStream().bufferedReader().readText()).getJSONArray("data").getJSONObject(0).getString("value")
            }.getOrNull()
            runOnUiThread {
                btc.text = q?.get("btc")?.first?.let { String.format(Locale("fa"), "%,.0f م", it / 1e6) } ?: "—"
                usdt.text = q?.get("usdt")?.first?.let { String.format(Locale("fa"), "%,.0f", it) } ?: "—"
                fear.text = f?.let { "$it از ۱۰۰" } ?: "—"
            }
        }.start()
    }

    private fun compare() {
        Toast.makeText(this, "در حال بک‌تست…", Toast.LENGTH_SHORT).show()
        Thread {
            val report = runCatching {
                val s = Engine.Series(Engine.candles("btc", "60", 1000))
                check(s.k.size > 100)
                "روند + MACD\n${run(s, { s.ready(it) }, { s.trend(it) < 0 })}\n\n" +
                    "تقاطع EMA20/50\n${run(s, { s.e20[it] > s.e50[it] && s.e20[it - 1] <= s.e50[it - 1] }, { s.e20[it] < s.e50[it] })}\n\n" +
                    "برگشت RSI\n${run(s, { s.rsi[it] > 30 && s.rsi[it - 1] <= 30 }, { s.rsi[it] > 55 })}\n\n" +
                    "کارمزد رفت‌وبرگشت ۰٫۵٪ فرض شده. نتیجه‌ی گذشته تضمین آینده نیست."
            }.getOrDefault("داده در دسترس نیست")
            runOnUiThread {
                if (!isFinishing) AlertDialog.Builder(this).setTitle("مقایسه استراتژی‌ها").setMessage(report).setPositiveButton("بستن", null).show()
            }
        }.start()
    }

    private fun run(s: Engine.Series, buy: (Int) -> Boolean, sell: (Int) -> Boolean): String {
        var entry = 0f
        val trades = mutableListOf<Float>()
        for (i in 60 until s.k.size) {
            if (entry == 0f && buy(i)) entry = s.k[i].c
            else if (entry > 0f && sell(i)) {
                trades.add((s.k[i].c / entry - 1) * 100 - 0.5f)
                entry = 0f
            }
        }
        if (trades.isEmpty()) return "معامله‌ای نداشت"
        return "${trades.size} معامله، برد ${trades.count { it > 0 } * 100 / trades.size}٪، جمع ${String.format("%.1f", trades.sum())}٪"
    }

    private fun pickAssets() {
        val codes = arrayOf("btc", "eth", "usdt", "gold")
        val names = arrayOf("بیت‌کوین", "اتریوم", "تتر", "طلای ۱۸")
        val prefs = getSharedPreferences("pilex", MODE_PRIVATE)
        val chosen = prefs.getStringSet("widget", codes.toSet())!!.toMutableSet()
        AlertDialog.Builder(this).setTitle("کوچک ۱، متوسط ۲ و بزرگ ۴ مورد اول")
            .setMultiChoiceItems(names, BooleanArray(4) { codes[it] in chosen }) { _, i, on ->
                if (on) chosen.add(codes[i]) else chosen.remove(codes[i])
            }
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit().putStringSet("widget", chosen).apply()
                val m = AppWidgetManager.getInstance(this)
                for (cls in listOf(SmallWidget::class.java, MediumWidget::class.java, LargeWidget::class.java)) {
                    val ids = m.getAppWidgetIds(ComponentName(this, cls))
                    sendBroadcast(Intent(this, cls).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
                }
            }.show()
    }

    private fun stat(row: LinearLayout, title: String): TextView {
        val c = card("#111A38", "#0A0F22")
        c.addView(text(title, 11f, muted))
        val value = text("…", 15f, Color.WHITE)
        c.addView(value)
        row.addView(c, params(0))
        return value
    }

    private fun button(root: LinearLayout, s: String, action: () -> Unit) {
        val b = Button(this)
        b.text = s
        b.setOnClickListener { action() }
        root.addView(b, params(-1))
    }

    private fun params(width: Int) = LinearLayout.LayoutParams(width, -2, if (width == 0) 1f else 0f)
        .apply { setMargins(dp(4), dp(6), dp(4), dp(6)) }

    private fun card(start: String, end: String) = column().apply {
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor(start), Color.parseColor(end))).apply {
            cornerRadius = dp(22).toFloat()
            setStroke(dp(1), Color.parseColor("#44E8B84B"))
        }
        setPadding(dp(14), dp(16), dp(14), dp(16))
        gravity = Gravity.CENTER
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun text(s: String, size: Float, color: Int) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
