package com.example.focus.ui.settings

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.example.focus.*
import com.example.focus.data.*
import com.example.focus.service.FocusAccessibilityService
import com.example.focus.service.FocusNotificationListener
import com.example.focus.ui.components.DelayConfirmationDialog
import com.example.focus.ui.components.FocusLogo
import com.example.focus.ui.drawer.AppEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.UUID

// Permission Health Utils
fun isDefaultLauncher(context: Context): Boolean {
    val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_HOME) }
    val resolveInfo = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    return resolveInfo?.activityInfo?.packageName == context.packageName
}

fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expectedComponentName = ComponentName(context, FocusAccessibilityService::class.java)
    val enabledServicesSetting = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val colonSplitter = android.text.TextUtils.SimpleStringSplitter(':')
    colonSplitter.setString(enabledServicesSetting)
    while (colonSplitter.hasNext()) {
        val componentNameString = colonSplitter.next()
        val enabledService = ComponentName.unflattenFromString(componentNameString)
        if (enabledService != null && enabledService == expectedComponentName) {
            return true
        }
    }
    return false
}

fun isNotificationServiceEnabled(context: Context): Boolean {
    val packageNames = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
    return packageNames?.contains(context.packageName) == true
}

fun hasUsageAccessPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

// ----------------------------------------------------
// 1. Settings Main Screen
// ----------------------------------------------------
@Composable
fun SettingsScreen(
    onItemClick: (NavKey) -> Unit,
    onBack: () -> Unit,
    dataStore: FocusDataStore
) {
    val context = LocalContext.current

    // Observe settings
    val themeName by dataStore.themeNameFlow.collectAsState(initial = "Charcoal")
    val fontSizeScale by dataStore.fontSizeScaleFlow.collectAsState(initial = 1.0f)

    // Permission statuses checked in UI
    var defaultLauncherOk by remember { mutableStateOf(false) }
    var accessibilityOk by remember { mutableStateOf(false) }
    var notificationListenerOk by remember { mutableStateOf(false) }
    var notificationRunningOk by remember { mutableStateOf(false) }
    var usageStatsOk by remember { mutableStateOf(false) }
    var overlayOk by remember { mutableStateOf(false) }
    var secureSettingsOk by remember { mutableStateOf(false) }

    fun refreshPermissions() {
        defaultLauncherOk = isDefaultLauncher(context)
        accessibilityOk = isAccessibilityServiceEnabled(context)
        notificationListenerOk = isNotificationServiceEnabled(context)
        notificationRunningOk = FocusNotificationListener.isRunning
        usageStatsOk = hasUsageAccessPermission(context)
        overlayOk = Settings.canDrawOverlays(context)
        secureSettingsOk = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        refreshPermissions()
        // Run heartbeat recovery check for notification access
        FocusNotificationListener.requestRebindIfNecessary(context)
    }

    val themeBackground = when (themeName) {
        "Platinum" -> Color(0xFF1C1D1F)
        "Beige" -> Color(0xFF1A1816)
        else -> Color(0xFF121212)
    }

    val primaryColor = Color(0xFFE6E2DD)
    val secondaryColor = Color(0xFF8C8A88)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeBackground)
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 48.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                FocusLogo(size = 32.dp, color = primaryColor)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "SETTINGS",
                    color = primaryColor,
                    fontSize = 14.sp,
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.ExtraLight
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Section: Permissions Health Dashboard
                item {
                    Text(
                        text = "PERMISSIONS & HEALTH",
                        color = secondaryColor,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    PermissionItem("Default Home Launcher", defaultLauncherOk) {
                        val intent = Intent(Settings.ACTION_HOME_SETTINGS)
                        context.startActivity(intent)
                    }

                    PermissionItem("Accessibility Service", accessibilityOk) {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        context.startActivity(intent)
                    }

                    val notifLabel = if (notificationListenerOk && !notificationRunningOk) {
                        "Notification Access (KILLED BY OEM)"
                    } else {
                        "Notification Access"
                    }
                    PermissionItem(notifLabel, notificationListenerOk && notificationRunningOk) {
                        val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                        context.startActivity(intent)
                    }

                    PermissionItem("Usage Stats Access", usageStatsOk) {
                        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                        context.startActivity(intent)
                    }

                    PermissionItem("Draw Over Other Apps (AOD)", overlayOk) {
                        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    }

                    PermissionItem("Secure Settings (Grayscale ADB)", secureSettingsOk) {
                        onItemClick(GrayscaleSettings)
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Section: Configuration
                item {
                    Text(
                        text = "DIGITAL DETOX TOOLS",
                        color = secondaryColor,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    SettingsMenuItem("App Blocker", "Choose apps to block entirely", onItemClick, AppBlockerSettings)
                    SettingsMenuItem("Focus Schedules", "Set automated focus windows", onItemClick, FocusScheduleSettings)
                    SettingsMenuItem("Daily Time Limits", "Cap daily usage for specific apps", onItemClick, TimeLimitSettings)
                    SettingsMenuItem("Grayscale Mode", "Black & white configuration", onItemClick, GrayscaleSettings)
                    SettingsMenuItem("Batched Alerts", "View filtered notifications", onItemClick, BatchedNotificationSettings)

                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Section: System & Help
                item {
                    Text(
                        text = "SYSTEM",
                        color = secondaryColor,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    SettingsMenuItem("Appearance", "Theme colors and font scaling", onItemClick, AppearanceSettings)
                    SettingsMenuItem("Help & FAQs", "Common questions and uninstallation", onItemClick, HelpSettings)
                }
            }

            // Back Link
            Text(
                text = "<- back to apps",
                color = secondaryColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(8.dp)
            )
        }
    }
}

@Composable
fun PermissionItem(
    title: String,
    isOk: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color(0xFFE6E2DD),
            fontSize = 14.sp,
            fontWeight = FontWeight.Light
        )

        Text(
            text = if (isOk) "ACTIVE" else "FIX ->",
            color = if (isOk) Color(0xFF4CAF50) else Color(0xFFF44336),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun SettingsMenuItem(
    title: String,
    subtitle: String,
    onItemClick: (NavKey) -> Unit,
    destination: NavKey
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onItemClick(destination) }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = title,
                color = Color(0xFFE6E2DD),
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = subtitle,
                color = Color(0xFF8C8A88),
                fontSize = 11.sp,
                fontWeight = FontWeight.Light
            )
        }

        Text(
            text = ">",
            color = Color(0xFF8C8A88).copy(alpha = 0.5f),
            fontSize = 14.sp
        )
    }
}

// ----------------------------------------------------
// 2. App Blocker Settings Screen
// ----------------------------------------------------
@Composable
fun AppBlockerSettingsScreen(
    onBack: () -> Unit,
    dataStore: FocusDataStore
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val blockedApps by dataStore.blockedAppsFlow.collectAsState(initial = emptySet())
    var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }

    // Impulse control delay confirmation dialog states
    var showDelayDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var delayDialogMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val apps = mutableListOf<AppEntry>()
        for (profile in launcherApps.profiles) {
            launcherApps.getActivityList(null, profile).forEach { activity ->
                apps.add(AppEntry(activity.label.toString(), activity.componentName.packageName, activity.componentName, activity.user))
            }
        }
        installedApps = apps.sortedBy { it.defaultLabel }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "APP BLOCKER",
                color = Color(0xFFE6E2DD),
                fontSize = 14.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.ExtraLight,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(installedApps) { app ->
                    val isBlocked = blockedApps.contains(app.packageName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = app.defaultLabel,
                            color = Color(0xFFE6E2DD),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Light,
                            modifier = Modifier.weight(1f)
                        )

                        Switch(
                            checked = isBlocked,
                            onCheckedChange = { checked ->
                                if (!checked) {
                                    // Disabling a block triggers the reflection delay
                                    delayDialogMessage = "You are attempting to unblock ${app.defaultLabel}. Take 30 seconds to reflect before committing."
                                    pendingAction = {
                                        coroutineScope.launch {
                                            dataStore.setAppBlocked(app.packageName, false)
                                        }
                                        Unit
                                    }
                                    showDelayDialog = true
                                } else {
                                    // Enabling block takes effect immediately
                                    coroutineScope.launch {
                                        dataStore.setAppBlocked(app.packageName, true)
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF121212),
                                checkedTrackColor = Color(0xFFE6E2DD)
                            )
                        )
                    }
                }
            }

            Text(
                text = "<- back",
                color = Color(0xFF8C8A88),
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(8.dp)
            )
        }

        if (showDelayDialog && pendingAction != null) {
            DelayConfirmationDialog(
                onConfirm = {
                    pendingAction?.invoke()
                    showDelayDialog = false
                    pendingAction = null
                },
                onDismiss = {
                    showDelayDialog = false
                    pendingAction = null
                },
                message = delayDialogMessage
            )
        }
    }
}

// ----------------------------------------------------
// 3. Focus Schedules Screen
// ----------------------------------------------------
@Composable
fun FocusScheduleSettingsScreen(
    onBack: () -> Unit,
    dataStore: FocusDataStore
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val schedules by dataStore.focusSchedulesFlow.collectAsState(initial = emptyList())
    var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }

    // Selected schedule for editing or creating
    var editingSchedule by remember { mutableStateOf<FocusSchedule?>(null) }

    // Delay Dialog state
    var showDelayDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var delayDialogMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val apps = mutableListOf<AppEntry>()
        for (profile in launcherApps.profiles) {
            launcherApps.getActivityList(null, profile).forEach { activity ->
                apps.add(AppEntry(activity.label.toString(), activity.componentName.packageName, activity.componentName, activity.user))
            }
        }
        installedApps = apps.sortedBy { it.defaultLabel }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        if (editingSchedule == null) {
            // ------------------ Schedule List View ------------------
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FOCUS SCHEDULES",
                        color = Color(0xFFE6E2DD),
                        fontSize = 14.sp,
                        letterSpacing = 4.sp,
                        fontWeight = FontWeight.ExtraLight
                    )

                    Text(
                        text = "+",
                        color = Color(0xFFE6E2DD),
                        fontSize = 28.sp,
                        modifier = Modifier
                            .clickable {
                                editingSchedule = FocusSchedule(
                                    id = UUID.randomUUID().toString(),
                                    name = "New Schedule",
                                    startTime = "09:00",
                                    endTime = "17:00",
                                    daysOfWeek = listOf(2, 3, 4, 5, 6), // Mon-Fri
                                    blockedApps = emptySet(),
                                    isActive = true
                                )
                            }
                            .padding(8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(schedules) { schedule ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingSchedule = schedule }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(schedule.name, color = Color(0xFFE6E2DD), fontSize = 16.sp, fontWeight = FontWeight.Normal)
                                Text("${schedule.startTime} - ${schedule.endTime} • ${schedule.blockedApps.size} apps", color = Color(0xFF8C8A88), fontSize = 12.sp)
                            }

                            Switch(
                                checked = schedule.isActive,
                                onCheckedChange = { active ->
                                    if (!active) {
                                        // Disabling schedule requires delay
                                        delayDialogMessage = "You are attempting to disable the '${schedule.name}' schedule. Take 30 seconds to reflect."
                                        pendingAction = {
                                            coroutineScope.launch {
                                                dataStore.saveFocusSchedule(schedule.copy(isActive = false))
                                            }
                                            Unit
                                        }
                                        showDelayDialog = true
                                    } else {
                                        coroutineScope.launch {
                                            dataStore.saveFocusSchedule(schedule.copy(isActive = true))
                                        }
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF121212),
                                    checkedTrackColor = Color(0xFFE6E2DD)
                                )
                            )
                        }
                    }
                }

                Text(
                    text = "<- back",
                    color = Color(0xFF8C8A88),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier
                        .clickable { onBack() }
                        .padding(8.dp)
                )
            }
        } else {
            // ------------------ Schedule Builder View ------------------
            val schedule = editingSchedule!!
            var name by remember { mutableStateOf(schedule.name) }
            var startTime by remember { mutableStateOf(schedule.startTime) }
            var endTime by remember { mutableStateOf(schedule.endTime) }
            var daysOfWeek by remember { mutableStateOf(schedule.daysOfWeek) }
            var blockedApps by remember { mutableStateOf(schedule.blockedApps) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 12.dp)
            ) {
                Text(
                    text = "EDIT SCHEDULE",
                    color = Color(0xFFE6E2DD),
                    fontSize = 14.sp,
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.ExtraLight,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Form
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Schedule Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFE6E2DD),
                        focusedBorderColor = Color(0xFFE6E2DD)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Start (HH:mm)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFFE6E2DD)),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("End (HH:mm)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFFE6E2DD)),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Days Selection (S M T W T F S)
                Text("Active Days", color = Color(0xFF8C8A88), fontSize = 12.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val dayNames = listOf("S", "M", "T", "W", "T", "F", "S")
                    for (i in 1..7) {
                        val isSelected = daysOfWeek.contains(i)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    if (isSelected) Color(0xFFE6E2DD) else Color.Transparent,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .border(1.dp, Color(0xFFE6E2DD), shape = RoundedCornerShape(18.dp))
                                .clickable {
                                    daysOfWeek = if (isSelected) {
                                        daysOfWeek - i
                                    } else {
                                        daysOfWeek + i
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayNames[i - 1],
                                color = if (isSelected) Color(0xFF121212) else Color(0xFFE6E2DD),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Blocked Apps list
                Text("Blocked Apps", color = Color(0xFF8C8A88), fontSize = 12.sp)
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    items(installedApps) { app ->
                        val isChecked = blockedApps.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    blockedApps = if (isChecked) {
                                        blockedApps - app.packageName
                                    } else {
                                        blockedApps + app.packageName
                                    }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    blockedApps = if (checked == true) {
                                        blockedApps + app.packageName
                                    } else {
                                        blockedApps - app.packageName
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFE6E2DD), checkmarkColor = Color(0xFF121212))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(app.defaultLabel, color = Color(0xFFE6E2DD), fontSize = 14.sp)
                        }
                    }
                }

                // Delete & Save Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Delete Button
                    Text(
                        text = "DELETE",
                        color = Color(0xFFF44336),
                        fontSize = 12.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .clickable {
                                delayDialogMessage = "You are attempting to delete the schedule '${schedule.name}'. Take 30 seconds to reflect."
                                pendingAction = {
                                    coroutineScope.launch {
                                        dataStore.deleteFocusSchedule(schedule.id)
                                        editingSchedule = null
                                    }
                                    Unit
                                }
                                showDelayDialog = true
                            }
                            .padding(8.dp)
                    )

                    Row {
                        TextButton(onClick = { editingSchedule = null }) {
                            Text("CANCEL", color = Color(0xFF8C8A88))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    val updatedSchedule = schedule.copy(
                                        name = name,
                                        startTime = startTime,
                                        endTime = endTime,
                                        daysOfWeek = daysOfWeek,
                                        blockedApps = blockedApps
                                    )
                                    dataStore.saveFocusSchedule(updatedSchedule)
                                    editingSchedule = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE6E2DD), contentColor = Color(0xFF121212))
                        ) {
                            Text("SAVE")
                        }
                    }
                }
            }
        }

        if (showDelayDialog && pendingAction != null) {
            DelayConfirmationDialog(
                onConfirm = {
                    pendingAction?.invoke()
                    showDelayDialog = false
                    pendingAction = null
                },
                onDismiss = {
                    showDelayDialog = false
                    pendingAction = null
                },
                message = delayDialogMessage
            )
        }
    }
}

// ----------------------------------------------------
// 4. Daily Time Limits Screen
// ----------------------------------------------------
@Composable
fun TimeLimitSettingsScreen(
    onBack: () -> Unit,
    dataStore: FocusDataStore
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val timeLimits by dataStore.timeLimitsFlow.collectAsState(initial = emptyMap())
    var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }

    // Dialog configuration to adjust time limit
    var selectedAppForLimit by remember { mutableStateOf<AppEntry?>(null) }
    var limitInputVal by remember { mutableStateOf("0") }

    // Delay Dialog state
    var showDelayDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var delayDialogMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val apps = mutableListOf<AppEntry>()
        for (profile in launcherApps.profiles) {
            launcherApps.getActivityList(null, profile).forEach { activity ->
                apps.add(AppEntry(activity.label.toString(), activity.componentName.packageName, activity.componentName, activity.user))
            }
        }
        installedApps = apps.sortedBy { it.defaultLabel }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "DAILY TIME LIMITS",
                color = Color(0xFFE6E2DD),
                fontSize = 14.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.ExtraLight,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(installedApps) { app ->
                    val limitMinutes = timeLimits[app.packageName] ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedAppForLimit = app
                                limitInputVal = limitMinutes.toString()
                            }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(app.defaultLabel, color = Color(0xFFE6E2DD), fontSize = 16.sp, fontWeight = FontWeight.Normal)
                            Text(app.packageName, color = Color(0xFF8C8A88), fontSize = 11.sp)
                        }

                        Text(
                            text = if (limitMinutes > 0) "$limitMinutes mins" else "NO LIMIT",
                            color = if (limitMinutes > 0) Color(0xFFE6E2DD) else Color(0xFF8C8A88),
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Text(
                text = "<- back",
                color = Color(0xFF8C8A88),
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(8.dp)
            )
        }

        // Limit Edit Dialog
        selectedAppForLimit?.let { app ->
            AlertDialog(
                onDismissRequest = { selectedAppForLimit = null },
                containerColor = Color(0xFF1E1E1E),
                titleContentColor = Color(0xFFE6E2DD),
                title = { Text("Limit for ${app.defaultLabel}", fontSize = 16.sp) },
                text = {
                    Column {
                        Text("Set limit in minutes (0 to disable):", color = Color(0xFF8C8A88), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        OutlinedTextField(
                            value = limitInputVal,
                            onValueChange = { limitInputVal = it },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFFE6E2DD)),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val newLimit = limitInputVal.toIntOrNull() ?: 0
                            val oldLimit = timeLimits[app.packageName] ?: 0

                            val action = {
                                coroutineScope.launch {
                                    dataStore.setAppTimeLimit(app.packageName, newLimit)
                                    selectedAppForLimit = null
                                }
                                Unit
                            }

                            if (newLimit == 0 && oldLimit > 0) {
                                // Disabling a limit triggers delay
                                delayDialogMessage = "You are attempting to disable the time limit on ${app.defaultLabel}. Take 30 seconds to reflect."
                                pendingAction = action
                                showDelayDialog = true
                            } else if (newLimit > oldLimit && oldLimit > 0) {
                                // Increasing a limit triggers delay
                                delayDialogMessage = "You are attempting to increase the limit for ${app.defaultLabel} from $oldLimit to $newLimit mins. Take 30 seconds to reflect."
                                pendingAction = action
                                showDelayDialog = true
                            } else {
                                // Setting limit for first time or lowering it takes effect immediately
                                action()
                            }
                        }
                    ) {
                        Text("SAVE", color = Color(0xFFE6E2DD))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedAppForLimit = null }) {
                        Text("CANCEL", color = Color(0xFF8C8A88))
                    }
                }
            )
        }

        if (showDelayDialog && pendingAction != null) {
            DelayConfirmationDialog(
                onConfirm = {
                    pendingAction?.invoke()
                    showDelayDialog = false
                    pendingAction = null
                },
                onDismiss = {
                    showDelayDialog = false
                    pendingAction = null
                },
                message = delayDialogMessage
            )
        }
    }
}

// ----------------------------------------------------
// 5. Grayscale Settings Screen
// ----------------------------------------------------
@Composable
fun GrayscaleSettingsScreen(
    onBack: () -> Unit,
    dataStore: FocusDataStore
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val grayscaleApps by dataStore.grayscaleAppsFlow.collectAsState(initial = emptySet())
    var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var secureSettingsOk by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val pm = context.packageManager
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val apps = mutableListOf<AppEntry>()
        for (profile in launcherApps.profiles) {
            launcherApps.getActivityList(null, profile).forEach { activity ->
                apps.add(AppEntry(activity.label.toString(), activity.componentName.packageName, activity.componentName, activity.user))
            }
        }
        installedApps = apps.sortedBy { it.defaultLabel }

        secureSettingsOk = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "GRAYSCALE CONFIG",
                color = Color(0xFFE6E2DD),
                fontSize = 14.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.ExtraLight,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // ADB Instruction Banner if not granted
            if (!secureSettingsOk) {
                Card(
                    shape = RoundedCornerShape(4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2C1C1C)),
                    border = BorderStroke(1.dp, Color(0xFFF44336).copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "ADB Activation Required",
                            color = Color(0xFFF44336),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "To allow Focus to force grayscale mode on selected apps, connect your phone to a PC with USB Debugging enabled, and run this command:\n\n" +
                                    "adb shell pm grant com.example.focus android.permission.WRITE_SECURE_SETTINGS",
                            color = Color(0xFFE6E2DD),
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            } else {
                Text(
                    text = "ADB Permission Active. Grayscale will apply when selected apps are in foreground.",
                    color = Color(0xFF4CAF50),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(installedApps) { app ->
                    val isGrayscale = grayscaleApps.contains(app.packageName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = app.defaultLabel,
                            color = Color(0xFFE6E2DD),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Light,
                            modifier = Modifier.weight(1f)
                        )

                        Switch(
                            checked = isGrayscale,
                            onCheckedChange = { checked ->
                                coroutineScope.launch {
                                    dataStore.setAppGrayscale(app.packageName, checked)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF121212),
                                checkedTrackColor = Color(0xFFE6E2DD)
                            )
                        )
                    }
                }
            }

            Text(
                text = "<- back",
                color = Color(0xFF8C8A88),
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(8.dp)
            )
        }
    }
}

// ----------------------------------------------------
// 6. Batched Notifications Settings Screen
// ----------------------------------------------------
@Composable
fun BatchedNotificationSettingsScreen(
    onBack: () -> Unit,
    database: NotificationDatabase
) {
    val coroutineScope = rememberCoroutineScope()
    val notificationDao = remember { database.notificationDao() }

    // Collect batched notifications
    val batchedList by notificationDao.getAllNotificationsFlow().collectAsState(initial = emptyList())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BATCHED ALERTS",
                    color = Color(0xFFE6E2DD),
                    fontSize = 14.sp,
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.ExtraLight
                )

                if (batchedList.isNotEmpty()) {
                    Text(
                        text = "CLEAR ALL",
                        color = Color(0xFFF44336),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .clickable {
                                coroutineScope.launch {
                                    notificationDao.deleteAll()
                                }
                            }
                            .padding(8.dp)
                    )
                }
            }

            if (batchedList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No batched alerts. Your mind is quiet.",
                        color = Color(0xFF8C8A88),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Light
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(batchedList) { notification ->
                        val date = remember(notification.timestamp) { Date(notification.timestamp) }
                        val timeStr = remember(date) { SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(date) }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF8C8A88).copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                .padding(12.dp)
                                .padding(bottom = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = notification.appName,
                                    color = Color(0xFFE6E2DD),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = timeStr,
                                    color = Color(0xFF8C8A88),
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            notification.title?.let {
                                Text(text = it, color = Color(0xFFE6E2DD), fontSize = 14.sp, fontWeight = FontWeight.Normal)
                            }
                            notification.text?.let {
                                Text(text = it, color = Color(0xFF8C8A88), fontSize = 13.sp, fontWeight = FontWeight.Light)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }

            Text(
                text = "<- back",
                color = Color(0xFF8C8A88),
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(8.dp)
            )
        }
    }
}

// ----------------------------------------------------
// 7. Appearance Settings Screen
// ----------------------------------------------------
@Composable
fun AppearanceSettingsScreen(
    onBack: () -> Unit,
    dataStore: FocusDataStore
) {
    val coroutineScope = rememberCoroutineScope()

    val themeName by dataStore.themeNameFlow.collectAsState(initial = "Charcoal")
    val fontSizeScale by dataStore.fontSizeScaleFlow.collectAsState(initial = 1.0f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "APPEARANCE",
                color = Color(0xFFE6E2DD),
                fontSize = 14.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.ExtraLight,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            // Theme Names Selection
            Text("THEME OPTIONS", color = Color(0xFF8C8A88), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(8.dp))

            val themes = listOf("Charcoal", "Platinum", "Beige")
            themes.forEach { theme ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            coroutineScope.launch { dataStore.setThemeName(theme) }
                        }
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = theme, color = Color(0xFFE6E2DD), fontSize = 16.sp, fontWeight = FontWeight.Light)
                    if (themeName == theme) {
                        Text(text = "SELECTED", color = Color(0xFFE6E2DD), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Font Scaling
            Text("FONT SCALE", color = Color(0xFF8C8A88), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            val newScale = (fontSizeScale - 0.1f).coerceAtLeast(0.8f)
                            dataStore.setFontSizeScale(newScale)
                        }
                    }
                ) {
                    Text("Smaller", color = Color(0xFFE6E2DD))
                }

                Text(
                    text = "${(fontSizeScale * 100).toInt()}%",
                    color = Color(0xFFE6E2DD),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Light
                )

                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            val newScale = (fontSizeScale + 0.1f).coerceAtMost(1.5f)
                            dataStore.setFontSizeScale(newScale)
                        }
                    }
                ) {
                    Text("Larger", color = Color(0xFFE6E2DD))
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "<- back",
                color = Color(0xFF8C8A88),
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(8.dp)
            )
        }
    }
}

// ----------------------------------------------------
// 8. Help & FAQ Screen
// ----------------------------------------------------
@Composable
fun HelpSettingsScreen(
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "HELP & SUPPORT",
                color = Color(0xFFE6E2DD),
                fontSize = 14.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.ExtraLight,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                item {
                    FAQItem(
                        question = "Is Focus really free?",
                        answer = "Yes, Focus is 100% free to use. There are no hidden fees, subscriptions, or premium locked features."
                    )

                    FAQItem(
                        question = "How do I uninstall Focus?",
                        answer = "To return to your original home screen, simply uninstall the Focus app by clicking on 'Uninstall' in the Google Play Store."
                    )

                    FAQItem(
                        question = "Why does Focus need Accessibility Service?",
                        answer = "Focus uses accessibility events solely to detect which application is currently in the foreground. This allows Focus to block access to restricted apps instantly, check usage statistics limits, and toggle grayscale mode automatically when leaving or entering designated apps."
                    )

                    FAQItem(
                        question = "What does the 30-second delay dialog do?",
                        answer = "The delay dialog is a reflection mechanism designed to prevent impulsive overrides. When you try to unblock an app or disable a focus schedule, you are forced to wait for 30 seconds to think about whether you really need to disable the restriction, breaking immediate instant gratification impulses."
                    )
                }
            }

            Text(
                text = "<- back",
                color = Color(0xFF8C8A88),
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(8.dp)
            )
        }
    }
}

@Composable
fun FAQItem(question: String, answer: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Text(
            text = "Q: $question",
            color = Color(0xFFE6E2DD),
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = answer,
            color = Color(0xFF8C8A88),
            fontSize = 13.sp,
            fontWeight = FontWeight.Light,
            lineHeight = 18.sp
        )
    }
}
