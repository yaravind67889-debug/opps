package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NeoBrutalistColorScheme = lightColorScheme(
    primary = NeoOrange,
    onPrimary = Color.White,
    primaryContainer = NeoYellow,
    onPrimaryContainer = NeoInk,
    secondary = NeoInk,
    onSecondary = Color.White,
    secondaryContainer = NeoSurfaceCream,
    onSecondaryContainer = NeoInk,
    tertiary = NeoCyan,
    onTertiary = NeoInk,
    background = NeoCanvas,
    onBackground = NeoInk,
    surface = NeoSurfaceWhite,
    onSurface = NeoInk,
    surfaceVariant = NeoSurfaceCream,
    onSurfaceVariant = NeoInk,
    outline = NeoBorder,
    error = NeoRed,
    onError = Color.White
)

@Composable
fun RedeemHubTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NeoBrutalistColorScheme,
        typography = Typography,
        content = content
    )
}
