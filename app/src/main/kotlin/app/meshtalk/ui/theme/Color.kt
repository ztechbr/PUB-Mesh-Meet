package app.meshtalk.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Brand palette (ADR-0019). Dark is the primary identity, tuned for low-light venues. */
object Brand {
    val Background = Color(0xFF121216)
    val Surface = Color(0xFF1C1C24)
    val SurfaceVariant = Color(0xFF292933)
    val Primary = Color(0xFFFF6B57)
    val PrimaryVariant = Color(0xFFE94F49)
    val Secondary = Color(0xFFA78BFA)
    val Accent = Color(0xFFFFB86B)
    val Success = Color(0xFF4ADE80)
    val Warning = Color(0xFFFBBF24)
    val Error = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFA1A1AA)
    val Outline = Color(0xFF373741)

    /** Dark ink used on coral, lilac and amber fills: keeps text contrast above WCAG AA. */
    val Ink = Color(0xFF16100F)
}

internal val DarkColors = darkColorScheme(
    primary = Brand.Primary,
    onPrimary = Brand.Ink,
    primaryContainer = Color(0xFF3B211D),
    onPrimaryContainer = Color(0xFFFFD6CF),
    secondary = Brand.Secondary,
    onSecondary = Brand.Ink,
    secondaryContainer = Color(0xFF2E2647),
    onSecondaryContainer = Color(0xFFE4DAFF),
    tertiary = Brand.Accent,
    onTertiary = Brand.Ink,
    tertiaryContainer = Color(0xFF3A2C1A),
    onTertiaryContainer = Color(0xFFFFE3C2),
    background = Brand.Background,
    onBackground = Brand.TextPrimary,
    surface = Brand.Surface,
    onSurface = Brand.TextPrimary,
    surfaceVariant = Brand.SurfaceVariant,
    onSurfaceVariant = Brand.TextSecondary,
    surfaceContainerLowest = Brand.Background,
    surfaceContainerLow = Color(0xFF18181F),
    surfaceContainer = Brand.Surface,
    surfaceContainerHigh = Color(0xFF23232C),
    surfaceContainerHighest = Brand.SurfaceVariant,
    outline = Brand.Outline,
    outlineVariant = Brand.Outline,
    error = Brand.Error,
    onError = Brand.Ink,
    errorContainer = Color(0xFF3A1618),
    onErrorContainer = Color(0xFFFECACA),
    inverseSurface = Brand.TextPrimary,
    inverseOnSurface = Brand.Background,
    scrim = Color(0xCC000000),
)

/** The existing light theme is preserved, re-tinted with the brand (ADR-0019). */
internal val LightColors = lightColorScheme(
    primary = Color(0xFFC93A27),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1DB),
    onPrimaryContainer = Color(0xFF410A03),
    secondary = Color(0xFF6343CF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAE2FF),
    onSecondaryContainer = Color(0xFF22105F),
    tertiary = Color(0xFF9A4B00),
    onTertiary = Color.White,
    background = Color(0xFFFAF7F5),
    onBackground = Color(0xFF18181B),
    surface = Color.White,
    onSurface = Color(0xFF18181B),
    surfaceVariant = Color(0xFFF1ECEA),
    onSurfaceVariant = Color(0xFF52525B),
    surfaceContainerLow = Color(0xFFF7F3F1),
    surfaceContainer = Color(0xFFF3EEEC),
    surfaceContainerHigh = Color(0xFFEDE8E6),
    outline = Color(0xFFD8D2CF),
    outlineVariant = Color(0xFFE7E1DE),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

/** Tokens Material 3 has no slot for. Read them with `MeshTalkTheme.colors`. */
@Immutable
data class MeshTalkColors(
    val success: Color,
    val warning: Color,
    val accent: Color,
    val primaryVariant: Color,
    val onAccentFill: Color,
    val primaryGradient: Brush,
    val heroGradient: Brush,
)

internal val DarkExtended = MeshTalkColors(
    success = Brand.Success,
    warning = Brand.Warning,
    accent = Brand.Accent,
    primaryVariant = Brand.PrimaryVariant,
    onAccentFill = Brand.Ink,
    primaryGradient = Brush.horizontalGradient(listOf(Brand.Primary, Brand.PrimaryVariant)),
    heroGradient = Brush.verticalGradient(listOf(Color(0xFF2A1A22), Brand.Background)),
)

internal val LightExtended = MeshTalkColors(
    success = Color(0xFF15803D),
    warning = Color(0xFFA16207),
    accent = Color(0xFFC2410C),
    primaryVariant = Color(0xFFAE2F1E),
    onAccentFill = Color.White,
    primaryGradient = Brush.horizontalGradient(listOf(Color(0xFFC93A27), Color(0xFFAE2F1E))),
    heroGradient = Brush.verticalGradient(listOf(Color(0xFFFFE9E4), Color(0xFFFAF7F5))),
)

val LocalMeshTalkColors = staticCompositionLocalOf { DarkExtended }

/** Stable avatar tints, picked by a hash of the peer id (no photos exist in this app). */
internal val AvatarPalette = listOf(
    Color(0xFFFF6B57), Color(0xFFA78BFA), Color(0xFFFFB86B),
    Color(0xFF34D399), Color(0xFF60A5FA), Color(0xFFF472B6),
)
