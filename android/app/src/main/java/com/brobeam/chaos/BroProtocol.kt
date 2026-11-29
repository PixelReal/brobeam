package com.brobeam.chaos

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlin.random.Random

object BroConfig {
    const val DEFAULT_ROOM_CODE = "DAWG7749"
    const val ACTION_LOCAL_UPDATED = "com.brobeam.chaos.ACTION_LOCAL_UPDATED"

    fun sanitizeRoom(raw: String): String {
        val cleaned = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        return if (cleaned.isEmpty()) DEFAULT_ROOM_CODE.lowercase() else cleaned.take(24)
    }

    fun topicName(room: String): String = "brobeam_v1_${sanitizeRoom(room)}"
}

data class BroMovePreset(
    val id: String,
    val shortLabel: String,
    val emoji: String,
    val headline: String,
    val roast: String,
    val theme: String,
    val soundType: String
) {
    companion object {
        private val roulettePool = listOf(
            Quad("🧎‍♂️🛒", "WALMART KNEES", "Just fell to my knees in an AutoZone parking lot thinking about bro.", "cyber"),
            Quad("🧠🫧", "47TB LOBOTOMY", "Beaming 47 terabytes of pure unfiltered brainrot straight to your cortex.", "magenta"),
            Quad("🧀🧱", "WALL GOBLIN", "I am currently inside your walls eating shredded Mexican-blend cheese.", "toxic"),
            Quad("📞👅", "FREAKY BOB CALLING", "Freaky Bob is on Line 2 asking why you haven't dapped bro today.", "magenta"),
            Quad("🦐📐", "SHRIMP POSTURE", "Satellite imagery detected catastrophic C-shaped gamer spine. Sit up lil bro.", "siren"),
            Quad("🦆💼", "GOOSE DIAGNOSIS", "Lab results came back: 0% locked-in genes, 100% certified silly goose.", "gold"),
            Quad("🐦👁️", "GOVERNMENT PIGEON", "Dispatched a tactical drone pigeon to stare through your bedroom window.", "cyber"),
            Quad("🌡️🥶", "IQ AUDIT FAILED", "Warning: Your active IQ temporarily dipped below room temperature (Celsius).", "siren"),
            Quad("🧙‍♂️✨", "SURPRISE BLESSING", "I cast Unexpected Front-Row Parking Spot & Crispy Fries For Bro.", "gold"),
            Quad("🚽⚡", "SKIBIDI EMERGENCY", "Code Brown DEFCON 1. Pray for the structural integrity of this porcelain.", "toxic")
        )

        private data class Quad(val emoji: String, val headline: String, val roast: String, val theme: String)

        val all: List<BroMovePreset> = listOf(
            BroMovePreset("fart", "FART", "💨☢️", "TACTICAL CROPDUST", "Unleashed a weaponized Crunchwrap Supreme onto your home screen (Lethality: 99.4%).", "toxic", "fart"),
            BroMovePreset("dap", "DAP", "🫱💥🫲", "MACH-7 DAP REQUEST", "HAND EXTENDED AT SUPERSONIC SPEED — DO NOT LEAVE YOUR HOMEBOY HANGING.", "gold", "dap"),
            BroMovePreset("oil", "OIL UP", "🧴👀", "GET OILED UP LIL BRO", "Costco 55-gallon drum secured. Check your front porch in 4 minutes.", "magenta", "whistle"),
            BroMovePreset("cooked", "COOKED", "💀📉", "OFFICIALLY COOKED", "NASA orbital sensors confirmed zero remaining aura at your GPS coordinates.", "siren", "boom"),
            BroMovePreset("braincell", "BRAINCELL", "🧠🪫", "BRAINCELL REPOSSESSION", "Mom said it's my turn with the 1 shared braincell. Hand it over RN.", "cyber", "modem"),
            BroMovePreset("broke", "BROKE", "🚨💳", "BROKE BOY RADAR", "Card just declined on a free water cup. Generational poverty alert.", "siren", "alarm"),
            BroMovePreset("gorilla", "MONKE", "🦍🍌", "SILVERBACK PROTOCOL", "Rejecting taxes and human society. Meet me in the woods beating chests.", "fire", "boom"),
            BroMovePreset("clown", "BOZO", "🤡🎪", "CIRCUS HQ DISPATCH", "Honk honk! Your promotion to Chief Executive Bozo was approved unanimously.", "magenta", "honk"),
            BroMovePreset("hopon", "HOP ON", "🎮⚡", "HOP ON RIGHT NOW", "Stop pretending to be productive and get in the lobby immediately.", "cyber", "alarm"),
            BroMovePreset("food", "FEED ME", "🍕🦖", "STARVING VICTORIAN CHILD", "Stomach making humpback whale noises. Tryna demolish 4,000 calories?", "gold", "dap"),
            BroMovePreset("caught4k", "4K", "📸🤨", "CAUGHT IN 8K IMAX", "Screenshotted and uploaded straight to the Federal Hall of Shame.", "siren", "boom"),
            BroMovePreset("roulette", "RNG", "🎰🤪", "BRAINROT ROULETTE", "Spinning the wheel of unhinged delusion...", "fire", "honk")
        )

        fun buildPayload(moveId: String, sender: String, streak: Int): BroPayload {
            val cleanSender = sender.trim().ifEmpty { "Android Bro" }
            val nowSec = System.currentTimeMillis() / 1000L
            if (moveId == "roulette") {
                val pick = roulettePool[Random.nextInt(roulettePool.size)]
                return BroPayload(
                    v = 1,
                    cid = UUID.randomUUID().toString(),
                    sender = cleanSender,
                    platform = "android",
                    moveId = "roulette",
                    emoji = pick.emoji,
                    headline = pick.headline,
                    roast = pick.roast,
                    theme = pick.theme,
                    streak = streak,
                    ts = nowSec
                )
            }
            val preset = all.firstOrNull { it.id == moveId } ?: all[0]
            return BroPayload(
                v = 1,
                cid = UUID.randomUUID().toString(),
                sender = cleanSender,
                platform = "android",
                moveId = preset.id,
                emoji = preset.emoji,
                headline = preset.headline,
                roast = preset.roast,
                theme = preset.theme,
                streak = streak,
                ts = nowSec
            )
        }
    }
}

data class BroPayload(
    val v: Int,
    val cid: String,
    val sender: String,
    val platform: String,
    val moveId: String,
    val emoji: String,
    val headline: String,
    val roast: String,
    val theme: String,
    val streak: Int,
    val ts: Long
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("v", v)
        obj.put("cid", cid)
        obj.put("sender", sender)
        obj.put("platform", platform)
        obj.put("moveId", moveId)
        obj.put("emoji", emoji)
        obj.put("headline", headline)
        obj.put("roast", roast)
        obj.put("theme", theme)
        obj.put("streak", streak)
        obj.put("ts", ts)
        return obj.toString()
    }

    fun relativeTimeText(): String {
        val nowSec = System.currentTimeMillis() / 1000L
        val delta = (nowSec - ts).coerceAtLeast(0L)
        return when {
            delta < 10 -> "JUST NOW"
            delta < 60 -> "${delta}s AGO"
            delta < 3600 -> "${delta / 60}m AGO"
            delta < 86400 -> "${delta / 3600}h AGO"
            else -> "${delta / 86400}d AGO"
        }
    }

    companion object {
        fun placeholder(): BroPayload = BroPayload(
            v = 1,
            cid = "init-0",
            sender = "SYSTEM",
            platform = "both",
            moveId = "dap",
            emoji = "🫱💥🫲",
            headline = "BROBEAM ARMED",
            roast = "Smash any button below to hijack your homeboy's iPhone widget!",
            theme = "gold",
            streak = 1,
            ts = System.currentTimeMillis() / 1000L
        )

        fun fromJsonString(raw: String): BroPayload? {
            return try {
                val obj = JSONObject(raw)
                BroPayload(
                    v = obj.optInt("v", 1),
                    cid = obj.optString("cid", "").ifEmpty { return null },
                    sender = obj.optString("sender", "Bro"),
                    platform = obj.optString("platform", "ios"),
                    moveId = obj.optString("moveId", "dap"),
                    emoji = obj.optString("emoji", "🔥"),
                    headline = obj.optString("headline", "BRO ALERT"),
                    roast = obj.optString("roast", ""),
                    theme = obj.optString("theme", "gold"),
                    streak = obj.optInt("streak", 1).coerceAtLeast(1),
                    ts = obj.optLong("ts", System.currentTimeMillis() / 1000L)
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

object BroPrefs {
    private const val PREF_NAME = "brobeam_prefs"
    private const val KEY_ROOM = "room_code"
    private const val KEY_SENDER = "sender_name"
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_RADAR = "radar_enabled"
    private const val KEY_STREAK = "streak_count"
    private const val KEY_LATEST = "latest_payload"
    private const val KEY_LAST_NOTIFIED_CID = "last_notified_cid"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getRoomCode(ctx: Context): String = prefs(ctx).getString(KEY_ROOM, BroConfig.DEFAULT_ROOM_CODE) ?: BroConfig.DEFAULT_ROOM_CODE
    fun setRoomCode(ctx: Context, code: String) = prefs(ctx).edit().putString(KEY_ROOM, code.trim().uppercase().ifEmpty { BroConfig.DEFAULT_ROOM_CODE }).apply()

    fun getSenderName(ctx: Context): String = prefs(ctx).getString(KEY_SENDER, "Android Bro") ?: "Android Bro"
    fun setSenderName(ctx: Context, name: String) = prefs(ctx).edit().putString(KEY_SENDER, name.trim().ifEmpty { "Android Bro" }).apply()

    fun isSoundEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SOUND, true)
    fun setSoundEnabled(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean(KEY_SOUND, on).apply()

    fun isRadarEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_RADAR, true)
    fun setRadarEnabled(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean(KEY_RADAR, on).apply()

    fun getStreak(ctx: Context): Int = prefs(ctx).getInt(KEY_STREAK, 1).coerceAtLeast(1)

    fun getLatest(ctx: Context): BroPayload {
        val raw = prefs(ctx).getString(KEY_LATEST, null) ?: return BroPayload.placeholder()
        return BroPayload.fromJsonString(raw) ?: BroPayload.placeholder()
    }

    fun saveLatest(ctx: Context, payload: BroPayload) {
        prefs(ctx).edit()
            .putString(KEY_LATEST, payload.toJsonString())
            .putInt(KEY_STREAK, payload.streak.coerceAtLeast(1))
            .apply()
    }

    fun getLastNotifiedCid(ctx: Context): String? = prefs(ctx).getString(KEY_LAST_NOTIFIED_CID, null)
    fun setLastNotifiedCid(ctx: Context, cid: String) = prefs(ctx).edit().putString(KEY_LAST_NOTIFIED_CID, cid).apply()
}

object BroNetwork {
    fun sendMove(roomCode: String, payload: BroPayload): Boolean {
        val topic = BroConfig.topicName(roomCode)
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://ntfy.sh/$topic")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 6000
                doOutput = true
                setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                val asciiSender = payload.sender.filter { it.code in 32..126 }.ifEmpty { "Bro" }
                val asciiHead = payload.headline.filter { it.code in 32..126 }.ifEmpty { "ALERT" }
                setRequestProperty("Title", "BroBeam: $asciiSender -> $asciiHead")
                setRequestProperty("Priority", "high")
            }
            val bytes = payload.toJsonString().toByteArray(StandardCharsets.UTF_8)
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            code in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun fetchRecent(roomCode: String, since: String = "24h"): List<BroPayload> {
        val topic = BroConfig.topicName(roomCode)
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://ntfy.sh/$topic/json?poll=1&since=$since")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 6000
                useCaches = false
            }
            if (conn.responseCode !in 200..299) return emptyList()

            val seen = LinkedHashMap<String, BroPayload>()
            BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    parseNtfyLine(line)?.let { p ->
                        seen[p.cid] = p
                    }
                    line = reader.readLine()
                }
            }
            seen.values.sortedBy { it.ts }
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn?.disconnect()
        }
    }

    fun parseNtfyLine(line: String): BroPayload? {
        if (line.isBlank()) return null
        return try {
            val env = JSONObject(line)
            if (env.optString("event") != "message") return null
            val inner = env.optString("message", "")
            if (inner.isBlank()) return null
            BroPayload.fromJsonString(inner)
        } catch (_: Exception) {
            null
        }
    }
}
