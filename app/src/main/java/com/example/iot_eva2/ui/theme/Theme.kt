package com.example.iot_eva2.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = AzulBotones,
    onPrimary = SurfaceWhite,
    secondary = AzulOscuro,
    onSecondary = SurfaceWhite,
    tertiary = VerdeExito,
    background = FondoOffWhite,
    surface = SurfaceWhite,
    onBackground = TextoPrincipal,
    onSurface = TextoPrincipal,
    surfaceVariant = FondoOffWhite,
    onSurfaceVariant = TextoSecundario,
    outline = BordeSuave
)

@Composable
fun IoTeva2Theme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = CelesteCabecera.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        content = content
    )
}
