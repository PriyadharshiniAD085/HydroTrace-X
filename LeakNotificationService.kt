package com.example.hydrotracex

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class LeakNotificationService : Service() {

    private val serviceScope    = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val CHANNEL_ID      = "leak_alerts"
    private val CHANNEL_NAME    = "Leak Alerts"
    private val POLL_INTERVAL   = 60_000L
    private val PREFS_NAME      = "notified_leaks"
    private val PREFS_KEY       = "notified_keys"

    // ── Load already-notified keys from SharedPreferences ─────────────────
    private fun loadNotifiedKeys(): MutableSet<String> {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // getStringSet returns a live reference — copy it to a mutable set
        return prefs.getStringSet(PREFS_KEY, emptySet())!!
            .toMutableSet()
    }

    private fun saveNotifiedKeys(keys: Set<String>) {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(PREFS_KEY, keys)
            .apply()
    }

    // ── Only keep the most recent N keys to prevent unbounded growth ───────
    private fun pruneOldKeys(keys: MutableSet<String>, maxSize: Int = 100): MutableSet<String> {
        if (keys.size <= maxSize) return keys
        // Drop oldest entries (set has no order, so we just trim to maxSize)
        return keys.toList().takeLast(maxSize).toMutableSet()
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1, buildForegroundNotification())
        startPolling()
    }

    private fun startPolling() {
        serviceScope.launch {
            while (isActive) {
                checkForLeaks()
                delay(POLL_INTERVAL)
            }
        }
    }

    private suspend fun checkForLeaks() {
        try {
            val url  = URL("https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app/leak_history.json")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod  = "GET"
            conn.connectTimeout = 5000
            conn.readTimeout    = 5000

            if (conn.responseCode == 200) {
                val response = conn.inputStream.bufferedReader().readText()

                // Guard: nothing in database yet
                if (response.trim() == "null" || response.trim().isEmpty()) return

                val json = JSONObject(response)

                // ── Find the single most recent leak not yet notified ──────
                var newestTimestamp = Long.MIN_VALUE
                var newestKey       = ""
                var newestObj: JSONObject? = null

                json.keys().forEach { key ->
                    try {
                        val obj    = json.getJSONObject(key)
                        val status = obj.optString("status", "")
                        val isLeak = status.contains("Leak", ignoreCase = true)

                        if (isLeak) {
                            // Safe timestamp parse — simulator may write String or Long
                            val ts = try {
                                obj.getLong("timestamp")
                            } catch (e: Exception) {
                                obj.optString("timestamp", "0").toLongOrNull() ?: 0L
                            }

                            if (ts > newestTimestamp) {
                                newestTimestamp = ts
                                newestKey       = key
                                newestObj       = obj
                            }
                        }
                    } catch (e: Exception) {
                        // Skip malformed record
                    }
                }

                // ── Only notify if this key is new ─────────────────────────
                if (newestKey.isNotEmpty() && newestObj != null) {
                    val notifiedKeys = loadNotifiedKeys()

                    if (newestKey !in notifiedKeys) {
                        notifiedKeys.add(newestKey)
                        val pruned = pruneOldKeys(notifiedKeys)
                        saveNotifiedKeys(pruned)

                        sendLeakNotification(
                            id       = newestKey.hashCode(),
                            area     = newestObj!!.optString("area",     "Unknown Area"),
                            wardName = newestObj!!.optString("wardName", "Unknown Ward"),
                            severity = newestObj!!.optString("severity", ""),
                            time     = newestObj!!.optString("time",     "")
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun sendLeakNotification(
        id: Int,
        area: String,
        wardName: String,
        severity: String,
        time: String
    ) {
        val intent = packageManager
            .getLaunchIntentForPackage(packageName)
            ?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("from_notification", true)
            }
            ?: Intent(this, RoleSelectionActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

        val pendingIntent = PendingIntent.getActivity(
            this, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val severityEmoji = when (severity.uppercase()) {
            "HIGH"   -> "🔴"
            "MEDIUM" -> "🟡"
            else     -> "🟢"
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("$severityEmoji Leak Detected — $wardName")
            .setContentText("📍 $area")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("📍 $area\n🕐 $time\n⚠️ Severity: ${severity.ifEmpty { "Unknown" }}")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .build()

        with(NotificationManagerCompat.from(this)) {
            try {
                notify(id, notification)
            } catch (e: SecurityException) {
                e.printStackTrace()
            }
        }
    }

    private fun buildForegroundNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("HydroTraceX")
            .setContentText("Monitoring pipeline for leaks...")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            )
            channel.description     = "Alerts for detected pipeline leaks"
            channel.enableVibration(true)
            channel.enableLights(true)
            channel.lightColor      = android.graphics.Color.RED
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}