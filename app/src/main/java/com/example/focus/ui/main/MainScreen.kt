package com.example.focus.ui.main

import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.example.focus.getAppIconBitmap
import com.example.focus.AppDrawer
import com.example.focus.Settings
import com.example.focus.data.BatchedNotification
import com.example.focus.data.FocusDataStore
import com.example.focus.data.NotificationDatabase
import com.example.focus.service.FocusNotificationListener
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.net.URL
import java.net.HttpURLConnection
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer

// ─────────────────────────────────────────────────────────────────────────────
// Active Media Model
// ─────────────────────────────────────────────────────────────────────────────
data class MediaState(
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val albumArt: Bitmap? = null
)

// ─────────────────────────────────────────────────────────────────────────────
// Design System Color Tokens
// ─────────────────────────────────────────────────────────────────────────────
private val BgDeep      = Color(0xFF0E0E0F)
private val Surface1    = Color(0xFF161618)
private val Surface2    = Color(0xFF1E1E22)
private val Pearl       = Color(0xFFECE9E4)
private val Silver      = Color(0xFF9E9B97)
private val Dim         = Color(0xFF55534F)
private val Gold        = Color(0xFFE8C97A)
private val GoldDim     = Color(0xFF6B5A2A)
private val Blue        = Color(0xFF4A80D9)
private val BlueDim     = Color(0xFF1A2E54)
private val Red         = Color(0xFFC94A4A)

data class AppUsageEntry(val appName: String, val usedMs: Long)

// ─────────────────────────────────────────────────────────────────────────────
// Startup Onboarding Checklist Screen
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun OnboardingPermissionScreen(
    context: Context,
    hasNotifPerm: Boolean,
    hasUsagePerm: Boolean,
    hasWriteSettingsPerm: Boolean,
    hasOverlayPerm: Boolean,
    hasDndPerm: Boolean,
    fontSizeScale: Float
) {
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val nextPermissionIntent = remember(hasNotifPerm, hasUsagePerm, hasWriteSettingsPerm, hasOverlayPerm, hasDndPerm) {
        when {
            !hasNotifPerm -> Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
            !hasUsagePerm -> Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS)
            !hasWriteSettingsPerm -> Intent(AndroidSettings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
            !hasOverlayPerm -> Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            !hasDndPerm -> Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            else -> null
        }
    }

    val nextPermissionLabel = remember(hasNotifPerm, hasUsagePerm, hasWriteSettingsPerm, hasOverlayPerm, hasDndPerm) {
        when {
            !hasNotifPerm -> "Grant Notification Access"
            !hasUsagePerm -> "Grant Screen Time Access"
            !hasWriteSettingsPerm -> "Grant Write Settings"
            !hasOverlayPerm -> "Grant Always-On Overlay"
            !hasDndPerm -> "Grant Do Not Disturb"
            else -> "All Granted"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
            .safeDrawingPadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Elegant Wireframe Logo
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .border(BorderStroke(1.dp, Gold), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.SelfImprovement,
                    contentDescription = null,
                    tint = Gold,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "WELCOME TO FOCUS",
                color = Pearl,
                fontSize = (18 * fontSizeScale).sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 4.sp,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Activate permissions below to build your distraction-free screen environment.",
                color = Silver,
                fontSize = (12 * fontSizeScale).sp,
                fontWeight = FontWeight.ExtraLight,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(36.dp))

            // Permission Checklist Panel
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface1),
                border = BorderStroke(0.5.dp, Pearl.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OnboardingPermissionRow(
                        title = "Notifications",
                        desc = "Needed to batch alerts & control music",
                        isGranted = hasNotifPerm,
                        fontSizeScale = fontSizeScale
                    ) {
                        try {
                            context.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }

                    HorizontalDivider(color = Dim.copy(alpha = 0.15f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 12.dp))

                    OnboardingPermissionRow(
                        title = "Screen Time Access",
                        desc = "Needed for wellbeing stats & time limits",
                        isGranted = hasUsagePerm,
                        fontSizeScale = fontSizeScale
                    ) {
                        try {
                            context.startActivity(Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }

                    HorizontalDivider(color = Dim.copy(alpha = 0.15f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 12.dp))

                    OnboardingPermissionRow(
                        title = "Write Settings",
                        desc = "Needed to adjust screen brightness",
                        isGranted = hasWriteSettingsPerm,
                        fontSizeScale = fontSizeScale
                    ) {
                        try {
                            context.startActivity(Intent(AndroidSettings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }

                    HorizontalDivider(color = Dim.copy(alpha = 0.15f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 12.dp))

                    OnboardingPermissionRow(
                        title = "Always-On Display Overlay",
                        desc = "Needed to show dim clock lockscreen",
                        isGranted = hasOverlayPerm,
                        fontSizeScale = fontSizeScale
                    ) {
                        try {
                            context.startActivity(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }

                    HorizontalDivider(color = Dim.copy(alpha = 0.15f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 12.dp))

                    OnboardingPermissionRow(
                        title = "Do Not Disturb Access",
                        desc = "Needed to toggle silent/Focus modes",
                        isGranted = hasDndPerm,
                        fontSizeScale = fontSizeScale
                    ) {
                        try {
                            context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Primary Dynamic Guided CTA Button
            val nextIntent = nextPermissionIntent
            val nextLabel = nextPermissionLabel
            if (nextIntent != null) {
                Button(
                    onClick = {
                        try {
                            nextIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            context.startActivity(nextIntent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Cannot open settings page", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Surface1,
                        contentColor = Pearl
                    ),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Gold.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        text = nextLabel.uppercase(Locale.getDefault()),
                        color = Gold,
                        fontSize = (12 * fontSizeScale).sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Grayscale mode ADB setup can be activated later in settings.",
                color = Dim,
                fontSize = (10 * fontSizeScale).sp,
                fontWeight = FontWeight.Light,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    title: String,
    desc: String,
    isGranted: Boolean,
    fontSizeScale: Float,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isGranted) Silver else Pearl,
                fontSize = (13 * fontSizeScale).sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.SansSerif
            )
            Text(
                text = desc,
                color = Dim,
                fontSize = (11 * fontSizeScale).sp,
                fontWeight = FontWeight.Light,
                fontFamily = FontFamily.SansSerif,
                lineHeight = 14.sp
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        if (isGranted) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Color.White.copy(alpha = 0.05f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Granted",
                    tint = Silver.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .border(BorderStroke(0.5.dp, Gold), RoundedCornerShape(8.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { onGrant() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "grant",
                    color = Gold,
                    fontSize = (11 * fontSizeScale).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.SansSerif
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Main Home Screen
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    dataStore: FocusDataStore,
    database: NotificationDatabase,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var timeStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf("") }
    val fontSizeScale by dataStore.fontSizeScaleFlow.collectAsState(initial = 1.0f)

    // Clock type
    val is24Hour by dataStore.is24HourFlow.collectAsState(initial = false)

    // Dynamic Permission Checks for Onboarding Mode
    var hasNotifPerm by remember { mutableStateOf(true) }
    var hasUsagePerm by remember { mutableStateOf(true) }
    var hasWriteSettingsPerm by remember { mutableStateOf(true) }
    var hasOverlayPerm by remember { mutableStateOf(true) }
    var hasDndPerm by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        while (isActive) {
            hasNotifPerm = isNotificationAccessGranted(context)
            hasUsagePerm = isUsageStatsAccessGranted(context)
            hasWriteSettingsPerm = isWriteSettingsGranted(context)
            hasOverlayPerm = isOverlayGranted(context)
            hasDndPerm = isNotificationPolicyAccessGranted(context)
            delay(500)
        }
    }

    val showOnboarding = !hasNotifPerm || !hasUsagePerm || !hasWriteSettingsPerm || !hasOverlayPerm || !hasDndPerm

    if (showOnboarding) {
        OnboardingPermissionScreen(
            context = context,
            hasNotifPerm = hasNotifPerm,
            hasUsagePerm = hasUsagePerm,
            hasWriteSettingsPerm = hasWriteSettingsPerm,
            hasOverlayPerm = hasOverlayPerm,
            hasDndPerm = hasDndPerm,
            fontSizeScale = fontSizeScale
        )
    } else {
        // Sound profile / DND states
        val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        val notificationManager = remember { context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }
        val phoneMode by dataStore.phoneModeFlow.collectAsState(initial = "NORMAL")
        val focusEndTime by dataStore.focusEndTimeFlow.collectAsState(initial = 0L)
        var showDndPermissionDialog by remember { mutableStateOf(false) }

        // Expandable stats state
        var statsExpanded by remember { mutableStateOf(false) }

        // Auto-apply stored phone mode to system on change or resume
        LaunchedEffect(phoneMode) {
            applyPhoneMode(context, phoneMode, notificationManager, audioManager)
        }

        // Notification badge
        val notifDao = remember { database.notificationDao() }
        val batchedList by notifDao.getAllNotificationsFlow().collectAsState(initial = emptyList())
        var showNotifPanel by remember { mutableStateOf(false) }

        // Flashlight & adjustable strength
        var isTorchOn by remember { mutableStateOf(false) }
        val cameraManager = remember { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }
        val cameraId = remember {
            try { cameraManager.cameraIdList.firstOrNull() ?: "0" } catch (e: Exception) { "0" }
        }
        val maxTorchStrength = remember {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val chars = cameraManager.getCameraCharacteristics(cameraId)
                    chars.get(CameraCharacteristics.FLASH_TORCH_STRENGTH_MAX_LEVEL) ?: 1
                } else {
                    1
                }
            } catch (e: Exception) {
                1
            }
        }
        var torchStrength by remember { mutableStateOf(1) }

        // Brightness state & dialog
        var brightnessValue by remember { mutableStateOf(128f) }
        var showWriteSettingsDialog by remember { mutableStateOf(false) }

        // Media sync state
        val mediaSessionManager = remember { context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager }
        val componentName = remember { ComponentName(context, FocusNotificationListener::class.java) }
        var activeController by remember { mutableStateOf<MediaController?>(null) }
        var mediaState by remember { mutableStateOf(MediaState()) }
        var hasNotificationAccess by remember { mutableStateOf(false) }

        // Gallery dialog
        var showGalleryDialog by remember { mutableStateOf(false) }

        // Volume state & sync
        val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
        var currentVolume by remember { mutableStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }

        DisposableEffect(context) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
                        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    }
                }
            }
            val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
            context.registerReceiver(receiver, filter)
            onDispose {
                try {
                    context.unregisterReceiver(receiver)
                } catch (_: Exception) {}
            }
        }

        // Lyrics & Fullscreen state
        var showLyricsDropdown by remember { mutableStateOf(false) }
        var showFullPlayer by remember { mutableStateOf(false) }
        var lyricsState by remember { mutableStateOf<List<LyricsLine>>(emptyList()) }

        LaunchedEffect(mediaState.title, mediaState.artist) {
            val title = mediaState.title
            val artist = mediaState.artist
            if (title.isBlank()) {
                lyricsState = emptyList()
                return@LaunchedEffect
            }
            lyricsState = getLyricsForSong(title, artist, mediaState.durationMs)

            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val query = URLEncoder.encode("$title $artist", "UTF-8")
                    val url = URL("https://lrclib.net/api/search?q=$query")
                    val conn = url.openConnection() as HttpURLConnection
                    conn.requestMethod = "GET"
                    conn.setRequestProperty("User-Agent", "FocusLauncher/1.0 (https://github.com/manit/Focus)")
                    conn.connectTimeout = 4000
                    conn.readTimeout = 4000
                    if (conn.responseCode == 200) {
                        val jsonText = conn.inputStream.bufferedReader().use { it.readText() }
                        val array = JSONArray(jsonText)
                        if (array.length() > 0) {
                            val bestMatch = array.getJSONObject(0)
                            val synced = bestMatch.optString("syncedLyrics", "")
                            val plain = bestMatch.optString("plainLyrics", "")
                            val parsed = if (synced.isNotBlank()) {
                                parseLrc(synced)
                            } else if (plain.isNotBlank()) {
                                createSimulatedLyrics(plain, mediaState.durationMs)
                            } else {
                                emptyList()
                            }
                            if (parsed.isNotEmpty()) {
                                lyricsState = parsed
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        // Read current system brightness on start and when active
        LaunchedEffect(Unit) {
            brightnessValue = try {
                AndroidSettings.System.getInt(context.contentResolver, AndroidSettings.System.SCREEN_BRIGHTNESS, 128).toFloat()
            } catch (e: Exception) {
                128f
            }
        }

        // Media Controller Loop
        LaunchedEffect(Unit) {
            var registeredController: MediaController? = null
            val callback = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    state?.let {
                        mediaState = mediaState.copy(
                            isPlaying = it.state == PlaybackState.STATE_PLAYING,
                            positionMs = it.position
                        )
                    }
                }

                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    metadata?.let {
                        val art = it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                            ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
                        mediaState = mediaState.copy(
                            title = it.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
                            artist = it.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
                            durationMs = it.getLong(MediaMetadata.METADATA_KEY_DURATION),
                            albumArt = art
                        )
                    }
                }
            }

            while (isActive) {
                // Check access
                val flat = AndroidSettings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                hasNotificationAccess = flat?.contains(context.packageName) == true

                if (hasNotificationAccess) {
                    val controllers = try {
                        mediaSessionManager.getActiveSessions(componentName)
                    } catch (e: Exception) {
                        null
                    }

                    val newController = controllers?.find {
                        it.playbackState?.state == PlaybackState.STATE_PLAYING
                    } ?: controllers?.firstOrNull()

                    if (newController != registeredController) {
                        registeredController?.unregisterCallback(callback)
                        registeredController = newController
                        activeController = newController
                        if (newController != null) {
                            newController.registerCallback(callback)
                            val pb = newController.playbackState
                            val md = newController.metadata
                            val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                                ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                            mediaState = MediaState(
                                title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
                                artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
                                isPlaying = pb?.state == PlaybackState.STATE_PLAYING,
                                positionMs = pb?.position ?: 0L,
                                durationMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
                                albumArt = art
                            )
                        } else {
                            mediaState = MediaState()
                        }
                    } else if (newController != null) {
                        val pb = newController.playbackState
                        if (pb != null) {
                            mediaState = mediaState.copy(
                                positionMs = pb.position,
                                isPlaying = pb.state == PlaybackState.STATE_PLAYING
                            )
                        }
                    }
                } else {
                    if (registeredController != null) {
                        registeredController.unregisterCallback(callback)
                        registeredController = null
                        activeController = null
                    }
                    mediaState = MediaState()
                }
                delay(1000)
            }
            registeredController?.unregisterCallback(callback)
        }

        // Clock tick & Focus Mode timer check
        LaunchedEffect(phoneMode, focusEndTime, is24Hour) {
            while (isActive) {
                val now = Date()
                timeStr = if (is24Hour) {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
                } else {
                    SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
                }
                dateStr = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(now).uppercase(Locale.getDefault())

                if (phoneMode == "FOCUS" && focusEndTime > 0L) {
                    if (System.currentTimeMillis() >= focusEndTime) {
                        coroutineScope.launch {
                            dataStore.setPhoneMode("NORMAL")
                            dataStore.setFocusEndTime(0L)
                            applyPhoneMode(context, "NORMAL", notificationManager, audioManager)
                        }
                    }
                }

                delay(1000)
            }
        }

        // Torch cleanup
        DisposableEffect(Unit) {
            onDispose {
                if (isTorchOn) {
                    try {
                        cameraManager.setTorchMode(cameraId, false)
                    } catch (_: Exception) {}
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BgDeep)
                .safeDrawingPadding()
        ) {
            // Main fullscreen content (no scroller)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // ── Top header bar: wordmark and bell icon ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Empty spacer to center Focus text (balance out right icon)
                    Spacer(modifier = Modifier.width(20.dp))

                    Text(
                        text = "FOCUS",
                        color = Dim,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 4.sp,
                        fontFamily = FontFamily.SansSerif
                    )

                    // Bell icon toggles sound profiles & batched alerts
                    Box {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Focus Mode Settings",
                            tint = if (phoneMode == "FOCUS") Gold else if (phoneMode == "RING") Blue else Silver.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() }
                                ) { showNotifPanel = !showNotifPanel }
                        )
                        if (batchedList.isNotEmpty()) {
                            val count = batchedList.size.coerceAtMost(99)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 5.dp, y = (-4).dp)
                                    .size(14.dp)
                                    .background(Blue, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (count >= 99) "99+" else count.toString(),
                                    color = Color.White,
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 8.sp
                                )
                            }
                        }
                    }
                }

                // ── Notification App Icons Row ──
                if ((phoneMode == "RING" || phoneMode == "NORMAL") && batchedList.isNotEmpty()) {
                    val uniquePackages = remember(batchedList) { batchedList.map { it.packageName }.distinct() }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        uniquePackages.forEach { pkg ->
                            val iconBmp = getAppIconBitmap(context, pkg)
                            if (iconBmp != null) {
                                Image(
                                    bitmap = iconBmp.asImageBitmap(),
                                    contentDescription = pkg,
                                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                                    modifier = Modifier
                                        .size(20.dp)
                                        .padding(horizontal = 4.dp)
                                        .clickable(
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() }
                                        ) {
                                            try {
                                                val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                                                if (launchIntent != null) {
                                                    context.startActivity(launchIntent)
                                                }
                                            } catch (_: Exception) {}
                                        }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                } else {
                    Spacer(modifier = Modifier.height(28.dp))
                }

                // ── BOLD Digital Clock ──────────────────────────────────────────
                Text(
                    text = timeStr,
                    color = Pearl,
                    fontSize = (64 * fontSizeScale).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-2).sp,
                    modifier = Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        coroutineScope.launch {
                            dataStore.setIs24Hour(!is24Hour)
                        }
                    }
                )

                if (phoneMode == "FOCUS" && focusEndTime > 0L) {
                    val remainingMs = (focusEndTime - System.currentTimeMillis()).coerceAtLeast(0L)
                    val minutes = (remainingMs / 1000) / 60
                    val seconds = (remainingMs / 1000) % 60
                    Text(
                        text = String.format(Locale.getDefault(), "%02d:%02d REMAINING", minutes, seconds),
                        color = Gold,
                        fontSize = (13 * fontSizeScale).sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.5.sp,
                        fontFamily = FontFamily.SansSerif,
                        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // Uppercase formatted date
                Text(
                    text = dateStr,
                    color = Silver.copy(alpha = 0.75f),
                    fontSize = (13 * fontSizeScale).sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = FontFamily.SansSerif,
                    textAlign = TextAlign.Center,
                    letterSpacing = 2.sp
                )

                Spacer(modifier = Modifier.height(28.dp))

                if (showNotifPanel) {
                    Dialog(
                        onDismissRequest = { showNotifPanel = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.85f))
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() }
                                ) { showNotifPanel = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .clickable(
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }
                                    ) { /* consume */ }
                            ) {
                                val hasDndPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    notificationManager.isNotificationPolicyAccessGranted
                                } else {
                                    true
                                }

                                BellMenuPanel(
                                    notifications = batchedList,
                                    phoneMode = phoneMode,
                                    focusEndTime = focusEndTime,
                                    onModeSelect = { targetMode ->
                                        if (!hasDndPermission) {
                                            showDndPermissionDialog = true
                                        } else {
                                            coroutineScope.launch {
                                                dataStore.setPhoneMode(targetMode)
                                                if (targetMode != "FOCUS") {
                                                    dataStore.setFocusEndTime(0L)
                                                }
                                                applyPhoneMode(context, targetMode, notificationManager, audioManager)
                                            }
                                        }
                                    },
                                    onDurationSelect = { durationMs ->
                                        coroutineScope.launch {
                                            val endTime = if (durationMs > 0L) System.currentTimeMillis() + durationMs else 0L
                                            dataStore.setFocusEndTime(endTime)
                                        }
                                    },
                                    onClearAll = {
                                        coroutineScope.launch { notifDao.deleteAll() }
                                        showNotifPanel = false
                                    },
                                    onDismiss = { id ->
                                        coroutineScope.launch { notifDao.deleteById(id) }
                                    },
                                    onClose = { showNotifPanel = false },
                                    fontSizeScale = fontSizeScale
                                )
                            }
                        }
                    }
                }

                // ── Collapsible Wellbeing Section ─────────────────────────────────
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                statsExpanded = !statsExpanded
                            }
                            .padding(vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(14.dp)
                                    .background(Pearl, RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "DIGITAL WELLBEING",
                                color = Pearl.copy(alpha = 0.85f),
                                fontSize = (11 * fontSizeScale).sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.5.sp,
                                fontFamily = FontFamily.SansSerif
                            )
                        }
                        Icon(
                            imageVector = if (statsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "Toggle screen time stats",
                            tint = Silver,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = statsExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)) {
                            WellbeingStatsPanel(context = context, fontSizeScale = fontSizeScale)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // ── Unified Music & System Settings Card ────────────────────────
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface1),
                    border = BorderStroke(0.5.dp, Pearl.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // 1. Music controller section
                        if (mediaState.title.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }
                                    ) {
                                        val pm = context.packageManager
                                        val targetPkg = activeController?.packageName
                                        val intent = targetPkg?.let { pm.getLaunchIntentForPackage(it) }
                                        if (intent != null) {
                                            safeLaunch(context, intent)
                                        } else {
                                            val fallback = Intent(Intent.ACTION_MAIN).apply {
                                                addCategory(Intent.CATEGORY_APP_MUSIC)
                                            }
                                            safeLaunch(context, fallback)
                                        }
                                    }
                            ) {
                                val art = mediaState.albumArt
                                if (art != null) {
                                    Image(
                                        bitmap = art.asImageBitmap(),
                                        contentDescription = "Album Art",
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Surface2)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Surface2),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.MusicNote,
                                            contentDescription = "Music",
                                            tint = Blue.copy(alpha = 0.6f),
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(16.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mediaState.title,
                                        color = Pearl,
                                        fontSize = (14 * fontSizeScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontFamily = FontFamily.SansSerif
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = mediaState.artist,
                                        color = Silver,
                                        fontSize = (11 * fontSizeScale).sp,
                                        fontWeight = FontWeight.Light,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontFamily = FontFamily.SansSerif
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Interactive Seek Bar (Slider)
                            var isDraggingSeekBar by remember { mutableStateOf(false) }
                            var dragSeekBarValue by remember { mutableStateOf(0f) }

                            val activeSeekBarValue = if (isDraggingSeekBar) dragSeekBarValue else mediaState.positionMs.toFloat()

                            SleekSlider(
                                value = activeSeekBarValue.coerceIn(0f, mediaState.durationMs.coerceAtLeast(1L).toFloat()),
                                onValueChange = {
                                    isDraggingSeekBar = true
                                    dragSeekBarValue = it
                                },
                                onValueChangeFinished = {
                                    try {
                                        activeController?.transportControls?.seekTo(dragSeekBarValue.toLong())
                                    } catch (_: Exception) {}
                                    isDraggingSeekBar = false
                                },
                                valueRange = 0f..mediaState.durationMs.coerceAtLeast(1L).toFloat(),
                                activeColor = Pearl,
                                inactiveColor = Pearl.copy(alpha = 0.15f),
                                thumbColor = Pearl,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val currentMs = activeSeekBarValue.toLong()
                                val secP = (currentMs / 1000) % 60
                                val minP = (currentMs / (1000 * 60)) % 60
                                val secD = (mediaState.durationMs / 1000) % 60
                                val minD = (mediaState.durationMs / (1000 * 60)) % 60
                                Text(String.format(Locale.getDefault(), "%d:%02d", minP, secP), color = Dim, fontSize = (10 * fontSizeScale).sp)
                                Text(String.format(Locale.getDefault(), "%d:%02d", minD, secD), color = Dim, fontSize = (10 * fontSizeScale).sp)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Mini player controls row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { activeController?.transportControls?.skipToPrevious() },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous", tint = Pearl, modifier = Modifier.size(22.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (mediaState.isPlaying) {
                                            activeController?.transportControls?.pause()
                                        } else {
                                            activeController?.transportControls?.play()
                                        }
                                    },
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Icon(
                                        imageVector = if (mediaState.isPlaying) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                                        contentDescription = "Play/Pause",
                                        tint = Pearl,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { activeController?.transportControls?.skipToNext() },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Outlined.SkipNext, contentDescription = "Next", tint = Pearl, modifier = Modifier.size(22.dp))
                                }
                                IconButton(
                                    onClick = { showFullPlayer = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Fullscreen,
                                        contentDescription = "Fullscreen",
                                        tint = Pearl.copy(alpha = 0.7f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .padding(vertical = 4.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = "Media Control",
                                    tint = Silver.copy(alpha = 0.5f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("music is quiet", color = Silver, fontSize = (12 * fontSizeScale).sp, fontWeight = FontWeight.Normal)
                            }
                        }



                        // 3. Torch strength sub-slider (only visible when torch is ON)
                        if (isTorchOn && maxTorchStrength > 1) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FlashlightOn,
                                    contentDescription = "Torch Strength",
                                    tint = Gold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                SleekSlider(
                                    value = torchStrength.toFloat(),
                                    onValueChange = { newVal ->
                                        val strength = newVal.toInt().coerceIn(1, maxTorchStrength)
                                        torchStrength = strength
                                        try {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                cameraManager.turnOnTorchWithStrengthLevel(cameraId, strength)
                                            }
                                        } catch (_: Exception) {}
                                    },
                                    valueRange = 1f..maxTorchStrength.toFloat(),
                                    activeColor = Gold,
                                    inactiveColor = Dim.copy(alpha = 0.3f),
                                    thumbColor = Gold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$torchStrength/$maxTorchStrength",
                                    color = Gold,
                                    fontSize = (11 * fontSizeScale).sp,
                                    fontFamily = FontFamily.SansSerif,
                                    modifier = Modifier.width(36.dp),
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }

                // ── QUICK ACTIONS Grid ─────────────────────────────────────────
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "QUICK ACTIONS",
                        color = Silver.copy(alpha = 0.6f),
                        fontSize = (11 * fontSizeScale).sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                        fontFamily = FontFamily.SansSerif,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    // Outlined symmetric rectangular actions grid
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            OutlinedGridItem(icon = Icons.Outlined.Phone, label = "phone", tintColor = Pearl) {
                                safeLaunch(context, Intent(Intent.ACTION_DIAL))
                            }
                            OutlinedGridItem(icon = Icons.Outlined.People, label = "contacts", tintColor = Pearl) {
                                safeLaunch(context, Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
                            }
                            OutlinedGridItem(icon = Icons.Outlined.Photo, label = "gallery", tintColor = Pearl) {
                                showGalleryDialog = true
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            OutlinedGridItem(icon = Icons.Outlined.PhotoCamera, label = "camera", tintColor = Pearl) {
                                safeLaunch(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                            }
                            OutlinedGridItem(
                                icon = if (isTorchOn) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                                label = if (isTorchOn) "torch · on" else "torch",
                                tintColor = if (isTorchOn) Gold else Pearl
                            ) {
                                try {
                                    val newOnState = !isTorchOn
                                    if (newOnState) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxTorchStrength > 1) {
                                            cameraManager.turnOnTorchWithStrengthLevel(cameraId, torchStrength)
                                        } else {
                                            cameraManager.setTorchMode(cameraId, true)
                                        }
                                    } else {
                                        cameraManager.setTorchMode(cameraId, false)
                                    }
                                    isTorchOn = newOnState
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Flashlight not available", Toast.LENGTH_SHORT).show()
                                }
                            }
                            OutlinedGridItem(icon = Icons.Outlined.Mic, label = "recorder", tintColor = Pearl) {
                                launchUtilityApp(
                                    context,
                                    listOf(
                                        "com.google.android.apps.recorder",
                                        "com.android.soundrecorder",
                                        "com.sec.android.app.voicenote",
                                        "com.miui.soundrecorder",
                                        "com.coloros.soundrecorder",
                                        "com.huawei.soundrecorder"
                                    ),
                                    Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }

            // ── PINNED BOTTOM NAVIGATION BAR ─────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Surface1)
            ) {
                // Top separator line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(Pearl.copy(alpha = 0.07f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // SOS — minimal text chip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                try {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))
                                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .border(BorderStroke(0.8.dp, Color(0xFFC94A4A).copy(alpha = 0.5f)), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "SOS",
                            color = Color(0xFFD96060),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp,
                            fontFamily = FontFamily.SansSerif
                        )
                    }

                    // App Drawer
                    Icon(
                        imageVector = Icons.Outlined.GridView,
                        contentDescription = "Drawer",
                        tint = Pearl.copy(alpha = 0.55f),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onItemClick(AppDrawer) }
                    )

                    // Play / Pause — center hero, larger with glow ring
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (mediaState.isPlaying) Blue.copy(alpha = 0.22f)
                                else Pearl.copy(alpha = 0.06f)
                            )
                            .combinedClickable(
                                onClick = {
                                    if (mediaState.title.isNotBlank()) {
                                        try {
                                            if (mediaState.isPlaying) activeController?.transportControls?.pause()
                                            else activeController?.transportControls?.play()
                                        } catch (_: Exception) {}
                                    }
                                },
                                onLongClick = {
                                    if (mediaState.title.isNotBlank()) showFullPlayer = true
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = if (mediaState.title.isNotBlank())
                                (if (mediaState.isPlaying) Blue else Pearl.copy(alpha = 0.8f))
                            else Pearl.copy(alpha = 0.3f),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Wellbeing Stats
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = "Wellbeing",
                        tint = if (statsExpanded) Gold else Pearl.copy(alpha = 0.55f),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { statsExpanded = !statsExpanded }
                    )

                    // Settings
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = Pearl.copy(alpha = 0.55f),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onItemClick(Settings) }
                    )
                }
            }
        }

        // ── Gallery Chooser Dialog ────────────────────────────────────────────────
        if (showGalleryDialog) {
            AlertDialog(
                onDismissRequest = { showGalleryDialog = false },
                containerColor   = Surface2,
                shape            = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text       = "open gallery",
                        fontSize   = 17.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = 2.sp,
                        color      = Pearl,
                        modifier   = Modifier.fillMaxWidth(),
                        textAlign  = TextAlign.Center
                    )
                },
                text = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        GalleryChoice(
                            icon  = Icons.Outlined.Collections,
                            label = "system\ngallery"
                        ) {
                            showGalleryDialog = false
                            launchUtilityApp(
                                context,
                                listOf("com.android.gallery3d", "com.sec.android.gallery3d",
                                       "com.miui.gallery", "com.coloros.gallery3d", "com.huawei.photos"),
                                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)
                            )
                        }
                        GalleryChoice(
                            icon  = Icons.Outlined.CloudQueue,
                            label = "google\nphotos"
                        ) {
                            showGalleryDialog = false
                            launchUtilityApp(
                                context,
                                listOf("com.google.android.apps.photos"),
                                Intent(Intent.ACTION_VIEW).apply { type = "image/*" }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showGalleryDialog = false }) {
                        Text("cancel", color = Silver, fontSize = 13.sp)
                    }
                }
            )
        }

        if (showWriteSettingsDialog) {
            AlertDialog(
                onDismissRequest = { showWriteSettingsDialog = false },
                containerColor   = Surface2,
                shape            = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text       = "permission required",
                        fontSize   = 17.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp,
                        color      = Pearl,
                        modifier   = Modifier.fillMaxWidth(),
                        textAlign  = TextAlign.Center
                    )
                },
                text = {
                    Text(
                        text = "Focus needs permission to change system settings to adjust screen brightness. Open settings to grant it?",
                        color = Silver,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showWriteSettingsDialog = false
                            try {
                                val intent = Intent(AndroidSettings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Could not open settings", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("open settings", color = Gold, fontSize = 13.sp)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showWriteSettingsDialog = false }) {
                        Text("cancel", color = Silver, fontSize = 13.sp)
                    }
                }
            )
        }

        if (showDndPermissionDialog) {
            AlertDialog(
                onDismissRequest = { showDndPermissionDialog = false },
                containerColor   = Surface2,
                shape            = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text       = "permission required",
                        fontSize   = 17.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp,
                        color      = Pearl,
                        modifier   = Modifier.fillMaxWidth(),
                        textAlign  = TextAlign.Center
                    )
                },
                text = {
                    Text(
                        text = "Focus needs permission to access system notification policy to control DND & sound profiles. Open settings to grant Do Not Disturb Access?",
                        color = Silver,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDndPermissionDialog = false
                            try {
                                val intent = Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Could not open settings", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("open settings", color = Gold, fontSize = 13.sp)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDndPermissionDialog = false }) {
                        Text("cancel", color = Silver, fontSize = 13.sp)
                    }
                }
            )
        }

        if (showFullPlayer) {
            FullScreenPlayerOverlay(
                context = context,
                mediaState = mediaState,
                activeController = activeController,
                is24Hour = is24Hour,
                timeStr = timeStr,
                dateStr = dateStr,
                currentVolume = currentVolume,
                maxVolume = maxVolume,
                audioManager = audioManager,
                isTorchOn = isTorchOn,
                cameraId = cameraId,
                cameraManager = cameraManager,
                maxTorchStrength = maxTorchStrength,
                torchStrength = torchStrength,
                fontSizeScale = fontSizeScale,
                lyrics = lyricsState,
                onClose = { showFullPlayer = false },
                onTorchToggle = {
                    try {
                        val newOnState = !isTorchOn
                        if (newOnState) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxTorchStrength > 1) {
                                cameraManager.turnOnTorchWithStrengthLevel(cameraId, torchStrength)
                            } else {
                                cameraManager.setTorchMode(cameraId, true)
                            }
                        } else {
                            cameraManager.setTorchMode(cameraId, false)
                        }
                        isTorchOn = newOnState
                    } catch (_: Exception) {}
                }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Sound profile helper
// ─────────────────────────────────────────────────────────────────────────────
fun applyPhoneMode(context: Context, mode: String, notificationManager: NotificationManager, audioManager: AudioManager) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!notificationManager.isNotificationPolicyAccessGranted) {
                return
            }
        }
        when (mode) {
            "FOCUS" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                }
                audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            }
            "NORMAL" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                }
                audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            }
            "RING" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                }
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
            }
        }
    } catch (_: Exception) {}
}

// ─────────────────────────────────────────────────────────────────────────────
// Bell Menu Panel (Modes Selector + Batched Alerts list)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun BellMenuPanel(
    notifications: List<BatchedNotification>,
    phoneMode: String,
    focusEndTime: Long,
    onModeSelect: (String) -> Unit,
    onDurationSelect: (Long) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: (Int) -> Unit,
    onClose: () -> Unit,
    fontSizeScale: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface1)
            .border(1.dp, Gold.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(Gold, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "focus & alerts",
                    color = Gold,
                    fontSize = (11 * fontSizeScale).sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.SansSerif
                )
            }
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                tint = Silver.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(16.dp)
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClose() }
            )
        }

        // ── Phone Mode Selector ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val modeList = listOf(
                Triple("FOCUS", "focus", Icons.Outlined.SelfImprovement),
                Triple("NORMAL", "normal", Icons.Outlined.Vibration),
                Triple("RING", "ring", Icons.Outlined.NotificationsActive)
            )

            modeList.forEach { (modeVal, label, icon) ->
                val isSelected = phoneMode == modeVal
                val activeColor = when (modeVal) {
                    "FOCUS" -> Gold
                    "RING" -> Blue
                    else -> Pearl
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) activeColor.copy(alpha = 0.1f) else Color.Transparent)
                        .border(
                            width = 0.5.dp,
                            color = if (isSelected) activeColor else Dim.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            onModeSelect(modeVal)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (isSelected) activeColor else Silver,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            color = if (isSelected) activeColor else Silver,
                            fontSize = (10 * fontSizeScale).sp,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Light,
                            fontFamily = FontFamily.SansSerif
                        )
                    }
                }
            }
        }

        // ── Focus duration sub-menu ──
        if (phoneMode == "FOCUS") {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "duration:",
                color = Gold.copy(alpha = 0.7f),
                fontSize = (9 * fontSizeScale).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val durations = listOf(
                    Pair(15 * 60 * 1000L, "15m"),
                    Pair(30 * 60 * 1000L, "30m"),
                    Pair(60 * 60 * 1000L, "1h"),
                    Pair(2 * 60 * 60 * 1000L, "2h"),
                    Pair(8 * 60 * 60 * 1000L, "8h"),
                    Pair(0L, "until off")
                )

                durations.forEach { (durationMs, durLabel) ->
                    val isDurationActive = if (durationMs == 0L) {
                        focusEndTime == 0L
                    } else {
                        focusEndTime > 0L && (focusEndTime - System.currentTimeMillis()) <= durationMs && (focusEndTime - System.currentTimeMillis()) > (durationMs - 60000L)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isDurationActive) Gold.copy(alpha = 0.15f) else Surface2)
                            .border(
                                width = 0.5.dp,
                                color = if (isDurationActive) Gold else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                onDurationSelect(durationMs)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = durLabel,
                            color = if (isDurationActive) Gold else Silver,
                            fontSize = (9 * fontSizeScale).sp,
                            fontWeight = FontWeight.Light,
                            fontFamily = FontFamily.SansSerif
                        )
                    }
                }
            }

            if (focusEndTime > 0L) {
                val remainingMs = focusEndTime - System.currentTimeMillis()
                val remainingMin = (remainingMs / 60000L).coerceAtLeast(0)
                val timeLabel = if (remainingMin >= 60) {
                    val hr = remainingMin / 60
                    val mn = remainingMin % 60
                    "${hr}h ${mn}m"
                } else {
                    "${remainingMin}m"
                }
                Text(
                    text = "focus mode active for another $timeLabel",
                    color = Gold,
                    fontSize = (9 * fontSizeScale).sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = FontFamily.SansSerif,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                Text(
                    text = "focus mode active until manually disabled",
                    color = Gold,
                    fontSize = (9 * fontSizeScale).sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = FontFamily.SansSerif,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = Dim.copy(alpha = 0.15f), thickness = 0.5.dp)
        Spacer(modifier = Modifier.height(10.dp))

        // ── Batched Notifications List ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "batched alerts",
                color = Silver,
                fontSize = (10 * fontSizeScale).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                fontFamily = FontFamily.SansSerif
            )
            if (notifications.isNotEmpty()) {
                Text(
                    text = "clear all",
                    color = Red.copy(alpha = 0.8f),
                    fontSize = (10 * fontSizeScale).sp,
                    letterSpacing = 0.5.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClearAll() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        if (notifications.isEmpty()) {
            Text(
                text = "your mind is quiet  ·  no batched alerts",
                color = Dim,
                fontSize = (11 * fontSizeScale).sp,
                fontWeight = FontWeight.Light,
                fontFamily = FontFamily.SansSerif,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            notifications.take(5).forEach { notif ->
                NotificationRow(
                    notification = notif,
                    onDismiss    = { onDismiss(notif.id) },
                    fontSizeScale = fontSizeScale,
                    onClose = onClose
                )
                HorizontalDivider(color = Dim.copy(alpha = 0.1f), thickness = 0.5.dp)
            }
            if (notifications.size > 5) {
                Text(
                    text = "+ ${notifications.size - 5} more",
                    color = Silver.copy(alpha = 0.5f),
                    fontSize = (10 * fontSizeScale).sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: BatchedNotification,
    onDismiss: () -> Unit,
    fontSizeScale: Float,
    context: Context = LocalContext.current,
    onClose: () -> Unit = {}
) {
    val timeStr = remember(notification.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(notification.timestamp))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                try {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(notification.packageName)
                    if (launchIntent != null) {
                        launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                        context.startActivity(launchIntent)
                        onClose()
                    }
                } catch (_: Exception) {}
            }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = notification.appName,
                    color = Pearl.copy(alpha = 0.9f),
                    fontSize = (12 * fontSizeScale).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.SansSerif
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = timeStr,
                    color = Dim,
                    fontSize = (10 * fontSizeScale).sp,
                    fontFamily = FontFamily.SansSerif
                )
            }
            notification.title?.let {
                Text(
                    text      = it,
                    color     = Pearl.copy(alpha = 0.7f),
                    fontSize  = (12 * fontSizeScale).sp,
                    fontWeight = FontWeight.Light,
                    maxLines  = 1,
                    overflow  = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.SansSerif
                )
            }
            notification.text?.let {
                Text(
                    text      = it,
                    color     = Silver.copy(alpha = 0.6f),
                    fontSize  = (11 * fontSizeScale).sp,
                    maxLines  = 1,
                    overflow  = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.SansSerif
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Dismiss",
            tint = Dim,
            modifier = Modifier
                .size(14.dp)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onDismiss() }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Outlined Grid Item Composable
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun RowScope.OutlinedGridItem(
    icon: ImageVector,
    label: String,
    tintColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1.2f) // slightly wider than tall to be beautiful rectangles
            .weight(1f)
            .padding(3.dp)
            .border(BorderStroke(0.5.dp, Pearl.copy(alpha = 0.15f)), RoundedCornerShape(2.dp))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tintColor.copy(alpha = 0.85f),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label.uppercase(Locale.getDefault()),
                color = tintColor.copy(alpha = 0.65f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Light,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Wellbeing Stats Panel
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun WellbeingStatsPanel(context: Context, fontSizeScale: Float) {
    var entries by remember { mutableStateOf<List<AppUsageEntry>>(emptyList()) }
    var hasPerm by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        while (isActive) {
            hasPerm = isUsageStatsAccessGranted(context)
            if (hasPerm) entries = getTopUsage(context, 5)
            delay(60_000)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (!hasPerm) {
            Text(
                text = "enable usage stats in settings → focus → usage access",
                color = Dim,
                fontSize = (10 * fontSizeScale).sp,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 0.5.sp
            )
        } else if (entries.isEmpty()) {
            Text(
                text = "no activity yet today",
                color = Dim,
                fontSize = (10 * fontSizeScale).sp,
                fontFamily = FontFamily.SansSerif
            )
        } else {
            val maxMs = entries.maxOf { it.usedMs }.coerceAtLeast(1L)
            entries.forEach { e ->
                UsageBarRow(e.appName, e.usedMs, maxMs, fontSizeScale)
                Spacer(modifier = Modifier.height(8.dp))
            }
            // Total
            val totalMs = entries.sumOf { it.usedMs }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "total shown: ${formatDuration(totalMs)}",
                color = Dim.copy(alpha = 0.7f),
                fontSize = (9 * fontSizeScale).sp,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
private fun UsageBarRow(appName: String, usedMs: Long, maxMs: Long, fontSizeScale: Float) {
    val fraction = (usedMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
    val animFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(600, easing = EaseOutCubic),
        label = "bar"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text     = appName.lowercase(),
            color    = Pearl.copy(alpha = 0.7f),
            fontSize = (10 * fontSizeScale).sp,
            fontWeight = FontWeight.Light,
            fontFamily = FontFamily.SansSerif,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(88.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Canvas(modifier = Modifier.weight(1f).height(2.5.dp)) {
            drawRoundRect(
                color  = Pearl.copy(alpha = 0.08f),
                size   = Size(size.width, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f)
            )
            if (animFraction > 0f) {
                drawRoundRect(
                    brush  = Brush.horizontalGradient(
                        listOf(Color(0xFFBFA04C), Color(0xFFE8C97A))
                    ),
                    size   = Size(size.width * animFraction, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text      = formatDuration(usedMs),
            color     = Gold.copy(alpha = 0.7f),
            fontSize  = (9 * fontSizeScale).sp,
            fontWeight = FontWeight.Light,
            fontFamily = FontFamily.SansSerif,
            modifier  = Modifier.width(40.dp),
            textAlign = TextAlign.End
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Gallery choice card
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun GalleryChoice(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(110.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(0.5.dp, Pearl.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClick() }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = Pearl.copy(0.7f), modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text       = label,
            color      = Silver,
            fontSize   = 11.sp,
            fontWeight = FontWeight.Light,
            fontFamily = FontFamily.SansSerif,
            letterSpacing = 0.5.sp,
            textAlign  = TextAlign.Center,
            lineHeight = 15.sp
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Permission Check Helpers
// ─────────────────────────────────────────────────────────────────────────────
private fun isNotificationAccessGranted(context: Context): Boolean {
    val flat = AndroidSettings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
    return flat?.contains(context.packageName) == true
}

private fun isUsageStatsAccessGranted(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun isWriteSettingsGranted(context: Context): Boolean {
    return try {
        AndroidSettings.System.canWrite(context)
    } catch (_: Exception) {
        false
    }
}

private fun isOverlayGranted(context: Context): Boolean {
    return try {
        AndroidSettings.canDrawOverlays(context)
    } catch (_: Exception) {
        false
    }
}

private fun isNotificationPolicyAccessGranted(context: Context): Boolean {
    return try {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.isNotificationPolicyAccessGranted
    } catch (_: Exception) {
        true
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Utility helpers
// ─────────────────────────────────────────────────────────────────────────────
private fun safeLaunch(context: Context, intent: Intent) {
    try {
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "App not available", Toast.LENGTH_SHORT).show()
    }
}

private fun launchUtilityApp(context: Context, packages: List<String>, fallback: Intent) {
    val pm = context.packageManager
    for (pkg in packages) {
        try {
            pm.getLaunchIntentForPackage(pkg)?.let {
                it.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(it)
                return
            }
        } catch (_: Exception) {}
    }
    safeLaunch(context, fallback)
}

private fun getTopUsage(context: Context, max: Int): List<AppUsageEntry> {
    return try {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val skip = setOf(context.packageName, "com.android.systemui", "android", "com.android.launcher3")
        val pm = context.packageManager
        usm.queryAndAggregateUsageStats(cal.timeInMillis, System.currentTimeMillis())
            .values
            .filter { it.totalTimeInForeground > 0 && it.packageName !in skip }
            .sortedByDescending { it.totalTimeInForeground }
            .take(max)
            .mapNotNull { stat ->
                try {
                    val name = pm.getApplicationLabel(pm.getApplicationInfo(stat.packageName, 0)).toString()
                    AppUsageEntry(name, stat.totalTimeInForeground)
                } catch (_: PackageManager.NameNotFoundException) { null }
            }
    } catch (_: Exception) { emptyList() }
}

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    return when { h > 0 -> "${h}h ${m}m"; m > 0 -> "${m}m"; else -> "<1m" }
}

// ─────────────────────────────────────────────────────────────────────────────
// Synced Lyrics Model & Static Database
// ─────────────────────────────────────────────────────────────────────────────
data class LyricsLine(val timeMs: Long, val text: String)

private val lyricsX = listOf(
    LyricsLine(0L, "Nicky Jam y J Balvin..."),
    LyricsLine(4000L, "Te estaba buscando..."),
    LyricsLine(8000L, "Y en la calle me decían..."),
    LyricsLine(12000L, "Que ya tenías a alguien..."),
    LyricsLine(16000L, "Cómo te mueves en la pista, mi amor"),
    LyricsLine(20000L, "Y esa carita que me dice que sí"),
    LyricsLine(24000L, "Yo no me aguanto, te quiero sentir"),
    LyricsLine(28000L, "Baby, olvídate de él y vente con mi"),
    LyricsLine(32000L, "Y no te voy a negar..."),
    LyricsLine(36000L, "Que me gustas tanto, no te voy a negar..."),
    LyricsLine(40000L, "Y me paso pensándote, te hablo claro"),
    LyricsLine(44000L, "Yo no sé por qué te fuiste, ¿qué pasó?"),
    LyricsLine(48000L, "Aquí te sigo esperando, mi amor...")
)

private val lyricsOnTheGround = listOf(
    LyricsLine(0L, "My life's been hectic, I've been writing songs"),
    LyricsLine(5000L, "I worked my whole life, just to get high"),
    LyricsLine(10000L, "Now I'm realized everything I need"),
    LyricsLine(15000L, "Is on the ground, everything I need is on the ground"),
    LyricsLine(20000L, "I worked my whole life, just to get high, to be like, \"Look at me now\""),
    LyricsLine(25000L, "I'm on top of the world, but I'm looking down"),
    LyricsLine(30000L, "Everything I need is on the ground..."),
    LyricsLine(35000L, "Nah, but they don't hear me though"),
    LyricsLine(40000L, "Yeah, what goes up must come down"),
    LyricsLine(45000L, "But everything I need is on the ground...")
)

private fun getLyricsForSong(title: String, artist: String, durationMs: Long): List<LyricsLine> {
    val cleanTitle = title.lowercase(Locale.getDefault())
    return when {
        cleanTitle.contains("on the ground") -> lyricsOnTheGround
        cleanTitle.contains("nicky jam") || cleanTitle.contains(" x ") || cleanTitle == "x" -> lyricsX
        else -> fallbackLyrics(title, durationMs)
    }
}

private fun fallbackLyrics(title: String, durationMs: Long): List<LyricsLine> {
    if (title.isBlank()) return emptyList()
    val lines = mutableListOf<LyricsLine>()
    val step = (durationMs / 10).coerceAtLeast(5000L) // 10 sections
    for (i in 0..10) {
        val time = i * step
        val phrase = when (i) {
            0 -> "🎵 Listening to $title..."
            1 -> "✨ Feel the vibe and energy"
            2 -> "💫 Lost in the sound..."
            3 -> "🌟 The rhythm is taking over"
            4 -> "🎹 Pure melody flowing through"
            5 -> "🎸 Dynamic beats rising"
            6 -> "🎵 Keep moving with the tempo"
            7 -> "✨ Let the music speak"
            8 -> "💫 Beautiful orchestration..."
            9 -> "🌟 Closing harmony..."
            else -> "🎵 End of track"
        }
        lines.add(LyricsLine(time, phrase))
    }
    return lines
}

// ─────────────────────────────────────────────────────────────────────────────
// Full Screen Music Player Overlay
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun FullScreenPlayerOverlay(
    context: Context,
    mediaState: MediaState,
    activeController: MediaController?,
    is24Hour: Boolean,
    timeStr: String,
    dateStr: String,
    currentVolume: Int,
    maxVolume: Int,
    audioManager: AudioManager,
    isTorchOn: Boolean,
    cameraId: String,
    cameraManager: CameraManager,
    maxTorchStrength: Int,
    torchStrength: Int,
    fontSizeScale: Float,
    lyrics: List<LyricsLine>,
    onClose: () -> Unit,
    onTorchToggle: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(getBackgroundGradient(mediaState.albumArt))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClose() } // Tap background to close
    ) {
        // Main content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { /* consume */ }
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Section: Clock
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text(
                    text = timeStr,
                    color = Pearl,
                    fontSize = (76 * fontSizeScale).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    fontFamily = FontFamily.SansSerif
                )
            }

            // 2. Middle Section: Album Art
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center
            ) {
                val art = mediaState.albumArt

                // ── Spotify-style animated swipe ───────────────────────────
                val swipeOffsetX = remember { Animatable(0f) }
                val swipeCoroutine = rememberCoroutineScope()
                val swipeThreshold = 80f
                val screenWidth = 1200f  // generous off-screen target in px

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .aspectRatio(1.0f)
                        .graphicsLayer {
                            translationX = swipeOffsetX.value
                            val drag = kotlin.math.abs(swipeOffsetX.value)
                            val progress = (drag / 500f).coerceIn(0f, 1f)
                            scaleX = 1f - progress * 0.07f
                            scaleY = scaleX
                            alpha = 1f - progress * 0.4f
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(Surface1)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    swipeCoroutine.launch {
                                        swipeOffsetX.snapTo(swipeOffsetX.value + dragAmount.x)
                                    }
                                },
                                onDragEnd = {
                                    val offset = swipeOffsetX.value
                                    swipeCoroutine.launch {
                                        when {
                                            offset < -swipeThreshold -> {
                                                // Fly out left, skip, fly in from right
                                                swipeOffsetX.animateTo(
                                                    -screenWidth,
                                                    animationSpec = tween(durationMillis = 220)
                                                )
                                                try { activeController?.transportControls?.skipToNext() } catch (_: Exception) {}
                                                swipeOffsetX.snapTo(screenWidth)
                                                swipeOffsetX.animateTo(
                                                    0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                            offset > swipeThreshold -> {
                                                // Fly out right, skip back, fly in from left
                                                swipeOffsetX.animateTo(
                                                    screenWidth,
                                                    animationSpec = tween(durationMillis = 220)
                                                )
                                                try { activeController?.transportControls?.skipToPrevious() } catch (_: Exception) {}
                                                swipeOffsetX.snapTo(-screenWidth)
                                                swipeOffsetX.animateTo(
                                                    0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                            else -> {
                                                // Snap back with bouncy spring
                                                swipeOffsetX.animateTo(
                                                    0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    swipeCoroutine.launch {
                                        swipeOffsetX.animateTo(0f, animationSpec = spring())
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (art != null) {
                        Image(
                            bitmap = art.asImageBitmap(),
                            contentDescription = "Album Art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = "Music",
                            tint = Silver.copy(alpha = 0.3f),
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
            }

            // 3. Bottom Section: Controls & Shortcuts
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                // Title and Artist Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Surface1),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.5.dp, Pearl.copy(alpha = 0.06f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = mediaState.title.ifBlank { "Quiet melody" },
                            color = Pearl,
                            fontSize = (14 * fontSizeScale).sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = FontFamily.SansSerif
                        )
                        Text(
                            text = mediaState.artist.ifBlank { "No artist playing" },
                            color = Silver,
                            fontSize = (12 * fontSizeScale).sp,
                            fontWeight = FontWeight.Light,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = FontFamily.SansSerif
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Progress slider
                        var isDraggingSeekBar by remember { mutableStateOf(false) }
                        var dragSeekBarValue by remember { mutableStateOf(0f) }

                        val activeSeekBarValue = if (isDraggingSeekBar) dragSeekBarValue else mediaState.positionMs.toFloat()

                        SleekSlider(
                            value = activeSeekBarValue.coerceIn(0f, mediaState.durationMs.coerceAtLeast(1L).toFloat()),
                            onValueChange = {
                                isDraggingSeekBar = true
                                dragSeekBarValue = it
                            },
                            onValueChangeFinished = {
                                try {
                                    activeController?.transportControls?.seekTo(dragSeekBarValue.toLong())
                                } catch (_: Exception) {}
                                isDraggingSeekBar = false
                            },
                            valueRange = 0f..mediaState.durationMs.coerceAtLeast(1L).toFloat(),
                            activeColor = Pearl,
                            inactiveColor = Pearl.copy(alpha = 0.15f),
                            thumbColor = Pearl,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val currentMs = activeSeekBarValue.toLong()
                            val secP = (currentMs / 1000) % 60
                            val minP = (currentMs / (1000 * 60)) % 60
                            val secD = (mediaState.durationMs / 1000) % 60
                            val minD = (mediaState.durationMs / (1000 * 60)) % 60
                            Text(String.format(Locale.getDefault(), "%d:%02d", minP, secP), color = Dim, fontSize = (10 * fontSizeScale).sp)
                            Text(String.format(Locale.getDefault(), "%d:%02d", minD, secD), color = Dim, fontSize = (10 * fontSizeScale).sp)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Playback Buttons & Headphones icon
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {}) {
                                Icon(Icons.Outlined.Headphones, contentDescription = "Device", tint = Silver.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { activeController?.transportControls?.skipToPrevious() },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous", tint = Pearl, modifier = Modifier.size(24.dp))
                                }
                                IconButton(
                                    onClick = {
                                        try {
                                            if (mediaState.isPlaying) {
                                                activeController?.transportControls?.pause()
                                            } else {
                                                activeController?.transportControls?.play()
                                            }
                                        } catch (_: Exception) {}
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (mediaState.isPlaying) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                                        contentDescription = "Play/Pause",
                                        tint = Pearl,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { activeController?.transportControls?.skipToNext() },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Outlined.SkipNext, contentDescription = "Next", tint = Pearl, modifier = Modifier.size(24.dp))
                                }
                            }

                            IconButton(onClick = onClose) {
                                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Silver, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Bottom bar shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Flashlight
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Surface1, CircleShape)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { onTorchToggle() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isTorchOn) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                            contentDescription = "Torch",
                            tint = if (isTorchOn) Gold else Pearl,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Notification count badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface1)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(Pearl, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Music Playing",
                            color = Silver,
                            fontSize = (10 * fontSizeScale).sp,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 0.5.sp
                        )
                    }

                    // Camera shortcut
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Surface1, CircleShape)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                try {
                                    val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = "Camera",
                            tint = Pearl,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Online LRCLIB Lyrics & Art Gradient Helpers
// ─────────────────────────────────────────────────────────────────────────────

fun parseLrc(lrcText: String): List<LyricsLine> {
    val lines = mutableListOf<LyricsLine>()
    val pattern = Regex("\\[(\\d+):(\\d+)(?:\\.(\\d+))?\\](.*)")
    lrcText.split("\n").forEach { rawLine ->
        val line = rawLine.trim()
        val match = pattern.find(line)
        if (match != null) {
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val msStr = if (match.groupValues.size > 3) match.groupValues[3] else ""
            val ms = if (msStr.isNotEmpty()) {
                when (msStr.length) {
                    1 -> (msStr.toLongOrNull() ?: 0L) * 100
                    2 -> (msStr.toLongOrNull() ?: 0L) * 10
                    else -> msStr.take(3).toLongOrNull() ?: 0L
                }
            } else {
                0L
            }
            val timeMs = (min * 60 + sec) * 1000 + ms
            val text = match.groupValues[4].trim()
            if (text.isNotBlank() || lines.isNotEmpty()) {
                lines.add(LyricsLine(timeMs, text))
            }
        }
    }
    return lines.sortedBy { it.timeMs }
}

fun createSimulatedLyrics(plainText: String, durationMs: Long): List<LyricsLine> {
    val rawLines = plainText.split("\n").map { it.trim() }.filter { it.isNotBlank() }
    if (rawLines.isEmpty()) return emptyList()
    val dur = if (durationMs > 0) durationMs else (rawLines.size * 4000L)
    val step = dur / rawLines.size
    return rawLines.mapIndexed { index, text ->
        LyricsLine(index * step, text)
    }
}

fun getDominantColor(bitmap: Bitmap?): Color {
    if (bitmap == null) return Color(0xFF0E0E0F) // BgDeep
    val w = bitmap.width
    val h = bitmap.height
    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var count = 0
    val stepX = (w / 12).coerceAtLeast(1)
    val stepY = (h / 12).coerceAtLeast(1)
    for (x in 0 until w step stepX) {
        for (y in 0 until h step stepY) {
            val pixel = bitmap.getPixel(x, y)
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            sumR += r
            sumG += g
            sumB += b
            count++
        }
    }
    if (count == 0) return Color(0xFF0E0E0F)
    val avgR = (sumR / count).toInt()
    val avgG = (sumG / count).toInt()
    val avgB = (sumB / count).toInt()
    return Color(avgR, avgG, avgB)
}

fun getBackgroundGradient(bitmap: Bitmap?): Brush {
    if (bitmap == null) return Brush.verticalGradient(listOf(Color(0xFF080809), Color(0xFF080809)))
    val dom = getDominantColor(bitmap)
    val topColor = Color(
        red = (dom.red * 0.55f + 0.05f).coerceIn(0f, 1f),
        green = (dom.green * 0.55f + 0.05f).coerceIn(0f, 1f),
        blue = (dom.blue * 0.55f + 0.05f).coerceIn(0f, 1f)
    )
    val midColor = Color(
        red = (dom.red * 0.25f + 0.02f).coerceIn(0f, 1f),
        green = (dom.green * 0.25f + 0.02f).coerceIn(0f, 1f),
        blue = (dom.blue * 0.25f + 0.02f).coerceIn(0f, 1f)
    )
    return Brush.verticalGradient(
        colors = listOf(topColor, midColor, Color(0xFF070708))
    )
}

@Composable
fun SleekSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color = Pearl,
    inactiveColor: Color = Pearl.copy(alpha = 0.15f),
    thumbColor: Color = Pearl
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val width = constraints.maxWidth.toFloat()
        val range = valueRange.endInclusive - valueRange.start
        val progress = if (range > 0f) (value - valueRange.start) / range else 0f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(width, range) {
                    detectTapGestures(
                        onTap = { offset ->
                            val pct = (offset.x / width).coerceIn(0f, 1f)
                            val newValue = valueRange.start + pct * range
                            onValueChange(newValue)
                            onValueChangeFinished?.invoke()
                        }
                    )
                }
                .pointerInput(width, range) {
                    detectDragGestures(
                        onDragStart = { },
                        onDragEnd = { onValueChangeFinished?.invoke() },
                        onDragCancel = { onValueChangeFinished?.invoke() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val pct = (change.position.x / width).coerceIn(0f, 1f)
                            val newValue = valueRange.start + pct * range
                            onValueChange(newValue)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            ) {
                val trackWidth = size.width
                val trackHeight = size.height
                val radius = trackHeight / 2f

                // Draw inactive track
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(0f, 0f),
                    size = Size(trackWidth, trackHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
                )

                // Draw active track
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, 0f),
                    size = Size(trackWidth * progress, trackHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
                )

                // Draw thumb
                val thumbX = trackWidth * progress
                drawCircle(
                    color = thumbColor,
                    radius = 4.dp.toPx(),
                    center = Offset(thumbX, trackHeight / 2f)
                )
            }
        }
    }
}
