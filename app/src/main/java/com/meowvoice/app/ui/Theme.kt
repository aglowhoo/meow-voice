package com.meowvoice.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.meowvoice.app.R

/** 色は res/values/colors.xml と values-night（画面の見本の色） */
@Immutable
data class VoiceColors(
    val background: Color,
    val card: Color,
    val text: Color,
    val textSub: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val line: Color,
    val strong: Color,
    val onStrong: Color,
    val snack: Color,
    val snackAction: Color,
    val recordDot: Color,
)

/** 字は Meow Note・Meow Task と同じ。細い字だけなので、太字は指定しない */
val GenInterface = FontFamily(Font(R.font.gen_interface_jp_light, FontWeight.Light))

private val typography = Typography().run {
    fun TextStyle.g() = copy(fontFamily = GenInterface)
    Typography(
        displayLarge = displayLarge.g(), displayMedium = displayMedium.g(), displaySmall = displaySmall.g(),
        headlineLarge = headlineLarge.g(), headlineMedium = headlineMedium.g(), headlineSmall = headlineSmall.g(),
        titleLarge = titleLarge.g(), titleMedium = titleMedium.g(), titleSmall = titleSmall.g(),
        bodyLarge = bodyLarge.g(), bodyMedium = bodyMedium.g(), bodySmall = bodySmall.g(),
        labelLarge = labelLarge.g(), labelMedium = labelMedium.g(), labelSmall = labelSmall.g(),
    )
}

val LocalColors = staticCompositionLocalOf<VoiceColors> { error("VoiceTheme の外") }

/** 明るい・暗いは、アプリの設定を [com.meowvoice.app.MeowApp.applyTheme] が端末の設定に重ねてある */
@Composable
fun VoiceTheme(content: @Composable () -> Unit) {
    val c = VoiceColors(
        background = colorResource(R.color.bg),
        card = colorResource(R.color.card),
        text = colorResource(R.color.text),
        textSub = colorResource(R.color.text_sub),
        accent = colorResource(R.color.accent),
        onAccent = colorResource(R.color.on_accent),
        accentSoft = colorResource(R.color.accent_soft),
        line = colorResource(R.color.line),
        strong = colorResource(R.color.strong),
        onStrong = colorResource(R.color.on_strong),
        snack = colorResource(R.color.snack_bg),
        snackAction = colorResource(R.color.snack_action),
        recordDot = colorResource(R.color.record_dot),
    )
    val base = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.accentSoft,
        onPrimaryContainer = c.accent,
        background = c.background,
        onBackground = c.text,
        surface = c.card,
        onSurface = c.text,
        onSurfaceVariant = c.textSub,
        surfaceContainer = c.card,
        surfaceContainerHigh = c.card,
        surfaceContainerHighest = c.card,
        outline = c.line,
    )
    CompositionLocalProvider(LocalColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
