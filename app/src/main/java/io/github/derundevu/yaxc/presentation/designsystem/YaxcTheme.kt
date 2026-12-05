package io.github.derundevu.yaxc.presentation.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackHost
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState

enum class YaxcThemeStyle {
    System,
    MidnightBlue,
    Graphite,
    Mint,
    LightSlate,

    ;

    val value: String
        get() = name.lowercase()

    companion object {
        fun fromValue(value: String?): YaxcThemeStyle {
            return entries.firstOrNull { it.value == value?.trim()?.lowercase() } ?: System
        }
    }
}

@Immutable
data class YaxcExtendedColors(
    val accentSoft: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textMuted: Color,
    val cardBorder: Color,
    val backgroundGradient: List<Color>,
)

@Immutable
data class YaxcSpacing(
    val xs: androidx.compose.ui.unit.Dp,
    val sm: androidx.compose.ui.unit.Dp,
    val md: androidx.compose.ui.unit.Dp,
    val lg: androidx.compose.ui.unit.Dp,
    val xl: androidx.compose.ui.unit.Dp,
    val xxl: androidx.compose.ui.unit.Dp,
)

@Immutable
data class YaxcShapes(
    val small: Shape,
    val medium: Shape,
    val large: Shape,
    val extraLarge: Shape,
    val pill: Shape,
    val circle: Shape,
)

@Immutable
data class YaxcContentPaddings(
    val dense: PaddingValues,
    val regular: PaddingValues,
    val section: PaddingValues,
    val card: PaddingValues,
    val panel: PaddingValues,
    val none: PaddingValues,
)

object YaxcShapeDefaults {
    val extraSmall = RoundedCornerShape(8.dp)
    val small = RoundedCornerShape(12.dp)
    val medium = RoundedCornerShape(16.dp)
    val large = RoundedCornerShape(18.dp)
    val extraLarge = RoundedCornerShape(22.dp)
    val pill = RoundedCornerShape(percent = 50)
    val circle: Shape = CircleShape
}

private val DefaultYaxcShapes = YaxcShapes(
    small = YaxcShapeDefaults.small,
    medium = YaxcShapeDefaults.medium,
    large = YaxcShapeDefaults.large,
    extraLarge = YaxcShapeDefaults.extraLarge,
    pill = YaxcShapeDefaults.pill,
    circle = YaxcShapeDefaults.circle,
)

private val DefaultMaterialShapes = Shapes(
    extraSmall = YaxcShapeDefaults.extraSmall,
    small = YaxcShapeDefaults.small,
    medium = YaxcShapeDefaults.medium,
    large = YaxcShapeDefaults.large,
    extraLarge = YaxcShapeDefaults.extraLarge,
)

private val DefaultYaxcContentPaddings = YaxcContentPaddings(
    dense = PaddingValues(8.dp),
    regular = PaddingValues(10.dp),
    section = PaddingValues(12.dp),
    card = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    panel = PaddingValues(16.dp),
    none = PaddingValues(0.dp),
)

private val LocalYaxcExtendedColors = staticCompositionLocalOf {
    midnightBlueExtendedColors()
}

private val LocalYaxcSpacing = staticCompositionLocalOf {
    YaxcSpacing(
        xs = 0.dp,
        sm = 0.dp,
        md = 0.dp,
        lg = 0.dp,
        xl = 0.dp,
        xxl = 0.dp,
    )
}

private val LocalYaxcShapes = staticCompositionLocalOf {
    DefaultYaxcShapes
}

private val LocalYaxcContentPaddings = staticCompositionLocalOf {
    DefaultYaxcContentPaddings
}

object YaxcTheme {
    val extendedColors: YaxcExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalYaxcExtendedColors.current

    val spacing: YaxcSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalYaxcSpacing.current

    val shapes: YaxcShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalYaxcShapes.current

    val paddings: YaxcContentPaddings
        @Composable
        @ReadOnlyComposable
        get() = LocalYaxcContentPaddings.current

    val backgroundBrush: Brush
        @Composable
        @ReadOnlyComposable
        get() = Brush.verticalGradient(extendedColors.backgroundGradient)
}

@Composable
@ReadOnlyComposable
fun yaxcIsLightTheme(): Boolean = MaterialTheme.colorScheme.surface.luminance() > 0.5f

@Composable
@ReadOnlyComposable
fun yaxcSoftFill(darkAlpha: Float, lightAlpha: Float = darkAlpha): Color {
    return if (yaxcIsLightTheme()) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = lightAlpha)
    } else {
        Color.White.copy(alpha = darkAlpha)
    }
}

@Composable
@ReadOnlyComposable
fun yaxcSoftStroke(darkAlpha: Float, lightAlpha: Float = darkAlpha): Color {
    return if (yaxcIsLightTheme()) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = lightAlpha)
    } else {
        Color.White.copy(alpha = darkAlpha)
    }
}

@Composable
@ReadOnlyComposable
fun yaxcSoftOnSurface(darkAlpha: Float, lightAlpha: Float = darkAlpha): Color {
    return MaterialTheme.colorScheme.onSurface.copy(
        alpha = if (yaxcIsLightTheme()) lightAlpha else darkAlpha,
    )
}

@Composable
private fun YaxcThemeStyle.resolve(): YaxcThemeStyle = when (this) {
    YaxcThemeStyle.System -> if (isSystemInDarkTheme()) YaxcThemeStyle.MidnightBlue else YaxcThemeStyle.LightSlate
    else -> this
}

private fun YaxcThemeStyle.colorScheme(): ColorScheme = when (this) {
    YaxcThemeStyle.System -> error("System theme must be resolved before color selection")
    YaxcThemeStyle.MidnightBlue -> midnightBlueColorScheme()
    YaxcThemeStyle.Graphite -> graphiteColorScheme()
    YaxcThemeStyle.Mint -> mintColorScheme()
    YaxcThemeStyle.LightSlate -> lightSlateColorScheme()
}

@Composable
internal fun yaxcThemePreviewColors(style: YaxcThemeStyle): ColorScheme {
    val resolvedStyle = style.resolve()
    return remember(resolvedStyle) { resolvedStyle.colorScheme() }
}

@Composable
fun YaxcTheme(
    style: YaxcThemeStyle = YaxcThemeStyle.System,
    feedback: YaxcFeedbackState = remember { YaxcFeedbackState() },
    content: @Composable () -> Unit,
) {
    val resolvedStyle = style.resolve()
    val colorScheme = resolvedStyle.colorScheme()

    val extendedColors = when (resolvedStyle) {
        YaxcThemeStyle.System -> error("System theme must be resolved before color selection")
        YaxcThemeStyle.MidnightBlue -> midnightBlueExtendedColors()
        YaxcThemeStyle.Graphite -> graphiteExtendedColors()
        YaxcThemeStyle.Mint -> mintExtendedColors()
        YaxcThemeStyle.LightSlate -> lightSlateExtendedColors()
    }

    val spacing = YaxcSpacing(
        xs = 4.dp,
        sm = 7.dp,
        md = 14.dp,
        lg = 18.dp,
        xl = 24.dp,
        xxl = 36.dp,
    )

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = DefaultMaterialShapes,
        typography = yaxcTypography(),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground,
            LocalYaxcExtendedColors provides extendedColors,
            LocalYaxcSpacing provides spacing,
            LocalYaxcShapes provides DefaultYaxcShapes,
            LocalYaxcContentPaddings provides DefaultYaxcContentPaddings,
            LocalYaxcFeedback provides feedback,
        ) {
            YaxcFeedbackHost(feedback)
            content()
        }
    }
}

@Composable
internal fun YaxcTvTypographyScope(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val baseTypography = MaterialTheme.typography
    val tvTypography = remember(baseTypography) { yaxcTvTypography(baseTypography) }
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = tvTypography,
        content = content,
    )
}

internal fun yaxcTvTypography(base: Typography): Typography = base.copy(
    headlineMedium = base.headlineMedium.copy(fontSize = 30.sp),
    headlineSmall = base.headlineSmall.copy(fontSize = 26.sp),
    titleLarge = base.titleLarge.copy(fontSize = 22.sp),
    titleMedium = base.titleMedium.copy(fontSize = 18.sp),
    titleSmall = base.titleSmall.copy(fontSize = 15.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = base.bodySmall.copy(fontSize = 14.sp, lineHeight = 19.sp),
    labelLarge = base.labelLarge.copy(fontSize = 15.sp),
    labelMedium = base.labelMedium.copy(fontSize = 13.sp),
    labelSmall = base.labelSmall.copy(fontSize = 13.sp),
)

@Composable
fun YaxcAppTheme(
    feedback: YaxcFeedbackState = remember { YaxcFeedbackState() },
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val settings = remember(context) { Settings(context) }
    var themeStyle by remember(settings) { mutableStateOf(settings.themeStyle) }

    DisposableEffect(settings) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "themeStyle") {
                themeStyle = settings.themeStyle
            }
        }
        settings.registerChangeListener(listener)
        onDispose {
            settings.unregisterChangeListener(listener)
        }
    }

    YaxcTheme(
        style = themeStyle,
        feedback = feedback,
        content = content,
    )
}

private fun midnightBlueColorScheme() = darkColorScheme(
    primary = Color(0xFF7CAEFF),
    onPrimary = Color(0xFF040B14),
    primaryContainer = Color(0xFF0A1A30),
    onPrimaryContainer = Color(0xFFDDEAFF),
    secondary = Color(0xFF8FA9CC),
    onSecondary = Color(0xFF0B1624),
    secondaryContainer = Color(0xFF101D2D),
    onSecondaryContainer = Color(0xFFD7E3F4),
    tertiary = Color(0xFF74D2C1),
    onTertiary = Color(0xFF031714),
    tertiaryContainer = Color(0xFF0C2A26),
    onTertiaryContainer = Color(0xFFC8F4EC),
    background = Color(0xFF040912),
    onBackground = Color(0xFFF2F6FC),
    surface = Color(0xFF08111B),
    onSurface = Color(0xFFF2F6FC),
    surfaceVariant = Color(0xFF0E1A28),
    onSurfaceVariant = Color(0xFF97A7BA),
    surfaceContainer = Color(0xFF09121D),
    surfaceContainerHigh = Color(0xFF0D1724),
    outline = Color(0xFF1D3147),
    outlineVariant = Color(0xFF132236),
    error = Color(0xFFFF7C82),
    onError = Color(0xFF2A0C11),
)

private fun graphiteColorScheme() = darkColorScheme(
    primary = Color(0xFFB2C2E6),
    onPrimary = Color(0xFF171C27),
    primaryContainer = Color(0xFF232C3B),
    onPrimaryContainer = Color(0xFFE5EBF8),
    secondary = Color(0xFFBEC5CF),
    onSecondary = Color(0xFF1E232B),
    secondaryContainer = Color(0xFF262D36),
    onSecondaryContainer = Color(0xFFE5E9EF),
    tertiary = Color(0xFF8FCED4),
    onTertiary = Color(0xFF122124),
    tertiaryContainer = Color(0xFF21373A),
    onTertiaryContainer = Color(0xFFD5F1F4),
    background = Color(0xFF111317),
    onBackground = Color(0xFFF4F5F7),
    surface = Color(0xFF171A20),
    onSurface = Color(0xFFF4F5F7),
    surfaceVariant = Color(0xFF20252D),
    onSurfaceVariant = Color(0xFFAAB1BC),
    surfaceContainer = Color(0xFF181D24),
    surfaceContainerHigh = Color(0xFF212630),
    outline = Color(0xFF343B48),
    outlineVariant = Color(0xFF282E39),
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF320D0D),
)

private fun mintColorScheme() = darkColorScheme(
    primary = Color(0xFF7CF4C4),
    onPrimary = Color(0xFF08231B),
    primaryContainer = Color(0xFF1B3A31),
    onPrimaryContainer = Color(0xFFBFF8E1),
    inversePrimary = Color(0xFF086D50),
    secondary = Color(0xFFB9CEC6),
    onSecondary = Color(0xFF182C25),
    secondaryContainer = Color(0xFF293D35),
    onSecondaryContainer = Color(0xFFD9EBE1),
    tertiary = Color(0xFF9BDCD2),
    onTertiary = Color(0xFF0D3631),
    tertiaryContainer = Color(0xFF254D46),
    onTertiaryContainer = Color(0xFFC8F6ED),
    background = Color(0xFF111A28),
    onBackground = Color(0xFFF4F8FA),
    surface = Color(0xFF151F2C),
    onSurface = Color(0xFFF4F8FA),
    surfaceVariant = Color(0xFF24332F),
    onSurfaceVariant = Color(0xFFB5C9BF),
    surfaceTint = Color(0xFF7CF4C4),
    surfaceDim = Color(0xFF111A28),
    surfaceBright = Color(0xFF303F47),
    surfaceContainerLowest = Color(0xFF0B131E),
    surfaceContainerLow = Color(0xFF121D28),
    surfaceContainer = Color(0xFF1A2731),
    surfaceContainerHigh = Color(0xFF223239),
    surfaceContainerHighest = Color(0xFF2B3D42),
    inverseSurface = Color(0xFFDEE9E4),
    inverseOnSurface = Color(0xFF1A2B24),
    outline = Color(0xFF80988E),
    outlineVariant = Color(0xFF364B43),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private fun lightSlateColorScheme() = lightColorScheme(
    primary = Color(0xFF1F4E8C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E7FF),
    onPrimaryContainer = Color(0xFF0C223E),
    secondary = Color(0xFF405C7A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8E7FB),
    onSecondaryContainer = Color(0xFF14273B),
    tertiary = Color(0xFF166A70),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBDF0F2),
    onTertiaryContainer = Color(0xFF04282C),
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF0F141C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F141C),
    surfaceVariant = Color(0xFFE4EAF4),
    onSurfaceVariant = Color(0xFF4B596B),
    surfaceContainer = Color(0xFFF8FAFD),
    surfaceContainerHigh = Color(0xFFEDF2F9),
    outline = Color(0xFFBEC8D6),
    outlineVariant = Color(0xFFD5DDE8),
    error = Color(0xFFB3202C),
    onError = Color(0xFFFFFFFF),
)

private fun midnightBlueExtendedColors() = YaxcExtendedColors(
    accentSoft = Color(0xFF12243D),
    success = Color(0xFF66EDBC),
    warning = Color(0xFFFFC468),
    danger = Color(0xFFFF7C82),
    textMuted = Color(0xFF738399),
    cardBorder = Color(0xFF18283B),
    backgroundGradient = listOf(
        Color(0xFF050A13),
        Color(0xFF040912),
        Color(0xFF081220),
    ),
)

private fun graphiteExtendedColors() = YaxcExtendedColors(
    accentSoft = Color(0xFF2A3444),
    success = Color(0xFF7ADEB8),
    warning = Color(0xFFF1BE72),
    danger = Color(0xFFFF8A8A),
    textMuted = Color(0xFF9199A4),
    cardBorder = Color(0xFF2D3643),
    backgroundGradient = listOf(
        Color(0xFF16191E),
        Color(0xFF111317),
        Color(0xFF1A1F28),
    ),
)

private fun mintExtendedColors() = YaxcExtendedColors(
    accentSoft = Color(0xFF1C3D32),
    success = Color(0xFF7CF4C4),
    warning = Color(0xFFF0C477),
    danger = Color(0xFFFFB4AB),
    textMuted = Color(0xFFA6BAB2),
    cardBorder = Color(0xFF33463F),
    backgroundGradient = listOf(
        Color(0xFF111A28),
        Color(0xFF101B24),
        Color(0xFF132824),
    ),
)

private fun lightSlateExtendedColors() = YaxcExtendedColors(
    accentSoft = Color(0xFFD8E5F6),
    success = Color(0xFF15956F),
    warning = Color(0xFFB77408),
    danger = Color(0xFFB3202C),
    textMuted = Color(0xFF5F6D80),
    cardBorder = Color(0xFFDCE4F0),
    backgroundGradient = listOf(
        Color(0xFFF7FAFE),
        Color(0xFFF3F6FB),
        Color(0xFFEAF0F8),
    ),
)

private fun yaxcTypography() = Typography().run {
    copy(
        displayLarge = displayLarge.copy(
            color = Color.Unspecified,
            fontSize = 56.sp,
            letterSpacing = (-1.5).sp,
        ),
        headlineMedium = headlineMedium.copy(
            color = Color.Unspecified,
            fontSize = 26.sp,
            letterSpacing = (-0.5).sp,
        ),
        titleLarge = titleLarge.copy(
            color = Color.Unspecified,
            fontSize = 20.sp,
            letterSpacing = (-0.25).sp,
        ),
        titleMedium = titleMedium.copy(
            color = Color.Unspecified,
            fontSize = 14.sp,
        ),
        titleSmall = titleSmall.copy(
            color = Color.Unspecified,
            fontSize = 12.sp,
        ),
        bodyLarge = bodyLarge.copy(
            color = Color.Unspecified,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        ),
        bodyMedium = bodyMedium.copy(
            color = Color.Unspecified,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        ),
        bodySmall = bodySmall.copy(
            color = Color.Unspecified,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        ),
        labelLarge = labelLarge.copy(
            color = Color.Unspecified,
            fontSize = 12.sp,
        ),
        labelMedium = labelMedium.copy(
            color = Color.Unspecified,
            fontSize = 10.sp,
        ),
        labelSmall = labelSmall.copy(
            color = Color.Unspecified,
            fontSize = 9.sp,
        ),
    )
}
