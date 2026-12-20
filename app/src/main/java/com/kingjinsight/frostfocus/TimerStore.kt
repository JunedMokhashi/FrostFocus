package com.kingjinsight.frostfocus

import android.content.Context
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The three presets. Index is stored in prefs. */
object Modes {
    val names = arrayOf("Focus", "Break", "Long break")
    const val DEFAULT_FOCUS_MIN = 25
    const val MIN_FOCUS = 1
    const val MAX_FOCUS = 180
    private val minutes = intArrayOf(DEFAULT_FOCUS_MIN, 5, 15)
    fun durationMs(mode: Int): Long = minutes[mode] * 60_000L
}

enum class RunState { IDLE, RUNNING, PAUSED }

/** How the user wants to be told a session ended. Stored as an index. */
object AlertStyle {
    const val NOTIFY = 0
    const val NOTIFY_VIBRATE = 1
    const val NOTIFY_VIBRATE_SOUND = 2
}

/**
 * All timer state lives in SharedPreferences so the activity and the service
 * always agree, even if the app is closed while a session runs.
 */
class TimerStore(context: Context) {
    private val p = context.applicationContext
        .getSharedPreferences("frostfocus", Context.MODE_PRIVATE)

    /** User-chosen focus length in minutes (Break and Long break stay fixed). */
    var focusMinutes: Int
        get() = p.getInt("focusMin", Modes.DEFAULT_FOCUS_MIN).coerceIn(Modes.MIN_FOCUS, Modes.MAX_FOCUS)
        set(v) = p.edit().putInt("focusMin", v.coerceIn(Modes.MIN_FOCUS, Modes.MAX_FOCUS)).apply()

    fun durationMs(mode: Int): Long =
        if (mode == 0) focusMinutes * 60_000L else Modes.durationMs(mode)

    var mode: Int
        get() = p.getInt("mode", 0)
        set(v) = p.edit().putInt("mode", v).apply()

    var state: RunState
        get() = runCatching { RunState.valueOf(p.getString("state", "IDLE")!!) }
            .getOrDefault(RunState.IDLE)
        set(v) = p.edit().putString("state", v.name).apply()

    /** SystemClock.elapsedRealtime() moment the running session ends. */
    var endAt: Long
        get() = p.getLong("endAt", 0L)
        set(v) = p.edit().putLong("endAt", v).apply()

    /** Time left while paused. */
    var pausedLeftMs: Long
        get() = p.getLong("pausedLeft", durationMs(mode))
        set(v) = p.edit().putLong("pausedLeft", v).apply()

    var alertStyle: Int
        get() = p.getInt("alertStyle", AlertStyle.NOTIFY_VIBRATE)
        set(v) = p.edit().putInt("alertStyle", v).apply()

    fun leftMs(): Long = when (state) {
        RunState.IDLE -> durationMs(mode)
        RunState.PAUSED -> pausedLeftMs
        RunState.RUNNING -> {
            val left = endAt - SystemClock.elapsedRealtime()
            // After a reboot elapsedRealtime restarts, so a stale endAt looks too far away.
            if (left > durationMs(mode)) durationMs(mode) else left.coerceAtLeast(0L)
        }
    }

    /** How long a running session has been past its end time (0 if not overdue). */
    fun overdueMs(): Long =
        if (state == RunState.RUNNING) (SystemClock.elapsedRealtime() - endAt).coerceAtLeast(0L) else 0L

    fun todayCount(): Int =
        if (p.getString("countDay", "") == today()) p.getInt("count", 0) else 0

    fun addSession() {
        p.edit().putString("countDay", today()).putInt("count", todayCount() + 1).apply()
    }

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
