package com.prismos.launcher

import android.content.Context
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

data class OsTheme(
    val title: String,
    val top: Color,
    val bottom: Color,
    val surface: Color,
    val accent: Color,
    val iconShape: Shape,
    val widgetShape: Shape,
    val font: FontFamily,
    val damping: Float,
    val stiffness: Float,
    val saturation: Float = 1f,
    val folders: Boolean = false,
    val shelf: Boolean = false,
    val reach: Boolean = false
)

object OsThemes {
    val all = listOf(
        OsTheme("Dot Matrix", Color.Black, Color(0xFF0D0D0D), Color(0x1FFFFFFF), Color(0xFFD71921),
            CircleShape, RoundedCornerShape(24.dp), FontFamily.Monospace, 0.82f, 1400f, saturation = 0f),
        OsTheme("Hyper Flow", Color(0xFF14285A), Color(0xFF3B1D60), Color(0x30FFFFFF), Color(0xFFFF8A3D),
            RoundedCornerShape(28), CircleShape, FontFamily.SansSerif, 0.45f, 380f, folders = true),
        OsTheme("Chroma", Color(0xFF00463F), Color(0xFF102A43), Color(0x28FFFFFF), Color(0xFF35E0A1),
            RoundedCornerShape(36), RoundedCornerShape(28.dp), FontFamily.SansSerif, 0.72f, 600f,
            saturation = 1.3f, shelf = true),
        OsTheme("Reach One", Color(0xFF05070C), Color(0xFF172033), Color(0x26FFFFFF), Color(0xFF6EA8FF),
            RoundedCornerShape(40), RoundedCornerShape(32.dp), FontFamily.Default, 0.8f, 500f, reach = true)
    )
}

/** Swapping themes only changes state; the app list and icon cache are untouched. */
class ThemeEngine(context: Context) {
    private val prefs = context.getSharedPreferences("prism", Context.MODE_PRIVATE)
    var current by mutableStateOf(
        OsThemes.all.firstOrNull { it.title == prefs.getString("theme", null) } ?: OsThemes.all.first()
    )
        private set

    fun select(theme: OsTheme) {
        current = theme
        prefs.edit().putString("theme", theme.title).apply()
    }
}
