package com.example.focus.ui.drawer

import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.example.focus.Settings
import com.example.focus.data.FocusDataStore
import com.example.focus.getAppIconBitmap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar


data class AppEntry(
    val defaultLabel: String,
    val packageName: String,
    val componentName: ComponentName,
    val user: UserHandle
)

private fun getMostUsedApps(installedApps: List<AppEntry>, context: Context, limit: Int = 10): List<AppEntry> {
    try {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val stats = usm.queryAndAggregateUsageStats(cal.timeInMillis, System.currentTimeMillis())
        if (stats.isNotEmpty()) {
            val sortedPackages = stats.values
                .filter { it.totalTimeInForeground > 0 }
                .sortedByDescending { it.totalTimeInForeground }
                .map { it.packageName }
            
            val result = mutableListOf<AppEntry>()
            for (pkg in sortedPackages) {
                val matched = installedApps.find { it.packageName == pkg }
                if (matched != null && matched.packageName != context.packageName) {
                    result.add(matched)
                    if (result.size >= limit) break
                }
            }
            if (result.isNotEmpty()) return result
        }
    } catch (_: Exception) {}
    
    // Fallback to first 10 installed apps if usage stats are unavailable
    return installedApps.take(limit)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppGridItem(
    app: AppEntry,
    displayName: String,
    isBlocked: Boolean,
    fontSizeScale: Float,
    primaryColor: Color,
    secondaryColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val bitmap = getAppIconBitmap(context, app.packageName)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .padding(vertical = 8.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1E1E22))
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = displayName,
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Apps,
                    contentDescription = null,
                    tint = secondaryColor.copy(alpha = 0.5f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isBlocked) "• $displayName" else displayName,
            color = if (isBlocked) secondaryColor else primaryColor,
            fontSize = (10 * fontSizeScale).sp,
            fontWeight = FontWeight.Light,
            fontFamily = FontFamily.SansSerif,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerScreen(
    onItemClick: (NavKey) -> Unit,
    onBack: () -> Unit,
    dataStore: FocusDataStore
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val themeName by dataStore.themeNameFlow.collectAsState(initial = "Charcoal")
    val fontSizeScale by dataStore.fontSizeScaleFlow.collectAsState(initial = 1.0f)

    // DataStore states
    val customNames by dataStore.customAppNamesFlow.collectAsState(initial = emptyMap())
    val hiddenApps by dataStore.hiddenAppsFlow.collectAsState(initial = emptySet())
    val blockedApps by dataStore.blockedAppsFlow.collectAsState(initial = emptySet())

    var searchQuery by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }

    // Dialog state
    var selectedAppForMenu by remember { mutableStateOf<AppEntry?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInputVal by remember { mutableStateOf("") }

    val themeBackground = when (themeName) {
        "Platinum" -> Color(0xFF1C1D1F)
        "Beige" -> Color(0xFF1A1816)
        else -> Color(0xFF121212)
    }

    val primaryColor = Color(0xFFE6E2DD)
    val secondaryColor = Color(0xFF8C8A88)

    // Load installed apps
    LaunchedEffect(Unit) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val apps = mutableListOf<AppEntry>()
        for (profile in launcherApps.profiles) {
            val activityList = launcherApps.getActivityList(null, profile)
            for (activity in activityList) {
                apps.add(
                    AppEntry(
                        defaultLabel = activity.label.toString(),
                        packageName = activity.componentName.packageName,
                        componentName = activity.componentName,
                        user = activity.user
                    )
                )
            }
        }
        installedApps = apps
    }

    // Most Used Apps
    val mostUsed = remember(installedApps) {
        getMostUsedApps(installedApps, context, 10)
    }

    // Filter and sort apps
    val displayedApps = remember(installedApps, searchQuery, customNames, hiddenApps) {
        installedApps
            .filter { app ->
                val isHidden = hiddenApps.contains(app.packageName)
                val displayName = customNames[app.packageName] ?: app.defaultLabel
                val matchesSearch = displayName.contains(searchQuery, ignoreCase = true) ||
                        app.packageName.contains(searchQuery, ignoreCase = true)
                matchesSearch && (!isHidden || searchQuery.isNotBlank())
            }
            .sortedBy { app ->
                customNames[app.packageName] ?: app.defaultLabel
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeBackground)
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "search apps...",
                        color = secondaryColor.copy(alpha = 0.5f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Light
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = primaryColor,
                    unfocusedTextColor = primaryColor,
                    focusedBorderColor = primaryColor.copy(alpha = 0.4f),
                    unfocusedBorderColor = primaryColor.copy(alpha = 0.15f),
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            )

            // App Grid (5 items per row)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (searchQuery.isBlank()) {
                    // Most Used Apps (Top 2 Rows)
                    if (mostUsed.isNotEmpty()) {
                        item {
                            Text(
                                text = "MOST USED",
                                color = secondaryColor.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 2.sp,
                                fontFamily = FontFamily.SansSerif,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
                            )
                        }
                        val mostUsedChunks = mostUsed.chunked(5)
                        items(mostUsedChunks.size) { rowIndex ->
                            val rowApps = mostUsedChunks[rowIndex]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                for (app in rowApps) {
                                    val customName = customNames[app.packageName]
                                    val displayName = customName ?: app.defaultLabel
                                    val isBlocked = blockedApps.contains(app.packageName)
                                    AppGridItem(
                                        app = app,
                                        displayName = displayName,
                                        isBlocked = isBlocked,
                                        fontSizeScale = fontSizeScale,
                                        primaryColor = primaryColor,
                                        secondaryColor = secondaryColor,
                                        onClick = {
                                            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
                                            try {
                                                launcherApps.startMainActivity(app.componentName, app.user, null, null)
                                            } catch (_: Exception) {}
                                        },
                                        onLongClick = {
                                            selectedAppForMenu = app
                                        }
                                    )
                                }
                                // Pad empty items to align correctly if the row is not full
                                repeat(5 - rowApps.size) {
                                    Spacer(modifier = Modifier.width(68.dp))
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }

                    // All Apps Header
                    item {
                        Text(
                            text = "ALL APPS",
                            color = secondaryColor.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 2.sp,
                            fontFamily = FontFamily.SansSerif,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
                        )
                    }
                }

                // Grid of All (or Matching Search) Apps
                val appChunks = displayedApps.chunked(5)
                items(appChunks.size) { rowIndex ->
                    val rowApps = appChunks[rowIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (app in rowApps) {
                            val customName = customNames[app.packageName]
                            val displayName = customName ?: app.defaultLabel
                            val isBlocked = blockedApps.contains(app.packageName)
                            AppGridItem(
                                app = app,
                                displayName = displayName,
                                isBlocked = isBlocked,
                                fontSizeScale = fontSizeScale,
                                primaryColor = primaryColor,
                                secondaryColor = secondaryColor,
                                onClick = {
                                    val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
                                    try {
                                        launcherApps.startMainActivity(app.componentName, app.user, null, null)
                                    } catch (_: Exception) {}
                                },
                                onLongClick = {
                                    selectedAppForMenu = app
                                }
                            )
                        }
                        // Pad empty items to align correctly if the row is not full
                        repeat(5 - rowApps.size) {
                            Spacer(modifier = Modifier.width(68.dp))
                        }
                    }
                }
            }

            // Bottom Navigation back to home / Settings Shortcut
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "<- back",
                    color = secondaryColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier
                        .clickable { onBack() }
                        .padding(8.dp)
                )

                Text(
                    text = "settings ->",
                    color = secondaryColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier
                        .clickable { onItemClick(Settings) }
                        .padding(8.dp)
                )
            }
        }

        // Long-Press App Menu Dialog
        selectedAppForMenu?.let { app ->
            val isHidden = hiddenApps.contains(app.packageName)
            val isBlocked = blockedApps.contains(app.packageName)
            val customName = customNames[app.packageName] ?: ""

            AlertDialog(
                onDismissRequest = { selectedAppForMenu = null },
                containerColor = Color(0xFF1E1E1E),
                titleContentColor = primaryColor,
                textContentColor = secondaryColor,
                title = {
                    Text(
                        text = customNames[app.packageName] ?: app.defaultLabel,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "Package: ${app.packageName}",
                            fontSize = 11.sp,
                            color = secondaryColor.copy(alpha = 0.7f),
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        TextButton(
                            onClick = {
                                renameInputVal = customName
                                showRenameDialog = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(contentColor = primaryColor)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Text("Rename app", fontWeight = FontWeight.Light)
                            }
                        }

                        TextButton(
                            onClick = {
                                coroutineScope.launch {
                                    dataStore.setAppHidden(app.packageName, !isHidden)
                                    selectedAppForMenu = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(contentColor = primaryColor)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Text(if (isHidden) "Unhide app" else "Hide app", fontWeight = FontWeight.Light)
                            }
                        }

                        TextButton(
                            onClick = {
                                coroutineScope.launch {
                                    dataStore.setAppBlocked(app.packageName, !isBlocked)
                                    selectedAppForMenu = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(contentColor = primaryColor)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Text(if (isBlocked) "Unblock app" else "Block app", fontWeight = FontWeight.Light)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { selectedAppForMenu = null }) {
                        Text("CLOSE", color = primaryColor)
                    }
                }
            )
        }

        // Rename Input Dialog
        if (showRenameDialog && selectedAppForMenu != null) {
            val app = selectedAppForMenu!!
            AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                containerColor = Color(0xFF1E1E1E),
                titleContentColor = primaryColor,
                title = { Text("Rename app", fontSize = 16.sp, fontWeight = FontWeight.Normal) },
                text = {
                    OutlinedTextField(
                        value = renameInputVal,
                        onValueChange = { renameInputVal = it },
                        placeholder = { Text("Enter custom app name", color = secondaryColor) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = primaryColor,
                            focusedBorderColor = primaryColor
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            coroutineScope.launch {
                                dataStore.setCustomAppName(app.packageName, renameInputVal)
                                showRenameDialog = false
                                selectedAppForMenu = null
                            }
                        }
                    ) {
                        Text("SAVE", color = primaryColor)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameDialog = false }) {
                        Text("CANCEL", color = secondaryColor)
                    }
                }
            )
        }
    }
}
