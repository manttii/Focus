package com.example.focus.ui.aod

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.focus.data.FocusDataStore
import com.example.focus.service.FocusNotificationListener
import com.example.focus.theme.FocusTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AodMediaState(
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val albumArt: Bitmap? = null
)

class AodActivity : ComponentActivity() {

    private lateinit var dataStore: FocusDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        dataStore = FocusDataStore(applicationContext)

        // Configure window for lockscreen and dim behavior
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Read current system brightness and apply it to AOD (with 1% safe minimum)
        val sysBrightness = try {
            android.provider.Settings.System.getInt(contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, 25)
        } catch (e: Exception) {
            25
        }
        val lp = window.attributes
        lp.screenBrightness = (sysBrightness.toFloat() / 255f).coerceIn(0.01f, 1.0f)
        window.attributes = lp

        setContent {
            FocusTheme {
                AodScreen(
                    dataStore = dataStore,
                    onExit = { finish() }
                )
            }
        }
    }
}

@Composable
fun AodScreen(dataStore: FocusDataStore, onExit: () -> Unit) {
    val context = LocalContext.current
    var timeStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf("") }
    var currentMinute by remember { mutableStateOf(0) }

    // Active notification packages collected from Listener Flow
    val activePkgs by FocusNotificationListener.activeNotificationPackages.collectAsState()

    // Media states
    val mediaSessionManager = remember { context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager }
    val componentName = remember { ComponentName(context, FocusNotificationListener::class.java) }
    var activeController by remember { mutableStateOf<MediaController?>(null) }
    var mediaState by remember { mutableStateOf(AodMediaState()) }
    var hasNotificationAccess by remember { mutableStateOf(false) }

    val is24Hour by dataStore.is24HourFlow.collectAsState(initial = false)

    // Clock update ticker & Burn-in pixel shifting
    LaunchedEffect(is24Hour) {
        while (isActive) {
            val now = Date()
            val cal = Calendar.getInstance().apply { time = now }
            timeStr = if (is24Hour) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
            } else {
                SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
            }
            dateStr = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now)
            currentMinute = cal.get(Calendar.MINUTE)
            delay(1000)
        }
    }

    // Media Controller Loop
    LaunchedEffect(Unit) {
        var registeredController: MediaController? = null
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                state?.let {
                    mediaState = mediaState.copy(
                        isPlaying = it.state == PlaybackState.STATE_PLAYING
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
                        albumArt = art
                    )
                }
            }
        }

        while (isActive) {
            val flat = android.provider.Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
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
                        mediaState = AodMediaState(
                            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
                            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
                            isPlaying = pb?.state == PlaybackState.STATE_PLAYING,
                            albumArt = art
                        )
                    } else {
                        mediaState = AodMediaState()
                    }
                } else if (newController != null) {
                    val pb = newController.playbackState
                    if (pb != null) {
                        mediaState = mediaState.copy(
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
                mediaState = AodMediaState()
            }
            delay(1000)
        }
        registeredController?.unregisterCallback(callback)
    }

    // Offset shifts slightly based on the minute to protect OLED screens
    val pixelShiftOffset = remember(currentMinute) {
        val x = (currentMinute % 5) * 4 - 8  // Range: -8dp to 8dp
        val y = ((currentMinute / 5) % 5) * 4 - 8
        IntOffset(x.dp.value.toInt(), y.dp.value.toInt())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black) // True black for OLED
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                onExit()
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .offset { pixelShiftOffset }
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    // Clicking content itself doesn't exit AOD (consumes event)
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live clock using signature thin typography
            Text(
                text = timeStr,
                color = Color(0xFFE6E2DD).copy(alpha = 0.85f),
                fontSize = 72.sp,
                fontWeight = FontWeight.ExtraLight,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Date
            Text(
                text = dateStr,
                color = Color(0xFF8C8A88).copy(alpha = 0.8f),
                fontSize = 18.sp,
                fontWeight = FontWeight.Light,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )

            // Dynamic Minimalist Music Player (Only shown if active track info is present)
            if (mediaState.title.isNotBlank()) {
                Spacer(modifier = Modifier.height(28.dp))
                Column(
                    modifier = Modifier
                        .width(280.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.03f))
                        .border(0.5.dp, Color(0xFFE6E2DD).copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val art = mediaState.albumArt
                        if (art != null) {
                            Image(
                                bitmap = art.asImageBitmap(),
                                contentDescription = "Album Art",
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    tint = Color(0xFFE6E2DD).copy(alpha = 0.4f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mediaState.title,
                                color = Color(0xFFE6E2DD).copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontFamily = FontFamily.SansSerif
                            )
                            Text(
                                text = mediaState.artist,
                                color = Color(0xFF8C8A88).copy(alpha = 0.7f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Light,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontFamily = FontFamily.SansSerif
                            )
                        }

                        // Playback transport buttons directly on AOD
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    try {
                                        activeController?.transportControls?.skipToPrevious()
                                    } catch (_: Exception) {}
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous", tint = Color(0xFFE6E2DD).copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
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
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (mediaState.isPlaying) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                                    contentDescription = "Play/Pause",
                                    tint = Color(0xFFE6E2DD).copy(alpha = 0.8f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    try {
                                        activeController?.transportControls?.skipToNext()
                                    } catch (_: Exception) {}
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Outlined.SkipNext, contentDescription = "Next", tint = Color(0xFFE6E2DD).copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (activePkgs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(32.dp))

                // Row of active notifications
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    activePkgs.take(5).forEach { pkg ->
                        NotificationIndicatorIcon(pkg = pkg)
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    if (activePkgs.size > 5) {
                        Text(
                            text = "+${activePkgs.size - 5}",
                            color = Color(0xFFE6E2DD).copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Light
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationIndicatorIcon(pkg: String) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .background(Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(Color(0xFFE6E2DD).copy(alpha = 0.7f), shape = CircleShape)
        )
    }
}
