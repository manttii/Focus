package com.example.focus

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object Main : NavKey
@Serializable data object AppDrawer : NavKey
@Serializable data object Settings : NavKey
@Serializable data object AppBlockerSettings : NavKey
@Serializable data object FocusScheduleSettings : NavKey
@Serializable data object TimeLimitSettings : NavKey
@Serializable data object GrayscaleSettings : NavKey
@Serializable data object BatchedNotificationSettings : NavKey
@Serializable data object AppearanceSettings : NavKey
@Serializable data object HelpSettings : NavKey
