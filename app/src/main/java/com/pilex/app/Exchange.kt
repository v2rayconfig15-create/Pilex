package com.pilex.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.util.Locale

class Row(val code: String, val price: Double, val change: Double, val volume: Double)

private val words = mapOf(
    "history" to "تاریخچه|History|السجل|Geçmiş", "overview" to "کلی|Overview|نظرة عامة|Genel",
    "spot" to "اسپات|Spot|الفوري|Spot",
    "market" to "بازار|Market|سوق|Piyasa", "limit" to "محدود|Limit|محدد|Limit", "price" to "قیمت|Price|السعر|Fiyat",
    "orders" to "سفارش‌های باز|Open orders|الأوامر المفتوحة|Açık emirler", "cancel" to "لغو|Cancel|إلغاء|İptal",
    "tp" to "حد سود|Take profit|جني الأرباح|Kâr al", "sl" to "حد ضرر|Stop loss|وقف الخسارة|Zarar durdur",
    "bad" to "ورودی نادرست است|Invalid input|إدخال غير صالح|Geçersiz giriş",
    "trade" to "معامله|Trade|تداول|İşlem", "futures" to "فیوچرز|Futures|العقود|Vadeli",
    "assets" to "دارایی|Assets|الأصول|Varlık", "demo" to "حساب آزمایشی|Demo|تجريبي|Demo",
    "buy" to "خرید|Buy|شراء|Al", "sell" to "فروش|Sell|بيع|Sat", "long" to "لانگ|Long|شراء|Long",
    "short" to "شورت|Short|بيع|Short", "amount" to "مقدار|Amount|الكمية|Miktar",
    "low" to "موجودی کافی نیست|Insufficient balance|الرصيد غير كاف|Yetersiz bakiye",
    "leverage" to "اهرم|Leverage|الرافعة|Kaldıraç", "positions" to "پوزیشن‌ها|Positions|المراكز|Pozisyonlar",
    "close" to "بستن|Close|إغلاق|Kapat", "total" to "ارزش کل|Total value|القيمة الإجمالية|Toplam",
    "add" to "افزایش موجودی آزمایشی|Add demo funds|إضافة رصيد تجريبي|Demo bakiye ekle",
    "reset" to "شروع دوباره حساب|Reset account|إعادة الضبط|Hesabı sıfırla",
    "home" to "خانه|Home|الرئيسية|Ana Sayfa", "markets" to "بازار|Markets|الأسواق|Piyasalar",
    "book" to "دفتر سفارش|Order book|دفتر الأوامر|Emir defteri", "signal" to "سیگنال|Signals|الإشارات|Sinyaller",
    "more" to "بیشتر|More|المزيد|Daha", "search" to "جست‌وجو|Search|بحث|Ara",
    "iran" to "بازار ایران|Iran market|سوق إيران|İran piyasası", "tools" to "ابزارها|Tools|أدوات|Araçlar",
    "chart" to "نمودار|Chart|الرسم|Grafik", "mood" to "احساس بازار|Sentiment|مزاج السوق|Piyasa hissi",
    "dom" to "سلطه بیت‌کوین|BTC dominance|هيمنة بيتكوين|BTC hakimiyeti", "hot" to "داغ|Trending|الرائج|Trend",
    "gain" to "صعودی|Gainers|الرابحون|Yükselen", "lose" to "نزولی|Losers|الخاسرون|Düşen",
    "fav" to "علاقه‌مندی|Favorites|المفضلة|Favoriler", "lang" to "زبان|Language|اللغة|Dil", "dash" to "داشبورد و ویجت|Dashboard & widgets|اللوحة والأدوات|Panel ve widget",
    "error" to "داده در دسترس نیست|Data unavailable|البيانات غير متوفرة|Veri yok",
    "view" to "فقط نمایش؛ معامله انجام نمی‌شود|View only, no trading|للعرض فقط|Sadece görüntüleme",
    "hold" to "نگه‌داشتن: افزودن به علاقه‌مندی|Long press to favorite|اضغط مطولاً للتفضيل|Favori için basılı tut"
)

class Gauge(context: Context, private val value: Int) : View(context) {
    override fun onDraw(c: Canvas) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = height * 0.1f
        p.strokeCap = Paint.Cap.ROUND
        val r = minOf(width / 2f, height.toFloat()) * 0.82f
        val cx = width / 2f
        val cy = height * 0.92f
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        listOf("#F6465D", "#E8751A", "#F5B700", "#3CBF8A", "#0BA868").forEachIndexed { i, col ->
            p.color = Color.parseColor(col)
            c.drawArc(oval, 183f + i * 36, 30f, false, p)
        }
        if (value < 0) return
        val a = Math.toRadians(180 + value * 1.8)
        p.style = Paint.Style.FILL
        p.color = Color.BLACK
        c.drawCircle(cx + r * Math.cos(a).toFloat(), cy + r * Math.sin(a).toFloat(), height * 0.09f, p)
        p.textAlign = Paint.Align.CENTER
        p.textSize = height * 0.28f
        c.drawText(value.toString(), cx, cy - height * 0.08f, p)
    }
}

class ExchangeActivity : Activity() {
    private val green = Color.parseColor("#0BA868")
    private val red = Color.parseColor("#F6465D")
    private val ink = Color.parseColor("#111111")
    private val grey = Color.parseColor("#8A8F99")
    private val soft = Color.parseColor("#F3F4F6")
    private val codes = listOf("btc", "eth", "bnb", "sol", "xrp", "ada", "doge", "trx", "ltc", "link", "dot", "avax", "shib", "uni", "atom", "bch", "etc", "not")
    private var rows = listOf<Row>()
    private var mood = -1
    private var dominance = "—"
    private var tab = 0
    private var filter = 0
    private var query = ""
    private var coin = "btc"
    private var asks = listOf<Pair<Double, Double>>()
    private var bids = listOf<Pair<Double, Double>>()
    private var failed = false
    private var backup = false
    private lateinit var box: LinearLayout
    private lateinit var head: LinearLayout
    private lateinit var nav: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { load(); handler.postDelayed(this, 5000) }
    }
    private val prefs by lazy { getSharedPreferences("pilex", MODE_PRIVATE) }
    private fun lang() = prefs.getInt("lang", 0)
    private fun t(key: String) = words.getValue(key).split("|")[lang()]

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (!prefs.getBoolean("light_set", false)) prefs.edit().putBoolean("dark", false).putBoolean("light_set", true).apply()
        build()
    }

    private var shownLang = -1
    private var busy = false
    private var time = ""

    override fun onResume() {
        super.onResume()
        if (shownLang >= 0 && shownLang != lang()) build()
        shownLang = lang()
        handler.post(tick)
    }
    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }

    private fun build() {
        val root = column()
        root.setBackgroundColor(Color.WHITE)
        root.layoutDirection = if (lang() == 0 || lang() == 2) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        head = column()
        head.setPadding(dp(16), dp(12), dp(16), 0)
        box = column()
        box.setPadding(dp(16), 0, dp(16), dp(16))
        val scroll = ScrollView(this)
        scroll.addView(box)
        nav = LinearLayout(this)
        nav.setPadding(0, dp(8), 0, dp(8))
        root.addView(head)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(View(this).apply { setBackgroundColor(soft) }, LinearLayout.LayoutParams(-1, dp(1)))
        root.addView(nav)
        setContentView(root)
        open(tab)
    }

    private fun open(i: Int) {
        tab = i
        head.removeAllViews()
        val top = LinearLayout(this)
        top.gravity = Gravity.CENTER_VERTICAL
        val profile = Glyph(this, 5, ink)
        profile.setOnClickListener { menu() }
        top.addView(profile, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(10) })
        head.addView(top, margin(0))
        if (i < 2) {
            val e = EditText(this)
            e.hint = "🔍  " + t("search")
            e.setText(query)
            e.textSize = 15f
            e.setSingleLine()
            e.setTextColor(ink)
            e.setHintTextColor(grey)
            e.background = round(soft, 24)
            e.setPadding(dp(16), dp(10), dp(16), dp(10))
            e.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { query = s.toString().trim(); fill() }
            })
            top.addView(e, LinearLayout.LayoutParams(0, -2, 1f))
        }
        nav.removeAllViews()
        listOf("home" to 0, "markets" to 1, "trade" to 2, "futures" to 3, "assets" to 4).forEachIndexed { n, (key, icon) ->
            val c = column()
            c.gravity = Gravity.CENTER
            val color = if (n == tab) ink else grey
            c.addView(Glyph(this, icon, color), LinearLayout.LayoutParams(dp(24), dp(24)))
            c.addView(text(t(key), 11f, color, n == tab).apply { gravity = Gravity.CENTER })
            c.setOnClickListener { open(n) }
            nav.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        }
        fill()
        load()
    }

    private var panel: TradePanel? = null

    private fun fill() {
        if (tab == 2 || tab == 3) {
            var current = panel
            if (current == null || current.parent !== box || current.code != coin || current.futures != (tab == 3)) {
                box.removeAllViews()
                current = TradePanel(this, coin, tab == 3, ::t, { pick() }) { fill() }
                panel = current
                box.addView(current)
            }
            current.update(prices(), asks, bids, rows.find { it.code == coin }?.change, time)
            return
        }
        box.removeAllViews()
        if (failed) box.addView(text(t("error"), 13f, red))
        if (backup) box.addView(text("CoinLore (USD) • Nobitex ✗ • VPN?", 12f, grey))
        when (tab) {
            0 -> { if (query.isEmpty()) header(); list() }
            1 -> list()
            else -> Demo.assets(this, box, prices(), ::t) { fill() }
        }
    }

    private var sort = 0
    private var toman = 0.0

    private fun header() {
        val top = LinearLayout(this)
        top.gravity = Gravity.CENTER_VERTICAL
        val values = column()
        val total = Demo.total(this, prices())
        val gain = total - 10000 - Demo.account(this).optDouble("added", 0.0)
        values.addView(text(t("total") + " (" + t("demo") + ") 👁", 13f, grey))
        values.addView(text(if (rows.isEmpty()) "—" else String.format(Locale.US, "%,.2f USDT", total), 28f, ink, true))
        if (rows.isNotEmpty()) values.addView(text("PNL " + String.format(Locale.US, "%+,.2f USDT", gain), 13f, if (gain >= 0) green else red))
        top.addView(values, LinearLayout.LayoutParams(0, -2, 1f))
        val funds = text("＋ " + t("assets"), 13f, Color.WHITE, true)
        funds.background = round(ink, 20)
        funds.setPadding(dp(16), dp(8), dp(16), dp(8))
        funds.setOnClickListener { open(4) }
        top.addView(funds)
        box.addView(top, margin(14))

        val quick = LinearLayout(this)
        fun action(icon: Int, label: String, run: () -> Unit) {
            val c = column()
            c.gravity = Gravity.CENTER_HORIZONTAL
            val frame = column()
            frame.gravity = Gravity.CENTER
            frame.background = outline()
            frame.addView(Glyph(this, icon, ink), LinearLayout.LayoutParams(dp(24), dp(24)))
            c.addView(frame, LinearLayout.LayoutParams(dp(50), dp(50)))
            c.addView(text(label, 11f, ink).apply { gravity = Gravity.CENTER; maxLines = 1 }, margin(6))
            c.setOnClickListener { run() }
            quick.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        }
        action(0, t("iran")) { go(IranActivity::class.java) }
        action(1, t("chart")) { startActivity(Intent(this, ChartActivity::class.java).putExtra("code", coin)) }
        action(2, t("trade")) { open(2) }
        action(3, t("signal")) { go(SignalActivity::class.java) }
        action(4, t("more")) { go(MenuActivity::class.java) }
        box.addView(quick, margin(18))

        val cards = LinearLayout(this)
        val left = card()
        left.addView(text(t("mood"), 12f, grey))
        left.addView(Gauge(this, mood), LinearLayout.LayoutParams(-1, dp(82)))
        val right = card()
        right.addView(text(t("dom"), 12f, grey))
        right.addView(text(dominance, 22f, ink, true))
        right.addView(text("USDT", 12f, grey), margin(10))
        right.addView(text(if (toman > 0) String.format(Locale.US, "%,.0f IRT", toman) else "—", 16f, ink, true))
        cards.addView(left, LinearLayout.LayoutParams(0, dp(140), 1f))
        cards.addView(right, LinearLayout.LayoutParams(0, dp(140), 1f).apply { marginStart = dp(10) })
        box.addView(cards, margin(18))
    }

    private fun outline() = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.parseColor("#EAECEF")) }

    private fun list() {
        val names = if (tab == 0) listOf(t("hot") + " 🔥", t("gain"), t("lose"), "24h Vol", t("fav"))
        else listOf(t("fav"), "USDT", t("gain"), t("lose"))
        val tabs = LinearLayout(this)
        names.forEachIndexed { i, name ->
            val on = i == filter.coerceAtMost(names.lastIndex)
            val c = column()
            c.addView(text(name, 14f, if (on) ink else grey, on).apply { gravity = Gravity.CENTER; maxLines = 1 })
            c.addView(View(this).apply { setBackgroundColor(if (on) Color.parseColor("#F0B90B") else Color.TRANSPARENT) },
                LinearLayout.LayoutParams(dp(24), dp(3)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(6) })
            c.setOnClickListener { filter = i; fill() }
            tabs.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        }
        box.addView(tabs, margin(16))

        val head = LinearLayout(this)
        fun sortHead(label: String, key: Int, width: Int, weight: Float, side: Int) {
            val v = text(label + if (sort == key) " ▼" else " ↕", 11f, grey)
            v.gravity = side
            v.setOnClickListener { sort = if (sort == key) 0 else key; fill() }
            head.addView(v, LinearLayout.LayoutParams(width, -2, weight))
        }
        sortHead("Pair / Vol", 1, 0, 1f, Gravity.START)
        sortHead(t("price"), 2, -2, 0f, Gravity.END)
        sortHead("24h", 3, dp(96), 0f, Gravity.END)
        box.addView(head, margin(12))

        val fav = prefs.getStringSet("fav", emptySet())!!
        var shown = rows.filter { query.isEmpty() || it.code.contains(query, true) }
        val index = filter.coerceAtMost(names.lastIndex)
        shown = if (tab == 0) when (index) {
            0 -> shown.sortedByDescending { Math.abs(it.change) }
            1 -> shown.filter { it.change > 0 }.sortedByDescending { it.change }
            2 -> shown.filter { it.change < 0 }.sortedBy { it.change }
            3 -> shown.sortedByDescending { it.volume }
            else -> shown.filter { it.code in fav }
        } else when (index) {
            0 -> shown.filter { it.code in fav }
            1 -> shown
            2 -> shown.filter { it.change > 0 }.sortedByDescending { it.change }
            else -> shown.filter { it.change < 0 }.sortedBy { it.change }
        }
        shown = when (sort) {
            1 -> shown.sortedBy { it.code }
            2 -> shown.sortedByDescending { it.price }
            3 -> shown.sortedByDescending { it.change }
            else -> shown
        }
        shown.forEach { x ->
            val r = LinearLayout(this)
            r.gravity = Gravity.CENTER_VERTICAL
            r.setPadding(0, dp(11), 0, dp(11))
            val logo = text(x.code.take(1).uppercase(), 15f, Color.WHITE, true)
            logo.gravity = Gravity.CENTER
            logo.background = round(Color.HSVToColor(floatArrayOf((codes.indexOf(x.code) * 47 % 360).toFloat(), 0.65f, 0.8f)), 20)
            r.addView(logo, LinearLayout.LayoutParams(dp(34), dp(34)))
            Logos.load(this, logo, x.code)
            val name = column()
            name.setPadding(dp(10), 0, dp(10), 0)
            name.addView(text((if (x.code in fav) "★ " else "") + x.code.uppercase(), 16f, ink, true))
            name.addView(text(short(x.volume), 11f, grey))
            r.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            val price = column()
            price.gravity = Gravity.END
            price.addView(text(number(x.price), 15f, ink, true).apply { gravity = Gravity.END })
            price.addView(text(if (toman > 0) String.format(Locale.US, "%,.0f IRT", x.price * toman) else "$", 11f, grey).apply { gravity = Gravity.END })
            r.addView(price, LinearLayout.LayoutParams(-2, -2))
            val pill = text("\u200E" + String.format(Locale.US, "%+.2f%%", x.change), 13f, Color.WHITE, true)
            pill.gravity = Gravity.CENTER
            pill.background = round(if (x.change >= 0) green else red, 6)
            r.addView(pill, LinearLayout.LayoutParams(dp(82), dp(34)).apply { marginStart = dp(14) })
            r.setOnClickListener { coin = x.code; asks = listOf(); bids = listOf(); open(2) }
            r.setOnLongClickListener {
                val set = fav.toMutableSet()
                if (!set.remove(x.code)) set.add(x.code)
                prefs.edit().putStringSet("fav", set).apply()
                fill()
                true
            }
            box.addView(r)
        }
        if (shown.isEmpty()) box.addView(text("—", 20f, grey).apply { gravity = Gravity.CENTER }, margin(30))
        box.addView(text(t("hold"), 11f, grey), margin(8))
    }

    private fun prices() = rows.associate { it.code to it.price }

    private fun pick() {
        AlertDialog.Builder(this).setItems(codes.map { it.uppercase() }.toTypedArray()) { _, i -> coin = codes[i]; asks = listOf(); bids = listOf(); fill(); load() }.show()
    }

    private fun menu() = go(MenuActivity::class.java)

    private fun get(url: String): String {
        val c = URL(url).openConnection()
        c.useCaches = false
        c.connectTimeout = 8000
        c.readTimeout = 8000
        return c.getInputStream().bufferedReader().readText()
    }

    private fun load() {
        if (busy) return
        busy = true
        val wanted = coin
        val onBook = tab == 2 || tab == 3
        Thread {
            runCatching {
                toman = JSONObject(get("https://apiv2.nobitex.ir/market/stats?srcCurrency=usdt&dstCurrency=rls"))
                    .getJSONObject("stats").getJSONObject("usdt-rls").getString("latest").toDouble() / 10
            }
            val fresh = runCatching {
                val s = JSONObject(get("https://apiv2.nobitex.ir/market/stats?srcCurrency=${codes.joinToString(",")}&dstCurrency=usdt")).getJSONObject("stats")
                codes.mapNotNull { code ->
                    val o = s.optJSONObject("$code-usdt") ?: return@mapNotNull null
                    val price = o.optString("latest").toDoubleOrNull() ?: return@mapNotNull null
                    Row(code, price, o.optString("dayChange").toDoubleOrNull() ?: 0.0, o.optString("volumeDst").toDoubleOrNull() ?: 0.0)
                }
            }.getOrNull()
            val other = if (!fresh.isNullOrEmpty()) null else runCatching {
                val a = JSONObject(get("https://api.coinlore.net/api/tickers/?start=0&limit=100")).getJSONArray("data")
                List(a.length()) { a.getJSONObject(it) }.mapNotNull { o ->
                    val code = o.getString("symbol").lowercase()
                    val price = o.optString("price_usd").toDoubleOrNull()
                    if (code !in codes || price == null) null
                    else Row(code, price, o.optString("percent_change_24h").toDoubleOrNull() ?: 0.0, o.optDouble("volume24", 0.0))
                }.distinctBy { it.code }
            }.getOrNull()
            runOnUiThread {
                backup = !other.isNullOrEmpty()
                if (backup) { rows = other!!; time = java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date()) }
            }
            runOnUiThread { failed = fresh.isNullOrEmpty() && !backup; if (!fresh.isNullOrEmpty()) { rows = fresh; time = java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date()); Orders.process(this, prices()) }; fill() }
            if (onBook) runCatching {
                val j = JSONObject(get("https://apiv2.nobitex.ir/v3/orderbook/${wanted.uppercase()}USDT"))
                fun side(a: JSONArray) = List(a.length()) { a.getJSONArray(it).getString(0).toDouble() to a.getJSONArray(it).getString(1).toDouble() }
                var sell = side(j.getJSONArray("asks"))
                var buy = side(j.getJSONArray("bids"))
                if (sell.isNotEmpty() && buy.isNotEmpty() && sell.minOf { it.first } < buy.maxOf { it.first }) sell = buy.also { buy = sell }
                runOnUiThread {
                    if (wanted == coin) { asks = sell.sortedBy { it.first }.take(8); bids = buy.sortedByDescending { it.first }.take(8); fill() }
                }
            }
            if (mood < 0) runCatching {
                mood = JSONObject(get("https://api.alternative.me/fng/")).getJSONArray("data").getJSONObject(0).getString("value").toInt()
            }
            if (dominance == "—") runCatching {
                dominance = JSONArray(get("https://api.coinlore.net/api/global/")).getJSONObject(0).getString("btc_d") + "%"
                runOnUiThread { if (tab == 0) fill() }
            }
            runOnUiThread { busy = false }
        }.start()
    }

    private fun go(c: Class<*>) = startActivity(Intent(this, c))
    private fun number(v: Double) = String.format(Locale.US, if (v >= 100) "%,.1f" else if (v >= 1) "%.4f" else "%.8f", v)
    private fun short(v: Double) = if (v >= 1e6) String.format(Locale.US, "%.2fM", v / 1e6) else if (v >= 1e3) String.format(Locale.US, "%.2fK", v / 1e3) else String.format(Locale.US, "%.2f", v)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun round(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private fun margin(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun card() = column().apply {
        setPadding(dp(14), dp(12), dp(14), dp(10))
        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setStroke(dp(1), Color.parseColor("#E5E7EB")) }
    }
    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
}
