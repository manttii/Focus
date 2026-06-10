package com.example.focus.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val FocusDarkColorScheme = darkColorScheme(
    primary          = GoldLight,
    onPrimary        = CharcoalBlack,
    primaryContainer = GoldDim,
    secondary        = CobaltBlue,
    onSecondary      = CharcoalBlack,
    secondaryContainer = CobaltDim,
    tertiary         = LimitAmber,
    background       = CharcoalBlack,
    onBackground     = PearlWhite,
    surface          = SurfaceDark,
    onSurface        = PearlWhite,
    surfaceVariant   = SurfaceVariant,
    onSurfaceVariant = SilverMist,
    error            = BlockRed,
    outline          = DimGray,
)

@Composable
fun FocusTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = FocusDarkColorScheme,
        typography  = Typography,
        content     = content
    )
}
