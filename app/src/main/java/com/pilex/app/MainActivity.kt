package com.pilex.app

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private var dark = true
    private var bg = 0
    private var surface = 0
    private var fg = 0
    private var muted = 0
    private var gold = 0
    private var tab = 0
    private lateinit var body: LinearLayout
    private lateinit var nav: LinearLayout
    private val titles = listOf("خانه", "بازار", "نمودار", "سیگنال", "تنظیمات")
    private val coins = listOf(
        Triple("بیت‌کوین", "۶٬۲۵۰", "+۲٫۴٪"),
        Triple("اتریوم", "۲۱۰", "-۱٫۱٪"),
        Triple("تتر", "۱۰۰", "+۰٫۳٪"),
        Triple("طلای ۱۸", "۸٬۴۰۰", "-۰٫۵٪")
    )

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
    }

    override fun onSaveInstanceState(out: Bundle) {
        out.putInt("tab", tab)
        super.onSaveInstanceState(out)
    }

    private fun show(i: Int) {
        tab = i
        body.removeAllViews()
        body.addView(label(if (i == 0) "pilex" else titles[i], 26f, gold, true))
        body.addView(label("داده‌ها نمونه و غیرواقعی‌اند", 12f, muted))
        when (i) {
            0 -> { hero(); tiles(); prices() }
            1 -> prices()
            2 -> hero()
            3 -> {
                signal("بیت‌کوین", "خرید (نمونه)", "#22C55E")
                signal("اتریوم", "فروش (نمونه)", "#EF4444")
            }
            else -> {
                val c = card()
                c.addView(label(if (dark) "رفتن به تم روشن" else "رفتن به تم تاریک", 16f))
                press(c) {
                    getSharedPreferences("pilex", MODE_PRIVATE).edit().putBoolean("dark", !dark).apply()
                    recreate()
                }
                body.addView(c)
            }
        }
        body.alpha = 0f
        body.translationY = dp(16).toFloat()
        body.animate().alpha(1f).translationY(0f).setDuration(250).start()
        drawNav()
    }

    private fun hero() {
        val c = card()
        c.addView(label("بیت‌کوین (میلیون تومان)", 14f, muted))
        c.addView(label("۶٬۲۵۰", 34f, fg, true))
        c.addView(label("\u200E+۲٫۴٪", 16f, Color.parseColor("#22C55E")))
        c.addView(Chart(this, gold), LinearLayout.LayoutParams(-1, dp(140)))
        body.addView(c)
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
            p.setMargins(dp(4), dp(12), dp(4), 0)
            r.addView(c, p)
        }
        body.addView(r)
    }

    private fun prices() {
        for ((name, price, change) in coins) {
            val c = card()
            val r = row()
            r.addView(label(name, 16f, fg, true), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(label(price, 16f))
            val color = Color.parseColor(if (change.startsWith("+")) "#22C55E" else "#EF4444")
            val ch = label("\u200E$change", 14f, color)
            ch.setPadding(dp(12), 0, 0, 0)
            r.addView(ch)
            c.addView(r)
            body.addView(c)
        }
    }

    private fun signal(name: String, text: String, color: String) {
        val c = card()
        c.addView(label(name, 16f, fg, true))
        c.addView(label(text, 15f, Color.parseColor(color)))
        body.addView(c)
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

class Chart(context: Context, color: Int) : View(context) {
    private val data = floatArrayOf(3f, 4f, 3.5f, 5f, 4.6f, 6f, 5.5f, 7f, 6.8f, 8f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    override fun onDraw(c: Canvas) {
        val p = Path()
        data.forEachIndexed { i, v ->
            val x = i * width / (data.size - 1f)
            val y = height - (v - 2f) / 7f * height
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        c.drawPath(p, paint)
    }
}
