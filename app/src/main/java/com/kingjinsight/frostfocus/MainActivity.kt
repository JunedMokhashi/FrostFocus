package com.kingjinsight.frostfocus

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var store: TimerStore
    private lateinit var ring: RingView
    private lateinit var btnStart: TextView
    private lateinit var btnReset: TextView
    private lateinit var todayText: TextView
    private lateinit var alertDesc: TextView
    private lateinit var modeChips: List<TextView>
    private lateinit var alertChips: List<TextView>

    private val handler = Handler(Looper.getMainLooper())
    private val poll = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 250)
        }
    }

    private val alertDescriptions = arrayOf(
        "Notification only",
        "Notification + vibration",
        "Notification + vibration + sound"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = TimerStore(this)

        ring = findViewById(R.id.ring)
        btnStart = findViewById(R.id.btnStart)
        btnReset = findViewById(R.id.btnReset)
        todayText = findViewById(R.id.todayText)
        alertDesc = findViewById(R.id.alertDesc)
        modeChips = listOf(R.id.chipFocus, R.id.chipBreak, R.id.chipLong).map { findViewById<TextView>(it) }
        alertChips = listOf(R.id.chipNotify, R.id.chipVibrate, R.id.chipSound).map { findViewById<TextView>(it) }

        modeChips.forEachIndexed { i, chip ->
            chip.setOnClickListener {
                // Presets can only change while nothing is running or paused.
                if (store.state == RunState.IDLE) {
                    store.mode = i
                    render()
                }
            }
        }
        alertChips.forEachIndexed { i, chip ->
            chip.setOnClickListener {
                store.alertStyle = i
                render()
            }
        }

        btnStart.setOnClickListener {
            if (store.state == RunState.RUNNING) {
                startService(serviceIntent(TimerService.ACTION_PAUSE))
            } else {
                startForegroundService(serviceIntent(TimerService.ACTION_START))
            }
        }
        btnReset.setOnClickListener {
            if (store.state != RunState.IDLE) startService(serviceIntent(TimerService.ACTION_RESET))
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(poll)
    }

    override fun onPause() {
        handler.removeCallbacks(poll)
        super.onPause()
    }

    private fun serviceIntent(action: String) =
        Intent(this, TimerService::class.java).setAction(action)

    private fun render() {
        // If the service died mid-session, don't leave the screen stuck on "running".
        if (store.state == RunState.RUNNING && store.overdueMs() > 3000) store.state = RunState.IDLE

        ring.update(store.leftMs(), Modes.durationMs(store.mode), Modes.names[store.mode])

        btnStart.text = when (store.state) {
            RunState.RUNNING -> "Pause"
            RunState.PAUSED -> "Resume"
            RunState.IDLE -> "Start"
        }
        val idle = store.state == RunState.IDLE
        btnReset.alpha = if (idle) 0.4f else 1f
        modeChips.forEachIndexed { i, chip ->
            chip.isSelected = i == store.mode
            chip.alpha = if (idle || i == store.mode) 1f else 0.45f
        }
        alertChips.forEachIndexed { i, chip -> chip.isSelected = i == store.alertStyle }
        alertDesc.text = alertDescriptions[store.alertStyle]

        val n = store.todayCount()
        todayText.text = if (n == 1) "Today: 1 focus session" else "Today: $n focus sessions"
    }
}
