package app.quietlauncher.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.quietlauncher.catalog.CatalogApp
import app.quietlauncher.catalog.CatalogStore
import com.android.launcher3.pm.UserCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal enum class Page(val title: String, val icon: Mark? = null) {
    Index("设置"),
    Find("搜索设置"),
    Desktop("桌面", Mark.Desktop),
    Dock("Dock 栏"),
    Drawer("应用抽屉", Mark.Drawer),
    Hidden("隐藏应用"),
    Groups("抽屉分组"),
    Folder("文件夹", Mark.Folder),
    Search("搜索", Mark.Search),
    Aliases("自定义别名"),
    Look("界面与外观", Mark.Look),
    Default("默认桌面", Mark.Home),
}

internal class Notice(val text: String, val undo: (() -> Unit)?)

internal class SettingsState(context: Context) {
    val prefs = QuietPrefs(context)
    val catalog = CatalogStore(context)
    var data by mutableStateOf(catalog.snapshot())
    var notice by mutableStateOf<Notice?>(null)
    var apps by mutableStateOf<List<CatalogApp>?>(null)
    var isHome by mutableStateOf(false)
    var work by mutableStateOf(false)
    var packs by mutableStateOf<Map<String, String>>(emptyMap())
    var refreshed by mutableIntStateOf(0)

    fun edit(text: String? = null, change: CatalogStore.() -> Unit) {
        val before = catalog.snapshot()
        catalog.change()
        val after = catalog.snapshot()
        data = after
        notice = text?.let {
            Notice(it) {
                if (catalog.snapshot() == after) catalog.restore(before)
                data = catalog.snapshot()
            }
        }
    }
}

internal data class Nav(val page: Page, val parent: String, val back: () -> Unit, val open: (Page, String) -> Unit)
internal val LocalNav = compositionLocalOf<Nav> { error("Missing settings navigation") }
internal val LocalSettingsScope = staticCompositionLocalOf<kotlinx.coroutines.CoroutineScope> {
    error("Missing settings scope")
}

@Composable
fun QuietSettings() {
    val context = LocalContext.current
    val state = remember { SettingsState(context) }
    var path by rememberSaveable { mutableStateOf(Page.Index.name) }
    var query by rememberSaveable { mutableStateOf("") }
    val holder = rememberSaveableStateHolder()
    val focus = LocalFocusManager.current
    val prefs = state.prefs
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, state) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> prefs.revision.intValue++ }
        prefs.prefs.registerOnSharedPreferenceChangeListener(listener)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                state.data = state.catalog.snapshot()
                val profiles = UserCache.INSTANCE.get(context)
                state.work = profiles.userProfiles.any { profiles.getUserInfo(it).isWork }
                state.isHome = when {
                    Build.VERSION.SDK_INT >= 29 -> context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true
                    else -> context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                        PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName
                }
                state.refreshed++
            }
        }
        val packages = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { state.refreshed++ }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, packages, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        owner.lifecycle.addObserver(observer)
        onDispose {
            context.unregisterReceiver(packages)
            owner.lifecycle.removeObserver(observer)
            prefs.prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    LaunchedEffect(state.refreshed) {
        state.packs = withContext(Dispatchers.IO) { findPacks(context) }
        state.apps = withContext(Dispatchers.IO) { state.catalog.apps() }
    }
    val back = {
        focus.clearFocus()
        if (path.endsWith("/Find")) query = ""
        path = path.substringBeforeLast('/')
    }
    BackHandler(path.contains('/'), back)
    val dark = when (prefs.theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val window = LocalActivity.current?.window
    SideEffect {
        window?.let {
            val bars = WindowCompat.getInsetsController(it, it.decorView)
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
        }
    }
    val palette = remember(dark) { Palette(dark) }
    CompositionLocalProvider(LocalPalette provides palette, LocalSettingsScope provides scope) {
        Box(Modifier.fillMaxSize().background(colors.bg).safeDrawingPadding().imePadding()) {
            AnimatedContent(path, transitionSpec = {
                val forward = targetState.length > initialState.length
                (slideInHorizontally(tween(220)) { if (forward) it else -it / 4 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(220)) { if (forward) -it / 4 else it } + fadeOut(tween(180)))
            }) { route ->
                val page = Page.valueOf(route.substringAfterLast('/').substringBefore(':'))
                val parent = Page.valueOf(route.substringBeforeLast('/').substringAfterLast('/').substringBefore(':'))
                val parentLabel = when (parent) {
                    Page.Find -> "“$query”"
                    Page.Drawer -> "抽屉"
                    else -> parent.title
                }
                val nav = Nav(page, parentLabel, back) { next, target ->
                    focus.clearFocus()
                    val destination = route + "/" + next.name + if (target.isEmpty()) "" else ":$target"
                    holder.removeState(destination)
                    path = destination
                }
                holder.SaveableStateProvider(route) {
                    val target = route.substringAfterLast('/').substringAfter(':', "")
                    CompositionLocalProvider(LocalNav provides nav, LocalTarget provides target) {
                        Column(Modifier.fillMaxSize().padding(horizontal = margin)) {
                            when (page) {
                                Page.Find -> FindSettings(state, query) { query = it }
                                Page.Hidden -> HiddenApps(state)
                                Page.Groups -> Groups(state)
                                Page.Aliases -> Aliases(state)
                                else -> {
                                    NavBar()
                                    PageList {
                                        when (page) {
                                            Page.Index -> Home(state)
                                            Page.Desktop -> Desktop(state)
                                            Page.Dock -> Dock(state)
                                            Page.Drawer -> Drawer(state)
                                            Page.Folder -> Folder(state)
                                            Page.Search -> Search(state)
                                            Page.Look -> Appearance(state)
                                            Page.Default -> DefaultHome(state)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            state.notice?.let { message ->
                LaunchedEffect(message) {
                    delay(4000)
                    state.notice = null
                }
                Row(Modifier.align(Alignment.BottomCenter).padding(20.dp)
                    .background(Color(0xFF27292D), RoundedCornerShape(26.dp)).heightIn(min = 50.dp)
                    .padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically) {
                    Label(message.text, Modifier.weight(1f).padding(vertical = 10.dp), Color.White, 14f)
                    message.undo?.let { undo ->
                        Action("撤销", color = Color(0xFF61E0D1)) {
                            state.notice = null
                            undo()
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavBar(right: @Composable () -> Unit = {}) {
    val nav = LocalNav.current
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
        if (nav.page != Page.Index) {
            Row(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.3f).heightIn(min = 48.dp)
                .clickable(onClick = nav.back), verticalAlignment = Alignment.CenterVertically) {
                Glyph(Mark.Back, colors.accent, 18)
                Label(nav.parent, color = colors.accent, size = 15f, lines = 1)
            }
        }
        Label(nav.page.title, if (nav.page == Page.Index) Modifier.align(Alignment.CenterStart)
            else Modifier.fillMaxWidth(0.44f), size = 18f, weight = FontWeight.SemiBold, center = nav.page != Page.Index)
        Box(Modifier.align(Alignment.CenterEnd)) { right() }
    }
}

@Composable
internal fun PageList(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 2.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
}

@Composable
private fun Home(state: SettingsState) {
    val nav = LocalNav.current
    val p = state.prefs
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.fill)
        .clickable { nav.open(Page.Find, "") }.heightIn(min = 36.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Glyph(Mark.Search, side = 15)
        Label("搜索设置", Modifier.padding(start = 6.dp), colors.secondary, 14f)
    }
    Group {
        val items = listOf(
            Page.Desktop to "${p.homeColumns} 列 × ${p.homeRows} 行 · " + if (p.dockEnabled) "底栏 ${p.dockSlots} 个" else "无底栏",
            Page.Drawer to if (p.drawerStyle == "list") "垂直列表" else "${p.drawerColumns} 列 × ${p.drawerRows} 行 · ${styles[p.drawerStyle]}",
            Page.Folder to "${if (p.folderImmersive) "沉浸" else "窗口"} · ${p.folderColumns} 列",
            Page.Search to "本机应用 · 拼音",
            Page.Look to "${state.packs[p.iconPack] ?: "系统默认"} · ${themes.getValue(p.theme)}",
        )
        items.forEachIndexed { i, (page, text) ->
            if (i > 0) Rule(46)
            QuietRow(page.title, text, icon = page.icon) { nav.open(page, "") }
        }
    }
    Group(footer = "QuietLauncher · 纯离线运行") {
        QuietRow("默认桌面", if (state.isHome) "已设为默认" else "未设为默认", icon = Mark.Home) {
            nav.open(Page.Default, "")
        }
    }
}

@Composable
private fun DefaultHome(state: SettingsState) {
    val context = LocalContext.current
    Group(footer = "更换默认桌面后，系统底边手势和最近任务仍由系统处理。") {
        if (state.isHome) QuietRow("QuietLauncher", "已设为默认")
        else QuietRow("选择默认桌面", "系统设置") {
            val chooser = Intent(Settings.ACTION_HOME_SETTINGS)
            if (runCatching { context.startActivity(chooser) }.isFailure &&
                runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }.isFailure) {
                state.notice = Notice("请在系统设置中打开默认应用，选择桌面。", null)
            }
        }
    }
}
