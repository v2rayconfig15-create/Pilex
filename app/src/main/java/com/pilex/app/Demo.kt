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

    private fun pnl(p: JSONObject, price: Double) =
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

    fun spot(a: Activity, box: LinearLayout, code: String, price: Double?, t: (String) -> String, refresh: () -> Unit) {
        val acc = account(a)
        val held = acc.optDouble(code, 0.0)
        label(a, box, "${t("demo")}  •  USDT ${money(acc.getDouble("usdt"))}  •  ${code.uppercase()} $held", 13f)
        if (price == null) return
        button(a, box, t("buy"), "#0BA868") {
            ask(a, "${t("amount")} (USDT)", "") { v ->
                val now = account(a)
                if (v > now.getDouble("usdt")) Toast.makeText(a, t("low"), Toast.LENGTH_SHORT).show() else {
                    now.put("usdt", now.getDouble("usdt") - v).put(code, now.optDouble(code, 0.0) + v * (1 - FEE) / price)
                    save(a, now)
                    refresh()
                }
            }
        }
        button(a, box, t("sell"), "#F6465D") {
            ask(a, "${t("amount")} (${code.uppercase()})", held.toString()) { v ->
                val now = account(a)
                val have = now.optDouble(code, 0.0)
                if (v > have) Toast.makeText(a, t("low"), Toast.LENGTH_SHORT).show() else {
                    now.put(code, have - v).put("usdt", now.getDouble("usdt") + v * price * (1 - FEE))
                    save(a, now)
                    refresh()
                }
            }
        }
    }

    fun futures(a: Activity, box: LinearLayout, code: String, prices: Map<String, Double>, t: (String) -> String, pick: () -> Unit, refresh: () -> Unit) {
        val acc = account(a)
        val price = prices[code]
        val lev = acc.optInt("lev", 5)
        label(a, box, "${code.uppercase()}/USDT ▾   ${price ?: "—"}", 22f)
        box.getChildAt(box.childCount - 1).setOnClickListener { pick() }
        label(a, box, "${t("demo")}  •  USDT ${money(acc.getDouble("usdt"))}", 13f)
        button(a, box, "${t("leverage")} ${lev}x", "#333333") {
            val list = intArrayOf(1, 3, 5, 10, 20)
            AlertDialog.Builder(a).setItems(list.map { "${it}x" }.toTypedArray()) { _, i -> save(a, account(a).put("lev", list[i])); refresh() }.show()
        }
        fun open(side: Int) {
            val entry = price ?: return
            ask(a, "Margin (USDT)", "") { v ->
                val now = account(a)
                val cost = v + v * lev * FEE
                if (cost > now.getDouble("usdt")) Toast.makeText(a, t("low"), Toast.LENGTH_SHORT).show() else {
                    save(a, now.put("usdt", now.getDouble("usdt") - cost))
                    Store.edit(a, "positions") { it.add(JSONObject().put("code", code).put("side", side).put("entry", entry).put("margin", v).put("lev", lev)) }
                    refresh()
                }
            }
        }
        button(a, box, t("long"), "#0BA868") { open(1) }
        button(a, box, t("short"), "#F6465D") { open(-1) }
        Store.edit(a, "positions") { l ->
            l.removeAll { p -> prices[p.getString("code")]?.let { pnl(p, it) <= -p.getDouble("margin") } == true }
        }
        label(a, box, t("positions"), 18f)
        Store.list(a, "positions").forEachIndexed { i, p ->
            val now = prices[p.getString("code")]
            val gain = now?.let { pnl(p, it) }
            label(a, box, "${p.getString("code").uppercase()} ${if (p.getInt("side") > 0) t("long") else t("short")} ${p.getInt("lev")}x\n" +
                "Entry ${p.getDouble("entry")}  Margin ${money(p.getDouble("margin"))}\nPNL ${gain?.let { money(it) } ?: "—"}",
                15f, Color.parseColor(if ((gain ?: 0.0) >= 0) "#0BA868" else "#F6465D"))
            if (now != null) button(a, box, t("close"), "#333333") {
                val fee = p.getDouble("margin") * p.getInt("lev") * FEE
                val account = account(a)
                save(a, account.put("usdt", account.getDouble("usdt") + maxOf(0.0, p.getDouble("margin") + pnl(p, now) - fee)))
                Store.edit(a, "positions") { it.removeAt(i) }
                refresh()
            }
        }
    }

    fun assets(a: Activity, box: LinearLayout, prices: Map<String, Double>, t: (String) -> String, refresh: () -> Unit) {
        val acc = account(a)
        val holdings = prices.keys.filter { acc.optDouble(it, 0.0) > 1e-10 }
        val open = Store.list(a, "positions").sumOf { p -> p.getDouble("margin") + (prices[p.getString("code")]?.let { pnl(p, it) } ?: 0.0) }
        val total = acc.getDouble("usdt") + open + holdings.sumOf { acc.getDouble(it) * prices.getValue(it) }
        label(a, box, "${t("total")} (${t("demo")})", 13f, Color.GRAY)
        label(a, box, "${money(total)} USDT", 34f)
        label(a, box, "PNL ${money(total - 10000 - acc.optDouble("added", 0.0))}", 15f)
        label(a, box, "USDT   ${money(acc.getDouble("usdt"))}", 17f)
        label(a, box, "Futures   ${money(open)}", 17f)
        holdings.forEach { label(a, box, "${it.uppercase()}   ${acc.getDouble(it)}   ≈ ${money(acc.getDouble(it) * prices.getValue(it))}", 17f) }
        button(a, box, t("add"), "#111111") {
            ask(a, "USDT", "1000") { v ->
                val now = account(a)
                save(a, now.put("usdt", now.getDouble("usdt") + v).put("added", now.optDouble("added", 0.0) + v))
                refresh()
            }
        }
        button(a, box, t("reset"), "#8A8F99") {
            AlertDialog.Builder(a).setMessage(t("reset") + "?").setPositiveButton("✓") { _, _ ->
                Store.edit(a, "account") { it.clear() }
                Store.edit(a, "positions") { it.clear() }
                refresh()
            }.setNegativeButton("✗", null).show()
        }
    }
}
