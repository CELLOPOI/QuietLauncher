@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.quietlauncher.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.animation.ValueAnimator
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay

internal class Palette(dark: Boolean) {
    private val night = dark
    private fun color(day: Long, nightColor: Long) = Color(if (night) nightColor else day)

    val bg = color(0xFFF2F3F5, 0xFF0B0C0E)
    val card = color(0xFFFFFFFF, 0xFF1C1D20)
    val sheet = color(0xFFFFFFFF, 0xFF26282C)
    val fill = color(0xFFE6E8EC, 0xFF2C2E33)
    val pressed = color(0xFFECEEF2, 0xFF2A2C31)
    val locate = color(0xFFE3F3F0, 0xFF173330)
    val line = color(0xFFEBECEF, 0xFF2C2E33)
    val split = color(0xFFD5D8DF, 0xFF3D4047)
    val text = color(0xFF111315, 0xFFF3F4F6)
    val secondary = color(0xFF6E737B, 0xFF989EA8)
    val disabled = color(0xFFAEB3BC, 0xFF5C616B)
    val accent = color(0xFF0F6E66, 0xFF3CC7BA)
    val soft = color(0xFFDFF2F0, 0xFF183835)
    val off = color(0xFFD9DCE2, 0xFF3A3D45)
    val warn = color(0xFFC87A19, 0xFFF0AD4E)
    val danger = color(0xFFD92D20, 0xFFF97066)
}

internal val LocalPalette = staticCompositionLocalOf { Palette(false) }
internal val colors: Palette @Composable get() = LocalPalette.current
internal val margin @Composable get() = if (LocalConfiguration.current.screenWidthDp < 340) 12.dp else 16.dp
internal val LocalTarget = compositionLocalOf { "" }

internal fun style(size: Float = 16f, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = (size + if (size >= 16f) 6 else 5).sp,
        fontWeight = weight, fontFeatureSettings = "tnum")

@Composable
internal fun Label(
    text: String, modifier: Modifier = Modifier, color: Color = colors.text, size: Float = 16f,
    weight: FontWeight = FontWeight.Normal, lines: Int = Int.MAX_VALUE, center: Boolean = false,
) {
    Text(text, modifier, color = color, style = style(size, weight), maxLines = lines,
        overflow = TextOverflow.Ellipsis, textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

internal enum class Mark { Desktop, Drawer, Folder, Search, Look, Home, Next, Back, Down, Up, Tick, Handle }

@Composable
internal fun Glyph(mark: Mark, color: Color = colors.secondary, side: Int = 20) {
    Canvas(Modifier.size(side.dp)) {
        scale(size.width / 24, pivot = Offset.Zero) {
            val pen = Stroke(if (side <= 15) 2.2f else 1.6f, cap = StrokeCap.Round)
            fun line(x: Float, y: Float, u: Float, v: Float) =
                drawLine(color, Offset(x, y), Offset(u, v), pen.width, StrokeCap.Round)
            fun box(x: Float, y: Float, w: Float, h: Float, radius: Float) =
                drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(radius), style = pen)
            when (mark) {
                Mark.Desktop -> {
                    box(4f, 3f, 16f, 18f, 2.5f)
                    box(7f, 6.5f, 4.5f, 4.5f, 1f)
                    line(7.5f, 17.5f, 16.5f, 17.5f)
                }
                Mark.Drawer -> {
                    repeat(6) {
                        drawCircle(color, 1.5f, Offset(7.5f + it % 3 * 4.5f, 7.5f + it / 3 * 4.5f), style = pen)
                    }
                    line(8.5f, 18f, 12f, 16f)
                    line(12f, 16f, 15.5f, 18f)
                }
                Mark.Folder -> {
                    box(3.5f, 7.5f, 17f, 12f, 2f)
                    line(4f, 8f, 4f, 5.5f)
                    line(4f, 5.5f, 10f, 5.5f)
                    line(10f, 5.5f, 12f, 7.5f)
                }
                Mark.Search -> {
                    drawCircle(color, 6.5f, Offset(10.5f, 10.5f), style = pen)
                    line(15.5f, 15.5f, 20f, 20f)
                }
                Mark.Look -> repeat(4) {
                    box(4f + it % 2 * 9.2f, 4f + it / 2 * 9.2f, 6.8f, 6.8f, if (it in 1..2) 3.4f else 1.8f)
                }
                Mark.Home -> {
                    line(4f, 10.5f, 12f, 4f)
                    line(12f, 4f, 20f, 10.5f)
                    line(6.5f, 9.5f, 6.5f, 19.5f)
                    line(6.5f, 19.5f, 17.5f, 19.5f)
                    line(17.5f, 19.5f, 17.5f, 9.5f)
                }
                Mark.Back, Mark.Next -> {
                    val x = if (mark == Mark.Back) 15f else 9f
                    line(x, 6f, 24 - x, 12f)
                    line(x, 18f, 24 - x, 12f)
                }
                Mark.Down, Mark.Up -> {
                    val y = if (mark == Mark.Up) 15f else 9f
                    line(6f, y, 12f, 24 - y)
                    line(18f, y, 12f, 24 - y)
                }
                Mark.Tick -> {
                    line(4f, 12f, 9f, 17f)
                    line(9f, 17f, 20f, 6f)
                }
                Mark.Handle -> repeat(3) { line(4f, 7f + it * 5, 20f, 7f + it * 5) }
            }
        }
    }
}

@Composable
internal fun Group(title: String = "", footer: String = "", content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (title.isNotEmpty()) Heading(title)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.card), content = content)
        if (footer.isNotEmpty()) Footer(footer)
    }
}

@Composable
internal fun Heading(text: String) =
    Label(text, Modifier.padding(start = 14.dp, bottom = 5.dp), colors.secondary, 13f, FontWeight.Medium)

@Composable
internal fun Footer(text: String) =
    Label(text, Modifier.padding(start = 14.dp, end = 10.dp, top = 7.dp), colors.secondary, 12.5f)

@Composable
internal fun Rule(inset: Int = 16) {
    Spacer(Modifier.fillMaxWidth().padding(start = inset.dp).height(0.5.dp).background(colors.line))
}

@Composable
internal fun Action(
    title: String, enabled: Boolean = true, color: Color = colors.accent,
    modifier: Modifier = Modifier, click: () -> Unit,
) {
    Box(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable(enabled, role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center) {
        Label(title, Modifier.padding(horizontal = 4.dp), if (enabled) color else colors.disabled, 15f, FontWeight.Medium, center = true)
    }
}

@Composable
internal fun Modifier.locate(label: String): Modifier {
    if (LocalTarget.current != label || label.isBlank()) return this
    val requester = remember { BringIntoViewRequester() }
    var highlighted by remember { mutableStateOf(true) }
    val motion = ValueAnimator.areAnimatorsEnabled()
    LaunchedEffect(label) {
        delay(if (motion) 230 else 1)
        requester.bringIntoView()
        delay(if (motion) 1800 else 2500)
        highlighted = false
    }
    val c = colors
    val background by animateColorAsState(if (highlighted) c.locate else Color.Transparent, tween(220))
    return bringIntoViewRequester(requester).background(background).drawBehind {
        if (highlighted) drawRect(c.accent, size = Size(3.dp.toPx(), size.height))
    }
}

@Composable
private fun QuietSwitch(on: Boolean, enabled: Boolean, pressed: Boolean) {
    val track by animateColorAsState(if (on) colors.accent else colors.off, tween(180))
    val offset by animateDpAsState(if (on) 22.dp else 2.dp, tween(180))
    val mark = if (on) Color.White else colors.secondary
    Box(Modifier.alpha(if (enabled) 1f else 0.4f).size(50.dp, 30.dp)
        .background(track, RoundedCornerShape(15.dp))) {
        Canvas(Modifier.matchParentSize()) {
            if (on) {
                drawLine(mark, Offset(7.dp.toPx(), 15.dp.toPx()), Offset(10.dp.toPx(), 18.dp.toPx()), 1.dp.toPx())
                drawLine(mark, Offset(10.dp.toPx(), 18.dp.toPx()), Offset(16.dp.toPx(), 12.dp.toPx()), 1.dp.toPx())
            } else {
                drawCircle(mark, 3.5.dp.toPx(), Offset(38.dp.toPx(), center.y), style = Stroke(1.dp.toPx()))
            }
        }
        val wider = if (pressed) 2.dp else 0.dp
        Box(Modifier.offset(if (on) offset - wider else offset, 2.dp).size(26.dp + wider, 26.dp)
            .shadow(3.dp, RoundedCornerShape(13.dp)).background(Color.White))
    }
}

@Composable
private fun RowScope.TitleValue(label: String, value: String, enabled: Boolean, home: Boolean) {
    val style = style(if (home) 14f else 15f)
    val measurer = rememberTextMeasurer()
    val width = if (value.isEmpty()) 0 else measurer.measure(value, style, softWrap = false).size.width
    val titleColor = if (enabled) colors.text else colors.disabled
    val subtitle = if (enabled) colors.secondary else colors.disabled
    BoxWithConstraints(Modifier.weight(1f)) {
        val large = LocalDensity.current.fontScale >= 1.25f
        val wrap = large || (width > constraints.maxWidth * if (home) 0.64f else 0.47f)
        if (wrap && value.isNotBlank()) {
            Column {
                Label(label, color = titleColor)
                Label(value, color = subtitle, size = 14f)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(label, Modifier.weight(1f), titleColor, 16f, if (home) FontWeight.Medium else FontWeight.Normal)
                if (value.isNotEmpty()) Label(value, Modifier.padding(start = 6.dp), subtitle, if (home) 14f else 15f)
            }
        }
    }
}

@Composable
internal fun QuietRow(
    label: String, value: String = "", enabled: Boolean = true, icon: Mark? = null,
    checked: Boolean? = null, toggle: ((Boolean) -> Unit)? = null, end: Mark? = Mark.Next,
    click: (() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val switchSource = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val switchPressed by switchSource.collectIsPressedAsState()
    val view = LocalView.current
    val change: (Boolean) -> Unit = {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        toggle?.invoke(it)
    }
    val split = checked != null && click != null
    Row(Modifier.fillMaxWidth().locate(label), verticalAlignment = Alignment.CenterVertically) {
        val touch = when {
            click != null -> Modifier.clickable(source, null, enabled, role = Role.Button, onClick = click)
            checked != null -> Modifier.toggleable(checked, source, null, enabled, Role.Switch, change)
            else -> Modifier
        }
        Row(Modifier.weight(1f).heightIn(min = 50.dp).then(touch)
            .background(if (pressed) colors.pressed else Color.Transparent)
            .padding(start = 16.dp, end = if (split) 10.dp else 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Glyph(icon)
                Spacer(Modifier.width(10.dp))
            }
            TitleValue(label, value, enabled, icon != null)
            if (click != null && end != null) {
                Spacer(Modifier.width(4.dp))
                Glyph(end, if (end == Mark.Tick) colors.accent else colors.disabled, if (end == Mark.Tick) 20 else 14)
            }
            if (checked != null && !split) {
                Spacer(Modifier.width(8.dp))
                QuietSwitch(checked, enabled, pressed)
            }
        }
        if (checked != null && split) {
            Spacer(Modifier.size(1.dp, 22.dp).background(colors.split))
            Box(Modifier.size(68.dp, 50.dp).semantics { contentDescription = label }
                .toggleable(checked, switchSource, null, enabled, Role.Switch, change)
                .background(if (switchPressed) colors.pressed else Color.Transparent), Alignment.Center) {
                QuietSwitch(checked, enabled, switchPressed)
            }
        }
    }
}

@Composable
internal fun QuietChoice(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().background(colors.fill, RoundedCornerShape(10.dp)).padding(2.dp)) {
        val itemWidth = maxWidth / items.size
        val x by animateDpAsState(itemWidth * selected, tween(180))
        Box(Modifier.matchParentSize()) {
            Box(Modifier.offset(x).width(itemWidth).fillMaxHeight().shadow(1.dp, RoundedCornerShape(8.dp)).background(colors.card))
        }
        Row(Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, text ->
                Box(Modifier.weight(1f).heightIn(min = 32.dp)
                    .selectable(index == selected, role = Role.RadioButton) { onSelect(index) }
                    .padding(horizontal = 4.dp, vertical = 6.dp), Alignment.Center) {
                    Label(text, color = if (index == selected) colors.text else colors.secondary,
                        size = 13f, weight = if (index == selected) FontWeight.SemiBold else FontWeight.Normal, center = true)
                }
            }
        }
    }
}

@Composable
internal fun Input(
    value: String, hint: String, modifier: Modifier = Modifier, search: Boolean = false,
    focus: Boolean = false, numeric: Boolean = false, onChange: (String) -> Unit,
) {
    val requester = remember { FocusRequester() }
    if (focus) LaunchedEffect(Unit) { requester.requestFocus() }
    Row(modifier.fillMaxWidth().background(colors.fill, RoundedCornerShape(10.dp))
        .heightIn(min = 36.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (search) {
            Glyph(Mark.Search, side = 15)
            Spacer(Modifier.width(6.dp))
        }
        BasicTextField(value, onChange, modifier = Modifier.weight(1f).focusRequester(requester)
            .semantics { contentDescription = hint }.padding(vertical = 8.dp),
            singleLine = true, cursorBrush = SolidColor(colors.accent), textStyle = style(14f).copy(color = colors.text),
            keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text),
            decorationBox = { field ->
                Box {
                    if (value.isBlank()) Label(hint, color = colors.secondary, size = 14f, lines = 1)
                    field()
                }
            })
        if (search && value.isNotEmpty()) {
            Box(Modifier.size(36.dp).clickable { onChange("") }.semantics { contentDescription = "清除" }, Alignment.Center) {
                Label("×", color = colors.secondary, size = 18f)
            }
        }
    }
}

@Composable
internal fun QuietSheet(
    title: String, dismiss: () -> Unit, enabled: Boolean = true, action: String = "完成",
    apply: (() -> Unit)? = null, preview: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), containerColor = colors.bg, dragHandle = null) {
        if (title.isNotEmpty()) Box(Modifier.fillMaxWidth().background(colors.sheet).padding(horizontal = 8.dp).heightIn(min = 52.dp)) {
            Action("取消", modifier = Modifier.align(Alignment.CenterStart), click = dismiss)
            Label(title, Modifier.align(Alignment.Center).padding(horizontal = 60.dp), size = 17f,
                weight = FontWeight.SemiBold, center = true)
            if (apply != null) Action(action, enabled, modifier = Modifier.align(Alignment.CenterEnd), click = apply)
        }
        preview()
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(margin),
            verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
    }
}
