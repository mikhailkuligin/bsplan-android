package ru.dsh.vidno.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import ru.dsh.vidno.R

val Onest = FontFamily(
    Font(R.font.onest_regular, FontWeight.Normal),
    Font(R.font.onest_medium, FontWeight.Medium),
    Font(R.font.onest_semibold, FontWeight.SemiBold),
    Font(R.font.onest_bold, FontWeight.Bold),
    Font(R.font.onest_extrabold, FontWeight.ExtraBold),
)

@Immutable
data class VidnoColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val ink2: Color,
    val muted: Color,
    val faint: Color,
    val line: Color,
    val lineSoft: Color,
    val lineStrong: Color,
    val accent: Color,
    val accentText: Color,
    val accentSoft: Color,
    val accentSoft2: Color,
    val accentShadow: Color,
    val weekend: Color,
    val weekendSoft: Color,
    val todayBg: Color,
    val todayBorder: Color,
    val sheet: Color,
    val scrim: Color,
    val controlTrack: Color,
    val controlThumb: Color,
    val switchOff: Color,
    val hover: Color,
    val toastBg: Color,
    val toastInk: Color,
    val art: Color,
    val success: Color,
    val error: Color,
)

val LightVidnoColors = VidnoColors(
    isDark = false,
    bg = Color(0xFFF1F4F9),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF4F6FA),
    ink = Color(0xFF151B2B),
    ink2 = Color(0xFF3C475B),
    muted = Color(0xFF5F6C82),
    faint = Color(0xFF637086),
    line = Color(0xFFE6EAF1),
    lineSoft = Color(0xFFEDF0F5),
    lineStrong = Color(0xFFD2D9E5),
    accent = Color(0xFF2C63E8),
    accentText = Color(0xFF2458D2),
    accentSoft = Color(0xFFE8EFFF),
    accentSoft2 = Color(0xFFF2F6FF),
    accentShadow = Color(0x472C61E8),
    weekend = Color(0xFFBF3550),
    weekendSoft = Color(0xFFFBEEF1),
    todayBg = Color(0x102E63E8),
    todayBorder = Color(0x262E63E8),
    sheet = Color(0xFFFAFBFE),
    scrim = Color(0x6E0D1523),
    controlTrack = Color(0xFFEDF1F7),
    controlThumb = Color(0xFFFFFFFF),
    switchOff = Color(0xFFD5DCE8),
    hover = Color(0x0A1D386A),
    toastBg = Color(0xFF182131),
    toastInk = Color(0xFFF6F8FC),
    art = Color(0xFFDDE8FF),
    success = Color(0xFF17805C),
    error = Color(0xFFB3263F),
)

val DarkVidnoColors = VidnoColors(
    isDark = true,
    bg = Color(0xFF0C1119),
    surface = Color(0xFF19212E),
    surface2 = Color(0xFF1F2A3A),
    ink = Color(0xFFF2F5FA),
    ink2 = Color(0xFFCED7E7),
    muted = Color(0xFF96A3B9),
    faint = Color(0xFF7C8AA0),
    line = Color(0xFF273244),
    lineSoft = Color(0xFF222C3B),
    lineStrong = Color(0xFF3A4860),
    accent = Color(0xFF3C6EE6),
    accentText = Color(0xFF91B2FF),
    accentSoft = Color(0x2B567FF5),
    accentSoft2 = Color(0x16567FF5),
    accentShadow = Color(0x662043CF),
    weekend = Color(0xFFFF8DA0),
    weekendSoft = Color(0x22FF7992),
    todayBg = Color(0x1F5B84F8),
    todayBorder = Color(0x387398FF),
    sheet = Color(0xFF151C27),
    scrim = Color(0xA803060B),
    controlTrack = Color(0xFF0F1620),
    controlThumb = Color(0xFF27354B),
    switchOff = Color(0xFF354257),
    hover = Color(0x0CFFFFFF),
    toastBg = Color(0xFFE8EEF9),
    toastInk = Color(0xFF121926),
    art = Color(0xFF253655),
    success = Color(0xFF54C9A0),
    error = Color(0xFFFF8FA0),
)

val LocalVidnoColors = staticCompositionLocalOf { LightVidnoColors }

object VidnoShapes {
    val week = RoundedCornerShape(22.dp)
    val week2 = RoundedCornerShape(24.dp)
    val week4 = RoundedCornerShape(19.dp)
    val card = RoundedCornerShape(20.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val field = RoundedCornerShape(17.dp)
    val form = RoundedCornerShape(18.dp)
    val segment = RoundedCornerShape(15.dp)
    val chip = RoundedCornerShape(6.dp)
    val chip2 = RoundedCornerShape(8.dp)
    val chip4 = RoundedCornerShape(5.dp)
    val rail = RoundedCornerShape(15.dp)
    val pill = RoundedCornerShape(100.dp)
}

object VidnoText {
    val titleUpcoming = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Bold, fontSize = 29.sp, lineHeight = 34.sp,
        letterSpacing = (-0.045 * 29).sp,
    )
    val titleRange = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 31.sp,
        letterSpacing = (-0.043 * 26).sp,
    )
    val sheetTitle = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 25.sp,
        letterSpacing = (-0.035 * 21).sp,
    )
    val sheetTitleDay = sheetTitle.copy(fontSize = 25.sp, lineHeight = 29.sp)
    val eventTitleDetail = sheetTitle.copy(fontSize = 24.sp, lineHeight = 28.sp)
    val rowTitle = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight(650), fontSize = 14.5.sp, lineHeight = 19.sp,
        letterSpacing = (-0.022 * 14.5).sp,
    )
    val rowSub = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, lineHeight = 15.sp,
    )
    val groupTitle = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp,
        letterSpacing = (-0.02 * 14).sp,
    )
    val meta = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 16.sp,
    )
    val overline = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp,
        letterSpacing = 0.078.sp * 10,
    )
    val body = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp,
    )
    val small = TextStyle(
        fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, lineHeight = 15.sp,
    )
}

private fun baseScheme(c: VidnoColors): ColorScheme {
    return if (c.isDark) {
        darkColorScheme(
            primary = c.accent, onPrimary = Color.White, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentText,
            background = c.bg, onBackground = c.ink, surface = c.surface, onSurface = c.ink,
            surfaceVariant = c.surface2, onSurfaceVariant = c.ink2, outline = c.lineStrong,
            error = c.error, onError = Color.White, secondaryContainer = c.accentSoft, onSecondaryContainer = c.accentText,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surface2, surfaceContainerHighest = c.surface2,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = Color.White, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentText,
            background = c.bg, onBackground = c.ink, surface = c.surface, onSurface = c.ink,
            surfaceVariant = c.surface2, onSurfaceVariant = c.ink2, outline = c.lineStrong,
            error = c.error, onError = Color.White, secondaryContainer = c.accentSoft, onSecondaryContainer = c.accentText,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surface2, surfaceContainerHighest = c.surface2,
        )
    }
}

@Composable
fun VidnoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkVidnoColors else LightVidnoColors
    val typography = Typography(
        bodyLarge = VidnoText.body.copy(color = colors.ink),
        bodyMedium = VidnoText.small.copy(color = colors.ink),
        bodySmall = VidnoText.small.copy(fontSize = 10.5.sp, color = colors.muted),
        labelLarge = VidnoText.small.copy(fontWeight = FontWeight.SemiBold, color = colors.ink),
        labelMedium = VidnoText.small.copy(fontSize = 10.5.sp, color = colors.muted),
        titleLarge = VidnoText.sheetTitle.copy(color = colors.ink),
        titleMedium = VidnoText.groupTitle.copy(color = colors.ink),
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalVidnoColors provides colors) {
        MaterialTheme(
            colorScheme = baseScheme(colors),
            typography = typography,
            shapes = MaterialTheme.shapes.copy(
                medium = VidnoShapes.field,
                large = VidnoShapes.card,
                extraLarge = VidnoShapes.sheet,
            ),
            content = content,
        )
    }
}

@Composable
fun vidnoColors(): VidnoColors = LocalVidnoColors.current

@Composable
fun VidnoIcon(
    @DrawableRes id: Int,
    modifier: Modifier = Modifier,
    tint: Color = vidnoColors().ink2,
    size: Dp = 20.dp,
    contentDescription: String? = null,
) {
    Icon(
        painter = painterResource(id),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}

fun TextStyle.withColor(color: Color): TextStyle = copy(color = color)

fun TextStyle.withSize(size: TextUnit, lineHeight: TextUnit = size * 1.2f): TextStyle =
    copy(fontSize = size, lineHeight = lineHeight)
