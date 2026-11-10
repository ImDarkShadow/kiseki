package com.kiseki.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.kiseki.app.domain.model.MoodLevel

// ==========================================
// Dark Palette (Obsidian & Serene Sapphire)
// ==========================================
val DarkBackground = Color(0xFF101214)
val DarkSurface = Color(0xFF101214)
val DarkSurfaceDim = Color(0xFF0C0E0F)
val DarkSurfaceBright = Color(0xFF26292D)
val DarkSurfaceContainerLowest = Color(0xFF0B0C0D)
val DarkSurfaceContainerLow = Color(0xFF17191C)
val DarkSurfaceContainer = Color(0xFF1E2024)
val DarkSurfaceContainerHigh = Color(0xFF25282D)
val DarkSurfaceContainerHighest = Color(0xFF2E3238)

val DarkOnSurface = Color(0xFFE3E5EA)
val DarkOnSurfaceVariant = Color(0xFFA1A6B0)
val DarkOutline = Color(0xFF484C55)
val DarkOutlineVariant = Color(0xFF2B2E35)

val DarkPrimary = Color(0xFFA8C7FA)
val DarkOnPrimary = Color(0xFF003062)
val DarkPrimaryContainer = Color(0xFF00468B)
val DarkOnPrimaryContainer = Color(0xFFD6E4FF)

val DarkSecondary = Color(0xFFBEC8D9)
val DarkOnSecondary = Color(0xFF28313F)
val DarkSecondaryContainer = Color(0xFF3E4756)
val DarkOnSecondaryContainer = Color(0xFFDAE4F5)

val DarkTertiary = Color(0xFFDFC08D)
val DarkOnTertiary = Color(0xFF3F2D06)
val DarkTertiaryContainer = Color(0xFF57431B)
val DarkOnTertiaryContainer = Color(0xFFFFDFB4)

val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)

// ==========================================
// Light Palette (Warm Paper & Deep Sapphire)
// ==========================================
val LightBackground = Color(0xFFFBFBFC)
val LightSurface = Color(0xFFFBFBFC)
val LightSurfaceDim = Color(0xFFECEEF1)
val LightSurfaceBright = Color(0xFFFFFFFF)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF4F5F8)
val LightSurfaceContainer = Color(0xFFECEEF2)
val LightSurfaceContainerHigh = Color(0xFFE4E7EC)
val LightSurfaceContainerHighest = Color(0xFFDDE1E6)

val LightOnSurface = Color(0xFF171A1E)
val LightOnSurfaceVariant = Color(0xFF424750)
val LightOutline = Color(0xFF727782)
val LightOutlineVariant = Color(0xFFC2C6D2)

val LightPrimary = Color(0xFF235C9C)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFD6E4FF)
val LightOnPrimaryContainer = Color(0xFF001A39)

val LightSecondary = Color(0xFF525E70)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFD6E3F7)
val LightOnSecondaryContainer = Color(0xFF0F1B2A)

val LightTertiary = Color(0xFF725A2C)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFFFDFB4)
val LightOnTertiaryContainer = Color(0xFF271900)

val LightError = Color(0xFFBA1A1A)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)

// ==========================================
// Universal Mood Palette
// ==========================================
object MoodColors {
    val Terrible = Color(0xFFEF5350)
    val TerribleContainer = Color(0xFF3B1212)
    val TerribleLight = Color(0xFFD32F2F)
    val TerribleLightContainer = Color(0xFFFFEBEE)

    val Bad = Color(0xFFFFA726)
    val BadContainer = Color(0xFF3E2200)
    val BadLight = Color(0xFFF57C00)
    val BadLightContainer = Color(0xFFFFF3E0)

    val Neutral = Color(0xFFFFEE58)
    val NeutralContainer = Color(0xFF383400)
    val NeutralLight = Color(0xFFE6A700)
    val NeutralLightContainer = Color(0xFFFFFDE7)

    val Good = Color(0xFF66BB6A)
    val GoodContainer = Color(0xFF0F3013)
    val GoodLight = Color(0xFF2E7D32)
    val GoodLightContainer = Color(0xFFE8F5E9)

    val Excellent = Color(0xFF42A5F5)
    val ExcellentContainer = Color(0xFF0D253E)
    val ExcellentLight = Color(0xFF1976D2)
    val ExcellentLightContainer = Color(0xFFE3F2FD)

    fun getColor(level: MoodLevel, isDark: Boolean = true): Color {
        return when (level) {
            MoodLevel.TERRIBLE -> if (isDark) Terrible else TerribleLight
            MoodLevel.BAD -> if (isDark) Bad else BadLight
            MoodLevel.NEUTRAL -> if (isDark) Neutral else NeutralLight
            MoodLevel.GOOD -> if (isDark) Good else GoodLight
            MoodLevel.AMAZING -> if (isDark) Excellent else ExcellentLight
        }
    }

    fun getContainerColor(level: MoodLevel, isDark: Boolean = true): Color {
        return when (level) {
            MoodLevel.TERRIBLE -> if (isDark) TerribleContainer else TerribleLightContainer
            MoodLevel.BAD -> if (isDark) BadContainer else BadLightContainer
            MoodLevel.NEUTRAL -> if (isDark) NeutralContainer else NeutralLightContainer
            MoodLevel.GOOD -> if (isDark) GoodContainer else GoodLightContainer
            MoodLevel.AMAZING -> if (isDark) ExcellentContainer else ExcellentLightContainer
        }
    }
}

// Backward compatibility aliases
val AmoledBlack = DarkBackground
val PureWhite = Color(0xFFFFFFFF)
val SurfaceDark = DarkSurfaceContainerLow
val SurfaceCard = DarkSurfaceContainer
val SurfaceElevated = DarkSurfaceContainerHigh
val TextPrimary = DarkOnSurface
val TextSecondary = DarkOnSurfaceVariant
val TextMuted = DarkOutline
val BorderDark = DarkOutlineVariant
val Accent = DarkPrimary
val Danger = DarkError

object KisekiColors {
    val Background = DarkBackground
    val Surface = DarkSurface
    val SurfaceContainer = DarkSurfaceContainer
    val SurfaceContainerLow = DarkSurfaceContainerLow
    val SurfaceContainerHigh = DarkSurfaceContainerHigh
    val SurfaceContainerHighest = DarkSurfaceContainerHighest

    val Primary = DarkPrimary
    val OnPrimary = DarkOnPrimary
    val OnBackground = DarkOnSurface
    val OnSurface = DarkOnSurface
    val OnSurfaceVariant = DarkOnSurfaceVariant

    val Outline = DarkOutline
    val OutlineVariant = DarkOutlineVariant

    val Secondary = DarkSecondary

    val Error = DarkError
    val ErrorContainer = DarkErrorContainer

    val Success = MoodColors.Good

    // Mood Colors
    val Mood1 = MoodColors.Terrible
    val Mood2 = MoodColors.Bad
    val Mood3 = MoodColors.Neutral
    val Mood4 = MoodColors.Good
    val Mood5 = MoodColors.Excellent
}
