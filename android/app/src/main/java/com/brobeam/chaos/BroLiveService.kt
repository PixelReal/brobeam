package com.brobeam.chaos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Maintains a lightweight streaming connection to https://ntfy.sh/brobeam_v1_<room>/json
 * so incoming button presses from the iPhone homeboy update the Android Home Screen Widget in <0.3s!
 */
class BroLiveService : Service() {
    @Volatile
    private var running = false
    private var activeConn: HttpURLConnection? = null
    private var workerThread: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!BroPrefs.isRadarEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val statusNotif = buildRadarNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(RADAR_NOTIF_ID, statusNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(RADAR_NOTIF_ID, statusNotif)
            }
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!running) {
            running = true
            startStreamLoop()
        } else {
            // Reconnect if room code changed
            try { activeConn?.disconnect() } catch (_: Exception) {}
        }
        return START_STICKY
    }

    private fun startStreamLoop() {
        workerThread = thread(name = "BroLiveStream", isDaemon = true) {
            while (running && BroPrefs.isRadarEnabled(this)) {
                val room = BroPrefs.getRoomCode(this)
                val topic = BroConfig.topicName(room)
                var conn: HttpURLConnection? = null
                try {
                    val url = URL("https://ntfy.sh/$topic/json?since=10m")
                    conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 90000
                        useCaches = false
                    }
                    activeConn = conn

                    if (conn.responseCode in 200..299) {
                        BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { reader ->
                            var line = reader.readLine()
                            while (running && line != null) {
                                BroNetwork.parseNtfyLine(line)?.let { payload ->
                                    handleIncomingPayload(payload)
                                }
                                line = reader.readLine()
                            }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    try { conn?.disconnect() } catch (_: Exception) {}
                }

                if (running) {
                    try { Thread.sleep(3000L) } catch (_: InterruptedException) {}
                }
            }
        }
    }

    private fun handleIncomingPayload(payload: BroPayload) {
        val prevCid = BroPrefs.getLastNotifiedCid(this)
        val prevLatest = BroPrefs.getLatest(this)
        if (payload.cid == prevCid || payload.ts < prevLatest.ts) {
            return
        }

        BroPrefs.saveLatest(this, payload)
        BroPrefs.setLastNotifiedCid(this, payload.cid)
        BroWidgetProvider.updateAllWidgets(this, payload)
        sendBroadcast(Intent(BroConfig.ACTION_LOCAL_UPDATED).setPackage(packageName))

        // Fire meme sound + heads-up alert when attack came from the other phone!
        if (payload.platform != "android" || payload.sender != BroPrefs.getSenderName(this)) {
            BroSoundEngine.playMemeEffect(this, payload.moveId)
            postIncomingAttackAlert(this, payload)
        }
    }

    private fun buildRadarNotification(): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            301,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_RADAR)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("BroBeam Radar Active (${BroPrefs.getRoomCode(this)})")
            .setContentText("Listening for instant widget attacks from homeboy...")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPi)
            .build()
    }

    override fun onDestroy() {
        running = false
        try { activeConn?.disconnect() } catch (_: Exception) {}
        workerThread?.interrupt()
        super.onDestroy()
    }

    companion object {
        private const val RADAR_NOTIF_ID = 9001
        private const val CHANNEL_RADAR = "brobeam_radar"
        private const val CHANNEL_ATTACK = "brobeam_attacks"

        fun ensureChannels(ctx: Context) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val radarChan = NotificationChannel(
                CHANNEL_RADAR,
                "BroBeam Live Widget Sync",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps your Home Screen widget instant-synced with your bro"
            }
            val attackChan = NotificationChannel(
                CHANNEL_ATTACK,
                "Incoming Bro Attacks",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when your homeboy hijacks your widget"
                enableVibration(true)
            }
            nm.createNotificationChannel(radarChan)
            nm.createNotificationChannel(attackChan)
        }

        fun postIncomingAttackAlert(ctx: Context, payload: BroPayload) {
            try {
                ensureChannels(ctx)
                val openPi = PendingIntent.getActivity(
                    ctx,
                    302,
                    Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notif = NotificationCompat.Builder(ctx, CHANNEL_ATTACK)
                    .setSmallIcon(android.R.drawable.stat_sys_warning)
                    .setContentTitle("${payload.emoji} ${payload.sender}: ${payload.headline}")
                    .setContentText(payload.roast)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(payload.roast))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(openPi)
                    .build()

                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify((System.currentTimeMillis() % 10000).toInt() + 1000, notif)
            } catch (_: Exception) {
            }
        }

        fun startIfEnabled(ctx: Context) {
            scheduleFallbackWorker(ctx)
            if (!BroPrefs.isRadarEnabled(ctx)) return
            try {
                ctx.startForegroundService(Intent(ctx, BroLiveService::class.java))
            } catch (_: Exception) {
            }
        }

        fun scheduleFallbackWorker(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<BroSyncWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(ctx.applicationContext).enqueueUniquePeriodicWork(
                "BroBeamPeriodicSync",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}

class BroSyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val recent = BroNetwork.fetchRecent(BroPrefs.getRoomCode(applicationContext), "24h")
        recent.lastOrNull()?.let { newest ->
            BroPrefs.saveLatest(applicationContext, newest)
            BroWidgetProvider.updateAllWidgets(applicationContext, newest)
        }
        return Result.success()
    }
}
