package com.pilex.app

import android.app.*
import android.app.job.*
import android.content.ComponentName
import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL

object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("tools", Context.MODE_PRIVATE)

    @Synchronized
    fun list(c: Context, key: String): MutableList<JSONObject> {
        val a = JSONArray(prefs(c).getString(key, "[]"))
        return MutableList(a.length()) { a.getJSONObject(it) }
    }

    @Synchronized
    fun edit(c: Context, key: String, change: (MutableList<JSONObject>) -> Unit) {
        val l = list(c, key)
        change(l)
        prefs(c).edit().putString(key, JSONArray(l).toString()).apply()
    }

    fun quotes(codes: List<String>): Map<String, Pair<Double, Double>> {
        if (codes.isEmpty()) return mapOf()
        val con = URL("https://apiv2.nobitex.ir/market/stats?srcCurrency=${codes.distinct().joinToString(",")}&dstCurrency=rls").openConnection()
        con.connectTimeout = 10000
        con.readTimeout = 10000
        val s = JSONObject(con.getInputStream().bufferedReader().readText()).getJSONObject("stats")
        val map = mutableMapOf<String, Pair<Double, Double>>()
        for (code in codes) {
            val o = s.optJSONObject("$code-rls") ?: continue
            val price = o.optString("latest").toDoubleOrNull() ?: continue
            map[code] = price / 10 to (o.optString("dayChange").toDoubleOrNull() ?: 0.0)
        }
        return map
    }

    val types = listOf("شکست مقاومت / قیمت بالاتر از", "شکست حمایت / قیمت پایین‌تر از", "تغییر ۲۴س بیشتر از ٪", "تغییر ۲۴س کمتر از ٪")

    fun check(c: Context): Int {
        val quotes = quotes(list(c, "alerts").map { it.getString("code") })
        val fired = mutableListOf<JSONObject>()
        edit(c, "alerts") { alerts ->
            alerts.removeAll { a ->
                val q = quotes[a.getString("code")] ?: return@removeAll false
                val v = a.getDouble("value")
                val hit = when (a.getInt("type")) {
                    0 -> q.first >= v
                    1 -> q.first <= v
                    2 -> q.second >= v
                    else -> q.second <= v
                }
                if (hit) fired.add(a)
                hit
            }
        }
        val nm = c.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("alerts", "هشدارها", NotificationManager.IMPORTANCE_HIGH))
        for (a in fired) {
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, "alerts") else Notification.Builder(c)
            val text = "${a.getString("code").uppercase()}: ${types[a.getInt("type")]} ${a.getDouble("value")}"
            nm.notify(text.hashCode(), b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("هشدار pilex").setContentText(text).build())
        }
        return fired.size
    }

    fun schedule(c: Context) {
        val s = c.getSystemService(JobScheduler::class.java)
        if (s.getPendingJob(1) != null) return
        s.schedule(JobInfo.Builder(1, ComponentName(c, AlertJob::class.java))
            .setPeriodic(15 * 60 * 1000L)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true).build())
    }
}

class AlertJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        Thread {
            runCatching { Store.check(this) }
            jobFinished(p, false)
        }.start()
        return true
    }

    override fun onStopJob(p: JobParameters) = true
}
