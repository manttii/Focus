package com.example.focus.theme

import androidx.compose.ui.graphics.Color

// ── Focus Brand Palette ─────────────────────────────────────────────────────

// Backgrounds
val CharcoalBlack   = Color(0xFF0E0E0F)   // Deepest background
val SurfaceDark     = Color(0xFF161618)   // Cards / elevated surfaces
val SurfaceVariant  = Color(0xFF1E1E22)   // Subtle elevation

// Primary text
val PearlWhite      = Color(0xFFECE9E4)   // Primary labels
val SilverMist      = Color(0xFF9E9B97)   // Secondary / muted labels
val DimGray         = Color(0xFF55534F)   // Disabled / ghost text

// Accent — GOLD (digital-wellbeing, active states, highlights)
val GoldLight       = Color(0xFFE8C97A)   // Primary gold accent
val GoldMid         = Color(0xFFBFA04C)   // Mid-tone gold for bars
val GoldDim         = Color(0xFF6B5A2A)   // Muted gold (used on dark cards)

// Accent — BLUE (notifications, info, links)
val CobaltBlue      = Color(0xFF4A80D9)   // Primary blue accent
val CobaltMid       = Color(0xFF2A5BA8)   // Mid-tone blue
val CobaltDim       = Color(0xFF1A2E54)   // Dark blue tint (badge bg)

// Semantic
val BlockRed        = Color(0xFFC94A4A)   // Emergency / block
val ScheduleGreen   = Color(0xFF4C9B6F)   // Schedule active
val LimitAmber      = Color(0xFFD4854A)   // Time limit warning

// Legacy aliases (for existing screens that reference old names)
val Purple80 = PearlWhite
val PurpleGrey80 = SilverMist
val Pink80 = GoldLight
val Purple40 = CobaltBlue
val PurpleGrey40 = GoldMid
val Pink40 = BlockRed
