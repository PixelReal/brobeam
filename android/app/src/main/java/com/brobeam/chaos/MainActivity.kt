package com.brobeam.chaos

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var roomStatusText: TextView
    private lateinit var stageCard: LinearLayout
    private lateinit var stageSenderText: TextView
    private lateinit var stageEmojiText: TextView
    private lateinit var stageHeadlineText: TextView
    private lateinit var stageRoastText: TextView
    private lateinit var feedContainer: LinearLayout
    private lateinit var customEmojiInput: EditText
    private lateinit var customHeadlineInput: EditText
    private lateinit var customRoastInput: EditText

    private var feedItems: List<BroPayload> = emptyList()
    private var pollJob: Job? = null

    private val localUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            renderLatestCard(BroPrefs.getLatest(this@MainActivity))
            refreshRemoteFeed(silent = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#0C0C11")
        window.navigationBarColor = Color.parseColor("#0C0C11")

        requestNotifPermissionIfNeeded()
        setContentView(buildCommandCenterUi())

        ContextCompat.registerReceiver(
            this,
            localUpdateReceiver,
            IntentFilter(BroConfig.ACTION_LOCAL_UPDATED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        renderLatestCard(BroPrefs.getLatest(this))
        BroLiveService.startIfEnabled(this)
    }

    override fun onResume() {
        super.onResume()
        startForegroundPoll()
    }

    override fun onPause() {
        pollJob?.cancel()
        super.onPause()
    }

    override fun onDestroy() {
        try { unregisterReceiver(localUpdateReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun startForegroundPoll() {
        pollJob?.cancel()
        pollJob = lifecycleScope.launch {
            while (isActive) {
                refreshRemoteFeed(silent = true)
                delay(3000L)
            }
        }
    }

    private fun refreshRemoteFeed(silent: Boolean) {
        lifecycleScope.launch {
            val room = BroPrefs.getRoomCode(this@MainActivity)
            val items = withContext(Dispatchers.IO) {
                BroNetwork.fetchRecent(room, "24h")
            }
            if (items.isNotEmpty()) {
                val newest = items.last()
                BroPrefs.saveLatest(this@MainActivity, newest)
                BroWidgetProvider.updateAllWidgets(this@MainActivity, newest)
                renderLatestCard(newest)
                feedItems = items.reversed().take(20)
                renderFeedList()
            } else if (!silent) {
                Toast.makeText(this@MainActivity, "Room synced — ready for chaos!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun fireMove(moveId: String) {
        lifecycleScope.launch {
            val nextStreak = BroPrefs.getStreak(this@MainActivity) + 1
            val payload = BroMovePreset.buildPayload(
                moveId = moveId,
                sender = BroPrefs.getSenderName(this@MainActivity),
                streak = nextStreak
            )
            transmitPayload(payload)
        }
    }

    private fun fireCustomCannon() {
        val head = customHeadlineInput.text.toString().trim()
        val body = customRoastInput.text.toString().trim()
        if (head.isEmpty() && body.isEmpty()) {
            Toast.makeText(this, "Type a headline or unhinged message first!", Toast.LENGTH_SHORT).show()
            return
        }
        val emoji = customEmojiInput.text.toString().trim().ifEmpty { "☢️🗣️" }.take(6)
        val payload = BroPayload(
            v = 1,
            cid = UUID.randomUUID().toString(),
            sender = BroPrefs.getSenderName(this),
            platform = "android",
            moveId = "cooked",
            emoji = emoji,
            headline = head.ifEmpty { "EMERGENCY TRANSMISSION" }.uppercase(),
            roast = body.ifEmpty { "Direct brainrot beam straight from your homeboy's Android." },
            theme = "magenta",
            streak = BroPrefs.getStreak(this) + 1,
            ts = System.currentTimeMillis() / 1000L
        )
        customHeadlineInput.setText("")
        customRoastInput.setText("")
        lifecycleScope.launch {
            transmitPayload(payload)
        }
    }

    private suspend fun transmitPayload(payload: BroPayload) {
        BroPrefs.saveLatest(this, payload)
        BroPrefs.setLastNotifiedCid(this, payload.cid)
        BroWidgetProvider.updateAllWidgets(this, payload)
        BroSoundEngine.playMemeEffect(this, payload.moveId)
        renderLatestCard(payload)
        feedItems = listOf(payload) + feedItems.take(19)
        renderFeedList()

        val room = BroPrefs.getRoomCode(this)
        val ok = withContext(Dispatchers.IO) {
            BroNetwork.sendMove(room, payload)
        }
        Toast.makeText(
            this,
            if (ok) "🚀 Beamed straight to Homeboy's iPhone!" else "⚠️ Network hiccup — check connection",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun requestPinWidget() {
        val mgr = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, BroWidgetProvider::class.java)
        if (mgr.isRequestPinAppWidgetSupported) {
            val ok = mgr.requestPinAppWidget(provider, null, null)
            if (!ok) {
                Toast.makeText(this, "Long-press your Home Screen → Widgets → BroBeam!", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Long-press your Home Screen → Widgets → BroBeam!", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 401)
            }
        }
    }

    // MARK: - Programmatic Neon Arcade UI
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBox(bgHex: String, strokeHex: String, radiusDp: Int = 18, strokeDp: Int = 2): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(bgHex))
            setStroke(dp(strokeDp), Color.parseColor(strokeHex))
        }
    }

    private fun buildCommandCenterUi(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0C0C11"))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(32))
        }
        scroll.addView(root)

        // 1. Header Bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "BROBEAM 9000"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(Typeface.DEFAULT_BOLD)
        })
        roomStatusText = TextView(this).apply {
            text = "🟢 SQUAD CODE: ${BroPrefs.getRoomCode(this@MainActivity)}"
            setTextColor(Color.parseColor("#4ADE80"))
            textSize = 11f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        }
        titleCol.addView(roomStatusText)
        header.addView(titleCol)

        val setupBtn = Button(this).apply {
            text = "⚙️ SETUP"
            isAllCaps = false
            setTextColor(Color.BLACK)
            textSize = 12f
            setTypeface(Typeface.DEFAULT_BOLD)
            background = roundedBox("#FFD60A", "#FFD60A", 99, 0)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setOnClickListener { showSetupDialog() }
        }
        header.addView(setupBtn)
        root.addView(header)

        // 2. 1-Tap Pin Widget Button
        val pinBtn = Button(this).apply {
            text = "📌 ADD LIVE WIDGET TO MY HOME SCREEN"
            isAllCaps = false
            setTextColor(Color.BLACK)
            textSize = 13f
            setTypeface(Typeface.DEFAULT_BOLD)
            background = roundedBox("#7CFF3A", "#7CFF3A", 14, 0)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(12)
            layoutParams = lp
            setOnClickListener { requestPinWidget() }
        }
        root.addView(pinBtn)

        // 3. Live Widget Stage Preview Card
        stageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = roundedBox("#3A2408", "#FFD60A", 22, 2)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(14)
            layoutParams = lp
            setOnClickListener {
                BroSoundEngine.playMemeEffect(this@MainActivity, BroPrefs.getLatest(this@MainActivity).moveId)
            }
        }
        stageSenderText = TextView(this).apply {
            setTextColor(Color.parseColor("#FFD60A"))
            textSize = 11f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        }
        stageCard.addView(stageSenderText)

        val stageMid = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(6))
        }
        stageEmojiText = TextView(this).apply {
            textSize = 42f
            setPadding(0, 0, dp(12), 0)
        }
        stageMid.addView(stageEmojiText)

        val stageTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        stageHeadlineText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(Typeface.DEFAULT_BOLD)
        }
        stageRoastText = TextView(this).apply {
            setTextColor(Color.parseColor("#E4E4E7"))
            textSize = 13f
        }
        stageTextCol.addView(stageHeadlineText)
        stageTextCol.addView(stageRoastText)
        stageMid.addView(stageTextCol)
        stageCard.addView(stageMid)

        stageCard.addView(TextView(this).apply {
            text = "TAP CARD TO REPLAY MEME AUDIO 🔊"
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 10f
            setTypeface(Typeface.DEFAULT_BOLD)
        })
        root.addView(stageCard)

        // 4. 12-Button Chaos Sound & Hijack Grid
        root.addView(TextView(this).apply {
            text = "⚡ 1-TAP WIDGET HIJACK DECK"
            setTextColor(Color.parseColor("#A1A1AA"))
            textSize = 12f
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(2), dp(18), 0, dp(8))
        })

        val grid = GridLayout(this).apply {
            columnCount = 3
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        for (preset in BroMovePreset.all) {
            val (bgHex, borderHex) = themeColors(preset.theme)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = roundedBox(bgHex, borderHex, 16, 1)
                setPadding(dp(6), dp(12), dp(6), dp(12))
                val glp = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                layoutParams = glp
                setOnClickListener { fireMove(preset.id) }
            }
            card.addView(TextView(this).apply {
                text = preset.emoji
                textSize = 24f
                gravity = Gravity.CENTER
            })
            card.addView(TextView(this).apply {
                text = preset.shortLabel
                setTextColor(Color.WHITE)
                textSize = 11f
                setTypeface(Typeface.DEFAULT_BOLD)
                gravity = Gravity.CENTER
            })
            grid.addView(card)
        }
        root.addView(grid)

        // 5. Custom Unhinged Message Cannon
        val cannonBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBox("#1C1526", "#FF47D1", 20, 1)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(16)
            layoutParams = lp
        }
        cannonBox.addView(TextView(this).apply {
            text = "🗣️ CUSTOM MESSAGE CANNON (BEAMS TO IPHONE WIDGET)"
            setTextColor(Color.parseColor("#FF47D1"))
            textSize = 11f
            setTypeface(Typeface.DEFAULT_BOLD)
        })

        val topInputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(8)
            layoutParams = lp
        }
        customEmojiInput = EditText(this).apply {
            setText("🦍🔥")
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = roundedBox("#272733", "#3F3F46", 12, 1)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            val lp = LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.rightMargin = dp(8)
            layoutParams = lp
        }
        customHeadlineInput = EditText(this).apply {
            hint = "BIG HEADLINE (e.g. LOOK OUTSIDE)"
            setHintTextColor(Color.parseColor("#71717A"))
            setTextColor(Color.WHITE)
            textSize = 13f
            background = roundedBox("#272733", "#3F3F46", 12, 1)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        topInputRow.addView(customEmojiInput)
        topInputRow.addView(customHeadlineInput)
        cannonBox.addView(topInputRow)

        customRoastInput = EditText(this).apply {
            hint = "Unhinged message to display on homeboy's iPhone..."
            setHintTextColor(Color.parseColor("#71717A"))
            setTextColor(Color.WHITE)
            textSize = 13f
            background = roundedBox("#272733", "#3F3F46", 12, 1)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(8)
            layoutParams = lp
        }
        cannonBox.addView(customRoastInput)

        cannonBox.addView(Button(this).apply {
            text = "☢️ BLAST CUSTOM MESSAGE TO BRO'S WIDGET"
            isAllCaps = false
            setTextColor(Color.BLACK)
            textSize = 13f
            setTypeface(Typeface.DEFAULT_BOLD)
            background = roundedBox("#FF7A1A", "#FF7A1A", 14, 0)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(10)
            layoutParams = lp
            setOnClickListener { fireCustomCannon() }
        })
        root.addView(cannonBox)

        // 6. Wall of Shame Live Feed
        root.addView(TextView(this).apply {
            text = "📜 WALL OF SHAME (LIVE LOG)"
            setTextColor(Color.parseColor("#A1A1AA"))
            textSize = 12f
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(2), dp(18), 0, dp(8))
        })
        feedContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(feedContainer)

        return scroll
    }

    private fun renderLatestCard(p: BroPayload) {
        val (bgHex, borderHex) = themeColors(p.theme)
        stageCard.background = roundedBox(bgHex, borderHex, 22, 2)
        val icon = if (p.platform == "android") "🤖" else "🍎"
        stageSenderText.text = "$icon ${p.sender.uppercase()} • 🔥x${p.streak} STREAK • ${p.relativeTimeText()}"
        stageSenderText.setTextColor(Color.parseColor(borderHex))
        stageEmojiText.text = p.emoji
        stageHeadlineText.text = p.headline
        stageHeadlineText.setTextColor(Color.parseColor(borderHex))
        stageRoastText.text = p.roast
        roomStatusText.text = "🟢 SQUAD CODE: ${BroPrefs.getRoomCode(this)}"
    }

    private fun renderFeedList() {
        feedContainer.removeAllViews()
        if (feedItems.isEmpty()) {
            feedContainer.addView(TextView(this).apply {
                text = "No attacks recorded yet — smash a button above!"
                setTextColor(Color.GRAY)
                textSize = 12f
            })
            return
        }
        for (item in feedItems.take(12)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBox("#16161F", "#272733", 12, 1)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                lp.bottomMargin = dp(8)
                layoutParams = lp
                setOnClickListener { BroSoundEngine.playMemeEffect(this@MainActivity, item.moveId) }
            }
            row.addView(TextView(this).apply {
                text = item.emoji
                textSize = 22f
                setPadding(0, 0, dp(10), 0)
            })
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply {
                text = "${item.sender}: ${item.headline}"
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(Typeface.DEFAULT_BOLD)
            })
            col.addView(TextView(this).apply {
                text = item.roast
                setTextColor(Color.parseColor("#A1A1AA"))
                textSize = 11f
                maxLines = 2
            })
            row.addView(col)
            row.addView(TextView(this).apply {
                text = item.relativeTimeText()
                setTextColor(Color.GRAY)
                textSize = 10f
            })
            feedContainer.addView(row)
        }
    }

    private fun showSetupDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        val nameEdit = EditText(this).apply {
            hint = "Your Nickname (e.g. Big Dawg)"
            setText(BroPrefs.getSenderName(this@MainActivity))
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val roomEdit = EditText(this).apply {
            hint = "Shared Squad Code (default DAWG7749)"
            setText(BroPrefs.getRoomCode(this@MainActivity))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val soundSwitch = Switch(this).apply {
            text = "Synthesized Meme Audio Effects"
            isChecked = BroPrefs.isSoundEnabled(this@MainActivity)
            setPadding(0, dp(12), 0, dp(6))
        }
        val radarSwitch = Switch(this).apply {
            text = "Instant Sub-Second Live Widget Radar"
            isChecked = BroPrefs.isRadarEnabled(this@MainActivity)
            setPadding(0, dp(6), 0, dp(6))
        }

        box.addView(TextView(this).apply { text = "Your Callsign:"; setTypeface(Typeface.DEFAULT_BOLD) })
        box.addView(nameEdit)
        box.addView(TextView(this).apply { text = "Shared Squad Room Code:"; setTypeface(Typeface.DEFAULT_BOLD); setPadding(0, dp(10), 0, 0) })
        box.addView(roomEdit)
        box.addView(soundSwitch)
        box.addView(radarSwitch)

        AlertDialog.Builder(this)
            .setTitle("Squad Setup")
            .setView(box)
            .setPositiveButton("Save & Sync") { _, _ ->
                BroPrefs.setSenderName(this, nameEdit.text.toString())
                BroPrefs.setRoomCode(this, roomEdit.text.toString())
                BroPrefs.setSoundEnabled(this, soundSwitch.isChecked)
                BroPrefs.setRadarEnabled(this, radarSwitch.isChecked)
                if (radarSwitch.isChecked) {
                    BroLiveService.startIfEnabled(this)
                } else {
                    stopService(Intent(this, BroLiveService::class.java))
                }
                renderLatestCard(BroPrefs.getLatest(this))
                refreshRemoteFeed(silent = false)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun themeColors(theme: String): Pair<String, String> = when (theme) {
        "toxic" -> "#143A10" to "#7CFF3A"
        "gold" -> "#3D2507" to "#FFD60A"
        "magenta" -> "#400D39" to "#FF47D1"
        "siren" -> "#470A10" to "#FF5258"
        "cyber" -> "#092842" to "#26E0FF"
        else -> "#421808" to "#FF8A1E"
    }
}
