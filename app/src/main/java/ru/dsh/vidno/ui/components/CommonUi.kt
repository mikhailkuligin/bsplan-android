package ru.dsh.vidno.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import ru.dsh.vidno.R
import ru.dsh.vidno.data.CalendarEvent
import ru.dsh.vidno.ui.theme.Onest
import ru.dsh.vidno.ui.theme.VidnoColors
import ru.dsh.vidno.ui.theme.VidnoIcon
import ru.dsh.vidno.ui.theme.VidnoShapes
import ru.dsh.vidno.ui.theme.VidnoText
import ru.dsh.vidno.ui.theme.vidnoColors
import kotlin.math.roundToInt

enum class CircleButtonStyle { SURFACE, ACCENT, SOFT, PLAIN }

@Composable
fun CircleIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: CircleButtonStyle = CircleButtonStyle.SURFACE,
    enabled: Boolean = true,
    showDot: Boolean = false,
    buttonSize: Dp = 34.dp,
    iconSize: Dp = 18.dp,
) {
    val c = vidnoColors()
    val background = when (style) {
        CircleButtonStyle.SURFACE -> c.surface
        CircleButtonStyle.ACCENT -> c.accent
        CircleButtonStyle.SOFT -> c.surface2
        CircleButtonStyle.PLAIN -> Color.Transparent
    }
    val foreground = when (style) {
        CircleButtonStyle.ACCENT -> Color.White
        CircleButtonStyle.SOFT, CircleButtonStyle.PLAIN -> c.ink2
        CircleButtonStyle.SURFACE -> c.ink2
    }
    Box(
        modifier = modifier
            .size(buttonSize + 10.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(background)
                .then(
                    if (style == CircleButtonStyle.SURFACE) {
                        Modifier.border(1.dp, c.line, CircleShape)
                    } else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            VidnoIcon(
                id = icon,
                tint = if (enabled) foreground else foreground.copy(alpha = .4f),
                size = iconSize,
                contentDescription = contentDescription,
            )
            if (showDot) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-2).dp, y = 2.dp)
                        .size(6.dp)
                        .background(c.accent, CircleShape)
                        .border(2.dp, background, CircleShape),
                )
            }
        }
    }
}

@Composable
fun Topline(
    showSettingsDot: Boolean,
    onSettings: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = vidnoColors()
    Row(
        modifier = modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Календарь",
            color = c.accentText,
            fontFamily = Onest,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight(650),
            letterSpacing = (-0.13).sp,
        )
        Spacer(Modifier.weight(1f))
        CircleIconButton(
            icon = R.drawable.ic_sliders,
            contentDescription = "Настройки виджета",
            onClick = onSettings,
            showDot = showSettingsDot,
        )
        CircleIconButton(
            icon = R.drawable.ic_plus,
            contentDescription = "Новое событие",
            onClick = onAdd,
            style = CircleButtonStyle.ACCENT,
        )
    }
}

@Composable
fun SheetHandle() {
    val c = vidnoColors()
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 36.dp, height = 4.dp)
                .background(c.lineStrong.copy(alpha = .8f), RoundedCornerShape(100)),
        )
    }
}

fun Modifier.vidnoAmbientBackground(c: VidnoColors): Modifier = this
    .background(c.bg)
    .drawBehind {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.accent.copy(alpha = if (c.isDark) .13f else .10f), Color.Transparent),
                center = Offset(size.width * 1.0f, size.height * .05f),
                radius = size.width * .95f,
            ),
            radius = size.width * .95f,
            center = Offset(size.width * 1.0f, size.height * .05f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.weekendSoft.copy(alpha = if (c.isDark) .45f else .7f), Color.Transparent),
                center = Offset(size.width * .02f, size.height * 1.0f),
                radius = size.width * .7f,
            ),
            radius = size.width * .7f,
            center = Offset(size.width * .02f, size.height * 1.0f),
        )
    }

fun eventBaseColor(event: CalendarEvent, c: VidnoColors): Color {
    val argb = event.colorArgb
    val base = Color(argb)
    return if (c.isDark) lerp(base, Color.White, .12f) else base
}

fun eventColorArgbAdjusted(event: CalendarEvent, c: VidnoColors): Int {
    val base = eventBaseColor(event, c)
    return android.graphics.Color.argb(
        (base.alpha * 255).roundToInt(),
        (base.red * 255).roundToInt(),
        (base.green * 255).roundToInt(),
        (base.blue * 255).roundToInt(),
    )
}

fun eventInk(event: CalendarEvent, c: VidnoColors): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(eventColorArgbAdjusted(event, c), hsl)
    if (c.isDark) {
        hsl[1] = (hsl[1] * .72f).coerceIn(0f, .75f)
        hsl[2] = hsl[2].coerceAtLeast(.72f)
    } else {
        hsl[1] = (hsl[1] * .90f).coerceIn(0f, .88f)
        hsl[2] = hsl[2].coerceAtMost(.43f)
    }
    return Color(ColorUtils.HSLToColor(hsl))
}

fun eventTint(event: CalendarEvent, c: VidnoColors): Color =
    eventBaseColor(event, c).copy(alpha = if (c.isDark) .20f else .11f)

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val c = vidnoColors()
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = c.faint,
        fontFamily = Onest,
        fontSize = 9.5.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
    )
}

@Composable
fun SmallPill(text: String, modifier: Modifier = Modifier, background: Color? = null, foreground: Color? = null) {
    val c = vidnoColors()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100))
            .background(background ?: c.accentSoft)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = foreground ?: c.accentText,
            fontFamily = Onest,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight(650),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: Int? = null,
) {
    val c = vidnoColors()
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(VidnoShapes.field)
            .background(if (enabled) c.accent else c.accent.copy(alpha = .45f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (leadingIcon != null) {
                VidnoIcon(leadingIcon, tint = Color.White, size = 17.dp)
            }
            Text(
                text = text,
                color = Color.White,
                fontFamily = Onest,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.13).sp,
            )
        }
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color? = null,
) {
    val c = vidnoColors()
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = (color ?: c.muted).copy(alpha = if (enabled) 1f else .42f),
            fontFamily = Onest,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun SoftDivider(modifier: Modifier = Modifier, inset: Dp = 12.dp) {
    val c = vidnoColors()
    Box(modifier.fillMaxWidth().padding(horizontal = inset).height(1.dp).background(c.lineSoft))
}

fun Modifier.ifTrue(condition: Boolean, block: Modifier.() -> Modifier): Modifier =
    if (condition) block() else this
