package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Neo-Brutalist Core Palette: Crisp Canvas, Stark Ink, Vibrant Pops
val NeoCanvas = Color(0xFFFBF8F3)          // Warm cream paper canvas
val NeoInk = Color(0xFF121212)             // Stark jet black for outlines & hard drop shadows
val NeoBorder = Color(0xFF18181B)          // Crisp 2.5dp border black
val NeoShadow = Color(0xFF121212)          // Hard unblurred drop shadow

// Neo-Brutalist Signature Accent Colors
val NeoOrange = Color(0xFFFF5701)          // Electric Neo-Orange (Primary action)
val NeoYellow = Color(0xFFFFE600)          // Cyber Yellow (Secondary sticker / active tabs)
val NeoGreen = Color(0xFF10B981)           // Punchy Mint Emerald (Success / In Stock / Verified)
val NeoGreenLight = Color(0xFFD1FAE5)      // Mint pastel surface
val NeoCyan = Color(0xFF06B6D4)            // Electric Cyan
val NeoCyanLight = Color(0xFFE0F2FE)       // Cyan pastel surface
val NeoPurple = Color(0xFF8B5CF6)          // Electric Lavender
val NeoPurpleLight = Color(0xFFEDE9FE)     // Lavender pastel surface
val NeoPink = Color(0xFFEC4899)            // Vibrant Pink
val NeoRed = Color(0xFFEF4444)             // Punch Red (Alert / Expired / Warning)
val NeoRedLight = Color(0xFFFEE2E2)        // Soft red alert surface
val NeoAmber = Color(0xFFF59E0B)           // Sunny Amber
val NeoAmberLight = Color(0xFFFEF3C7)      // Soft amber surface

// Surfaces
val NeoSurfaceWhite = Color(0xFFFFFFFF)    // Crisp white card surface
val NeoSurfaceCream = Color(0xFFF4F0EA)    // Recessed inset surface
val NeoSurfaceMuted = Color(0xFFE7E2D9)    // Secondary inset background

// Backward-compatible tokens mapped to Neo-Brutalist design language
val NeuBackground = NeoCanvas
val NeuSurface = NeoSurfaceWhite
val NeuSurfaceLight = NeoSurfaceWhite
val NeuSurfaceDark = NeoSurfaceCream
val NeuInset = NeoSurfaceCream
val NeuBorderLight = NeoBorder
val NeuSurfaceVariant = NeoSurfaceCream

// Shadows (Solid Black for hard drop shadows)
val NeuShadowDark = NeoShadow
val NeuShadowDarkFaint = NeoShadow
val NeuShadowLight = Color.Transparent

// Primary Action Accents
val NeuBluePrimary = NeoOrange
val NeuBlueDark = Color(0xFFCC4400)
val NeuBlueLight = Color(0xFFFF8533)
val NeuBlueGradientStart = NeoOrange
val NeuBlueGradientEnd = Color(0xFFFF7A00)

// Secondary & Auxiliary Accents
val NeuCyanColor = NeoCyan
val NeuEmerald = NeoGreen
val NeuAmber = NeoAmber
val NeuCoralRed = NeoRed
val NeuDarkFab = NeoInk

// Text tokens (Stark contrast on paper)
val NeoTextPrimary = NeoInk
val NeoTextSecondary = Color(0xFF4B5563)
val NeoTextMuted = Color(0xFF6B7280)
val NeuTextPrimary = NeoTextPrimary
val NeuTextSecondary = NeoTextSecondary
val NeuTextMuted = NeoTextMuted
val NeuTextBlue = NeoOrange

// Backward-compatible aliases for legacy themes
val PrimaryMagenta = NeoOrange
val PrimaryMagentaDark = Color(0xFFCC4400)
val PrimaryMagentaLight = Color(0xFFFF8533)
val DarkNavyBackground = NeoCanvas
val DarkNavySurface = NeoSurfaceWhite
val DarkNavySurfaceVariant = NeoSurfaceCream
val DarkNavyCard = NeoSurfaceWhite
val DarkNavyBorder = NeoBorder
val TextPrimaryDark = NeoInk
val TextSecondaryDark = Color(0xFF4B5563)
val EmeraldGreen = NeoGreen
val AmberGold = NeoAmber
val DangerRed = NeoRed
val NeonCyan = NeoCyan
val ElectricPurple = NeoPurple
