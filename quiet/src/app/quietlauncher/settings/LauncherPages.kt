package app.quietlauncher.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import app.quietlauncher.workspace.GridSpec
import app.quietlauncher.workspace.LayoutLock
import app.quietlauncher.catalog.LocalUsage
import app.quietlauncher.catalog.DrawerOpen

private val positions = mapOf("none" to "无", "top" to "顶部", "bottom" to "底部")
private val indicators = mapOf("none" to "无", "ring" to "圆环", "dot" to "圆点", "line" to "线")
private val homeSearch = mapOf("none" to "无", "widget" to "小组件", "above" to "底栏图标上方",
    "below" to "底栏图标下方", "always" to "常驻")
private val wallpapers = mapOf("on" to "开启", "off" to "关闭", "reverse" to "反向", "manual" to "手动偏移")
internal val styles = mapOf("grid" to "垂直滑动", "list" to "垂直列表", "horizontal" to "水平分页")

@Composable
internal fun Desktop(state: SettingsState) {
    val nav = LocalNav.current
    val p = state.prefs
    var size by remember(p.homeSize) { mutableIntStateOf(p.homeSize) }
    var change by remember { mutableStateOf<GridSpec?>(null) }
    var radius by remember { mutableStateOf(false) }
    var unlock by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var reset by remember { mutableStateOf(emptySet<String>()) }
    QuietPreview(Page.Desktop, p, size)
    Group(footer = "次网格定位允许图标与小组件停在半格位置。") {
        QuietSlider(state, size, { size = it }, { p.homeSize = it })
        Rule()
        LabelRow("文本标签", p::homeLabels, p::homeLabelSize, p::homeLabelFont, p::homeLabelColor,
            p::homeLabelShadow, p::homeLabelSingle)
        Rule()
        GridRow(state, Page.Desktop) { change = it }
        Rule()
        QuietRow("次网格定位", enabled = !p.layoutLocked, checked = p.halfGrid,
            toggle = { change = p.layout().copy(half = it) })
        Rule()
        Margins(p::homeMarginX, p::homeMarginY)
    }
    val widgetHint = when {
        p.homeSearch != "widget" -> ""
        p.layoutLocked -> "请先解除布局锁定，再长按桌面空白处添加“搜索应用”小组件。"
        else -> "长按桌面空白处，点“小组件”，在 QuietLauncher 下拖出“搜索应用”。已放置的小组件可单独移除。"
    }
    Group(footer = widgetHint) {
        QuietRow("Dock 栏", "${p.dockSlots} 个", checked = p.dockEnabled, toggle = { p.dockEnabled = it }) {
            nav.open(Page.Dock, "")
        }
        Rule()
        Options("搜索栏位置", p::homeSearch, homeSearch,
            if (p.dockEnabled) emptyMap() else mapOf("above" to "需开启 Dock", "below" to "需开启 Dock"))
        Rule()
        QuietRow("小组件圆角", "${p.widgetRadius} dp") { radius = true }
    }
    Group {
        Options("壁纸滚动", p::wallpaperMode, wallpapers)
        if (p.wallpaperMode == "manual") {
            Rule()
            CountRow("壁纸偏移", p.wallpaperOffset, 0..100, "%", 5) { p.wallpaperOffset = it }
        }
        Rule()
        EffectChoice("滚动效果", p::homeEffect)
        Rule()
        Toggle("无限滚动", p::homeLoop)
        Rule()
        Options("页面指示器", p::indicator, indicators)
    }
    Group { Toggle("新应用自动添加快捷方式", p::addNewApps) }
    Advanced(setOf("锁定布局", "小组件重叠", "放置时重叠", "边缘阴影", "上滑指示")) {
        Rule()
        Toggle("锁定布局", p::layoutLocked)
        if (p.layoutLocked) {
            Rule()
            QuietRow("临时解锁") { unlock = true }
        }
        Rule()
        QuietRow("小组件重叠", checked = p.widgetOverlap, toggle = {
            if (!it) p.placeOverlap = false
            p.widgetOverlap = it
        })
        Rule()
        Toggle("放置时重叠", p::placeOverlap, p.widgetOverlap, "需开启重叠")
        Rule()
        Toggle("边缘阴影", p::edgeShadow)
        Rule()
        Toggle("上滑指示", p::swipeHint, p.drawerOpen == "swipe", "需滑动打开")
    }
    Reset(state, Page.Desktop) { grid, keys -> reset = keys; change = grid }
    if (unlock) QuietSheet("临时解锁", { unlock = false }) {
        Group {
            QuietRow("启动应用后重新锁定", end = null) {
                LayoutLock.unlock(context, false)
                unlock = false
            }
            Rule()
            QuietRow("熄屏后重新锁定", end = null) {
                LayoutLock.unlock(context, true)
                unlock = false
            }
        }
    }
    if (radius) {
        var draft by remember { mutableIntStateOf(p.widgetRadius) }
        QuietSheet("小组件圆角", { radius = false }, p.widgetRadius != draft, apply = {
            p.widgetRadius = draft
            radius = false
        }) {
            Box(Modifier.fillMaxWidth().height(118.dp).background(colors.card, RoundedCornerShape(14.dp)), Alignment.Center) {
                Box(Modifier.size(150.dp, 90.dp).background(colors.soft, RoundedCornerShape(draft.dp))
                    .border(1.dp, colors.accent, RoundedCornerShape(draft.dp)))
            }
            Group { CountRow("圆角", draft, 0..48, " dp") { draft = it } }
        }
    }
    change?.let {
        LayoutConfirmation(state, it, { change = null; reset = emptySet() }) {
            if (reset.isNotEmpty()) state.resetSection(Page.Desktop, reset)
        }
    }
}

@Composable
internal fun Dock(state: SettingsState) {
    val p = state.prefs
    var scale by remember(p.dockSize) { mutableIntStateOf(p.dockSize) }
    var edit by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(false) }
    var change by remember { mutableStateOf<GridSpec?>(null) }
    var reset by remember { mutableStateOf(emptySet<String>()) }
    val locked = p.layoutLocked
    QuietPreview(Page.Dock, p, if (p.dockMatch) p.homeSize else scale)
    Group {
        Toggle("启用 Dock 栏", p::dockEnabled)
        Rule()
        QuietRow("页数", if (locked) "布局已锁定" else "${p.dockPages} 页", !locked) { edit = true }
        Rule()
        QuietRow("图标位置", "${p.dockSlots} 个", !locked) { edit = true }
        Rule()
        Toggle("无限滚动", p::dockLoop, p.dockPages > 1, "至少 2 页可用")
    }
    Group(footer = "关闭“匹配桌面大小”后可单独调节底栏图标尺寸。") {
        Toggle("匹配桌面大小", p::dockMatch)
        Rule()
        if (p.dockMatch) QuietRow("图标大小", "跟随桌面 (${p.homeSize}%)", false)
        else QuietSlider(state, scale, { scale = it }, { p.dockSize = it })
        Rule()
        LabelRow("显示文字", p::dockLabels, p::dockLabelSize, p::dockLabelFont, p::dockLabelColor,
            p::dockLabelShadow, p::dockLabelSingle)
        Rule()
        Toggle("底栏背景", p::dockBackground)
        if (p.dockBackground) {
            Rule()
            Options("背景颜色", p::dockColor, ink.filterKeys { it != 0 })
            Rule()
            CountRow("不透明度", p.dockAlpha, 0..100, "%", 5) { p.dockAlpha = it }
            Rule()
            CountRow("背景圆角", p.dockRadius, 0..48, " dp") { p.dockRadius = it }
        }
        Rule()
        Margins(p::dockMarginX, p::dockMarginY)
    }
    Advanced(setOf("作为覆盖层显示")) {
        Rule()
        QuietRow("作为覆盖层显示", enabled = !locked, checked = p.dockOverlay, toggle = { overlay = true })
    }
    Reset(state, Page.Dock) { grid, keys -> reset = keys; change = grid }
    if (overlay) QuietSheet("底栏覆盖层", { overlay = false }, action = "应用", apply = {
        p.dockOverlay = !p.dockOverlay
        overlay = false
    }) {
        QuietPreview(Page.Dock, p, if (p.dockMatch) p.homeSize else scale, overlay = !p.dockOverlay)
        Footer(if (p.dockOverlay) "关闭后会为底栏预留高度，桌面网格将相应缩小。" else "开启后底栏覆盖桌面下方，请留意最后一排的位置。")
    }
    if (edit) {
        var slots by remember { mutableIntStateOf(p.dockSlots) }
        var pages by remember { mutableIntStateOf(p.dockPages) }
        QuietSheet("Dock 栏", { edit = false }, slots != p.dockSlots || pages != p.dockPages, "应用", {
            change = p.layout().copy(slots = slots, pages = pages)
            edit = false
        }) {
            QuietPreview(Page.Dock, p, if (p.dockMatch) p.homeSize else scale, slots)
            Group {
                CountRow("页数", pages, 1..5, " 页") { pages = it }
                Rule()
                CountRow("图标位置", slots, 1..(LocalConfiguration.current.screenWidthDp / 32).coerceIn(1, 12), " 个") { slots = it }
            }
        }
    }
    change?.let {
        LayoutConfirmation(state, it, { change = null; reset = emptySet() }) {
            if (reset.isNotEmpty()) state.resetSection(Page.Dock, reset)
        }
    }
}

@Composable
internal fun Drawer(state: SettingsState) {
    val p = state.prefs
    val nav = LocalNav.current
    val context = LocalContext.current
    var clear by remember { mutableStateOf(false) }
    var scale by remember(p.drawerSize) { mutableIntStateOf(p.drawerSize) }
    QuietPreview(Page.Drawer, p, if (p.drawerMatch) p.homeSize else scale)
    Group("整理") {
        val count = state.apps?.count { it.id in state.data.hidden } ?: state.data.hidden.size
        QuietRow("隐藏应用", "$count 个") { nav.open(Page.Hidden, "") }
        Rule()
        val groups = state.data.groups
        val summary = if (groups.isEmpty()) "无" else if (groups.size > 2) "${groups.size} 个"
            else groups.joinToString("、") { it.name }
        QuietRow("抽屉分组", summary) { nav.open(Page.Groups, "") }
        Rule()
        Toggle("文件夹优先", p::foldersFirst)
        if (state.work) {
            Rule()
            Toggle("工作应用在专属标签页中", p::workTab)
        }
    }
    Group("搜索与输入", if (!p.autoKeyboard) "关闭“打开抽屉时显示键盘”后，上滑仅浏览应用，点按搜索框才弹出键盘。" else "") {
        Options("搜索栏位置", p::searchPosition, positions)
        Rule()
        Toggle("打开抽屉时显示键盘", p::autoKeyboard)
        Rule()
        Toggle("下拉搜索", p::pullSearch)
    }
    Group("布局") {
        Toggle("匹配桌面大小", p::drawerMatch)
        Rule()
        if (p.drawerMatch) QuietRow("图标大小", "匹配桌面", false)
        else QuietSlider(state, scale, { scale = it }, { p.drawerSize = it })
        Rule()
        LabelRow("显示文字", p::drawerLabels, p::drawerLabelSize, p::drawerLabelFont, p::drawerLabelColor,
            p::drawerLabelShadow, p::drawerLabelSingle)
        Rule()
        GridRow(state, Page.Drawer)
        Rule()
        Options("抽屉风格", p::drawerStyle, styles)
        if (p.drawerStyle == "horizontal") {
            Rule()
            EffectChoice("横向翻页效果", p::drawerEffect)
            Rule()
            Toggle("无限滚动", p::drawerLoop)
            Rule()
            Toggle("隔离标签页", p::isolateTabs)
        }
        Rule()
        Options("过渡动画", p::drawerTransition, mapOf("slide" to "向上滑动", "zoom" to "缩放", "fade" to "淡入"))
        Rule()
        Options("标签页栏", p::tabsPosition, positions)
        Rule()
        OpenMethod(state)
        if (p.drawerStyle != "horizontal") {
            Rule()
            Toggle("快速滚动条", p::fastScroll)
        }
    }
    Group("颜色") {
        Options("抽屉背景", p::drawerColor, ink)
        Rule()
        CountRow("不透明度", p.drawerOpacity, 0..100, "%", 5) { p.drawerOpacity = it }
        Rule()
        Options("搜索栏颜色", p::searchColor, ink)
        Rule()
        Options("滚动条颜色", p::scrollColor, ink)
    }
    Group("常用推荐") {
        Toggle("常用应用", p::frequentApps)
        Rule()
        Toggle("常用快捷方式", p::frequentShortcuts)
        Rule()
        Toggle("智能文件夹", p::smartFolders)
        Rule()
        QuietRow("清空本地启动记录") { clear = true }
    }
    if (clear) QuietSheet("清空启动记录", { clear = false }) {
        Group(footer = "仅清除此桌面记录的启动次数，不删除应用或手动分组。") {
            Action("清空本地启动记录", color = colors.danger, modifier = Modifier.fillMaxWidth()) {
                LocalUsage.clear(context)
                clear = false
                state.notice = Notice("已清空启动记录", null)
            }
        }
    }
    Advanced(setOf("自动关闭", "保存当前位置")) {
        Rule()
        Toggle("自动关闭", p::autoClose)
        Rule()
        Toggle("保存当前位置", p::savePosition)
    }
    Reset(state, Page.Drawer)
}

@Composable
private fun OpenMethod(state: SettingsState) {
    val context = LocalContext.current
    val p = state.prefs
    val methods = mapOf("swipe" to "滑动打开", "icon" to "图标", "other" to "长按空白处")
    var selecting by remember { mutableStateOf(false) }
    QuietRow("打开方式", methods[p.drawerOpen].orEmpty()) { selecting = true }
    if (selecting) {
        var selected by remember { mutableStateOf(p.drawerOpen) }
        val reason = when {
            p.layoutLocked -> "需先解锁布局"
            !state.isHome -> "需设为默认桌面"
            else -> ""
        }
        QuietSheet("打开方式", { selecting = false },
            selected != p.drawerOpen && (selected != "icon" || reason.isEmpty()), "确认", {
                selecting = false
                if (selected == "icon") {
                    DrawerOpen.requestIcon(context)?.let { state.notice = Notice(it, null) }
                } else p.drawerOpen = selected
            }) {
            Group(footer = when (selected) {
                "other" -> "长按桌面空白处，点按“全部应用”即可打开抽屉。"
                "icon" -> "确认后把“全部应用”放到桌面空位，不挪动已有图标。"
                else -> ""
            }) {
                methods.entries.forEachIndexed { i, (id, name) ->
                    if (i > 0) Rule()
                    QuietRow(if (id == "other") "其他（长按空白处）" else name,
                        if (id == "icon") reason else "", id != "icon" || reason.isEmpty(),
                        end = if (id == selected) Mark.Tick else null) { selected = id }
                }
            }
        }
    }
}

@Composable
internal fun Folder(state: SettingsState) {
    val p = state.prefs
    Group {
        Options("打开方式", p::folderImmersive, mapOf(false to "窗口", true to "沉浸"))
        Rule()
        Options("图标排列", p::folderVertical, mapOf(false to "横向", true to "纵向"))
        Rule()
        GridRow(state, Page.Folder)
        Rule()
        Toggle("显示文字", state.prefs::folderLabels)
        Rule()
        Options("背景颜色", p::folderColor, ink)
    }
    Reset(state, Page.Folder)
}

@Composable
private fun QuietPreview(page: Page, p: QuietPrefs, scale: Int, slots: Int = p.dockSlots,
                         overlay: Boolean = p.dockOverlay) {
    val c = colors
    val height = if (page == Page.Desktop) 140 else 112
    val tone = if (c.card == Color.White) Color(0xFF798787) else Color(0xFFA9B4B4)
    Group {
        Canvas(Modifier.fillMaxWidth().height(height.dp)) {
            fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color, line: Boolean = false) {
                drawRoundRect(color, Offset(center.x + x.dp.toPx(), y.dp.toPx()), Size(w.dp.toPx(), h.dp.toPx()),
                    CornerRadius(r.dp.toPx()), style = if (line) Stroke(1.dp.toPx()) else androidx.compose.ui.graphics.drawscope.Fill)
            }
            fun block(x: Float, y: Float, side: Float, color: Color) =
                rect(x - side / 2, y - side / 2, side, side, side * .25f, color)
            when (page) {
                Page.Desktop -> {
                    rect(-82f, 14f, 74f, 112f, 12f, c.bg)
                    rect(8f, 14f, 74f, 112f, 12f, c.bg)
                    val cell = 60f / p.homeColumns
                    val row = 80f / p.homeRows
                    val side = minOf(cell * .9f, row * .95f, scale * .1f)
                    val radius = p.widgetRadius * .3f
                    rect(-73f, 23f, 1.7f * cell, row * 2, radius, c.soft)
                    rect(-73f, 23f, 1.7f * cell, row * 2, radius, c.accent, true)
                    repeat(p.homeColumns) { i ->
                        if (i != p.homeColumns / 2) block(-75f + cell * (i + .5f), 90f, side, tone)
                        block(15f + cell * (i + .5f), 74f, 4f, c.split)
                    }
                    block(15f + cell * 1.5f, 74f - if (p.halfGrid) 0f else row / 2, side, c.accent)
                    if (p.indicator != "none") rect(-55f, 101f, 12f, 2f, 1f, c.accent)
                    if (p.dockEnabled) repeat(slots) { i ->
                        block(-75f + 60f / slots * (i + .5f), 113f, minOf(8f, 54f / slots), tone.copy(alpha = .74f))
                    }
                }
                Page.Dock -> {
                    rect(-88f, 12f, 176f, 88f, 12f, c.bg)
                    repeat(5) { if (it != 2) block(-64f + it * 32f, if (overlay) 60f else 36f, minOf(26f, p.homeSize * .2f), tone.copy(alpha = .35f)) }
                    if (p.dockEnabled) {
                        if (p.dockBackground) rect(-80f, 57f, 160f, 36f, p.dockRadius * .5f, Color(p.dockColor).copy(alpha = p.dockAlpha / 100f))
                        repeat(slots) { block(-80f + 160f / slots * (it + .5f), 76f,
                            minOf(144f / slots, scale * .2f), if (it == 0) c.accent else tone) }
                    }
                }
                else -> {
                    val background = if (p.drawerColor == 0) c.bg else Color(p.drawerColor)
                    val searchBar = if (p.searchColor == 0) c.card else Color(p.searchColor)
                    val scroll = if (p.scrollColor == 0) c.accent else Color(p.scrollColor)
                    rect(-78f, 14f, 156f, 84f, 12f, background.copy(alpha = p.drawerOpacity / 100f))
                    if (p.searchPosition != "none") {
                        val y = if (p.searchPosition == "top") 25f else 71f
                        rect(-67f, y, 134f, 16f, 8f, searchBar)
                        rect(-59f, y + 4, 7f, 7f, 4f, c.secondary, true)
                    }
                    val list = p.drawerStyle == "list"
                    val columns = if (list) 1 else p.drawerColumns
                    val cell = 134f / columns
                    val top = if (p.searchPosition == "top") 58f else 32f
                    repeat(columns) {
                        val x = if (list) -56f else -67f + cell * (it + .5f)
                        val size = minOf(cell * .8f, scale * .14f, 20f)
                        block(x, top, size, tone)
                        block(x, top + 22, size, tone.copy(alpha = .7f))
                        if (list) {
                            rect(-39f, top - 2, 90f, 4f, 2f, tone)
                            rect(-39f, top + 20, 74f, 4f, 2f, tone.copy(alpha = .7f))
                        }
                    }
                    if (p.fastScroll && p.drawerStyle != "horizontal") rect(70f, top, 3f, 20f, 1.5f, scroll)
                }
            }
        }
    }
}
