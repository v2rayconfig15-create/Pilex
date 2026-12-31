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
                val text = content(context)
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

    private fun content(context: Context): String {
        val all = listOf("btc" to "بیت‌کوین", "eth" to "اتریوم", "usdt" to "تتر", "gold" to "طلای ۱۸")
        val chosen = context.getSharedPreferences("pilex", Context.MODE_PRIVATE).getStringSet("widget", null)
        val show = all.filter { chosen == null || it.first in chosen }.take(listOf(1, 2, 4)[kind])
        val q = runCatching { Store.quotes(listOf("btc", "eth", "usdt")) }.getOrNull()
        val lines = show.map { (code, name) ->
            val v = if (code != "gold") q?.get(code)?.first else runCatching {
                val c = URL("https://iran-market.github.io/data/popular.json").openConnection()
                c.connectTimeout = 4000
                c.readTimeout = 4000
                val a = JSONObject(c.getInputStream().bufferedReader().readText()).getJSONArray("data")
                (0 until a.length()).map { a.getJSONObject(it) }
                    .first { it.getString("symbol") == "GOLD_18K_IRR" }.getDouble("price")
            }.getOrNull()
            "$name: ${money(v)}"
        }
        return (lines + "تومان • ${SimpleDateFormat("HH:mm", Locale.US).format(Date())} ⟳").joinToString("\n")
    }
}

class SmallWidget : PriceWidget(0)
class MediumWidget : PriceWidget(1)
class LargeWidget : PriceWidget(2)
