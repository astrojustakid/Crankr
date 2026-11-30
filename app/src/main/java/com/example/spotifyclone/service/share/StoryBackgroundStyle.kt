package com.example.spotifyclone.service.share

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.spotifyclone.theme.Background
import com.example.spotifyclone.theme.HomeTopGlow
import com.example.spotifyclone.theme.Primary
import com.example.spotifyclone.theme.PrimaryDark

enum class StoryBackgroundStyle(val displayName: String) {
    GLASS_BLUR("Glass Cover"),
    GRADIENT_DOMINANT("Gradien Cover"),
    SOLID_DOMINANT("Warna Dominan"),
    GRADIENT_CRANKR("Tema Crankr"),
    SOLID_BLACK("OLED Hitam")
}

data class StoryColorPalette(
    val dominantColor: Color = Color(0xFFE50914),
    val secondaryColor: Color = Color(0xFF1A1A20),
    val dominantColorInt: Int = android.graphics.Color.parseColor("#E50914"),
    val themeAccentColor: Color = Primary,
    val themeBackgroundColor: Color = Background,
    val themeGlowColor: Color = HomeTopGlow
) {
    val pitchBlackColor: Color = Color(0xFF050608)
    val pitchBlackInt: Int = android.graphics.Color.parseColor("#050608")
    val themeAccentInt: Int get() = themeAccentColor.toArgb()
    val themeBackgroundInt: Int get() = themeBackgroundColor.toArgb()
    val themeGlowInt: Int get() = themeGlowColor.toArgb()
    val themeDarkAccentInt: Int get() = PrimaryDark.toArgb()

    fun getBrush(style: StoryBackgroundStyle): Brush {
        return when (style) {
            StoryBackgroundStyle.GLASS_BLUR -> Brush.verticalGradient(
                listOf(dominantColor.copy(alpha = 0.72f), pitchBlackColor)
            )
            StoryBackgroundStyle.SOLID_BLACK -> Brush.linearGradient(
                listOf(pitchBlackColor, pitchBlackColor)
            )
            StoryBackgroundStyle.SOLID_DOMINANT -> Brush.linearGradient(
                listOf(dominantColor, dominantColor)
            )
            StoryBackgroundStyle.GRADIENT_DOMINANT -> Brush.verticalGradient(
                listOf(dominantColor, pitchBlackColor)
            )
            StoryBackgroundStyle.GRADIENT_CRANKR -> Brush.verticalGradient(
                listOf(themeAccentColor.copy(alpha = 0.75f), themeGlowColor, themeBackgroundColor)
            )
        }
    }

    fun createAndroidPaint(style: StoryBackgroundStyle, width: Float, height: Float): Paint {
        return Paint().apply {
            isAntiAlias = true
            when (style) {
                StoryBackgroundStyle.GLASS_BLUR,
                StoryBackgroundStyle.GRADIENT_DOMINANT -> {
                    shader = LinearGradient(
                        0f, 0f, 0f, height,
                        intArrayOf(dominantColorInt, pitchBlackInt),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                StoryBackgroundStyle.SOLID_BLACK -> {
                    color = pitchBlackInt
                    shader = null
                }
                StoryBackgroundStyle.SOLID_DOMINANT -> {
                    color = dominantColorInt
                    shader = null
                }
                StoryBackgroundStyle.GRADIENT_CRANKR -> {
                    shader = LinearGradient(
                        0f, 0f, 0f, height,
                        intArrayOf(themeDarkAccentInt, themeGlowInt, themeBackgroundInt),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            }
        }
    }
}
