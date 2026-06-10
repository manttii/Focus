package com.example.focus.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.focus.data.BatchedNotification
import com.example.focus.data.NotificationDatabase
import com.example.focus.data.FocusDataStore
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow


class FocusNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var database: NotificationDatabase

    companion object {
        @Volatile
        var isRunning = false
            private set

        val pendingIntentCache = ConcurrentHashMap<String, android.app.PendingIntent>()

        private val _activeNotificationPackages = MutableStateFlow<Set<String>>(emptySet())
        val activeNotificationPackages: StateFlow<Set<String>> = _activeNotificationPackages.asStateFlow()

        private var instance: FocusNotificationListener? = null

        fun updateActiveNotifications() {
            instance?.let { service ->
                try {
                    val activePkgs = service.activeNotifications
                        .filter { sbn -> !service.shouldBatch(sbn) }
                        .map { it.packageName }
                        .toSet()
                    _activeNotificationPackages.value = activePkgs
                } catch (e: Exception) {
                    // Service might be disconnected
                }
            }
        }

        // Force request rebind if killed by OEM
        fun requestRebindIfNecessary(context: Context) {
            if (!isRunning) {
                val pm = context.packageManager
                pm.setComponentEnabledSetting(
                    ComponentName(context, FocusNotificationListener::class.java),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    ComponentName(context, FocusNotificationListener::class.java),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        database = NotificationDatabase.getDatabase(applicationContext)
        instance = this
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        isRunning = true
        updateActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isRunning = false
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        super.onNotificationPosted(sbn)
        if (shouldBatch(sbn)) {
            // Dismiss/cancel it from the status bar
            cancelNotification(sbn.key)

            // Save to Room DB for Batch Delivery
            serviceScope.launch {
                val appName = getAppName(sbn.packageName)
                val title = sbn.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                val text = sbn.notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                
                val key = "${sbn.packageName}_${sbn.postTime}"
                sbn.notification.contentIntent?.let {
                    pendingIntentCache[key] = it
                }

                val batchedNotification = BatchedNotification(
                    packageName = sbn.packageName,
                    appName = appName,
                    title = title,
                    text = text,
                    timestamp = sbn.postTime
                )
                database.notificationDao().insert(batchedNotification)

                // Retrieve mode and play sound/vibrate
                val dataStore = FocusDataStore(applicationContext)
                val phoneMode = try {
                    dataStore.phoneModeFlow.first()
                } catch (e: Exception) {
                    "NORMAL"
                }

                if (phoneMode == "NORMAL") {
                    try {
                        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            vibrator.vibrate(android.os.VibrationEffect.createOneShot(200, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            vibrator.vibrate(200)
                        }
                    } catch (_: Exception) {}
                } else if (phoneMode == "RING") {
                    try {
                        val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                        val r = android.media.RingtoneManager.getRingtone(applicationContext, uri)
                        r.play()
                    } catch (_: Exception) {}
                }
            }
        } else {
            // Update AOD icons list
            updateActiveNotifications()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        super.onNotificationRemoved(sbn)
        updateActiveNotifications()
    }

    private fun shouldBatch(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName

        // Whitelist essential system apps and our own launcher
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui" || pkg == "com.android.settings") {
            return false
        }

        // Whitelist telephone / call categories
        val category = sbn.notification.category
        if (category == Notification.CATEGORY_CALL ||
            category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_EVENT) {
            return false
        }

        // Whitelist ongoing call or incoming call flags
        val flags = sbn.notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) {
            return false
        }

        // Batch all other notifications
        return true
    }

    private fun getAppName(packageName: String): String {
        return try {
            val pm = packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            packageName
        }
    }
}
