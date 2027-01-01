package com.pilex.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.text.InputType
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.URL
import java.util.Locale

class Glyph(context: Context, private val type: Int, private val color: Int) : View(context) {
    override fun onDraw(c: Canvas) {
        c.scale(width / 24f, height / 24f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = color
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.8f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        val path = Path()
        fun line(vararg v: Float) {
            path.moveTo(v[0], v[1])
            for (i in 2 until v.size step 2) path.lineTo(v[i], v[i + 1])
        }
        fun frame() = path.addRoundRect(RectF(3f, 3f, 21f, 21f), 5f, 5f, Path.Direction.CW)
        when (type) {
            0 -> { line(3f, 11f, 12f, 3f, 21f, 11f); line(5f, 10f, 5f, 21f, 19f, 21f, 19f, 10f); line(10f, 21f, 10f, 15f, 14f, 15f, 14f, 21f) }
            1 -> { frame(); line(7f, 15f, 10f, 11f, 13f, 13f, 17f, 8f) }
            2 -> { frame(); line(7f, 10f, 17f, 10f, 14f, 7f); line(17f, 14f, 7f, 14f, 10f, 17f) }
            3 -> { frame(); line(11f, 8f, 17f, 8f); line(11f, 12f, 17f, 12f); line(11f, 16f, 17f, 16f); line(7f, 8f, 8f, 8f); line(7f, 12f, 8f, 12f); line(7f, 16f, 8f, 16f) }
            4 -> { path.addRoundRect(RectF(3f, 6f, 21f, 20f), 3f, 3f, Path.Direction.CW); line(5f, 6f, 16f, 3f, 17f, 6f); line(15f, 13f, 21f, 13f) }
            else -> { path.addCircle(12f, 12f, 10f, Path.Direction.CW); path.addCircle(12f, 9f, 3.5f, Path.Direction.CW); line(6f, 19f, 9f, 15f, 15f, 15f, 18f, 19f) }
        }
        c.drawPath(path, p)
    }
}

object Logos {
    private val cache = HashMap<String, Bitmap>()

    fun load(activity: Activity, view: TextView, code: String) {
        fun apply(b: Bitmap) {
            view.background = BitmapDrawable(activity.resources, b)
            view.text = ""
        }
        cache[code]?.let { apply(it); return }
        Thread {
            val bitmap = runCatching {
                URL("https://cdn.jsdelivr.net/npm/cryptocurrency-icons@0.18.1/128/color/$code.png")
                    .openStream().use { BitmapFactory.decodeStream(it) }
            }.getOrNull() ?: return@Thread
            activity.runOnUiThread { cache[code] = bitmap; apply(bitmap) }
        }.start()
    }
}

object Demo {
    private const val FEE = 0.001

    fun account(c: Context) = Store.list(c, "account").firstOrNull() ?: JSONObject().put("usdt", 10000.0)

    private fun save(c: Context, a: JSONObject) = Store.edit(c, "account") { it.clear(); it.add(a) }

    private fun money(v: Double) = String.format(Locale.US, "%,.2f", v)

    fun pnl(p: JSONObject, price: Double) =
        (price - p.getDouble("entry")) / p.getDouble("entry") * p.getInt("side") * p.getDouble("margin") * p.getInt("lev")

    private fun label(a: Activity, box: LinearLayout, s: String, size: Float = 15f, color: Int = Color.parseColor("#111111")) {
        box.addView(TextView(a).apply { text = s; textSize = size; setTextColor(color); setPadding(0, 14, 0, 14) })
    }

    private fun button(a: Activity, box: LinearLayout, s: String, color: String, action: () -> Unit) {
        box.addView(Button(a).apply {
            text = s
            setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply { setColor(Color.parseColor(color)); cornerRadius = 24f }
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })
    }

    private fun ask(a: Activity, title: String, preset: String, done: (Double) -> Unit) {
        val e = EditText(a)
        e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        e.setText(preset)
        AlertDialog.Builder(a).setTitle(title).setView(e).setPositiveButton("✓") { _, _ ->
            val v = e.text.toString().map { if (it.isDigit()) Character.digit(it, 10).toString() else if (it == '٫') "." else it.toString() }
                .joinToString("").toDoubleOrNull()
            if (v != null && v > 0) done(v) else Toast.makeText(a, "✗", Toast.LENGTH_SHORT).show()
        }.setNegativeButton("✗", null).show()
    }

    fun total(a: Activity, prices: Map<String, Double>): Double {
        val acc = account(a)
        val positions = Store.list(a, "positions").sumOf { p -> p.getDouble("margin") + (prices[p.getString("code")]?.let { pnl(p, it) } ?: 0.0) }
        val orders = Store.list(a, "orders").sumOf { o ->
            if (Orders.refundKey(o) == "usdt") o.getDouble("reserved") else o.getDouble("reserved") * (prices[o.getString("code")] ?: 0.0)
        }
        return acc.getDouble("usdt") + positions + orders + prices.keys.sumOf { acc.optDouble(it, 0.0) * prices.getValue(it) }
    }

    private var page = 0

    fun assets(a: Activity, box: LinearLayout, prices: Map<String, Double>, t: (String) -> String, refresh: () -> Unit) {
        val acc = account(a)
        val total = total(a, prices)
        val futures = Store.list(a, "positions").sumOf { p -> p.getDouble("margin") + (prices[p.getString("code")]?.let { pnl(p, it) } ?: 0.0) }
        val tabs = LinearLayout(a)
        listOf(t("overview"), t("spot"), t("futures"), t("history")).forEachIndexed { i, name ->
            tabs.addView(TextView(a).apply {
                text = name
                textSize = if (i == page) 18f else 15f
                setTextColor(if (i == page) Color.BLACK else Color.GRAY)
                setPadding(0, 30, 0, 30)
                setOnClickListener { page = i; refresh() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        box.addView(tabs)
        val holdings = prices.keys.filter { acc.optDouble(it, 0.0) > 1e-10 }
        if (page == 0) {
            label(a, box, "${t("total")} (${t("demo")})", 13f, Color.GRAY)
            label(a, box, if (prices.isEmpty()) "—" else "${money(total)} USDT", 32f)
            if (prices.isNotEmpty()) label(a, box, "PNL ${money(total - 10000 - acc.optDouble("added", 0.0))}", 15f)
            button(a, box, t("add"), "#1E2329") {
                ask(a, "USDT", "1000") { v ->
                    val now = account(a)
                    save(a, now.put("usdt", now.getDouble("usdt") + v).put("added", now.optDouble("added", 0.0) + v))
                    refresh()
                }
            }
            button(a, box, t("reset"), "#8A8F99") {
                AlertDialog.Builder(a).setMessage(t("reset") + "?").setPositiveButton("✓") { _, _ ->
                    listOf("account", "positions", "orders", "history").forEach { key -> Store.edit(a, key) { it.clear() } }
                    refresh()
                }.setNegativeButton("✗", null).show()
            }
            label(a, box, "${t("spot")}   ${money(total - futures)} USDT", 17f)
            label(a, box, "${t("futures")}   ${money(futures)} USDT", 17f)
        }
        if (page == 1) {
            label(a, box, "USDT   ${money(acc.getDouble("usdt"))}", 17f)
            holdings.forEach { code ->
                val row = LinearLayout(a)
                val logo = TextView(a).apply { text = code.take(1).uppercase(); gravity = android.view.Gravity.CENTER }
                row.addView(logo, LinearLayout.LayoutParams(80, 80))
                Logos.load(a, logo, code)
                label(a, row, "   ${code.uppercase()}   ${acc.getDouble(code)}\n   ≈ ${money(acc.getDouble(code) * prices.getValue(code))} USDT")
                box.addView(row)
            }
        }
        if (page == 2) {
            label(a, box, "${money(futures)} USDT", 28f)
            Store.list(a, "positions").forEach { label(a, box, "${it.getString("code").uppercase()} ${it.getInt("lev")}x   ${money(it.getDouble("margin"))} USDT") }
        }
        if (page == 3) Store.list(a, "history").asReversed().forEach { label(a, box, it.getString("text"), 13f) }
    }
}
