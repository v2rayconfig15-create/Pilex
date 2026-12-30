package com.pilex.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

abstract class PriceWidget(private val kind: Int) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        Thread {
            try {
                val text = content()
                for (id in ids) {
                    val v = RemoteViews(context.packageName, R.layout.widget)
                    v.setTextViewText(R.id.text, text)
                    v.setTextColor(R.id.text, Color.parseColor(listOf("#F3D58A", "#FFFFFF", "#0D1630")[kind]))
                    v.setInt(R.id.text, "setBackgroundResource",
                        listOf(R.drawable.w_navy, R.drawable.w_black, R.drawable.w_light)[kind])
                    val i = Intent(context, javaClass)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id))
                    v.setOnClickPendingIntent(R.id.text, PendingIntent.getBroadcast(
                        context, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                    manager.updateAppWidget(id, v)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun money(v: Double?) = if (v == null) "—" else String.format(Locale("fa"), "%,.0f", v)

    private fun content(): String {
        val q = runCatching { Store.quotes(listOf("btc", "eth", "usdt")) }.getOrNull()
        val lines = mutableListOf("بیت‌کوین: ${money(q?.get("btc")?.first)}")
        if (kind >= 1) lines.add("تتر: ${money(q?.get("usdt")?.first)}")
        if (kind == 2) {
            lines.add("اتریوم: ${money(q?.get("eth")?.first)}")
            val gold = runCatching {
                val c = URL("https://iran-market.github.io/data/popular.json").openConnection()
                c.connectTimeout = 4000
                c.readTimeout = 4000
                val a = JSONObject(c.getInputStream().bufferedReader().readText()).getJSONArray("data")
                (0 until a.length()).map { a.getJSONObject(it) }
                    .first { it.getString("symbol") == "GOLD_18K_IRR" }.getDouble("price")
            }.getOrNull()
            lines.add("طلای ۱۸: ${money(gold)}")
        }
        lines.add("تومان • ${SimpleDateFormat("HH:mm", Locale.US).format(Date())} ⟳")
        return lines.joinToString("\n")
    }
}

class SmallWidget : PriceWidget(0)
class MediumWidget : PriceWidget(1)
class LargeWidget : PriceWidget(2)
