package com.brobeam.chaos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import java.util.concurrent.Executors

class BroWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        renderWidgets(context, appWidgetManager, appWidgetIds, BroPrefs.getLatest(context))
        val pending = goAsync()
        ioPool.execute {
            try {
                val recent = BroNetwork.fetchRecent(BroPrefs.getRoomCode(context), "24h")
                recent.lastOrNull()?.let { newest ->
                    BroPrefs.saveLatest(context, newest)
                    updateAllWidgets(context, newest)
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return

        val moveId: String? = when (action) {
            ACTION_SEND_FART -> "fart"
            ACTION_SEND_DAP -> "dap"
            ACTION_SEND_OIL -> "oil"
            ACTION_SEND_ROULETTE -> "roulette"
            else -> null
        }

        if (moveId != null) {
            BroSoundEngine.triggerVibration(context, shortPulse = true)
            val nextStreak = BroPrefs.getStreak(context) + 1
            val payload = BroMovePreset.buildPayload(
                moveId = moveId,
                sender = BroPrefs.getSenderName(context),
                streak = nextStreak
            )
            BroPrefs.saveLatest(context, payload)
            BroPrefs.setLastNotifiedCid(context, payload.cid)
            updateAllWidgets(context, payload)
            context.sendBroadcast(Intent(BroConfig.ACTION_LOCAL_UPDATED).setPackage(context.packageName))

            val pending = goAsync()
            ioPool.execute {
                try {
                    BroNetwork.sendMove(BroPrefs.getRoomCode(context), payload)
                } finally {
                    pending.finish()
                }
            }
        } else if (action == ACTION_REFRESH_WIDGET) {
            BroSoundEngine.triggerVibration(context, shortPulse = true)
            val pending = goAsync()
            ioPool.execute {
                try {
                    val recent = BroNetwork.fetchRecent(BroPrefs.getRoomCode(context), "24h")
                    recent.lastOrNull()?.let { newest ->
                        BroPrefs.saveLatest(context, newest)
                        updateAllWidgets(context, newest)
                        context.sendBroadcast(Intent(BroConfig.ACTION_LOCAL_UPDATED).setPackage(context.packageName))
                    }
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_SEND_FART = "com.brobeam.chaos.ACTION_SEND_FART"
        const val ACTION_SEND_DAP = "com.brobeam.chaos.ACTION_SEND_DAP"
        const val ACTION_SEND_OIL = "com.brobeam.chaos.ACTION_SEND_OIL"
        const val ACTION_SEND_ROULETTE = "com.brobeam.chaos.ACTION_SEND_ROULETTE"
        const val ACTION_REFRESH_WIDGET = "com.brobeam.chaos.ACTION_REFRESH_WIDGET"

        private val ioPool = Executors.newCachedThreadPool()

        fun updateAllWidgets(context: Context, payload: BroPayload = BroPrefs.getLatest(context)) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, BroWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                renderWidgets(context, mgr, ids, payload)
            }
        }

        private fun renderWidgets(
            context: Context,
            mgr: AppWidgetManager,
            ids: IntArray,
            payload: BroPayload
        ) {
            val bgRes = when (payload.theme) {
                "toxic" -> R.drawable.bg_widget_toxic
                "gold" -> R.drawable.bg_widget_gold
                "magenta" -> R.drawable.bg_widget_magenta
                "siren" -> R.drawable.bg_widget_siren
                "cyber" -> R.drawable.bg_widget_cyber
                else -> R.drawable.bg_widget_fire
            }
            val accentColor = when (payload.theme) {
                "toxic" -> Color.parseColor("#7CFF3A")
                "gold" -> Color.parseColor("#FFD60A")
                "magenta" -> Color.parseColor("#FF47D1")
                "siren" -> Color.parseColor("#FF5258")
                "cyber" -> Color.parseColor("#26E0FF")
                else -> Color.parseColor("#FF8A1E")
            }

            val badgeIcon = if (payload.platform == "android") "🤖" else "🍎"
            val senderLine = "$badgeIcon ${payload.sender.uppercase()} • 🔥x${payload.streak} • ${payload.relativeTimeText()}"

            for (widgetId in ids) {
                val views = RemoteViews(context.packageName, R.layout.bro_widget)
                views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
                views.setTextViewText(R.id.widget_sender, senderLine)
                views.setTextColor(R.id.widget_sender, accentColor)
                views.setTextViewText(R.id.widget_emoji, payload.emoji)
                views.setTextViewText(R.id.widget_headline, payload.headline)
                views.setTextColor(R.id.widget_headline, accentColor)
                views.setTextViewText(R.id.widget_roast, payload.roast)

                // Open MainActivity when tapping central reaction stage
                val openAppIntent = Intent(context, MainActivity::class.java)
                val openAppPi = PendingIntent.getActivity(
                    context,
                    200,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_stage, openAppPi)

                // Wire 4 distinct Home Screen buttons + Sync button
                views.setOnClickPendingIntent(R.id.btn_widget_fart, broadcastPi(context, ACTION_SEND_FART, 101))
                views.setOnClickPendingIntent(R.id.btn_widget_dap, broadcastPi(context, ACTION_SEND_DAP, 102))
                views.setOnClickPendingIntent(R.id.btn_widget_oil, broadcastPi(context, ACTION_SEND_OIL, 103))
                views.setOnClickPendingIntent(R.id.btn_widget_rng, broadcastPi(context, ACTION_SEND_ROULETTE, 104))
                views.setOnClickPendingIntent(R.id.widget_refresh_btn, broadcastPi(context, ACTION_REFRESH_WIDGET, 105))

                mgr.updateAppWidget(widgetId, views)
            }
        }

        private fun broadcastPi(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, BroWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
