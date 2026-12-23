package app.quietlauncher.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.quietlauncher.workspace.GridSpec

private data class Entry(
    val page: Page, val title: String, val keys: String = "", val keywords: String = "",
    val direct: Page? = null, val highlight: String = title,
) {
    val names = keys.split(' ').filter(String::isNotEmpty)
}

private val directory = buildList {
    fun labels(page: Page, title: String, prefix: String) {
        val keys = listOf("Labels", "LabelSize", "LabelColor", "LabelFont", "LabelShadow", "LabelSingle")
        add(Entry(page, title, keys.joinToString(" ") { prefix + it }, "文字 标签 字号 字体 阴影 单行"))
    }
    with(Page.Desktop) {
        add(Entry(this, "图标大小", "homeSize", "尺寸 比例"))
        labels(this, "文本标签", "home")
        add(Entry(this, "桌面网格", "homeColumns homeRows", "行数 列数"))
        add(Entry(this, "次网格定位", "halfGrid", "半格"))
        add(Entry(this, "边距", "homeMarginX homeMarginY"))
        add(Entry(this, "Dock 栏", keywords = "底栏 任务栏 底部"))
        add(Entry(this, "小组件圆角", "widgetRadius"))
        add(Entry(this, "搜索栏位置", "homeSearch", "底栏 搜索框"))
        add(Entry(this, "壁纸滚动", "wallpaperMode wallpaperOffset", "偏移"))
        add(Entry(this, "滚动效果", "homeEffect", "动画 翻页"))
        add(Entry(this, "无限滚动", "homeLoop", "循环"))
        add(Entry(this, "页面指示器", "indicator"))
        add(Entry(this, "新应用自动添加快捷方式", "addNewApps"))
        add(Entry(this, "锁定布局", "layoutLocked", "高级设置 解锁"))
        add(Entry(this, "小组件重叠", "widgetOverlap placeOverlap", "高级设置"))
        add(Entry(this, "放置时重叠", keywords = "高级设置"))
        add(Entry(this, "边缘阴影", "edgeShadow", "高级设置"))
        add(Entry(this, "上滑指示", "swipeHint", "高级设置"))
    }
    with(Page.Dock) {
        add(Entry(this, "启用 Dock 栏", "dockEnabled"))
        add(Entry(this, "页数", "dockPages"))
        add(Entry(this, "图标位置", "dockSlots", "底栏图标数"))
        add(Entry(this, "无限滚动", "dockLoop"))
        add(Entry(this, "匹配桌面大小", "dockMatch"))
        add(Entry(this, "图标大小", "dockSize"))
        labels(this, "显示文字", "dock")
        add(Entry(this, "底栏背景", "dockBackground dockColor dockAlpha dockRadius", "底栏颜色 背景圆角"))
        add(Entry(this, "边距", "dockMarginX dockMarginY"))
        add(Entry(this, "作为覆盖层显示", "dockOverlay", "高级设置"))
    }
    with(Page.Drawer) {
        add(Entry(this, "隐藏应用", keywords = "取消隐藏 允许搜索", direct = Page.Hidden))
        add(Entry(this, "抽屉分组", keywords = "标签页 文件夹", direct = Page.Groups))
        add(Entry(this, "文件夹优先", "foldersFirst"))
        add(Entry(this, "工作应用在专属标签页中", "workTab"))
        add(Entry(this, "常用应用", "frequentApps"))
        add(Entry(this, "常用快捷方式", "frequentShortcuts"))
        add(Entry(this, "智能文件夹", "smartFolders"))
        add(Entry(this, "清空本地启动记录"))
        add(Entry(this, "搜索栏位置", "searchPosition", "搜索框"))
        add(Entry(this, "打开抽屉时显示键盘", "autoKeyboard", "输入法"))
        add(Entry(this, "下拉搜索", "pullSearch"))
        add(Entry(this, "打开方式", "drawerOpen", "滑动打开 长按空白处 全部应用"))
        add(Entry(this, "过渡动画", "drawerTransition"))
        add(Entry(this, "匹配桌面大小", "drawerMatch"))
        add(Entry(this, "图标大小", "drawerSize"))
        labels(this, "显示文字", "drawer")
        add(Entry(this, "抽屉网格", "drawerColumns drawerRows", "行数 列数"))
        add(Entry(this, "抽屉风格", "drawerStyle", "水平分页 垂直列表"))
        add(Entry(this, "横向翻页效果", "drawerEffect", "动画"))
        add(Entry(this, "无限滚动", "drawerLoop"))
        add(Entry(this, "隔离标签页", "isolateTabs"))
        add(Entry(this, "标签页栏", "tabsPosition"))
        add(Entry(this, "快速滚动条", "fastScroll", "字母索引"))
        add(Entry(this, "抽屉背景", "drawerColor drawerOpacity", "颜色 不透明度"))
        add(Entry(this, "搜索栏颜色", "searchColor"))
        add(Entry(this, "滚动条颜色", "scrollColor"))
        add(Entry(this, "自动关闭", "autoClose", "高级设置"))
        add(Entry(this, "保存当前位置", "savePosition", "高级设置"))
    }
    add(Entry(Page.Folder, "文件夹网格", "folderColumns folderRows"))
    add(Entry(Page.Folder, "图标排列", "folderVertical"))
    add(Entry(Page.Folder, "打开方式", "folderImmersive"))
    add(Entry(Page.Folder, "背景颜色", "folderColor"))
    add(Entry(Page.Folder, "显示文字", "folderLabels"))
    add(Entry(Page.Search, "拼音与首字母", keywords = "本机应用"))
    add(Entry(Page.Search, "单行显示结果", "oneRow"))
    add(Entry(Page.Search, "应用别名", keywords = "自定义别名", direct = Page.Aliases))
    add(Entry(Page.Look, "外观主题", "theme", "浅色 深色 夜间"))
    add(Entry(Page.Look, "图标包", "iconPack", "Pure 轻雨"))
    add(Entry(Page.Look, "未适配图标套用遮罩", "iconMask"))
    add(Entry(Page.Default, "默认桌面", keywords = "系统桌面"))
}

@Composable
internal fun FindSettings(state: SettingsState, query: String, set: (String) -> Unit) {
    val nav = LocalNav.current
    val p = state.prefs
    var entered by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Input(query, "搜索设置", Modifier.weight(1f), search = true, focus = !entered, onChange = set)
        Action("取消", click = nav.back)
    }
    // 首次输入后返回命中列表时保留滚动位置，不再次抢焦点。
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(400); entered = true }
    val term = query.trim()
    val results = directory.filter {
        if (!state.work && it.keys == "workTab") return@filter false
        (it.title + " " + it.keywords + " " + it.page.title).contains(term, ignoreCase = true)
    }
    PageList {
        if (term.isNotEmpty() && results.isEmpty()) Group {
            Label("无匹配设置", Modifier.fillMaxWidth().padding(24.dp), colors.secondary, center = true)
        }
        if (term.isNotEmpty() && results.isNotEmpty()) Group {
            results.forEachIndexed { i, item ->
                if (i > 0) Rule()
                val destination = item.direct ?: item.page
                Row(Modifier.fillMaxWidth().clickable {
                    val target = when {
                        item.direct != null -> ""
                        item.keys in listOf("drawerLoop", "isolateTabs", "drawerEffect") && p.drawerStyle != "horizontal" -> "抽屉风格"
                        item.keys == "fastScroll" && p.drawerStyle == "horizontal" -> "抽屉风格"
                        item.keys == "iconMask" && p.iconPack !in state.packs -> "图标包"
                        else -> item.highlight
                    }
                    nav.open(destination, target)
                }.padding(vertical = 9.dp, horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Label(item.title)
                        Label("${item.page.title} → ${item.title}", color = colors.secondary, size = 12.5f)
                    }
                    when (item.title) {
                        "Dock 栏" -> Label(if (p.dockEnabled) "开启 · ${p.dockSlots} 个" else "关闭", color = colors.secondary, size = 14f)
                        "隐藏应用" -> Label("${state.data.hidden.size} 个", color = colors.secondary, size = 14f)
                    }
                    Glyph(Mark.Next, colors.disabled, 14)
                }
            }
        }
        Footer("仅搜索桌面设置项，查找手机应用请前往应用抽屉。")
    }
}

private val layoutKeys = setOf("homeColumns", "homeRows", "halfGrid", "dockSlots", "dockPages")

internal fun SettingsState.resetSection(page: Page, only: Set<String>? = null) {
    val editor = prefs.prefs.edit()
    directory.filter { it.page == page }.flatMap { it.names }
        .filter { it !in layoutKeys && (only == null || it in only) }.forEach { editor.remove(it) }
    editor.apply()
}

@Composable
internal fun Reset(state: SettingsState, page: Page, adjust: ((GridSpec, Set<String>) -> Unit)? = null) {
    val p = state.prefs
    p.revision.intValue
    val all = p.prefs.all
    val changed = directory.filter { entry ->
        entry.page == page && entry.names.any { it in all && all[it] != p.defaults[it] }
    }
    if (changed.isEmpty()) return
    var show by remember { mutableStateOf(false) }
    Group { Action("恢复默认值", modifier = Modifier.fillMaxWidth()) { show = true } }
    if (show) {
        var selection by remember { mutableStateOf(changed.toSet()) }
        val keys = selection.flatMap { it.names }.toSet()
        val hasLayout = keys.any { it in layoutKeys }
        val blocked = p.layoutLocked && hasLayout
        QuietSheet("恢复默认值", { show = false }, !blocked && keys.isNotEmpty(), "恢复", {
            show = false
            if (hasLayout && adjust != null) {
                val grid = p.layout()
                adjust(GridSpec(
                    if ("homeColumns" in keys) 5 else grid.cols,
                    if ("homeRows" in keys) 7 else grid.rows,
                    if ("halfGrid" in keys) true else grid.half,
                    if ("dockSlots" in keys) 5 else grid.slots,
                    if ("dockPages" in keys) 1 else grid.pages,
                ), keys)
            } else state.resetSection(page, keys)
        }) {
            Group("选择要恢复的设置", if (blocked) "请先解除布局锁定。" else "不清空桌面、分组或隐藏列表。卸载应用会清除全部本地配置。") {
                changed.forEachIndexed { i, item ->
                    if (i > 0) Rule()
                    QuietRow(item.title, end = if (item in selection) Mark.Tick else null) {
                        selection = if (item in selection) selection - item else selection + item
                    }
                }
            }
            Action(if (selection.isEmpty()) "全选" else "取消全选") {
                selection = if (selection.isEmpty()) changed.toSet() else emptySet()
            }
        }
    }
}
