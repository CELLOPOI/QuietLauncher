// Modified by CELLOPOI for QuietLauncher (2026). See NOTICE for license scope.
package app.lawnchair.allapps

import android.content.Context
import android.content.SharedPreferences
import android.os.UserHandle
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.quietlauncher.catalog.CatalogStore
import app.quietlauncher.catalog.DrawerItem
import app.quietlauncher.catalog.DrawerPage
import app.quietlauncher.catalog.DrawerPaging
import app.quietlauncher.catalog.DrawerTabs
import app.quietlauncher.catalog.Entry
import app.quietlauncher.catalog.GroupKind
import app.quietlauncher.catalog.UsageRows
import app.quietlauncher.catalog.nearestAnchor
import app.quietlauncher.settings.QuietPrefs
import com.android.launcher3.InvariantDeviceProfile.OnIDPChangeListener
import com.android.launcher3.allapps.AllAppsRecyclerView
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.AlphabeticalAppsList
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.PrivateProfileManager
import com.android.launcher3.allapps.WorkProfileManager
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.views.ActivityContext

class LawnchairAlphabeticalAppsList<T>(
    private val context: T,
    appsStore: AllAppsStore<T>,
    workProfileManager: WorkProfileManager?,
    private val privateManager: PrivateProfileManager?,
) : AlphabeticalAppsList<T>(context, appsStore, workProfileManager, privateManager),
    OnIDPChangeListener,
    DefaultLifecycleObserver,
    SharedPreferences.OnSharedPreferenceChangeListener
    where T : Context, T : ActivityContext {

    private val store = CatalogStore(context)
    private val settings = QuietPrefs(context)
    private val usage = UsageRows(context) { onAppsUpdated() }
    private val isBrowse = workProfileManager != null || privateManager != null
    val isVerticalList = isBrowse && settings.drawerStyle == "list"
    val isHorizontal = isBrowse && settings.drawerStyle == "horizontal"
    private var recycler: AllAppsRecyclerView? = null
    private var paging: DrawerPaging? = null
    private var displayedIds = emptyList<String>()
    private var pageCount = 1
    private var page = 0
    private var tab = DrawerTabs.selected(store)
    private val anchorKey = if (workProfileManager == null) "personalAnchor" else "workAnchor"
    private data class QueryAnchor(val ids: List<String>, val position: Int, val offset: Int, val tab: String?)
    private var beforeSearch: QueryAnchor? = null
    private var restorePending = isBrowse && !isHorizontal && settings.savePosition
    private val scroll = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
            if (newState != RecyclerView.SCROLL_STATE_IDLE || !settings.savePosition || isHorizontal) return
            val manager = rv.layoutManager as? LinearLayoutManager ?: return
            val pos = manager.findFirstVisibleItemPosition()
            val anchor = displayedIds.getOrNull(pos) ?: return
            val child = manager.findViewByPosition(pos) ?: return
            store.prefs.edit().putString(anchorKey, anchor)
                .putInt(anchorKey + "Index", pos)
                .putInt(anchorKey + "Offset", manager.getDecoratedTop(child) - manager.paddingTop)
                .apply()
        }
    }

    init {
        context.deviceProfile.inv.addOnChangeListener(this)
        context.lifecycle.addObserver(this)
        if (isVerticalList) setNumAppsPerRowAllApps(1)
        store.prefs.registerOnSharedPreferenceChangeListener(this)
        if (isBrowse) usage.prefs.registerOnSharedPreferenceChangeListener(this)
        settings.prefs.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        paging?.release()
        usage.invalidate()
        usage.prefs.unregisterOnSharedPreferenceChangeListener(this)
        recycler?.removeOnScrollListener(scroll)
        recycler = null
        context.deviceProfile.inv.removeOnChangeListener(this)
        store.prefs.unregisterOnSharedPreferenceChangeListener(this)
        settings.prefs.unregisterOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) {
        if (!isBrowse) return
        if (prefs === usage.prefs) {
            usage.invalidate()
            recycler?.post { onAppsUpdated() }
            return
        }
        when (key) {
            DrawerTabs.ACTIVE, DrawerTabs.PAGE -> {
                clearAnchor()
                onAppsUpdated()
                recycler?.scrollToPosition(0)
            }
            "savePosition" -> if (!settings.savePosition) clearAnchor()
            "state", "foldersFirst", "smartFolders", "frequentApps", "frequentShortcuts" -> onAppsUpdated()
        }
    }

    fun bindRecycler(view: AllAppsRecyclerView) {
        if (!isBrowse || recycler === view) return
        recycler?.removeOnScrollListener(scroll)
        recycler = view
        paging?.release()
        if (isHorizontal) paging = DrawerPaging(view, settings.drawerEffect, ::turnPage)
        else {
            view.addOnScrollListener(scroll)
            view.post { restoreAnchor() }
        }
    }

    fun captureQueryAnchor() {
        if (!isBrowse || isHorizontal || beforeSearch != null) return
        val manager = recycler?.layoutManager as? LinearLayoutManager ?: return
        val first = manager.findFirstVisibleItemPosition()
        if (first !in displayedIds.indices) return
        val child = manager.findViewByPosition(first) ?: return
        beforeSearch = QueryAnchor(displayedIds, first, manager.getDecoratedTop(child) - manager.paddingTop, tab)
    }

    fun releaseQueryAnchor(restore: Boolean) {
        val anchor = beforeSearch ?: return
        beforeSearch = null
        if (!restore || anchor.tab != tab || displayedIds.isEmpty()) return
        val manager = recycler?.layoutManager as? LinearLayoutManager ?: return
        val first = nearestAnchor(anchor.ids, displayedIds, anchor.position)
        manager.scrollToPositionWithOffset(first, anchor.offset)
    }

    private fun clearAnchor() {
        beforeSearch = null
        restorePending = false
        store.prefs.edit().remove(anchorKey).remove(anchorKey + "Index").remove(anchorKey + "Offset").apply()
    }

    private fun restoreAnchor() {
        if (!restorePending || displayedIds.isEmpty()) return
        val manager = recycler?.layoutManager as? LinearLayoutManager ?: return
        restorePending = false
        val id = store.prefs.getString(anchorKey, null) ?: return
        val pos = displayedIds.indexOf(id).takeIf { it >= 0 }
            ?: store.prefs.getInt(anchorKey + "Index", 0).coerceIn(displayedIds.indices)
        manager.scrollToPositionWithOffset(pos, store.prefs.getInt(anchorKey + "Offset", 0))
    }

    fun cellHeight(defaultHeight: Int): Int {
        val profile = context.deviceProfile.allAppsProfile
        val minimum = (48 * context.resources.displayMetrics.density).toInt()
        if (isVerticalList) return maxOf(minimum, profile.iconSizePx + minimum / 3)
        if (!isHorizontal) return defaultHeight
        val view = recycler ?: return defaultHeight
        val height = view.height - view.paddingBottom - view.paddingTop
        if (height <= 0) return defaultHeight
        return maxOf(minimum, height / settings.drawerRows.coerceIn(1, 12))
    }

    private fun turnPage(direction: Int): Boolean {
        val current = DrawerPage(tab, page)
        val tabs = store.snapshot().groups.filter { it.kind == GroupKind.TAB }.map { it.id }
        val next = current.step(direction, pageCount, tabs, settings.isolateTabs, settings.drawerLoop)
        if (next == current) return false
        DrawerTabs.navigate(store, next)
        return true
    }

    override fun setNumAppsPerRowAllApps(numAppsPerRow: Int) {
        super.setNumAppsPerRowAllApps(if (isVerticalList) 1 else numAppsPerRow)
    }

    override fun onAppsUpdated() {
        val manager = recycler?.layoutManager as? LinearLayoutManager
        val previous = displayedIds
        val previousTab = tab
        val first = manager?.findFirstVisibleItemPosition() ?: -1
        val child = manager?.findViewByPosition(first)
        val offset = if (manager != null && child != null) manager.getDecoratedTop(child) - manager.paddingTop else 0
        displayedIds = emptyList()
        super.onAppsUpdated()
        if (restorePending) recycler?.post { restoreAnchor() }
        // 数据增删或排序变化时，保留入口与视口上沿的距离。主动切换分组从顶部开始。
        if (isBrowse && !isHorizontal && previousTab == tab && first in previous.indices &&
            previous != displayedIds && displayedIds.isNotEmpty() && (first > 0 || offset < 0)
        ) {
            manager?.scrollToPositionWithOffset(nearestAnchor(previous, displayedIds, first), offset)
        }
    }

    override fun addAppsWithSections(appList: List<AppInfo?>?, startPosition: Int): Int {
        if (appList.isNullOrEmpty()) return startPosition
        val state = store.snapshot()
        val serials = mutableMapOf<UserHandle, Long>()
        val entries = appList.filterNotNull().mapNotNull { app ->
            val component = app.componentName ?: return@mapNotNull null
            val serial = serials.getOrPut(app.user) { CatalogStore.serial(context, app.user) }
            val id = CatalogStore.key(serial, component)
            Entry(id, app.title?.toString().orEmpty(), app)
        }
        if (privateManager != null && isWorkOrPrivateSpace(appList)) {
            val visible = entries.filterNot { it.id in state.hidden }.map { it.value }
            return super.addAppsWithSections(visible, startPosition)
        }
        tab = DrawerTabs.selected(store)
        val classified = usage.withCategories(entries, state, tab)
        val ordinary = CatalogStore.index.drawer(entries, classified, tab, settings.foldersFirst)
        val frequent = if (tab == null) usage.recommendations(ordinary, settings.drawerColumns) else emptyList()
        val rows = if (frequent.isEmpty()) ordinary else frequent.map { it.first } + ordinary
        val shortcuts = frequent.associate { it.first.id to it.second }
        val shown = if (isHorizontal) {
            val size = context.deviceProfile.numShownAllAppsColumns.coerceAtLeast(1) *
                settings.drawerRows.coerceIn(1, 12)
            pageCount = ((rows.size + size - 1) / size).coerceAtLeast(1)
            page = store.prefs.getInt(DrawerTabs.PAGE, 0).coerceIn(0, pageCount - 1)
            rows.subList(page * size, minOf(rows.size, (page + 1) * size))
        } else rows
        displayedIds = List(startPosition) { "header-$it" } + shown.map { it.id }
        var position = startPosition
        var lastSection: String? = null
        for (row in shown) {
            val section = if (row.id in shortcuts) "常用" else CatalogStore.index.section(row.label)
            if (section != lastSection && !isHorizontal) {
                fastScrollerSections.add(FastScrollSectionInfo(section, position))
                lastSection = section
            }
            val item = when (row) {
                is DrawerItem.App -> AdapterItem.asApp(row.entry.value).apply {
                    quietShortcut = shortcuts[row.id]
                }
                is DrawerItem.Folder -> AdapterItem.asFolder(FolderInfo().apply {
                    title = row.label
                    // 抽屉文件夹不写入工作区数据库，也不修改全局模型的图标位置。
                    row.apps.forEach { add(AppInfo(it)) }
                })
            }
            mAdapterItems.add(item)
            position++
        }
        return position
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) {
        onAppsUpdated()
    }
}
