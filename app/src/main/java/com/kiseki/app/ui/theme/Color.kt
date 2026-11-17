package com.kiseki.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.kiseki.app.domain.model.MoodLevel

// ==========================================
// Dark Palette (Zen Obsidian & Japanese Ink)
// ==========================================
val DarkBackground = Color(0xFF0F1013)
val DarkSurface = Color(0xFF14161A)
val DarkSurfaceDim = Color(0xFF0A0B0E)
val DarkSurfaceBright = Color(0xFF282C34)
val DarkSurfaceContainerLowest = Color(0xFF090A0C)
val DarkSurfaceContainerLow = Color(0xFF17191E)
val DarkSurfaceContainer = Color(0xFF1D2026)
val DarkSurfaceContainerHigh = Color(0xFF252931)
val DarkSurfaceContainerHighest = Color(0xFF2D323C)

val DarkOnSurface = Color(0xFFF3F4F6)
val DarkOnSurfaceVariant = Color(0xFF9CA3AF)
val DarkOutline = Color(0xFF4B5563)
val DarkOutlineVariant = Color(0xFF262A32)

// Zen-Minimalism: Pure white primary button/action on dark canvas
val DarkPrimary = Color(0xFFFFFFFF)
val DarkOnPrimary = Color(0xFF111215)
val DarkPrimaryContainer = Color(0xFF252931)
val DarkOnPrimaryContainer = Color(0xFFF3F4F6)

val DarkSecondary = Color(0xFFD1D5DB)
val DarkOnSecondary = Color(0xFF1F2937)
val DarkSecondaryContainer = Color(0xFF262A32)
val DarkOnSecondaryContainer = Color(0xFFE5E7EB)

val DarkTertiary = Color(0xFFE5E7EB)
val DarkOnTertiary = Color(0xFF1F2937)
val DarkTertiaryContainer = Color(0xFF262A32)
val DarkOnTertiaryContainer = Color(0xFFE5E7EB)

val DarkError = Color(0xFFF87171)
val DarkOnError = Color(0xFF450A0A)
val DarkErrorContainer = Color(0xFF450A0A)
val DarkOnErrorContainer = Color(0xFFFECACA)

// ==========================================
// Light Palette (Warm Paper & Subtle Ink)
// ==========================================
val LightBackground = Color(0xFFF8F9FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceDim = Color(0xFFECEEF1)
val LightSurfaceBright = Color(0xFFFFFFFF)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF3F4F6)
val LightSurfaceContainer = Color(0xFFECEFF3)
val LightSurfaceContainerHigh = Color(0xFFE2E6EB)
val LightSurfaceContainerHighest = Color(0xFFD5D9E0)

val LightOnSurface = Color(0xFF111827)
val LightOnSurfaceVariant = Color(0xFF4B5563)
val LightOutline = Color(0xFF9CA3AF)
val LightOutlineVariant = Color(0xFFE5E7EB)

// Deep charcoal primary in light mode
val LightPrimary = Color(0xFF111827)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFE5E7EB)
val LightOnPrimaryContainer = Color(0xFF111827)

val LightSecondary = Color(0xFF374151)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFE5E7EB)
val LightOnSecondaryContainer = Color(0xFF1F2937)

val LightTertiary = Color(0xFF4B5563)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFE5E7EB)
val LightOnTertiaryContainer = Color(0xFF111827)

val LightError = Color(0xFFDC2626)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF7F1D1D)

// ==========================================
// Universal Mood Palette (Restrained, Editorial)
// ==========================================
object MoodColors {
    val Terrible = Color(0xFFEF4444)
    val TerribleContainer = Color(0xFF2D1214)
    val TerribleLight = Color(0xFFDC2626)
    val TerribleLightContainer = Color(0xFFFEE2E2)

    val Bad = Color(0xFFF97316)
    val BadContainer = Color(0xFF321A0C)
    val BadLight = Color(0xFFEA580C)
    val BadLightContainer = Color(0xFFFFEDD5)

    val Neutral = Color(0xFFEAB308)
    val NeutralContainer = Color(0xFF2F280A)
    val NeutralLight = Color(0xFFCA8A04)
    val NeutralLightContainer = Color(0xFFFEF9C3)

    val Good = Color(0xFF22C55E)
    val GoodContainer = Color(0xFF102816)
    val GoodLight = Color(0xFF16A34A)
    val GoodLightContainer = Color(0xFFDCFCE7)

    val Excellent = Color(0xFF3B82F6)
    val ExcellentContainer = Color(0xFF102036)
    val ExcellentLight = Color(0xFF2563EB)
    val ExcellentLightContainer = Color(0xFFDBEAFE)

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
