package vn.notplayer.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object Palette {
    val Bg = Color(0xFF0E0F13)
    val Surface = Color(0xFF181A21)
    val Surface2 = Color(0xFF22252E)
    val Line = Color(0xFF262933)
    val Track = Color(0xFF3A3E4A)
    val Text = Color(0xFFF4F4F6)
    val Soft = Color(0xFFD5D7DF)
    val Muted = Color(0xFFA3A7B5)
    val Accent = Color(0xFFFF7A59)
    val OnAccent = Color(0xFF1A0E0A)
    val Mint = Color(0xFF6EE7B7)
    val MintBg = Color(0xFF13261F)
    val MintSoft = Color(0xFFB9D9CB)
    val Tints = listOf(
        Color(0xFF4A3566), Color(0xFF1F4E5A), Color(0xFF5C3A2E),
        Color(0xFF2E4A35), Color(0xFF2B3A67), Color(0xFF6B3346)
    )
}

@Composable
fun NotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Accent,
            onPrimary = Palette.OnAccent,
            secondary = Palette.Mint,
            background = Palette.Bg,
            onBackground = Palette.Text,
            surface = Palette.Bg,
            onSurface = Palette.Text,
            surfaceVariant = Palette.Surface,
            onSurfaceVariant = Palette.Muted,
            outline = Palette.Line
        ),
        content = content
    )
}

/** Line icons drawn from SVG path data (24×24 grid). */
object Ic {
    private fun icon(name: String, vararg paths: String, filled: Boolean = false, width: Float = 2f): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        for (d in paths) {
            b.addPath(
                pathData = addPathNodes(d),
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = if (filled) null else SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
        return b.build()
    }

    val Home by lazy { icon("home", "M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z") }
    val Search by lazy { icon("search", "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z", "M20 20l-3.5-3.5") }
    val Library by lazy { icon("library", "M5 4v16", "M10 4v16", "M15 4l5 16") }
    val Settings by lazy {
        icon(
            "settings",
            "M4 6h9", "M19 6h1", "M4 12h3", "M11 12h9", "M4 18h11", "M19 18h1",
            "M16 3.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z",
            "M9 9.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z",
            "M17 15.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z"
        )
    }
    val Play by lazy { icon("play", "M8 5v14l11-7z", filled = true) }
    val Pause by lazy { icon("pause", "M7 5h3.2v14H7z", "M13.8 5H17v14h-3.2z", filled = true) }
    val Next by lazy { icon("next", "M5 5v14l10-7z", "M16.5 5h2.5v14h-2.5z", filled = true) }
    val Prev by lazy { icon("prev", "M19 5v14L9 12z", "M5 5h2.5v14H5z", filled = true) }
    val Shuffle by lazy { icon("shuffle", "M16 3h5v5", "M4 20L21 3", "M21 16v5h-5", "M15 15l6 6", "M4 4l5 5") }
    val Repeat by lazy { icon("repeat", "M17 2l4 4-4 4", "M3 11V9a3 3 0 0 1 3-3h15", "M7 22l-4-4 4-4", "M21 13v2a3 3 0 0 1-3 3H3") }
    val RepeatOne by lazy { icon("repeat_one", "M17 2l4 4-4 4", "M3 11V9a3 3 0 0 1 3-3h15", "M7 22l-4-4 4-4", "M21 13v2a3 3 0 0 1-3 3H3", "M11 10.5l1.5-1v5") }
    val Back by lazy { icon("back", "M15 18l-6-6 6-6") }
    val Down by lazy { icon("down", "M6 9l6 6 6-6") }
    val Chevron by lazy { icon("chevron", "M9 18l6-6-6-6") }
    val Shield by lazy { icon("shield", "M12 3L5 6v5c0 4.5 3 8.5 7 10 4-1.5 7-5.5 7-10V6z", "M9 12l2 2 4-4") }
    val Moon by lazy { icon("moon", "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z") }
    val Timer by lazy { icon("timer", "M12 5a8 8 0 1 0 0 16a8 8 0 1 0 0-16z", "M12 9v4l2 2", "M9 2h6") }
    val Close by lazy { icon("close", "M6 6l12 12", "M18 6L6 18") }
    val Note by lazy {
        icon(
            "note", "M9 18V5l11-2v13",
            "M6 15a3 3 0 1 0 0 6a3 3 0 1 0 0-6z",
            "M17 13a3 3 0 1 0 0 6a3 3 0 1 0 0-6z",
            width = 2.2f
        )
    }
    val Vinyl by lazy {
        icon(
            "vinyl",
            "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z",
            "M12 9.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z",
            width = 1.2f
        )
    }
    val Headphones by lazy { icon("headphones", "M3 18v-6a9 9 0 0 1 18 0v6", "M21 19a2 2 0 0 1-2 2h-1v-6h3z", "M3 19a2 2 0 0 0 2 2h1v-6H3z") }
    val Download by lazy { icon("download", "M12 4v11", "M7 10l5 5 5-5", "M5 20h14") }
    val Fill by lazy { icon("fill", "M17 17L7 7", "M7 15V7h8") }
    val Check by lazy { icon("check", "M5 12.5l4.5 4.5L19 7") }
    val Plus by lazy { icon("plus", "M12 5v14", "M5 12h14") }
    val Retry by lazy { icon("retry", "M20 11a8 8 0 1 0-2.3 5.7", "M20 4v7h-7") }
    val Infinity by lazy { icon("autoplay", "M4 6h10", "M4 12h10", "M4 18h6", "M15 15v6l5-3z") }
    val Trash by lazy { icon("trash", "M4 7h16", "M10 11v6", "M14 11v6", "M6 7l1 13h10l1-13", "M9 7V4h6v3") }
}
