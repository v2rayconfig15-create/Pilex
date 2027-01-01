package com.pilex.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*

class MenuActivity : Activity() {
    private val ink = Color.parseColor("#1E2329")
    private val prefs by lazy { getSharedPreferences("pilex", MODE_PRIVATE) }
    private fun t(s: String) = s.split("|")[prefs.getInt("lang", 0)]

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        show()
    }

    private fun show() {
        val root = column()
        val lang = prefs.getInt("lang", 0)
        root.layoutDirection = if (lang == 0 || lang == 2) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        root.setPadding(40, 40, 40, 40)
        root.addView(text("‹  " + t("خدمات|Services|الخدمات|Hizmetler"), 22f, true).apply { setOnClickListener { finish() } })
        root.addView(text((prefs.getString("name", null) ?: "pilex") + " • " + t("حساب آزمایشی|Demo account|حساب تجريبي|Demo hesap"), 14f))
        fun tools(tab: Int) = { startActivity(Intent(this, ToolsActivity::class.java).putExtra("tab", tab)) }
        fun go(c: Class<*>) = { startActivity(Intent(this, c)) }

        section(root, t("بازار|Markets|الأسواق|Piyasalar"), listOf(
            Item(t("بازار ایران|Iran market|سوق إيران|İran"), 4, go(IranActivity::class.java)),
            Item(t("رمزارز|Crypto|العملات|Kripto"), 1, go(MainActivity::class.java)),
            Item(t("نمودار|Chart|الرسم|Grafik"), 2, go(ChartActivity::class.java))
        ))
        section(root, t("معامله‌گری|Trading|التداول|İşlem"), listOf(
            Item(t("سیگنال|Signals|الإشارات|Sinyal"), 1, go(SignalActivity::class.java)),
            Item(t("استراتژی و ویجت|Strategy & widget|الاستراتيجية|Strateji"), 2, go(HubActivity::class.java)),
            Item(t("ماشین‌حساب|Calculator|الحاسبة|Hesap"), 3, tools(2))
        ))
        section(root, t("ابزارها|Tools|الأدوات|Araçlar"), listOf(
            Item(t("واچ‌لیست|Watchlist|المراقبة|İzleme"), 0, tools(0)),
            Item(t("هشدار قیمت|Price alerts|التنبيهات|Alarmlar"), 3, tools(1)),
            Item(t("ژورنال|Journal|السجل|Günlük"), 3, tools(3))
        ))
        section(root, t("تنظیمات|Settings|الإعدادات|Ayarlar"), listOf(
            Item(t("نام پروفایل|Profile name|اسم الملف|Profil adı"), 5) {
                val e = EditText(this)
                e.setText(prefs.getString("name", ""))
                AlertDialog.Builder(this).setView(e).setPositiveButton("✓") { _, _ ->
                    prefs.edit().putString("name", e.text.toString().trim().ifEmpty { null }).apply()
                    show()
                }.show()
                Unit
            },
            Item(t("ویجت|Widget|الأداة|Widget"), 4, go(HubActivity::class.java)),
            Item("Language", 5) {
                AlertDialog.Builder(this).setItems(arrayOf("فارسی", "English", "العربية", "Türkçe")) { _, i ->
                    prefs.edit().putInt("lang", i).apply()
                    show()
                }.show()
                Unit
            }
        ))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private class Item(val name: String, val icon: Int, val run: () -> Unit)

    private fun section(root: LinearLayout, title: String, items: List<Item>) {
        root.addView(text(title, 16f, true))
        val row = LinearLayout(this)
        for (i in 0 until 3) {
            val c = column()
            c.gravity = Gravity.CENTER
            items.getOrNull(i)?.let { item ->
                c.addView(Glyph(this, item.icon, ink), LinearLayout.LayoutParams(80, 80))
                c.addView(text(item.name, 12f).apply { gravity = Gravity.CENTER })
                c.setOnClickListener { item.run() }
            }
            row.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(row)
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun text(s: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(ink); setPadding(0, 24, 0, 24)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
}
