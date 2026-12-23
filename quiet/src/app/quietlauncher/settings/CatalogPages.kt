package app.quietlauncher.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import android.content.pm.LauncherApps
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toBitmap
import app.quietlauncher.catalog.CatalogApp
import app.quietlauncher.catalog.DrawerGroup
import app.quietlauncher.catalog.GroupKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun AppIcon(app: CatalogApp, side: Int = 32) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { side.dp.roundToPx() }
    val icon by produceState<ImageBitmap?>(null, app, pixels) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.getSystemService(LauncherApps::class.java)
                    ?.getActivityList(app.component.packageName, app.user)
                    ?.firstOrNull { it.componentName == app.component }
                    ?.getBadgedIcon(0)?.toBitmap(pixels, pixels)?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(Modifier.size(side.dp), Alignment.Center) {
        icon?.let { Image(it, contentDescription = null) }
            ?: Spacer(Modifier.fillMaxSize().background(colors.fill, RoundedCornerShape(8.dp)))
    }
}

@Composable
private fun AppRow(app: CatalogApp, action: String, selected: Boolean? = null, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click)
        .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AppIcon(app)
        Label(app.label, Modifier.weight(1f), lines = 2)
        if (selected == null) {
            Label(action, Modifier.widthIn(max = 110.dp), colors.accent, 14f, lines = 2)
        } else if (selected) {
            Glyph(Mark.Tick, colors.accent)
        } else {
            Spacer(Modifier.size(18.dp).border(1.dp, colors.disabled, RoundedCornerShape(9.dp)))
        }
    }
}

@Composable
private fun AppList(
    state: SettingsState, query: String, visible: (CatalogApp) -> Boolean = { true },
    footer: String = "", row: @Composable (CatalogApp) -> Unit,
) {
    val all = state.apps
    val matches by produceState<List<CatalogApp>?>(null, all, query, state.data.aliases) {
        value = when {
            all == null -> null
            query.isBlank() -> all
            else -> withContext(Dispatchers.Default) { state.catalog.search(all, query) }
        }
    }
    val results = matches?.filter(visible)
    val scroll = rememberLazyListState()
    LaunchedEffect(query) { scroll.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxWidth(), state = scroll, contentPadding = PaddingValues(top = 16.dp, bottom = 72.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (results.isNullOrEmpty()) {
            item {
                Label(if (results == null) "正在读取应用…" else "没有找到应用", Modifier.fillMaxWidth().padding(20.dp),
                    colors.secondary, 15f, center = true)
            }
        } else {
            items(results, key = { it.id }) { app -> row(app) }
        }
        if (footer.isNotEmpty()) item { Footer(footer) }
    }
}

@Composable
internal fun HiddenApps(state: SettingsState) {
    val hidden = state.data.hidden
    var query by rememberSaveable { mutableStateOf("") }
    var onlyHidden by rememberSaveable { mutableStateOf(hidden.isNotEmpty()) }
    var batch by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    fun finish() {
        selected = emptySet()
        batch = false
    }
    fun change(ids: Set<String>, hide: Boolean, title: String) {
        state.edit((if (hide) "已隐藏" else "已取消隐藏") + title) { setHidden(ids, hide) }
        finish()
    }
    BackHandler(batch) { finish() }
    NavBar { Action(if (batch) "取消" else "选择") { if (batch) finish() else batch = true } }
    Input(query, "搜索全部应用", search = true) { query = it }
    Spacer(Modifier.height(10.dp))
    val count = state.apps?.count { it.id in hidden } ?: hidden.size
    QuietChoice(listOf("仅看已隐藏 ($count)", "全部应用"), if (onlyHidden) 0 else 1) { onlyHidden = it == 0 }
    if (batch) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("已选 ${selected.size} 个", Modifier.weight(1f), size = 14f)
            Action("取消隐藏", selected.any { it in hidden }) {
                val ids = selected.intersect(hidden.keys)
                change(ids, false, " ${ids.size} 个应用")
            }
            Action("隐藏", selected.any { it !in hidden }) {
                val ids = selected - hidden.keys
                change(ids, true, " ${ids.size} 个应用")
            }
        }
    }
    AppList(state, query, { !onlyHidden || it.id in hidden }, "隐藏后不在应用抽屉显示，桌面已有图标不变。") { app ->
        val searchable = hidden[app.id]
        Group {
            AppRow(app, if (searchable != null) "取消隐藏" else "隐藏", if (batch) app.id in selected else null) {
                if (batch) selected = selected.flip(app.id)
                else change(setOf(app.id), searchable == null, "“${app.label}”")
            }
            if (!batch && searchable != null) {
                Rule()
                QuietRow("仍可在搜索中找到", checked = searchable, toggle = {
                    state.edit { setSearchable(app.id, it) }
                })
            }
        }
    }
}

private fun Set<String>.flip(id: String) = if (id in this) this - id else this + id

@Composable
internal fun Search(state: SettingsState) {
    val nav = LocalNav.current
    Group(footer = "离线支持中文、完整拼音、首字母、英文与自定义别名。") {
        QuietRow("搜索范围", "仅本机应用")
        Rule()
        QuietRow("拼音与首字母", "已启用")
        Rule()
        QuietRow("单行显示结果", checked = state.prefs.oneRow, toggle = { state.prefs.oneRow = it })
    }
    Group("自定义别名") {
        QuietRow("应用别名", "${state.data.aliases.size} 个应用") { nav.open(Page.Aliases, "") }
        val apps = state.apps.orEmpty().filter { it.id in state.data.aliases }
        apps.forEach { app ->
            Rule()
            AliasRow(state, app)
        }
    }
    Reset(state, Page.Search)
}

@Composable
internal fun Aliases(state: SettingsState) {
    var query by rememberSaveable { mutableStateOf("") }
    NavBar()
    Input(query, "搜索全部应用", search = true) { query = it }
    AppList(state, query) { app -> Group { AliasRow(state, app) } }
}

@Composable
private fun AliasRow(state: SettingsState, app: CatalogApp) {
    var editing by remember { mutableStateOf(false) }
    val aliases = state.data.aliases[app.id].orEmpty()
    AppRow(app, aliases.joinToString(" · ").ifEmpty { "添加别名" }) { editing = true }
    if (editing) {
        var draft by remember { mutableStateOf(aliases) }
        var text by remember { mutableStateOf("") }
        val newAlias = text.trim()
        val duplicate = draft.any { it.equals(newAlias, true) }
        val next = if (newAlias.isEmpty()) draft else draft + newAlias
        QuietSheet("应用别名", { editing = false }, !duplicate && next != aliases, apply = {
            state.edit { setAliases(app.id, next) }
            editing = false
        }) {
            Group {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app)
                    Label(app.label, Modifier.padding(start = 10.dp), lines = 2)
                }
                Rule()
                Column(Modifier.padding(12.dp)) {
                    draft.forEach { alias ->
                        Row(Modifier.padding(vertical = 2.dp).background(colors.soft, RoundedCornerShape(24.dp))
                            .padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Label(alias, Modifier.weight(1f, fill = false), colors.accent, 14f)
                            Action("×", modifier = Modifier.semantics { contentDescription = "移除$alias" }) {
                                draft = draft - alias
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Input(text, "添加别名…", Modifier.weight(1f), focus = true) { text = it }
                        Action("添加", newAlias.isNotEmpty() && !duplicate) {
                            draft = next
                            text = ""
                        }
                    }
                    if (duplicate) Label("别名已存在", color = colors.danger, size = 13f)
                }
            }
        }
    }
}

@Composable
internal fun Groups(state: SettingsState) {
    var editing by remember { mutableStateOf<DrawerGroup?>(null) }
    val groups = state.data.groups
    NavBar { Action("新建") { editing = DrawerGroup("", GroupKind.TAB) } }
    PageList {
        GroupKind.entries.forEach { kind ->
            val same = groups.filter { it.kind == kind }
            val title = if (kind == GroupKind.TAB) "标签页" else "文件夹"
            Group(title) {
                if (same.isEmpty()) QuietRow("新建$title") { editing = DrawerGroup("", kind) }
                same.forEachIndexed { i, group ->
                    if (i != 0) Rule()
                    key(group.id) {
                        GroupRow(group, { editing = group }) { delta ->
                            val position = (i + delta).coerceIn(same.indices)
                            if (position != i) {
                                val sorted = same.toMutableList()
                                sorted.add(position, sorted.removeAt(i))
                                val iterator = sorted.iterator()
                                state.edit("已调整${title}顺序") {
                                    setGroups(groups.map { if (it.kind == kind) iterator.next() else it })
                                }
                            }
                        }
                    }
                }
            }
        }
        Footer("拖动右侧手柄可调整顺序。抽屉分组不改变桌面上的文件夹。")
    }
    editing?.let { GroupEditor(state, it) { editing = null } }
}

@Composable
private fun GroupRow(group: DrawerGroup, edit: () -> Unit, move: (Int) -> Unit) {
    var dy by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(1) }
    Row(Modifier.fillMaxWidth().onSizeChanged { height = it.height }
        .zIndex(if (dy != 0f) 1f else 0f).graphicsLayer { translationY = dy }
        .background(if (dy == 0f) colors.card else colors.locate),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { QuietRow(group.name, "${group.members.size} 个应用", click = edit) }
        Box(Modifier.size(48.dp).semantics {
            contentDescription = "移动${group.name}"
            customActions = listOf(
                CustomAccessibilityAction("上移") { move(-1); true },
                CustomAccessibilityAction("下移") { move(1); true },
            )
        }.pointerInput(group, move) {
            detectDragGestures(onDragEnd = {
                move((dy / height).roundToInt())
                dy = 0f
            }, onDragCancel = { dy = 0f }) { change, amount ->
                change.consume()
                dy += amount.y
            }
        }, Alignment.Center) { Glyph(Mark.Handle) }
    }
}

@Composable
private fun GroupEditor(state: SettingsState, original: DrawerGroup, dismiss: () -> Unit) {
    val groups = state.data.groups
    val creating = groups.none { it.id == original.id }
    var draft by remember { mutableStateOf(original) }
    var picking by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(state.prefs.tabsPosition == "top") }
    val firstTab = draft.kind == GroupKind.TAB && groups.none { it.kind == GroupKind.TAB }
    val name = draft.name.trim()
    val duplicate = groups.any { it.id != draft.id && it.kind == draft.kind && it.name.equals(name, true) }
    if (picking) {
        var members by remember { mutableStateOf(draft.members) }
        var query by remember { mutableStateOf("") }
        QuietSheet("应用成员", { picking = false }, apply = {
            draft = draft.copy(members = members)
            picking = false
        }) {
            Input(query, "搜索全部应用", search = true) { query = it }
            Box(Modifier.height((androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.56f).dp)) {
                AppList(state, query) { app ->
                    Group { AppRow(app, "", app.id in members) { members = members.flip(app.id) } }
                }
            }
        }
    } else if (deleting) {
        QuietSheet("删除分组", { deleting = false }) {
            Group {
                Label("删除“${original.name}”分组不会卸载其中的 ${original.members.size} 个应用。", Modifier.padding(16.dp),
                    colors.secondary, 14f, center = true)
                Rule(0)
                Action("删除分组，保留应用", color = colors.danger, modifier = Modifier.fillMaxWidth()) {
                    state.edit("已删除“${original.name}”") { setGroups(groups - original) }
                    dismiss()
                }
            }
        }
    } else {
        QuietSheet(if (creating) "新建分组" else "编辑分组", dismiss,
            name.isNotBlank() && !duplicate && draft.copy(name = name) != original, apply = {
                state.edit {
                    setGroups(if (creating) groups + draft else groups.map { if (it.id == draft.id) draft else it })
                }
                if (firstTab && showTabs) state.prefs.tabsPosition = "top"
                dismiss()
            }) {
            QuietChoice(listOf("标签页", "文件夹"), draft.kind.ordinal) {
                draft = draft.copy(kind = GroupKind.entries[it])
            }
            Group {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label("名称", Modifier.padding(end = 16.dp))
                    Input(draft.name, "输入分组名称") { draft = draft.copy(name = it) }
                }
                if (duplicate) Label("名称已存在", Modifier.padding(start = 16.dp, bottom = 8.dp), colors.danger, 13f)
                Rule()
                QuietRow("应用成员", "${draft.members.size} 个应用") { picking = true }
                Rule()
                QuietRow("也在全部应用中显示", checked = draft.showInAll, toggle = { draft = draft.copy(showInAll = it) })
                if (firstTab) {
                    Rule()
                    QuietRow("在顶部显示标签页", checked = showTabs, toggle = { showTabs = it })
                }
            }
            if (!creating) Group {
                Action("删除分组", color = colors.danger, modifier = Modifier.fillMaxWidth()) { deleting = true }
            }
        }
    }
}
