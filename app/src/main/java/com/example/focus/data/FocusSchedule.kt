package com.example.focus.data

import kotlinx.serialization.Serializable

@Serializable
data class FocusSchedule(
    val id: String,
    val name: String,
    val startTime: String, // format "HH:mm" (e.g., "09:00")
    val endTime: String,   // format "HH:mm" (e.g., "17:00")
    val daysOfWeek: List<Int>, // 1 = Sunday, 2 = Monday, ..., 7 = Saturday (matching Calendar.DAY_OF_WEEK)
    val blockedApps: Set<String>,
    val isActive: Boolean = true
)
