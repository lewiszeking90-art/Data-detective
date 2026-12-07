package com.datadetective

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import kotlin.concurrent.thread

data class AppTraffic(val label: String, val packageName: String, val received: Long, val sent: Long) {
    val total: Long get() = received + sent
}

class MainActivity : Activity() {
    private lateinit var statsManager: NetworkStatsManager
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var totalText: TextView
    private lateinit var refreshButton: Button
    @Volatile private var running = false
    private val fmt = DecimalFormat("#,##0.00")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        statsManager = getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        buildScreen()
        updatePermissionState()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 34, 36, 28)
            setBackgroundColor(Color.rgb(12, 18, 31))
        }
        scroll.addView(page)
        setContentView(scroll)

        page.addView(TextView(this).apply {
            text = "DATA DETECTIVE"
            textSize = 25f
            setTextColor(Color.WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
        })
        page.addView(TextView(this).apply {
            text = "Surveillance de ta consommation Internet"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 6, 0, 22)
        })

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 20, 22, 20)
            setBackgroundColor(Color.rgb(26, 38, 58))
        }
        page.addView(panel)
        panel.addView(TextView(this).apply {
            text = "CONSOMMATION AUJOURD'HUI"
            textSize = 12f
            setTextColor(Color.rgb(160, 185, 220))
        })
        totalText = TextView(this).apply {
            text = "—"
            textSize = 32f
            setTextColor(Color.WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 7, 0, 4)
        }
        panel.addView(totalText)
        status = TextView(this).apply {
            text = "Vérification de l'autorisation…"
            textSize = 13f
            setTextColor(Color.LTGRAY)
        }
        panel.addView(status)

        page.addView(Button(this).apply {
            text = "ACTIVER L'ACCÈS AUX STATISTIQUES"
            setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        })
        refreshButton = Button(this).apply {
            text = "ACTUALISER MAINTENANT"
            setOnClickListener { loadTraffic() }
        }
        page.addView(refreshButton)
        page.addView(TextView(this).apply {
            text = "APPLICATIONS — DU PLUS GOURMAND AU MOINS GOURMAND"
            textSize = 13f
            setTextColor(Color.rgb(115, 190, 255))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 26, 0, 12)
        })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(list)
        page.addView(TextView(this).apply {
            text = "Les chiffres proviennent des statistiques Android. Ils peuvent être arrondis ou mis à jour avec un délai. Le suivi se rafraîchit lorsque cette page reste ouverte."
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(0, 24, 0, 8)
        })
    }

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    private fun updatePermissionState() {
        if (hasUsageAccess()) {
            status.text = "Autorisation accordée • actualisation automatique active"
            loadTraffic()
        } else {
            status.text = "Autorisation nécessaire : ouvre les paramètres et autorise Data Detective."
            totalText.text = "En attente"
        }
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun queryUid(uid: Int, networkType: Int, start: Long, end: Long): Pair<Long, Long> {
        var rx = 0L
        var tx = 0L
        var query: NetworkStats? = null
        try {
            query = statsManager.queryDetailsForUid(networkType, null, start, end, uid)
            val bucket = NetworkStats.Bucket()
            while (query.hasNextBucket()) {
                query.getNextBucket(bucket)
                rx += bucket.rxBytes
                tx += bucket.txBytes
            }
        } catch (_: Exception) {
        } finally {
            query?.close()
        }
        return Pair(rx, tx)
    }

    private fun loadTraffic() {
        if (!hasUsageAccess()) {
            updatePermissionState()
            return
        }
        refreshButton.isEnabled = false
        status.text = "Lecture des statistiques Android…"
        thread {
            val start = startOfToday()
            val end = System.currentTimeMillis()
            val apps = try { packageManager.getInstalledApplications(0) } catch (_: Exception) { emptyList() }
            val results = ArrayList<AppTraffic>()
            var allRx = 0L
            var allTx = 0L

            for (app in apps) {
                if (app.uid < 10000) continue
                val mobile = queryUid(app.uid, ConnectivityManager.TYPE_MOBILE, start, end)
                val wifi = queryUid(app.uid, ConnectivityManager.TYPE_WIFI, start, end)
                val rx = mobile.first + wifi.first
                val tx = mobile.second + wifi.second
                if (rx + tx > 0) {
                    val label = try { packageManager.getApplicationLabel(app).toString() } catch (_: Exception) { app.packageName }
                    results.add(AppTraffic(label, app.packageName, rx, tx))
                    allRx += rx
                    allTx += tx
                }
            }
            results.sortByDescending { it.total }
            runOnUiThread {
                totalText.text = formatBytes(allRx + allTx)
                status.text = "Mis à jour à ${SimpleDateFormat("HH:mm:ss").format(Date())} • ↓ ${formatBytes(allRx)} • ↑ ${formatBytes(allTx)}"
                renderResults(results)
                refreshButton.isEnabled = true
            }
        }
    }

    private fun renderResults(results: List<AppTraffic>) {
        list.removeAllViews()
        if (results.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Aucune consommation détectée aujourd'hui, ou statistiques indisponibles."
                setTextColor(Color.LTGRAY)
                textSize = 14f
                setPadding(0, 12, 0, 12)
            })
            return
        }
        results.forEachIndexed { index, item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 14, 16, 14)
                setBackgroundColor(if (index % 2 == 0) Color.rgb(25, 34, 50) else Color.rgb(19, 28, 43))
            }
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(TextView(this).apply {
                text = item.label
                textSize = 16f
                setTextColor(Color.WHITE)
                setTypeface(null, android.graphics.Typeface.BOLD)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(TextView(this).apply {
                text = formatBytes(item.total)
                textSize = 15f
                setTextColor(Color.rgb(95, 205, 255))
                setTypeface(null, android.graphics.Typeface.BOLD)
            })
            card.addView(top)
            card.addView(TextView(this).apply {
                text = "↓ ${formatBytes(item.received)} reçus     ↑ ${formatBytes(item.sent)} envoyés"
                textSize = 13f
                setTextColor(Color.LTGRAY)
                setPadding(0, 7, 0, 2)
            })
            card.addView(TextView(this).apply {
                text = item.packageName
                textSize = 10f
                setTextColor(Color.GRAY)
            })
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 7 })
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "${fmt.format(kb)} Ko"
        val mb = kb / 1024.0
        if (mb < 1024) return "${fmt.format(mb)} Mo"
        return "${fmt.format(mb / 1024.0)} Go"
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) updatePermissionState()
    }

    override fun onStart() {
        super.onStart()
        running = true
        thread {
            while (running) {
                try { Thread.sleep(5000) } catch (_: InterruptedException) {}
                if (running && hasUsageAccess()) runOnUiThread {
                    if (!isFinishing && hasWindowFocus()) loadTraffic()
                }
            }
        }
    }

    override fun onStop() {
        running = false
        super.onStop()
    }
}
