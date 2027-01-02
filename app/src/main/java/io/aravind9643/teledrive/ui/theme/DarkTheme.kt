package io.aravind9643.teledrive.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import io.aravind9643.core.ui.theme.CoreTheme
import io.aravind9643.core.ui.theme.ThemeMode
import io.aravind9643.core.ui.theme.ThemeSettings

/** The look the person chose, for the screens that put a theme of their own on top. */
val LocalThemeSettings = staticCompositionLocalOf { ThemeSettings() }

/** Photos and videos look best on dark, so the viewer and editor are dark whatever the rest is. Black stays black. */
@Composable
fun DarkTheme(content: @Composable () -> Unit) {
    val settings = LocalThemeSettings.current
    CoreTheme(if (settings.mode == ThemeMode.AMOLED) settings else settings.copy(mode = ThemeMode.DARK), dark = true, content = content)
}
