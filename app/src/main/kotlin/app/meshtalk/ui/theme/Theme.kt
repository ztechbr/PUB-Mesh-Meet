package app.meshtalk.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * ADR-0019: brand colour schemes (dark is the primary identity), bundled typography and shapes.
 * Dynamic system colour was removed because it replaced the brand. The app still follows the
 * system light/dark setting, as before.
 */
@Composable
fun MeshTalkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMeshTalkColors provides if (darkTheme) DarkExtended else LightExtended) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = MeshTalkTypography,
            shapes = MeshTalkShapes,
            content = content,
        )
    }
}

object MeshTalkTheme {
    val colors: MeshTalkColors
        @Composable @ReadOnlyComposable
        get() = LocalMeshTalkColors.current
}
