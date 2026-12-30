package com.pilex.app

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class ToolsActivity : Activity() {
    private lateinit var body: LinearLayout
    private var tab = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        Store.schedule(this)
        val root = column()
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.setPadding(32, 32, 32, 32)
        val tabs = LinearLayout(this)
        listOf("واچ‌لیست", "هشدار", "ماشین‌حساب", "ژورنال").forEachIndexed { i, name ->
            val b = Button(this)
            b.text = name
            b.textSize = 11f
            b.setOnClickListener { tab = i; render() }
            tabs.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(tabs)
        body = column()
        val scroll = ScrollView(this)
        scroll.addView(body)
        root.addView(scroll)
        setContentView(root)
        render()
    }

    private fun render() {
        body.removeAllViews()
        when (tab) {
            0 -> watch()
            1 -> alerts()
            2 -> calculators()
            else -> journal()
        }
    }

    private fun watch() {
        val code = input("نماد (مثل btc)", false)
        button("افزودن به علاقه‌مندی‌ها") {
            val c = code.text.toString().trim().lowercase()
            if (c.matches(Regex("[a-z0-9]+"))) {
                Store.edit(this, "watch") { l -> if (l.none { it.getString("code") == c }) l.add(JSONObject().put("code", c)) }
                render()
            }
        }
        val codes = Store.list(this, "watch").map { it.getString("code") }
        val rows = codes.associateWith { c ->
            text("${c.uppercase()}: …").also { row ->
                button("حذف ${c.uppercase()}") { Store.edit(this, "watch") { l -> l.removeAll { it.getString("code") == c } }; render() }
            }
        }
        Thread {
            val q = runCatching { Store.quotes(codes) }.getOrNull()
            runOnUiThread {
                for ((c, row) in rows) row.text = q?.get(c)?.let { "${c.uppercase()}: ${money(it.first)} تومان (${it.second}٪)" }
                    ?: "${c.uppercase()}: در دسترس نیست"
            }
        }.start()
    }

    private fun alerts() {
        val code = input("نماد (مثل btc)", false)
        val type = Spinner(this)
        type.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, Store.types)
        body.addView(type)
        val value = input("قیمت (تومان) یا درصد")
        button("ثبت هشدار") {
            val c = code.text.toString().trim().lowercase()
            val v = num(value)
            if (c.matches(Regex("[a-z0-9]+")) && v != null) {
                Store.edit(this, "alerts") { it.add(JSONObject().put("code", c).put("type", type.selectedItemPosition).put("value", v)) }
                render()
            } else toast("نماد و مقدار را درست وارد کن")
        }
        button("بررسی اکنون") {
            Thread {
                val r = runCatching { Store.check(this) }
                runOnUiThread { toast(r.fold({ "$it هشدار فعال شد" }, { "دریافت قیمت ناموفق بود" })); render() }
            }.start()
        }
        text("بررسی خودکار حدود هر ۱۵ دقیقه")
        Store.list(this, "alerts").forEachIndexed { i, a ->
            text("${a.getString("code").uppercase()}: ${Store.types[a.getInt("type")]} ${money(a.getDouble("value"))}")
            button("حذف هشدار") { Store.edit(this, "alerts") { it.removeAt(i) }; render() }
        }
    }

    private fun calculators() {
        text("سود و زیان")
        val entry = input("قیمت ورود")
        val exit = input("قیمت خروج")
        val qty = input("مقدار")
        val fee = input("کارمزد هر طرف (٪)")
        val short = CheckBox(this)
        short.text = "معامله فروش (Short)"
        body.addView(short)
        val out = TextView(this)
        button("محاسبه سود و زیان") {
            val a = num(entry); val b = num(exit); val q = num(qty)
            out.text = if (a == null || b == null || q == null || a <= 0) "ورودی ناقص است" else {
                val gross = (b - a) * q * if (short.isChecked) -1 else 1
                val net = gross - (a + b) * q * (num(fee) ?: 0.0) / 100
                "سود/زیان خالص: ${money(net)} (${String.format("%.2f", net / (a * q) * 100)}٪)"
            }
        }
        body.addView(out)
        text("حجم، ریسک، حد ضرر و حد سود (برای Short تیک بالا را بزن)")
        val capital = input("سرمایه")
        val risk = input("ریسک هر معامله (٪)")
        val price = input("قیمت ورود")
        val stopPercent = input("فاصله حد ضرر (٪)")
        val ratio = input("نسبت سود به ریسک (مثلا 2)")
        val result = TextView(this)
        button("محاسبه") {
            val c = num(capital); val r = num(risk); val p = num(price); val s = num(stopPercent); val rr = num(ratio)
            result.text = if (c == null || r == null || p == null || s == null || rr == null || s <= 0 || p <= 0) "ورودی ناقص است" else {
                val d = p * s / 100 * if (short.isChecked) -1 else 1
                val loss = c * r / 100
                val q = loss / abs(d)
                "حد ضرر: ${money(p - d)}\nحد سود: ${money(p + d * rr)}\nحجم: $q\nارزش معامله: ${money(q * p)}\nحداکثر زیان (بدون کارمزد): ${money(loss)}" +
                    if (q * p > c) "\n⚠ ارزش معامله از سرمایه بیشتر است" else ""
            }
        }
        body.addView(result)
    }

    private fun journal() {
        val name = input("نماد یا عنوان", false)
        val pnl = input("سود (مثبت) یا زیان (منفی)")
        val note = input("یادداشت", false)
        button("ثبت معامله") {
            val v = num(pnl)
            if (v != null && name.text.isNotBlank()) {
                val date = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date())
                Store.edit(this, "journal") { it.add(JSONObject().put("name", name.text.toString()).put("pnl", v).put("note", note.text.toString()).put("date", date)) }
                render()
            } else toast("عنوان و مبلغ لازم است")
        }
        val trades = Store.list(this, "journal")
        val values = trades.map { it.getDouble("pnl") }
        val win = values.filter { it > 0 }.sum()
        val lose = -values.filter { it < 0 }.sum()
        val rate = if (values.isEmpty()) "—" else "${values.count { it > 0 } * 100 / values.size}٪"
        val factor = if (lose == 0.0) "— (هنوز زیانی نیست)" else String.format("%.2f", win / lose)
        text("تعداد: ${values.size}\nWin Rate: $rate\nProfit Factor: $factor\nجمع: ${money(win - lose)}")
        trades.indices.reversed().forEach { i ->
            val t = trades[i]
            text("${t.getString("date")}  ${t.getString("name")}: ${money(t.getDouble("pnl"))}\n${t.getString("note")}")
            button("حذف معامله") { Store.edit(this, "journal") { it.removeAt(i) }; render() }
        }
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun text(s: String) = TextView(this).also { it.text = s; it.textSize = 16f; it.setPadding(0, 16, 0, 16); body.addView(it) }

    private fun button(s: String, action: () -> Unit) {
        val b = Button(this)
        b.text = s
        b.setOnClickListener { action() }
        body.addView(b)
    }

    private fun input(hint: String, number: Boolean = true) = EditText(this).also {
        it.hint = hint
        if (number) it.inputType = 2 or 4096 or 8192
        body.addView(it)
    }

    private fun num(e: EditText) = e.text.toString()
        .map { if (it.isDigit()) Character.digit(it, 10).toString() else if (it == '٫') "." else it.toString() }
        .joinToString("").toDoubleOrNull()

    private fun money(v: Double) = String.format(Locale("fa"), "%,.0f", v)

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
