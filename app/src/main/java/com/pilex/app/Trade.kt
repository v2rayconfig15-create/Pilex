package com.pilex.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

private const val FEE = 0.001
private fun plain(v: Double) = BigDecimal.valueOf(v).setScale(8, RoundingMode.DOWN).stripTrailingZeros().toPlainString()

object Orders {
    fun account(c: Activity) = Demo.account(c)
    fun save(c: Activity, a: JSONObject) = Store.edit(c, "account") { it.clear(); it.add(a) }
    fun add(c: Activity, key: String, amount: Double) {
        val a = account(c)
        save(c, a.put(key, a.optDouble(key, 0.0) + amount))
    }

    fun log(c: Activity, line: String) {
        val time = java.text.SimpleDateFormat("MM/dd HH:mm", Locale.US).format(java.util.Date())
        Store.edit(c, "history") { it.add(JSONObject().put("text", "$time  $line")); while (it.size > 100) it.removeAt(0) }
    }

    fun refundKey(o: JSONObject) = if (!o.getBoolean("futures") && o.getInt("side") < 0) o.getString("code") else "usdt"

    fun fill(c: Activity, o: JSONObject, price: Double) {
        val amount = o.getDouble("amount")
        log(c, "${o.getString("code").uppercase()} ${if (o.getInt("side") > 0) "▲" else "▼"} ${plain(amount)} @ ${plain(price)}")
        when {
            o.getBoolean("futures") -> {
                val lev = o.getInt("lev")
                add(c, "usdt", o.getDouble("reserved") - amount - amount * lev * FEE)
                Store.edit(c, "positions") {
                    it.add(JSONObject().put("id", System.nanoTime()).put("code", o.getString("code")).put("side", o.getInt("side"))
                        .put("entry", price).put("margin", amount).put("lev", lev).put("tp", o.getDouble("tp")).put("sl", o.getDouble("sl")))
                }
            }
            o.getInt("side") > 0 -> add(c, o.getString("code"), amount * (1 - FEE) / price)
            else -> add(c, "usdt", amount * price * (1 - FEE))
        }
    }

    fun close(c: Activity, p: JSONObject, price: Double) {
        val margin = p.getDouble("margin")
        val gain = (price - p.getDouble("entry")) / p.getDouble("entry") * p.getInt("side") * margin * p.getInt("lev")
        var found = false
        Store.edit(c, "positions") { l -> found = l.removeAll { it.toString() == p.toString() } }
        if (found) {
            add(c, "usdt", maxOf(0.0, margin + gain - margin * p.getInt("lev") * FEE))
            log(c, "${p.getString("code").uppercase()} ✕ ${plain(price)}  PNL ${String.format(Locale.US, "%.2f", gain)}")
        }
    }

    fun process(c: Activity, prices: Map<String, Double>) {
        for (o in Store.list(c, "orders")) {
            val now = prices[o.getString("code")] ?: continue
            val limit = o.getDouble("limit")
            if (if (o.getInt("side") > 0) now <= limit else now >= limit) {
                Store.edit(c, "orders") { l -> l.removeAll { it.getLong("id") == o.getLong("id") } }
                fill(c, o, limit)
            }
        }
        for (p in Store.list(c, "positions")) {
            val now = prices[p.getString("code")] ?: continue
            val side = p.getInt("side")
            val tp = p.optDouble("tp", 0.0)
            val sl = p.optDouble("sl", 0.0)
            val liquidated = (now - p.getDouble("entry")) / p.getDouble("entry") * side * p.getInt("lev") <= -1
            if (liquidated) Store.edit(c, "positions") { l -> l.removeAll { it.toString() == p.toString() } }
            else if ((tp > 0 && (now - tp) * side >= 0) || (sl > 0 && (sl - now) * side >= 0)) close(c, p, now)
        }
    }
}

class TradePanel(
    private val a: Activity, val code: String, val futures: Boolean,
    private val t: (String) -> String, pick: () -> Unit, private val changed: () -> Unit
) : LinearLayout(a) {
    private var side = 1
    private var limit = false
    private var lev = 5
    private var price: Double? = null
    private var page = 0
    private val green = Color.parseColor("#0BA868")
    private val red = Color.parseColor("#F6465D")
    private val ink = Color.parseColor("#111111")
    private val soft = Color.parseColor("#F3F4F6")
    private val book = column()
    private val lists = column()
    private val available = text("", 12f, Color.GRAY)
    private val limitPrice = field(t("price"))
    private val amount = field("")
    private val tp = field(t("tp"))
    private val sl = field(t("sl"))
    private val action = button("", green) { place() }

    init {
        orientation = VERTICAL
        val title = text("${code.uppercase()}/USDT ▾", 22f, ink, true)
        title.setOnClickListener { pick() }
        addView(title)
        val mini = ProView(a, false).apply { pane = 0 }
        addView(text("${code.uppercase()}/IRT • 15m", 11f, Color.GRAY))
        addView(mini, LinearLayout.LayoutParams(-1, (220 * a.resources.displayMetrics.density).toInt()))
        Thread {
            val candles = runCatching { Engine.candles(code, "15", 200) }.getOrNull()
            if (candles != null) a.runOnUiThread { mini.data = candles }
        }.start()
        addView(button(t("chart"), ink) { a.startActivity(Intent(a, ChartActivity::class.java).putExtra("code", code)) })
        val columns = LinearLayout(a)
        val form = column()
        if (!futures) toggle(form, listOf(t("buy"), t("sell"))) { side = if (it == 0) 1 else -1; refreshForm() }
        toggle(form, listOf(t("market"), t("limit"))) { limit = it == 1; refreshForm() }
        if (futures) toggle(form, listOf("1x", "3x", "5x", "10x", "20x"), 2) { lev = intArrayOf(1, 3, 5, 10, 20)[it]; refreshForm() }
        form.addView(limitPrice)
        form.addView(amount)
        val percents = LinearLayout(a)
        for (p in listOf(25, 50, 75, 100)) {
            val v = text("$p%", 12f, ink)
            v.gravity = Gravity.CENTER
            v.setPadding(0, 16, 0, 16)
            v.setOnClickListener {
                val max = balance() / if (futures) 1 + lev * FEE else 1.0
                amount.setText(plain(max * p / 100))
            }
            percents.addView(v, LinearLayout.LayoutParams(0, -2, 1f))
        }
        form.addView(percents)
        form.addView(SeekBar(a).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    if (user) amount.setText(plain(balance() / (if (futures) 1 + lev * FEE else 1.0) * p / 100))
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        form.addView(available)
        if (futures) { form.addView(tp); form.addView(sl) }
        form.addView(action)
        if (futures) {
            action.visibility = View.GONE
            form.addView(button(t("long"), green) { side = 1; place() })
            form.addView(button(t("short"), red) { side = -1; place() })
        }
        columns.addView(form, LinearLayout.LayoutParams(0, -2, 1.35f))
        columns.addView(book, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 20 })
        addView(columns)
        addView(lists)
        refreshForm()
    }

    private fun key() = if (!futures && side < 0) code else "usdt"
    private fun balance() = Orders.account(a).optDouble(key(), 0.0)
    private fun number(e: EditText) = e.text.toString()
        .map { if (it.isDigit()) Character.digit(it, 10).toString() else if (it == '٫') "." else it.toString() }
        .joinToString("").toDoubleOrNull()?.takeIf { it > 0 && !it.isInfinite() }

    private fun refreshForm() {
        limitPrice.visibility = if (limit) View.VISIBLE else View.GONE
        amount.hint = if (futures) "Margin USDT" else if (side > 0) "USDT" else code.uppercase()
        available.text = "${t("demo")}: ${plain(balance())} ${key().uppercase()}"
        action.text = t(if (futures) (if (side > 0) "long" else "short") else if (side > 0) "buy" else "sell")
        (action.background as GradientDrawable).setColor(if (side > 0) green else red)
    }

    private fun toast(s: String) = Toast.makeText(a, s, Toast.LENGTH_SHORT).show()

    private fun place() {
        val now = price ?: return toast(t("error"))
        val value = number(amount) ?: return toast(t("bad"))
        val wanted = if (limit) number(limitPrice) ?: return toast(t("bad")) else now
        val resting = limit && if (side > 0) wanted < now else wanted > now
        val entry = if (resting) wanted else now
        val take = number(tp) ?: 0.0
        val stop = number(sl) ?: 0.0
        if (futures && ((take > 0 && (take - entry) * side <= 0) || (stop > 0 && (entry - stop) * side <= 0))) return toast(t("bad"))
        val reserved = if (futures) value * (1 + lev * FEE) else value
        if (reserved > balance() + 1e-7) return toast(t("low"))
        val order = JSONObject().put("id", System.nanoTime()).put("code", code).put("side", side).put("futures", futures)
            .put("amount", value).put("reserved", reserved).put("lev", lev).put("limit", wanted).put("tp", take).put("sl", stop)
        Orders.add(a, key(), -reserved)
        if (resting) Store.edit(a, "orders") { it.add(order) } else Orders.fill(a, order, now)
        amount.setText("")
        toast("✓")
        changed()
    }

    fun update(prices: Map<String, Double>, asks: List<Pair<Double, Double>>, bids: List<Pair<Double, Double>>, change: Double?, time: String) {
        price = prices[code]
        refreshForm()
        book.removeAllViews()
        val biggest = (asks + bids).maxOfOrNull { it.second } ?: 1.0
        book.addView(text("⟳ $time", 11f, Color.GRAY))
        fun line(p: Pair<Double, Double>, color: Int) {
            val r = LinearLayout(a)
            val depth = android.graphics.drawable.ClipDrawable(android.graphics.drawable.ColorDrawable((color and 0x00FFFFFF) or 0x22000000), Gravity.RIGHT, android.graphics.drawable.ClipDrawable.HORIZONTAL)
            depth.level = (p.second / biggest * 10000).toInt()
            r.background = depth
            val v = text(plain(p.first), 12f, color)
            v.setOnClickListener { limitPrice.setText(plain(p.first)) }
            r.addView(v, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(text(String.format(Locale.US, "%.3f", p.second), 12f, ink))
            book.addView(r)
        }
        asks.reversed().forEach { line(it, red) }
        book.addView(text(price?.let { plain(it) } ?: "—", 20f, if ((change ?: 0.0) >= 0) green else red, true))
        change?.let { book.addView(text(String.format(Locale.US, "%+.2f%%", it), 12f, if (it >= 0) green else red)) }
        bids.forEach { line(it, green) }
        lists.removeAllViews()
        val pages = if (futures) listOf("positions", "orders", "history") else listOf("orders", "history")
        toggle(lists, pages.map { t(it) }, page) { page = it; changed() }
        when (pages[page]) {
            "orders" -> for (o in Store.list(a, "orders")) {
                lists.addView(text("${o.getString("code").uppercase()} ${if (o.getInt("side") > 0) "▲" else "▼"} ${plain(o.getDouble("amount"))} @ ${plain(o.getDouble("limit"))}", 13f, ink))
                lists.addView(button(t("cancel"), Color.GRAY) {
                    var found = false
                    Store.edit(a, "orders") { l -> found = l.removeAll { it.getLong("id") == o.getLong("id") } }
                    if (found) Orders.add(a, Orders.refundKey(o), o.getDouble("reserved"))
                    changed()
                })
            }
            "history" -> for (h in Store.list(a, "history").asReversed().take(30)) {
                lists.addView(text(h.getString("text"), 13f, ink))
            }
            else -> for (p in Store.list(a, "positions")) {
                val now = prices[p.getString("code")]
                val gain = now?.let { Demo.pnl(p, it) }
                lists.addView(text("${p.getString("code").uppercase()} ${t(if (p.getInt("side") > 0) "long" else "short")} ${p.getInt("lev")}x  Entry ${plain(p.getDouble("entry"))}\n" +
                    "TP ${plain(p.optDouble("tp", 0.0))}  SL ${plain(p.optDouble("sl", 0.0))}  PNL ${gain?.let { String.format(Locale.US, "%.2f", it) } ?: "—"}",
                    13f, if ((gain ?: 0.0) >= 0) green else red))
                if (now != null) lists.addView(button(t("close"), ink) { Orders.close(a, p, now); changed() })
            }
        }
    }

    private fun column() = LinearLayout(a).apply { orientation = VERTICAL }
    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(a).apply {
        text = s; textSize = size; setTextColor(color); setPadding(0, 8, 0, 8)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun field(hintText: String) = EditText(a).apply {
        hint = hintText; textSize = 14f; setTextColor(Color.BLACK)
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        background = GradientDrawable().apply { setColor(Color.parseColor("#F3F4F6")); cornerRadius = 20f }
        setPadding(28, 24, 28, 24)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 }
    }
    private fun button(s: String, color: Int, run: () -> Unit) = TextView(a).apply {
        text = s; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setPadding(20, 22, 20, 22)
        background = GradientDrawable().apply { setColor(color); cornerRadius = 20f }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 }
        setOnClickListener { run() }
    }
    private fun toggle(box: LinearLayout, names: List<String>, start: Int = 0, pick: (Int) -> Unit) {
        val row = LinearLayout(a)
        val chips = names.map { text(it, 13f, ink).apply { gravity = Gravity.CENTER; setPadding(0, 18, 0, 18) } }
        fun paint(n: Int) = chips.forEachIndexed { i, c -> c.setBackgroundColor(if (i == n) Color.parseColor("#DDE0E6") else soft) }
        chips.forEachIndexed { i, c -> c.setOnClickListener { paint(i); pick(i) }; row.addView(c, LinearLayout.LayoutParams(0, -2, 1f)) }
        paint(start)
        box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
    }
}
