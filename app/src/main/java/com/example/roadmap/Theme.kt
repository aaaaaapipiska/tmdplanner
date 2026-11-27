package com.example.roadmap

import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

data class AppPalette(
    val bgDark: Color,
    val cardDark: Color,
    val surfaceElevated: Color,
    val borderDefault: Color,
    val accent: Color,
    val accentBg: Color,
    val onAccent: Color,
    val success: Color,
    val successBg: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
)

enum class AppThemePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val staticPalette: AppPalette
) {
    SYSTEM_DYNAMIC(
        id = "system_dynamic",
        title = "System (Material You)",
        subtitle = "Под цвет системы и обоев",
        staticPalette = AppPalette(
            bgDark = Color(0xFF090B10),
            cardDark = Color(0xFF121621),
            surfaceElevated = Color(0xFF1A2030),
            borderDefault = Color(0xFF2B354D),
            accent = Color(0xFF8AB4F8),
            accentBg = Color(0x268AB4F8),
            onAccent = Color(0xFF081221),
            success = Color(0xFF10D48E),
            successBg = Color(0xFF0B221A),
            warning = Color(0xFFFFA726),
            danger = Color(0xFFF6465D),
            textPrimary = Color(0xFFEDF2FA),
            textSecondary = Color(0xFF94A3B8),
            textMuted = Color(0xFF64748B)
        )
    ),
    GOLD_TERMINAL(
        id = "gold_terminal",
        title = "Gold Terminal",
        subtitle = "Классика • тёмный + золото",
        staticPalette = AppPalette(
            bgDark = Color(0xFF0B0E11),
            cardDark = Color(0xFF14181F),
            surfaceElevated = Color(0xFF1B202A),
            borderDefault = Color(0xFF28303D),
            accent = Color(0xFFF0B90B),
            accentBg = Color(0x26F0B90B),
            onAccent = Color(0xFF000000),
            success = Color(0xFF0ECB81),
            successBg = Color(0xFF0C231B),
            warning = Color(0xFFFF9800),
            danger = Color(0xFFF6465D),
            textPrimary = Color(0xFFEAECEF),
            textSecondary = Color(0xFF848E9C),
            textMuted = Color(0xFF5E6673)
        )
    ),
    COLD_GLASS(
        id = "cold_glass",
        title = "Cold Glass",
        subtitle = "Холодный сине-фиолетовый",
        staticPalette = AppPalette(
            bgDark = Color(0xFF080B14),
            cardDark = Color(0xFF101626),
            surfaceElevated = Color(0xFF172036),
            borderDefault = Color(0xFF283556),
            accent = Color(0xFF818CF8),
            accentBg = Color(0x29818CF8),
            onAccent = Color(0xFF080B14),
            success = Color(0xFF38BDF8),
            successBg = Color(0xFF0C1E2E),
            warning = Color(0xFFFBBF24),
            danger = Color(0xFFFB7185),
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = Color(0xFF94A3B8),
            textMuted = Color(0xFF64748B)
        )
    ),
    MONOCHROME(
        id = "monochrome",
        title = "Monochrome",
        subtitle = "Чёрный OLED + серебро",
        staticPalette = AppPalette(
            bgDark = Color(0xFF060607),
            cardDark = Color(0xFF111114),
            surfaceElevated = Color(0xFF1A1A1F),
            borderDefault = Color(0xFF2B2B33),
            accent = Color(0xFFF4F4F5),
            accentBg = Color(0x22F4F4F5),
            onAccent = Color(0xFF060607),
            success = Color(0xFF4ADE80),
            successBg = Color(0xFF0E2016),
            warning = Color(0xFFD4D4D8),
            danger = Color(0xFFF87171),
            textPrimary = Color(0xFFFAFAFA),
            textSecondary = Color(0xFFA1A1AA),
            textMuted = Color(0xFF63636E)
        )
    ),
    CYBER_MINT(
        id = "cyber_mint",
        title = "Cyber Mint",
        subtitle = "Графит + неоновая мята",
        staticPalette = AppPalette(
            bgDark = Color(0xFF071013),
            cardDark = Color(0xFF0F1B20),
            surfaceElevated = Color(0xFF16262C),
            borderDefault = Color(0xFF243B44),
            accent = Color(0xFF00E5C3),
            accentBg = Color(0x2600E5C3),
            onAccent = Color(0xFF041311),
            success = Color(0xFF22C55E),
            successBg = Color(0xFF0B2418),
            warning = Color(0xFFF59E0B),
            danger = Color(0xFFFF5C77),
            textPrimary = Color(0xFFECFDF5),
            textSecondary = Color(0xFF86A6B0),
            textMuted = Color(0xFF53707A)
        )
    ),
    CRIMSON_PRO(
        id = "crimson_pro",
        title = "Crimson Pro",
        subtitle = "Обсидиан + рубиновый",
        staticPalette = AppPalette(
            bgDark = Color(0xFF0C090B),
            cardDark = Color(0xFF171114),
            surfaceElevated = Color(0xFF22191E),
            borderDefault = Color(0xFF382830),
            accent = Color(0xFFFF3B5C),
            accentBg = Color(0x29FF3B5C),
            onAccent = Color(0xFFFFFFFF),
            success = Color(0xFF10B981),
            successBg = Color(0xFF0B231C),
            warning = Color(0xFFF59E0B),
            danger = Color(0xFFFF4D6D),
            textPrimary = Color(0xFFF9F1F3),
            textSecondary = Color(0xFFA89098),
            textMuted = Color(0xFF6E5961)
        )
    );

    companion object {
        fun fromId(id: String?): AppThemePreset {
            return entries.find { it.id == id } ?: GOLD_TERMINAL
        }
    }
}

@Composable
fun resolvePalette(preset: AppThemePreset): AppPalette {
    if (preset != AppThemePreset.SYSTEM_DYNAMIC) {
        return preset.staticPalette
    }

    val context = LocalContext.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val scheme = dynamicDarkColorScheme(context)
        return AppPalette(
            bgDark = lerp(scheme.background, Color(0xFF07080B), 0.55f),
            cardDark = lerp(scheme.surfaceVariant, Color(0xFF101218), 0.62f),
            surfaceElevated = lerp(scheme.surfaceVariant, Color(0xFF171A22), 0.42f),
            borderDefault = lerp(scheme.outlineVariant, scheme.primary, 0.28f),
            accent = scheme.primary,
            accentBg = scheme.primary.copy(alpha = 0.18f),
            onAccent = scheme.onPrimary,
            success = Color(0xFF10D48E),
            successBg = lerp(Color(0xFF0A2118), scheme.background, 0.18f),
            warning = Color(0xFFFFA726),
            danger = scheme.error,
            textPrimary = scheme.onBackground,
            textSecondary = scheme.onSurfaceVariant,
            textMuted = scheme.onSurfaceVariant.copy(alpha = 0.62f)
        )
    }

    return preset.staticPalette
}

val LocalAppPalette = staticCompositionLocalOf { AppThemePreset.GOLD_TERMINAL.staticPalette }