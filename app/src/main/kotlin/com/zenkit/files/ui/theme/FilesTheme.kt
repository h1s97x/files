package com.zenkit.files.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitColors
import com.zenkit.common.designsystem.ZenKitTheme
import com.zenkit.files.domain.FileKind

data class FilesPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val onDangerSoft: Color,
    val hairline: Color,
    val scrim: Color,
) {
    val body: Color get() = if (isDark) text.copy(alpha = 0.78f) else text.copy(alpha = 0.72f)
}

fun lightFilesPalette(): FilesPalette = FilesPalette(
    isDark = false,
    background = ZenKitColors.LightBackground,
    surface = ZenKitColors.LightSurface,
    surfaceAlt = Color(0xFFF5F5F6),
    text = ZenKitColors.LightText,
    muted = ZenKitColors.LightMuted,
    accent = ZenKitColors.Accent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFFFFF0E2),
    onAccentSoft = Color(0xFFA54E00),
    danger = Color(0xFFD9483F),
    dangerSoft = Color(0xFFFDE8E6),
    onDangerSoft = Color(0xFFB3261E),
    hairline = Color(0x14000000),
    scrim = Color(0x66000000),
)

fun darkFilesPalette(): FilesPalette = FilesPalette(
    isDark = true,
    background = ZenKitColors.DarkBackground,
    surface = ZenKitColors.DarkSurface,
    surfaceAlt = Color(0xFF343438),
    text = ZenKitColors.DarkText,
    muted = ZenKitColors.DarkMuted,
    accent = ZenKitColors.DarkAccent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFF3D2A1B),
    onAccentSoft = Color(0xFFFFB26B),
    danger = Color(0xFFFF6B61),
    dangerSoft = Color(0xFF3F2422),
    onDangerSoft = Color(0xFFFF9A92),
    hairline = Color(0x1AFFFFFF),
    scrim = Color(0x99000000),
)

val LocalFilesPalette = staticCompositionLocalOf { lightFilesPalette() }

object FilesShapes {
    val Pill = RoundedCornerShape(50)
    val Panel = RoundedCornerShape(22.dp)
    val Control = RoundedCornerShape(14.dp)
    val Menu = RoundedCornerShape(16.dp)
    val Card = RoundedCornerShape(18.dp)
    val Badge = RoundedCornerShape(12.dp)
}

data class KindTone(
    val background: Color,
    val foreground: Color,
)

/** 每种文件类型 / 首页分类对应的图标底色与前景色。 */
fun kindTone(kind: FileKind, palette: FilesPalette): KindTone {
    return if (palette.isDark) {
        when (kind) {
            FileKind.FOLDER -> KindTone(Color(0xFF3D2A1B), Color(0xFFFFB26B))
            FileKind.IMAGE -> KindTone(Color(0xFF1E3A2B), Color(0xFF6FD49A))
            FileKind.VIDEO -> KindTone(Color(0xFF2C2747), Color(0xFFB0A2FF))
            FileKind.AUDIO -> KindTone(Color(0xFF3F2430), Color(0xFFFF8FB4))
            FileKind.DOCUMENT -> KindTone(Color(0xFF1F3147), Color(0xFF7BB8FF))
            FileKind.ARCHIVE -> KindTone(Color(0xFF3D3319), Color(0xFFE5C25A))
            FileKind.APK -> KindTone(Color(0xFF173A37), Color(0xFF5ED3C7))
            FileKind.OTHER -> KindTone(Color(0xFF33343A), Color(0xFFA9ABB2))
        }
    } else {
        when (kind) {
            FileKind.FOLDER -> KindTone(Color(0xFFFFE9D2), Color(0xFFC9620A))
            FileKind.IMAGE -> KindTone(Color(0xFFDDF3E4), Color(0xFF1E7F4F))
            FileKind.VIDEO -> KindTone(Color(0xFFE7E2FA), Color(0xFF5B45B8))
            FileKind.AUDIO -> KindTone(Color(0xFFFCE0EA), Color(0xFFB23A6C))
            FileKind.DOCUMENT -> KindTone(Color(0xFFDDEBFA), Color(0xFF2360A8))
            FileKind.ARCHIVE -> KindTone(Color(0xFFFBF0D2), Color(0xFF8A6412))
            FileKind.APK -> KindTone(Color(0xFFD7F1EE), Color(0xFF0F7A70))
            FileKind.OTHER -> KindTone(Color(0xFFECEDEF), Color(0xFF5F6165))
        }
    }
}

private val FilesTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun FilesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    ZenKitTheme(darkTheme = darkTheme) {
        val palette = if (darkTheme) darkFilesPalette() else lightFilesPalette()
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            typography = FilesTypography,
        ) {
            CompositionLocalProvider(
                LocalFilesPalette provides palette,
                content = content,
            )
        }
    }
}
