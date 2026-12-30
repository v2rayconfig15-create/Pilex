package com.pilex.app

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private var dark = true
    private var bg = 0
    private var surface = 0
    private var fg = 0
    private var muted = 0
    private var gold = 0
    private var tab = 0
    private var filter = 0
    private var query = ""
    private var loading = false
    private var failed = false
    private var list: LinearLayout? = null
    private var status: TextView? = null
    private lateinit var body: LinearLayout
    private lateinit var nav: LinearLayout
    private val titles = listOf("خانه", "بازار", "نمودار", "سیگنال", "تنظیمات")
    private val green = Color.parseColor("#22C55E")
    private val red = Color.parseColor("#EF4444")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        dark = getSharedPreferences("pilex", MODE_PRIVATE).getBoolean("dark", true)
        bg = Color.parseColor(if (dark) "#05070D" else "#F4F5F9")
        surface = Color.parseColor(if (dark) "#101A33" else "#FFFFFF")
        fg = Color.parseColor(if (dark) "#F5F6FA" else "#0D1630")
        muted = Color.parseColor(if (dark) "#8C96B0" else "#6B7390")
        gold = Color.parseColor(if (dark) "#E8B84B" else "#A87B12")
        window.statusBarColor = bg
        window.navigationBarColor = if (dark) surface else Color.BLACK
        if (!dark) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = column()
        root.setBackgroundColor(bg)
        body = column()
        body.setPadding(dp(16), dp(16), dp(16), dp(16))
        val scroll = ScrollView(this)
        scroll.addView(body)
        nav = row()
        nav.setBackgroundColor(surface)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(nav)
        setContentView(root)
        show(state?.getInt("tab") ?: 0)
        load()
    }

    override fun onSaveInstanceState(out: Bundle) {
        out.putInt("tab", tab)
        super.onSaveInstanceState(out)
    }

    private fun load() {
        if (loading) return
        loading = true
        failed = false
        refresh()
        Thread {
            try {
                val coins = Market.prices()
                val time = SimpleDateFormat("HH:mm:ss", Locale("fa")).format(Date())
                runOnUiThread { Market.coins = coins; Market.updated = time; refresh() }
                Market.details(coins)
            } catch (e: Exception) {
                failed = true
            }
            runOnUiThread { loading = false; refresh() }
        }.start()
    }

    private fun statusText(): String {
        val last = if (Market.updated.isEmpty()) "" else "آخرین به‌روزرسانی: ${Market.updated}"
        return when {
            failed -> "API نوبیتکس در دسترس نیست. $last"
            loading -> "در حال دریافت… $last"
            else -> last
        }
    }

    private fun refresh() {
        if (tab == 1 && list != null) {
            status?.text = statusText()
            fill()
        } else build()
    }

    private fun show(i: Int) {
        tab = i
        build()
        body.alpha = 0f
        body.animate().alpha(1f).setDuration(250).start()
        drawNav()
    }

    private fun build() {
        list = null
        body.removeAllViews()
        body.addView(label(if (tab == 0) "pilex" else titles[tab], 26f, gold, true))
        status = label(statusText(), 12f, if (failed) red else muted)
        body.addView(status)
        when (tab) {
            0 -> { button("به‌روزرسانی") { load() }; hero(); tiles(); movers() }
            1 -> market()
            2 -> hero()
            3 -> body.addView(label("سیگنال هنوز آماده نیست.", 16f))
            else -> button(if (dark) "رفتن به تم روشن" else "رفتن به تم تاریک") {
                getSharedPreferences("pilex", MODE_PRIVATE).edit().putBoolean("dark", !dark).apply()
                recreate()
            }
        }
    }

    private fun button(text: String, action: () -> Unit) {
        val c = card()
        c.addView(label(text, 15f, gold, true))
        press(c, action)
        body.addView(c)
    }

    private fun market() {
        val search = EditText(this)
        search.hint = "جست‌وجوی ارز"
        search.setText(query)
        search.setTextColor(fg)
        search.setHintTextColor(muted)
        search.setSingleLine()
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { query = s.toString().trim(); fill() }
        })
        body.addView(search)
        val r = row()
        listOf("همه", "صعودی", "نزولی").forEachIndexed { i, t ->
            val l = label(t, 14f, if (i == filter) gold else muted, true)
            l.setPadding(dp(12), dp(8), dp(12), dp(8))
            press(l) { filter = i; build() }
            r.addView(l)
        }
        body.addView(r)
        button("به‌روزرسانی") { load() }
        list = column()
        body.addView(list)
        fill()
    }

    private fun fill() {
        val box = list ?: return
        box.removeAllViews()
        Market.coins.filter {
            (query.isEmpty() || it.name.contains(query) || it.code.contains(query, true)) &&
                (filter == 0 || (filter == 1 && (it.change ?: 0.0) > 0) || (filter == 2 && (it.change ?: 0.0) < 0))
        }.forEach { box.addView(coinCard(it)) }
    }

    private fun num(v: Double?): String {
        if (v == null) return "در دسترس نیست"
        val f = Locale("fa")
        return when {
            v >= 1e9 -> String.format(f, "%,.1f میلیارد", v / 1e9)
            v >= 1e6 -> String.format(f, "%,.1f میلیون", v / 1e6)
            else -> String.format(f, "%,.0f", v)
        }
    }

    private fun percent(v: Double?) =
        if (v == null) "—" else "\u200E" + String.format(Locale("fa"), "%+.2f٪", v)

    private fun tint(v: Double?) = if (v == null || v == 0.0) muted else if (v > 0) green else red

    private fun coinCard(x: Coin): LinearLayout {
        val c = card()
        val r = row()
        r.addView(label(x.name, 16f, fg, true), LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(Chart(this, x.spark, tint(x.change)), LinearLayout.LayoutParams(dp(70), dp(28)))
        val ch = label(percent(x.change), 14f, tint(x.change))
        ch.setPadding(dp(12), 0, 0, 0)
        r.addView(ch)
        c.addView(r)
        c.addView(label("${num(x.price)} تومان", 17f))
        c.addView(label("حجم ۲۴س (نوبیتکس): ${num(x.volume)} تومان", 12f, muted))
        c.addView(label("ارزش بازار (دلار): ${num(x.cap)}", 12f, muted))
        return c
    }

    private fun hero() {
        val x = Market.coins.firstOrNull() ?: return
        val c = card()
        c.addView(label("${x.name} (تومان)", 14f, muted))
        c.addView(label(num(x.price), 30f, fg, true))
        c.addView(label(percent(x.change), 16f, tint(x.change)))
        c.addView(Chart(this, x.spark, gold), LinearLayout.LayoutParams(-1, dp(140)))
        body.addView(c)
    }

    private fun movers() {
        val sorted = Market.coins.filter { it.change != null }.sortedByDescending { it.change }
        body.addView(label("صعودی‌ها", 18f, green, true))
        sorted.filter { it.change!! > 0 }.take(3).forEach { body.addView(coinCard(it)) }
        body.addView(label("نزولی‌ها", 18f, red, true))
        sorted.filter { it.change!! < 0 }.takeLast(3).reversed().forEach { body.addView(coinCard(it)) }
    }

    private fun tiles() {
        val r = row()
        for (i in 1..3) {
            val c = card()
            c.gravity = Gravity.CENTER
            c.addView(Icon(this, i, gold), LinearLayout.LayoutParams(dp(36), dp(36)))
            c.addView(label(titles[i], 13f))
            press(c) { show(i) }
            val p = LinearLayout.LayoutParams(0, -2, 1f)
            p.setMargins(dp(4), dp(12), dp(4), dp(12))
            r.addView(c, p)
        }
        body.addView(r)
    }

    private fun drawNav() {
        nav.removeAllViews()
        titles.forEachIndexed { i, t ->
            val color = if (i == tab) gold else muted
            val item = column()
            item.gravity = Gravity.CENTER
            item.setPadding(0, dp(8), 0, dp(8))
            item.addView(Icon(this, i, color), LinearLayout.LayoutParams(dp(24), dp(24)))
            item.addView(label(t, 11f, color))
            press(item) { show(i) }
            nav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    private fun press(v: View, action: () -> Unit) {
        v.setOnClickListener {
            v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80).withEndAction {
                v.animate().scaleX(1f).scaleY(1f).setDuration(80).withEndAction { action() }.start()
            }.start()
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    private fun card(): LinearLayout {
        val c = column()
        val shape = GradientDrawable()
        shape.setColor(surface)
        shape.cornerRadius = dp(20).toFloat()
        shape.setStroke(dp(1), Color.argb(60, 232, 184, 75))
        c.background = shape
        c.setPadding(dp(16), dp(16), dp(16), dp(16))
        c.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        return c
    }

    private fun label(s: String, size: Float, color: Int = fg, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.DEFAULT_BOLD
        return t
    }
}

class Icon(context: Context, private val type: Int, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(c: Canvas) {
        c.scale(width / 24f, height / 24f)
        val p = Path()
        fun line(vararg v: Float) {
            p.moveTo(v[0], v[1])
            for (i in 2 until v.size step 2) p.lineTo(v[i], v[i + 1])
        }
        when (type) {
            0 -> { line(3f, 11f, 12f, 3f, 21f, 11f); line(6f, 10f, 6f, 21f, 18f, 21f, 18f, 10f) }
            1 -> { line(5f, 20f, 5f, 12f); line(12f, 20f, 12f, 4f); line(19f, 20f, 19f, 9f) }
            2 -> { line(3f, 3f, 3f, 21f, 21f, 21f); line(6f, 16f, 11f, 10f, 15f, 13f, 21f, 5f) }
            3 -> line(13f, 2f, 5f, 14f, 11f, 14f, 10f, 22f, 19f, 9f, 13f, 9f, 13f, 2f)
            else -> {
                line(3f, 7f, 21f, 7f); line(3f, 17f, 21f, 17f)
                p.addCircle(9f, 7f, 3f, Path.Direction.CW)
                p.addCircle(15f, 17f, 3f, Path.Direction.CW)
            }
        }
        c.drawPath(p, paint)
    }
}
