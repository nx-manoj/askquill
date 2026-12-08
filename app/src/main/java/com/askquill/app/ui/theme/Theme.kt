package com.askquill.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val QuillColorScheme = lightColorScheme(
    primary = QuillIndigoStart,
    onPrimary = QuillSurface,
    secondary = QuillCoral,
    onSecondary = QuillSurface,
    tertiary = QuillEmerald,
    background = QuillBg,
    onBackground = QuillInk,
    surface = QuillSurface,
    onSurface = QuillInk,
    surfaceVariant = QuillQuoteBg,
    onSurfaceVariant = QuillInkSecondary
)

@Composable
fun AskQuillTheme(styleSystemBars: Boolean = true, content: @Composable () -> Unit) {
    val view = LocalView.current
    if (styleSystemBars && !view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = QuillBg.toArgb()
            window.navigationBarColor = QuillBg.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = QuillColorScheme,
        typography = QuillTypography,
        content = content
    )
}
