package com.soni08.remotetarget.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RemoteTargetService : Service() {

    companion object {
        const val CHANNEL_ID = "remote_target_bg_channel"
        const val NOTIF_ID = 24001

        fun startService(context: Context) {
            val intent = Intent(context, RemoteTargetService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val authUrl = "https://ss752723.stars.ne.jp/remote_auth/auth_api.php"
    private val relayUrl = "https://ss752723.stars.ne.jp/remote_auth/relay_api.php"
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private var lastMsgId = 0

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification("バックグラウンド常時待機中"))
        scheduler.scheduleWithFixedDelay({ runLoopTick() }, 0, 1, TimeUnit.SECONDS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scheduler.shutdownNow()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Remote Target Background Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RemoteTargetAndroidDaemon")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .build()
    }

    private fun runLoopTick() {
        try {
            val prefs = getSharedPreferences("android_daemon_prefs", Context.MODE_PRIVATE)
            var chId = prefs.getString("channel_id", "").orEmpty()
            var token = prefs.getString("session_token", "").orEmpty()
            val lid = prefs.getString("login_id", "").orEmpty()
            val pw = prefs.getString("password", "").orEmpty()
            val ck = prefs.getString("connect_key", "").orEmpty()
            val sa = prefs.getString("secret_answer", "").orEmpty()

            if (lid.isEmpty() || pw.isEmpty() || ck.isEmpty() || sa.isEmpty()) return

            if (chId.isEmpty() || token.isEmpty()) {
                val authBody = JSONObject().apply {
                    put("action", "login_local_connect")
                    put("login_id", lid)
                    put("password", pw)
                    put("connect_key", ck)
                    put("secret_answer", sa)
                    put("role", "target")
                }
                val authRes = postJson(authUrl, authBody)
                if (authRes.optBoolean("ok", false)) {
                    chId = authRes.optString("channel_id", "")
                    token = authRes.optString("session_token", "")
                    prefs.edit()
                        .putString("channel_id", chId)
                        .putString("session_token", token)
                        .apply()
                } else {
                    return
                }
            }

            val pollBody = JSONObject().apply {
                put("action", "poll")
                put("role", "target")
                put("channel_id", chId)
                put("session_token", token)
                put("after_id", lastMsgId)
            }
            val pollRes = postJson(relayUrl, pollBody)
            if (pollRes.optBoolean("ok", false)) {
                lastMsgId = pollRes.optInt("after_id", lastMsgId)
            } else if (pollRes.optString("error") == "unauthorized" || pollRes.optString("error") == "invalid_session") {
                prefs.edit().putString("channel_id", "").putString("session_token", "").apply()
            }
        } catch (_: Exception) {
        }
    }

    private fun postJson(targetUrl: String, body: JSONObject): JSONObject {
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 8000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
        val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        conn.disconnect()
        return JSONObject(raw)
    }
}
