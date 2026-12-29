package com.zenkit.files.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitTheme
import com.zenkit.files.domain.FileKind

/**
 * 文件管理专属色板：在 ZenKit 品牌色基础上扩展出 tonal 背景、层次表面与状态色。
 * 深 / 浅色使用同一组语义字段，界面只引用语义名，不直接写色值。
 */
data class FilesPalette(
    val isDark: Boolean,
    /** 页面基础底色 */
    val background: Color,
    /** 页面顶部 tonal 渐变起始色 */
    val backgroundTop: Color,
    /** 卡片 / 列表行表面 */
    val surface: Color,
    /** 内凹表面：搜索框、标签、次级按钮 */
    val surfaceAlt: Color,
    /** 抬升表面：底部操作条、弹层、顶部圆钮 */
    val surfaceHigh: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    /** 用作文字 / 图标前景时的强调色，浅色下比 accent 更深以满足对比度 */
    val accentText: Color,
    /** 品牌渐变终止色 */
    val accentDeep: Color,
    val onAccent: Color,
    val accentSoft: Color,
    /** 柔和强调渐变终止色 */
    val accentSoftEnd: Color,
    val onAccentSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val onDangerSoft: Color,
    val hairline: Color,
    val scrim: Color,
    /** 进度条 / 存储条轨道 */
    val track: Color,
    /** 轻提示底色与文字 */
    val snackbar: Color,
    val onSnackbar: Color,
    /** 轻提示操作按钮文字色 */
    val snackbarAction: Color,
) {
    val body: Color get() = if (isDark) text.copy(alpha = 0.78f) else text.copy(alpha = 0.72f)
}

fun lightFilesPalette(): FilesPalette = FilesPalette(
    isDark = false,
    background = Color(0xFFF4F4F6),
    backgroundTop = Color(0xFFFFEFE0),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFF0F1F4),
    surfaceHigh = Color(0xFFFFFFFF),
    text = Color(0xFF17181A),
    muted = Color(0xFF676C74),
    accent = Color(0xFFF9831F),
    accentText = Color(0xFFC2410C),
    accentDeep = Color(0xFFF0620A),
    onAccent = Color(0xFF1F1300),
    accentSoft = Color(0xFFFFF1E3),
    accentSoftEnd = Color(0xFFFFE3C8),
    onAccentSoft = Color(0xFFB45309),
    danger = Color(0xFFC4363B),
    dangerSoft = Color(0xFFFDEBE9),
    onDangerSoft = Color(0xFFB3261E),
    hairline = Color(0x12000000),
    scrim = Color(0x66000000),
    track = Color(0xFFEBEDF0),
    snackbar = Color(0xFF26282B),
    onSnackbar = Color(0xFFFFFFFF),
    snackbarAction = Color(0xFFF9831F),
)

fun darkFilesPalette(): FilesPalette = FilesPalette(
    isDark = true,
    background = Color(0xFF0F1012),
    backgroundTop = Color(0xFF221910),
    surface = Color(0xFF1A1B1E),
    surfaceAlt = Color(0xFF25272B),
    surfaceHigh = Color(0xFF232529),
    text = Color(0xFFF3F4F6),
    muted = Color(0xFF9BA0A8),
    accent = Color(0xFFFF9A45),
    accentText = Color(0xFFFF9A45),
    accentDeep = Color(0xFFFF7A1F),
    onAccent = Color(0xFF1F1300),
    accentSoft = Color(0xFF3A2413),
    accentSoftEnd = Color(0xFF2C1C0F),
    onAccentSoft = Color(0xFFFFB77A),
    danger = Color(0xFFFF6B61),
    dangerSoft = Color(0xFF3A2220),
    onDangerSoft = Color(0xFFFFA199),
    hairline = Color(0x1FFFFFFF),
    scrim = Color(0x99000000),
    track = Color(0xFF2B2D32),
    snackbar = Color(0xFFE9EAEC),
    onSnackbar = Color(0xFF17181A),
    snackbarAction = Color(0xFFB83C0C),
)

val LocalFilesPalette = staticCompositionLocalOf { lightFilesPalette() }

object FilesShapes {
    val Pill = RoundedCornerShape(50)
    val Panel = RoundedCornerShape(28.dp)
    val Card = RoundedCornerShape(24.dp)
    val Control = RoundedCornerShape(18.dp)
    val Menu = RoundedCornerShape(22.dp)
    val Badge = RoundedCornerShape(15.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Row = RoundedCornerShape(20.dp)
    val Inner = RoundedCornerShape(14.dp)
}

data class KindTone(
    val background: Color,
    val foreground: Color,
)

/** 每种文件类型 / 首页分类对应的图标底色与前景色。 */
fun kindTone(kind: FileKind, palette: FilesPalette): KindTone {
    return if (palette.isDark) {
        when (kind) {
            FileKind.FOLDER -> KindTone(Color(0xFF3E2A18), Color(0xFFFFB46C))
            FileKind.IMAGE -> KindTone(Color(0xFF1C3A2B), Color(0xFF6FD69B))
            FileKind.VIDEO -> KindTone(Color(0xFF2C2747), Color(0xFFB0A2FF))
            FileKind.AUDIO -> KindTone(Color(0xFF40242F), Color(0xFFFF8FB4))
            FileKind.DOCUMENT -> KindTone(Color(0xFF1E3147), Color(0xFF7BB8FF))
            FileKind.ARCHIVE -> KindTone(Color(0xFF3E3418), Color(0xFFE6C45C))
            FileKind.APK -> KindTone(Color(0xFF163A37), Color(0xFF5ED5C9))
            FileKind.OTHER -> KindTone(Color(0xFF303237), Color(0xFFA9ABB2))
        }
    } else {
        when (kind) {
            FileKind.FOLDER -> KindTone(Color(0xFFFFE7CE), Color(0xFFC25C06))
            FileKind.IMAGE -> KindTone(Color(0xFFD9F3E2), Color(0xFF197A4A))
            FileKind.VIDEO -> KindTone(Color(0xFFE5DFFB), Color(0xFF5540B5))
            FileKind.AUDIO -> KindTone(Color(0xFFFCDEE9), Color(0xFFAE3567))
            FileKind.DOCUMENT -> KindTone(Color(0xFFD9E9FB), Color(0xFF1F5CA5))
            FileKind.ARCHIVE -> KindTone(Color(0xFFFBF0CF), Color(0xFF866010))
            FileKind.APK -> KindTone(Color(0xFFD2F0EC), Color(0xFF0C766C))
            FileKind.OTHER -> KindTone(Color(0xFFEAECEF), Color(0xFF5A5D63))
        }
    }
}

private val FilesTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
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
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
    ),
)

private fun lightFilesColorScheme(p: FilesPalette) = lightColorScheme(
    primary = p.accent,
    onPrimary = p.onAccent,
    primaryContainer = p.accentSoft,
    onPrimaryContainer = p.onAccentSoft,
    secondary = p.accent,
    onSecondary = p.onAccent,
    secondaryContainer = p.accentSoft,
    onSecondaryContainer = p.onAccentSoft,
    tertiary = p.accentDeep,
    onTertiary = p.onAccent,
    background = p.background,
    onBackground = p.text,
    surface = p.surface,
    onSurface = p.text,
    surfaceVariant = p.surfaceAlt,
    onSurfaceVariant = p.body,
    surfaceTint = Color.Transparent,
    outline = p.muted,
    outlineVariant = p.hairline,
    error = p.danger,
    onError = Color.White,
    errorContainer = p.dangerSoft,
    onErrorContainer = p.onDangerSoft,
    scrim = p.scrim,
    inverseSurface = p.snackbar,
    inverseOnSurface = p.onSnackbar,
    inversePrimary = p.accent,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = p.surface,
    surfaceContainer = p.surface,
    surfaceContainerHigh = p.surfaceHigh,
    surfaceContainerHighest = p.surfaceHigh,
)

private fun darkFilesColorScheme(p: FilesPalette) = darkColorScheme(
    primary = p.accent,
    onPrimary = p.onAccent,
    primaryContainer = p.accentSoft,
    onPrimaryContainer = p.onAccentSoft,
    secondary = p.accent,
    onSecondary = p.onAccent,
    secondaryContainer = p.accentSoft,
    onSecondaryContainer = p.onAccentSoft,
    tertiary = p.accentDeep,
    onTertiary = p.onAccent,
    background = p.background,
    onBackground = p.text,
    surface = p.surface,
    onSurface = p.text,
    surfaceVariant = p.surfaceAlt,
    onSurfaceVariant = p.body,
    surfaceTint = Color.Transparent,
    outline = p.muted,
    outlineVariant = p.hairline,
    error = p.danger,
    onError = Color(0xFF3A0B09),
    errorContainer = p.dangerSoft,
    onErrorContainer = p.onDangerSoft,
    scrim = p.scrim,
    inverseSurface = p.snackbar,
    inverseOnSurface = p.onSnackbar,
    inversePrimary = p.accent,
    surfaceContainerLowest = p.background,
    surfaceContainerLow = p.surface,
    surfaceContainer = p.surface,
    surfaceContainerHigh = p.surfaceHigh,
    surfaceContainerHighest = p.surfaceHigh,
)

@Composable
fun FilesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    ZenKitTheme(darkTheme = darkTheme) {
        val palette = if (darkTheme) darkFilesPalette() else lightFilesPalette()
        val scheme = if (darkTheme) darkFilesColorScheme(palette) else lightFilesColorScheme(palette)
        MaterialTheme(
            colorScheme = scheme,
            typography = FilesTypography,
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, density.fontScale * fontScale),
                LocalFilesPalette provides palette,
                content = content,
            )
        }
    }
}
