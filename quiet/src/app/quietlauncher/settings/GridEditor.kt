package app.quietlauncher.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import app.quietlauncher.workspace.GridPlan
import app.quietlauncher.workspace.GridSpec
import app.quietlauncher.workspace.LayoutChange
import app.quietlauncher.workspace.Placement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun QuietPrefs.layout() = GridSpec(homeColumns, homeRows, halfGrid, dockSlots, dockPages)

@Composable
internal fun LayoutConfirmation(
    state: SettingsState, desired: GridSpec, dismiss: () -> Unit, onSuccess: () -> Unit = {},
) {
    val context = LocalContext.current
    var result by remember(desired) { mutableStateOf<LayoutChange?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = LocalSettingsScope.current
    fun commit(change: LayoutChange) {
        if (busy) return
        busy = true
        scope.launch {
            val success = withContext(Dispatchers.IO) { change.apply(context) }
            if (success) {
                val before = state.prefs.prefs.all
                onSuccess()
                // 只记录连同网格一起被恢复的项目，撤销前逐项检查，避免覆盖后续编辑。
                val after = state.prefs.prefs.all
                val restored = before.filterKeys { it !in after }
                val text = if (change.moved > 0) "已移动 ${change.moved} 项" else "已应用布局"
                state.notice = Notice(text) {
                    scope.launch {
                        val undone = withContext(Dispatchers.IO) { change.undo(context) }
                        if (undone) {
                            val edit = state.prefs.prefs.edit()
                            restored.forEach { (key, value) ->
                                if (!state.prefs.prefs.contains(key)) when (value) {
                                    is Int -> edit.putInt(key, value)
                                    is String -> edit.putString(key, value)
                                    is Boolean -> edit.putBoolean(key, value)
                                }
                            }
                            edit.apply()
                        } else state.notice = Notice("布局已变化，无法撤销。", null)
                    }
                }
            } else state.notice = Notice("桌面已变化，请重新检查布局。", null)
            busy = false
            dismiss()
        }
    }
    LaunchedEffect(desired) {
        val change = withContext(Dispatchers.IO) {
            with(desired) { LayoutChange.preview(context, cols, rows, half, slots, pages) }
        }
        when {
            change.error != null -> {
                state.notice = Notice(change.error, null)
                dismiss()
            }
            change.moved == 0 -> commit(change)
            else -> result = change
        }
    }
    val change = result ?: return
    QuietSheet("", { if (!busy) dismiss() }) {
        Group {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Label("有 ${change.moved} 项需要移动", size = 17f, weight = FontWeight.SemiBold)
                Label(change.summary, Modifier.padding(top = 10.dp), colors.secondary, 14f, center = true)
                if (change.newPages > 0) Label("将新增 ${change.newPages} 页放置超出的项目。", size = 14f)
                change.plan?.let { Movement(it) }
                val large = LocalDensity.current.fontScale >= 1.25f || LocalConfiguration.current.screenWidthDp < 340
                @Composable
                fun Confirm(modifier: Modifier) {
                    Action(if (change.newPages > 0) "移到新页" else "确认移动", !busy,
                        color = colors.card, modifier = modifier.background(colors.accent, RoundedCornerShape(12.dp))) {
                        commit(change)
                    }
                }
                @Composable
                fun Cancel(modifier: Modifier) {
                    Action(if (change.newPages > 0) "返回调整" else "取消", !busy, color = colors.text,
                        modifier = modifier.background(colors.fill, RoundedCornerShape(12.dp)), click = dismiss)
                }
                if (large) {
                    Confirm(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Cancel(Modifier.fillMaxWidth())
                } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Cancel(Modifier.weight(1f))
                    Confirm(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Movement(plan: GridPlan) {
    val pair = plan.visibleMoves.first()
    val c = colors
    fun point(item: Placement, grid: GridSpec): Offset {
        val x = if (item.dock) item.screen % grid.slots else item.x
        return if (item.dock) Offset(x.toFloat(), grid.rows.toFloat())
        else Offset(x.toFloat() / grid.unit, item.y.toFloat() / grid.unit)
    }
    val before = point(pair.before, plan.old)
    val after = point(pair.after, plan.target)
    Canvas(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(140.dp).background(c.bg, RoundedCornerShape(12.dp))) {
        val cell = minOf(size.width / (kotlin.math.abs(after.x - before.x) + 5),
            size.height / (kotlin.math.abs(after.y - before.y) + 3))
        val origin = center - (before + after + Offset(1f, 1f)) * (cell / 2)
        for (i in -15..15) {
            val x = origin.x + i * cell
            val y = origin.y + i * cell
            if (x in 10f..size.width - 10f) drawLine(c.split, Offset(x, 0f), Offset(x, size.height))
            if (y in 10f..size.height - 10f) drawLine(c.split, Offset(0f, y), Offset(size.width, y))
        }
        val s = Size(cell * .76f, cell * .76f)
        val offset = origin + Offset(cell * .12f, cell * .12f)
        val radius = CornerRadius(cell * .18f)
        drawRoundRect(c.warn, offset + before * cell, s, radius, style = Stroke(1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx()))))
        drawRoundRect(c.accent, offset + after * cell, s, radius)
    }
}

@Composable
internal fun GridRow(state: SettingsState, page: Page, adjust: ((GridSpec) -> Unit)? = null) {
    val p = state.prefs
    val desktop = page == Page.Desktop
    val isFolder = page == Page.Folder
    val label = if (desktop) "桌面网格" else if (isFolder) "文件夹网格" else "抽屉网格"
    val columns = if (desktop) p::homeColumns else if (isFolder) p::folderColumns else p::drawerColumns
    val rows = if (desktop) p::homeRows else if (isFolder) p::folderRows else p::drawerRows
    val config = LocalConfiguration.current
    var shown by remember { mutableStateOf(false) }
    val locked = desktop && p.layoutLocked
    QuietRow(label, if (locked) "布局已锁定" else "${columns.get()} 列 × ${rows.get()} 行", !locked) { shown = true }
    if (shown) {
        var x by remember { mutableIntStateOf(columns.get()) }
        var y by remember { mutableIntStateOf(rows.get()) }
        QuietSheet(label, { shown = false }, x != columns.get() || y != rows.get(), "应用", {
            if (desktop) adjust?.invoke(p.layout().copy(cols = x, rows = y))
            else p.setGrid(columns, rows, x, y)
            shown = false
        }) {
            Group {
                val c = colors
                Canvas(Modifier.align(Alignment.CenterHorizontally).padding(18.dp)
                    .size(158.dp, 210.dp).background(c.bg, RoundedCornerShape(12.dp)).padding(10.dp)) {
                    val width = size.width / x
                    val height = size.height / y
                    val s = Size(width * .83f, height * .83f)
                    repeat(x * y) { i ->
                        val pos = Offset((i % x + .085f) * width, (i / x + .085f) * height)
                        val active = i % x < 2 && i / x < 2
                        val corner = CornerRadius(3.dp.toPx())
                        if (active) drawRoundRect(c.soft, pos, s, corner)
                        drawRoundRect(if (active) c.accent else c.split, pos, s, corner, style = Stroke(1.dp.toPx()))
                    }
                }
            }
            Group(footer = "点按“取消”不会更改当前布局。") {
                if (page == Page.Drawer && p.drawerStyle == "list") QuietRow("列数", "列表模式", false)
                else CountRow("列数", x, 2..(config.screenWidthDp / (if (desktop) 32 else 48)).coerceIn(2, 12), " 列") { x = it }
                Rule()
                CountRow("行数", y, 2..((config.screenHeightDp - 64) / 48).coerceIn(2, 12), " 行") { y = it }
            }
        }
    }
}
