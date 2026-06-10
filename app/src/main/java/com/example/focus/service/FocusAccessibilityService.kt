package com.example.focus.service

import android.accessibilityservice.AccessibilityService
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.example.focus.data.FocusDataStore
import com.example.focus.data.FocusSchedule
import com.example.focus.ui.block.BlockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FocusAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var dataStore: FocusDataStore

    @Volatile private var blockedApps  = emptySet<String>()
    @Volatile private var grayscaleApps = emptySet<String>()
    @Volatile private var timeLimits   = emptyMap<String, Int>()
    @Volatile private var schedules    = emptyList<FocusSchedule>()
    @Volatile private var overtimeApps = emptySet<String>()

    // Throttle: only one block intent per unique (package, second) pair
    private var lastBlockedPkg = ""
    private var lastBlockedTime = 0L

    // Day tracking for midnight reset
    private var lastCheckedDay = ""

    override fun onCreate() {
        super.onCreate()
        dataStore = FocusDataStore(applicationContext)

        // ── CRITICAL FIX: Load initial values SYNCHRONOUSLY before any event fires ──
        // This prevents the race condition where events arrive before the coroutine
        // has collected its first value from DataStore.
        runBlocking(Dispatchers.IO) {
            try {
                blockedApps  = dataStore.blockedAppsFlow.first()
                grayscaleApps = dataStore.grayscaleAppsFlow.first()
                timeLimits   = dataStore.timeLimitsFlow.first()
                schedules    = dataStore.focusSchedulesFlow.first()
                overtimeApps = dataStore.overtimeAppsFlow.first()
            } catch (e: Exception) {
                // Fallback to empty — coroutines below will populate on first emission
            }
        }

        // ── Then keep live-updating via flows ──
        serviceScope.launch { dataStore.blockedAppsFlow.collect  { blockedApps   = it } }
        serviceScope.launch { dataStore.grayscaleAppsFlow.collect { grayscaleApps = it } }
        serviceScope.launch { dataStore.timeLimitsFlow.collect   { timeLimits    = it } }
        serviceScope.launch { dataStore.focusSchedulesFlow.collect { schedules   = it } }
        serviceScope.launch { dataStore.overtimeAppsFlow.collect  { overtimeApps = it } }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Only act on window/content changes
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return

        val packageName = event.packageName?.toString() ?: return

        // Skip system UI, our own app, settings
        val skipPackages = setOf(
            this.packageName,
            "com.android.systemui",
            "android",
            "com.google.android.packageinstaller",
            "com.android.settings",
            BlockActivity::class.java.`package`?.name ?: ""
        )
        if (packageName in skipPackages) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                toggleGrayscale(false)
            }
            return
        }

        // Debounce: don't spam intent if we already blocked this pkg in the last 2 seconds
        val now = System.currentTimeMillis()
        if (packageName == lastBlockedPkg && (now - lastBlockedTime) < 2000L) return

        // Midnight rollover check (runs at most once per day)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        if (today != lastCheckedDay) {
            lastCheckedDay = today
            serviceScope.launch { dataStore.clearOvertimeAppsIfNewDay(today) }
        }

        // Check blocking
        val blockReason = checkBlocking(packageName)
        if (blockReason != null) {
            lastBlockedPkg  = packageName
            lastBlockedTime = now
            blockApp(packageName, blockReason)
            return
        }

        // Grayscale
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            toggleGrayscale(grayscaleApps.contains(packageName))
        }
    }

    override fun onInterrupt() { /* No-op */ }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        toggleGrayscale(false)
    }

    // ─── Blocking Logic ───────────────────────────────────────────────────────

    private fun checkBlocking(packageName: String): String? {
        // 1. Manual block
        if (blockedApps.contains(packageName)) {
            return "App is manually blocked"
        }

        // 2. Focus Schedule
        val activeSchedule = getActiveScheduleForApp(packageName)
        if (activeSchedule != null) {
            return "Blocked by schedule: ${activeSchedule.name}"
        }

        // 3. Daily time limit
        val limitMinutes = timeLimits[packageName] ?: 0
        if (limitMinutes > 0) {
            // Fast path: persisted overtime set (no UsageStats query needed)
            if (overtimeApps.contains(packageName)) {
                return "Daily limit of ${limitMinutes}m reached — try again tomorrow"
            }
            // Slow path: query live usage stats
            if (hasUsageAccessPermission()) {
                val usedMinutes = getAppUsageMinutesToday(packageName)
                if (usedMinutes >= limitMinutes) {
                    serviceScope.launch { dataStore.setAppOvertime(packageName) }
                    return "Daily limit of ${limitMinutes}m reached — try again tomorrow"
                }
            }
        }

        return null
    }

    private fun getActiveScheduleForApp(packageName: String): FocusSchedule? {
        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_WEEK)
        val nowStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        for (schedule in schedules) {
            if (schedule.isActive &&
                schedule.daysOfWeek.contains(currentDay) &&
                schedule.blockedApps.contains(packageName) &&
                isTimeInWindow(nowStr, schedule.startTime, schedule.endTime)) {
                return schedule
            }
        }
        return null
    }

    private fun isTimeInWindow(nowTime: String, startTime: String, endTime: String): Boolean {
        return if (startTime <= endTime) {
            nowTime >= startTime && nowTime <= endTime
        } else {
            nowTime >= startTime || nowTime <= endTime
        }
    }

    private fun blockApp(packageName: String, reason: String) {
        try {
            val intent = Intent(this, BlockActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                putExtra(BlockActivity.EXTRA_BLOCKED_PACKAGE, packageName)
                putExtra(BlockActivity.EXTRA_BLOCK_REASON, reason)
            }
            startActivity(intent)
        } catch (e: Exception) {
            // Service may not have display access — ignore
        }
    }

    // ─── Grayscale ────────────────────────────────────────────────────────────

    private fun toggleGrayscale(enable: Boolean) {
        try {
            val hasPermission = checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                Settings.Secure.putInt(contentResolver, "accessibility_display_daltonizer_enabled", if (enable) 1 else 0)
                Settings.Secure.putInt(contentResolver, "accessibility_display_daltonizer", if (enable) 0 else -1)
            }
        } catch (e: SecurityException) { /* ADB permission not granted */ }
    }

    // ─── Usage Stats ──────────────────────────────────────────────────────────

    @Suppress("DEPRECATION")
    private fun hasUsageAccessPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun getAppUsageMinutesToday(packageName: String): Int {
        return try {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val stats = usm.queryAndAggregateUsageStats(cal.timeInMillis, System.currentTimeMillis())
            val usageMs = stats[packageName]?.totalTimeInForeground ?: 0L
            (usageMs / 1000 / 60).toInt()
        } catch (e: Exception) { 0 }
    }
}
