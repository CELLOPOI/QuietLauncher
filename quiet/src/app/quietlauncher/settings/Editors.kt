package app.quietlauncher.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.material3.Slider
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import kotlin.reflect.KMutableProperty0

internal val ink = linkedMapOf(
    0 to "跟随主题", -1 to "白色", 0xFF111315.toInt() to "黑色", 0xFF6E737B.toInt() to "灰色",
    0xFF0F6E66.toInt() to "松青", 0xFF2864BA.toInt() to "蓝色", 0xFFE6C67D.toInt() to "金色",
)
internal val effects = listOf(
    "none", "simple", "cube", "stack", "tablet", "revolve", "flipX", "flipY",
    "depth", "accordion", "glass", "wipe", "zoomFade", "throw", "zoom",
).zip("无 简单 立方体 卡片堆叠 平板 旋转门 水平翻转 垂直翻转 远近交替 手风琴 玻璃 擦除 缩放淡出 抛出 缩放".split(" ")).toMap()

@Composable
internal fun Toggle(label: String, key: KMutableProperty0<Boolean>, enabled: Boolean = true, reason: String = "") {
    QuietRow(label, if (enabled) "" else reason, enabled, checked = key.get(), toggle = key::set)
}

@Composable
internal fun <T> Options(
    title: String, property: KMutableProperty0<T>, options: Map<T, String>,
    disabled: Map<T, String> = emptyMap(),
) {
    var open by remember { mutableStateOf(false) }
    QuietRow(title, options[property.get()].orEmpty()) { open = true }
    if (open) QuietSheet(title, { open = false }) {
        Group {
            options.entries.forEachIndexed { i, (key, label) ->
                if (i > 0) Rule()
                QuietRow(label, disabled[key].orEmpty(), key !in disabled,
                    end = if (key == property.get()) Mark.Tick else null) {
                    property.set(key)
                    open = false
                }
            }
        }
    }
}

@Composable
internal fun Advanced(labels: Set<String>, content: @Composable ColumnScope.() -> Unit) {
    val found = LocalTarget.current in labels
    var expanded by rememberSaveable { mutableStateOf(found) }
    Group {
        QuietRow("高级设置", if (expanded) "收起" else "", end = if (expanded) Mark.Up else Mark.Down) {
            expanded = !expanded
        }
        AnimatedVisibility(expanded) { Column { content() } }
    }
}

@Composable
internal fun CountRow(
    label: String, value: Int, range: IntRange, suffix: String, step: Int = 1, update: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Label(label, Modifier.weight(1f))
        @Composable
        fun Control(increase: Boolean) {
            val enabled = if (increase) value < range.last else value > range.first
            Box(Modifier.size(48.dp).clickable(enabled) {
                update((value + if (increase) step else -step).coerceIn(range))
            }.semantics { contentDescription = (if (increase) "增加" else "减少") + label }, Alignment.Center) {
                Box(Modifier.size(30.dp).background(colors.fill, RoundedCornerShape(15.dp)), Alignment.Center) {
                    Label(if (increase) "+" else "−", color = if (enabled) colors.text else colors.disabled)
                }
            }
        }
        Control(false)
        Label("$value$suffix", Modifier.widthIn(min = 48.dp), size = 15f, weight = FontWeight.Medium, center = true)
        Control(true)
    }
}

@Composable
internal fun LabelRow(
    title: String, visible: KMutableProperty0<Boolean>, size: KMutableProperty0<Int>,
    font: KMutableProperty0<String>, color: KMutableProperty0<Int>,
    shadow: KMutableProperty0<Boolean>, single: KMutableProperty0<Boolean>,
) {
    var editing by remember { mutableStateOf(false) }
    QuietRow(title, if (single.get()) "单行" else "多行", checked = visible.get(), toggle = visible::set) { editing = true }
    if (editing) {
        val draft = remember { TextDraft(size.get(), font.get(), color.get(), shadow.get(), single.get()) }
        val changed = draft.size != size.get() || draft.font != font.get() || draft.color != color.get() ||
            draft.shadow != shadow.get() || draft.single != single.get()
        QuietSheet(title, { editing = false }, changed, apply = {
            size.set(draft.size)
            font.set(draft.font)
            color.set(draft.color)
            shadow.set(draft.shadow)
            single.set(draft.single)
            editing = false
        }) {
            Group {
                CountRow("字号", draft.size, 9..20, " sp") { draft.size = it }
                Rule()
                Options("字体", draft::font, mapOf("sans-serif" to "默认", "sans-serif-medium" to "中等",
                    "serif" to "衬线", "monospace" to "等宽"))
                Rule()
                Options("文字颜色", draft::color, ink)
                Rule()
                Toggle("文字阴影", draft::shadow)
                Rule()
                Toggle("单行显示", draft::single)
            }
        }
    }
}

private class TextDraft(size: Int, font: String, color: Int, shadow: Boolean, single: Boolean) {
    var size by mutableIntStateOf(size)
    var font by mutableStateOf(font)
    var color by mutableIntStateOf(color)
    var shadow by mutableStateOf(shadow)
    var single by mutableStateOf(single)
}

@Composable
internal fun Margins(horizontal: KMutableProperty0<Int>, vertical: KMutableProperty0<Int>) {
    var show by remember { mutableStateOf(false) }
    val names = listOf("自动", "无", "小", "中", "大")
    val x = names[horizontal.get()]
    val y = names[vertical.get()]
    QuietRow("边距", if (x == y) x else "$x × $y") { show = true }
    if (show) {
        var h by remember { mutableIntStateOf(horizontal.get()) }
        var v by remember { mutableIntStateOf(vertical.get()) }
        QuietSheet("边距", { show = false }, h != horizontal.get() || v != vertical.get(), apply = {
            horizontal.set(h)
            vertical.set(v)
            show = false
        }) {
            Column { Heading("横向"); QuietChoice(names, h) { h = it } }
            Column { Heading("纵向"); QuietChoice(names, v) { v = it } }
            if (h > 2 || v > 2) Footer("加大边距会减少文字和小组件的可用空间。")
        }
    }
}

@Composable
internal fun QuietSlider(
    state: SettingsState, value: Int, onPreview: (Int) -> Unit, commit: (Int) -> Unit,
    label: String = "图标大小", range: IntRange = 50..150, unit: String = "%",
) {
    val interaction = remember { MutableInteractionSource() }
    val dragging by interaction.collectIsDraggedAsState()
    var latest by remember(value) { mutableIntStateOf(value) }
    var editing by remember { mutableStateOf(false) }
    val c = colors
    val thumb = if (dragging) 25.dp else 22.dp
    val fraction = (value - range.first).toFloat() / (range.last - range.first)
    Column(Modifier.locate(label).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 9.dp).clickable { editing = true },
            verticalAlignment = Alignment.CenterVertically) {
            Label(label, Modifier.weight(1f))
            Label("$value$unit", color = colors.accent, size = 15f)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(12.dp).border(1.dp, c.secondary, RoundedCornerShape(3.dp)))
            BoxWithConstraints(Modifier.weight(1f).padding(horizontal = 4.dp).height(42.dp), Alignment.CenterStart) {
                val width = maxWidth - 22.dp
                Canvas(Modifier.fillMaxSize().padding(horizontal = 11.dp)) {
                    val start = Offset(0f, center.y)
                    drawLine(c.fill, start, Offset(size.width, center.y), 4.dp.toPx(), StrokeCap.Round)
                    drawLine(c.accent, start, Offset(size.width * fraction, center.y), 4.dp.toPx(), StrokeCap.Round)
                    drawCircle(c.secondary, 2.dp.toPx())
                }
                Box(Modifier.offset(width * fraction + (22.dp - thumb) / 2).size(thumb)
                    .shadow(4.dp, RoundedCornerShape(50)).background(Color.White))
                Slider(value.toFloat(), { latest = it.roundToInt(); onPreview(latest) }, Modifier.fillMaxWidth().alpha(0f)
                    .semantics { contentDescription = label }, valueRange = range.first.toFloat()..range.last.toFloat(),
                    interactionSource = interaction, onValueChangeFinished = { commit(latest) })
            }
            Spacer(Modifier.size(16.dp).border(1.dp, c.secondary, RoundedCornerShape(4.dp)))
        }
    }
    if (editing) {
        var input by remember { mutableStateOf(value.toString()) }
        val number = input.toIntOrNull()
        QuietSheet(label, { editing = false }, number != null && number in range && number != value, apply = {
            number?.let(commit)
            editing = false
        }) {
            val example = remember(state.apps, state.data.hidden) {
                state.apps?.filterNot { it.id in state.data.hidden }?.maxByOrNull { it.label.length }
            }
            if (example != null) Group {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val percent = number?.coerceIn(range) ?: value
                    AppIcon(example, (48 * percent / 100f).roundToInt())
                    Label(example.label, Modifier.padding(top = 5.dp), size = 13f, center = true)
                }
            }
            Input(input, "${range.first}–${range.last}$unit", focus = true, numeric = true) {
                input = it.filter(Char::isDigit).take(3)
            }
            Group {
                CountRow(label, number?.coerceIn(range) ?: value, range, unit) { input = it.toString() }
            }
            if (number == null || number !in range) Label("范围为 ${range.first}–${range.last}$unit", color = colors.danger)
        }
    }
}
