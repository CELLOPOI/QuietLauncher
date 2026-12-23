package app.quietlauncher.catalog

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import app.quietlauncher.settings.QuietPrefs
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_ALL_APPS
import com.android.launcher3.LauncherSettings.Favorites.ITEM_TYPE_APPLICATION
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.shortcuts.ShortcutRequest
import com.android.launcher3.util.Executors

internal class UsageRows(context: Context, private val refresh: () -> Unit) {
    private val app = context.applicationContext
    private val settings = QuietPrefs(context)
    val prefs = LocalUsage.prefs(app)
    private var requested = emptyList<UsageHit>()
    private var loaded = emptyMap<UsageHit, WorkspaceItemInfo>()
    private var version = 0

    fun invalidate() {
        version++
        requested = emptyList()
        loaded = emptyMap()
    }

    fun recommendations(
        rows: List<DrawerItem<AppInfo>>,
        limit: Int,
    ): List<Pair<DrawerItem<AppInfo>, WorkspaceItemInfo?>> {
        if (!settings.frequentApps && !settings.frequentShortcuts) return emptyList()
        val available = rows.filterIsInstance<DrawerItem.App<AppInfo>>()
            .filterNot { it.entry.value.isDisabled || it.entry.value.isArchived }
            .associateBy { it.id }
        val hits = frequentEntries(
            prefs.all, available.keys, settings.frequentApps, settings.frequentShortcuts, limit,
        )
        val shortcuts = hits.filter { it.shortcut != null }
        if (shortcuts != requested) {
            requested = shortcuts
            val generation = ++version
            loaded = emptyMap()
            if (shortcuts.isNotEmpty()) {
                Executors.MODEL_EXECUTOR.execute {
                    val resolved = shortcuts.mapNotNull { hit ->
                        val owner = available.getValue(hit.owner).entry.value
                        val component = owner.componentName ?: return@mapNotNull null
                        val info = ShortcutRequest(app, owner.user)
                            .forPackage(component.packageName, listOf(hit.shortcut!!))
                            .query(ShortcutRequest.ALL)
                            .firstOrNull { it.isEnabled && it.activity == component } ?: return@mapNotNull null
                        val item = WorkspaceItemInfo(info, app).apply { container = CONTAINER_ALL_APPS }
                        LauncherAppState.getInstance(app).iconCache.getShortcutIcon(item, info)
                        hit to item
                    }.toMap()
                    Executors.MAIN_EXECUTOR.execute {
                        if (version == generation) {
                            loaded = resolved
                            refresh()
                        }
                    }
                }
            }
        }
        return hits.mapNotNull { hit ->
            val shortcut = loaded[hit]
            if (hit.shortcut != null && shortcut == null) return@mapNotNull null
            val appRow = available.getValue(hit.owner)
            DrawerItem.App(appRow.entry.copy(id = "frequent:${hit.key}")) to shortcut
        }
    }

    fun withCategories(entries: List<Entry<AppInfo>>, state: CatalogState, tab: String?): CatalogState {
        if (!settings.smartFolders) return state
        val members = state.groups.firstOrNull { it.id == tab }?.members
        val categories = buildMap {
            for (entry in entries) {
                if (entry.id in state.hidden || (members != null && entry.id !in members)) continue
                val category = entry.value.quietCategory
                if (category == ApplicationInfo.CATEGORY_UNDEFINED) continue
                val title = ApplicationInfo.getCategoryTitle(app, category) ?: continue
                put(entry.id, title.toString())
            }
        }
        return state.copy(groups = state.groups + smartFolders(categories))
    }
}

object LocalUsage {
    internal fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences("quiet_usage", Context.MODE_PRIVATE)

    @JvmStatic
    fun record(context: Context, item: ItemInfo?) {
        val component = item?.targetComponent ?: return
        val shortcut = (item as? WorkspaceItemInfo)?.deepShortcutId
        val settings = QuietPrefs(context)
        if (shortcut != null) {
            if (!settings.frequentShortcuts) return
        } else if (!settings.frequentApps || item.itemType != ITEM_TYPE_APPLICATION) return
        val id = CatalogStore.id(context, component, item.user)
        if (id in CatalogStore(context).snapshot().hidden) return
        val key = UsageHit(id, shortcut).key
        val store = prefs(context)
        store.edit().putInt(key, store.getInt(key, 0) + 1).apply()
    }

    @JvmStatic
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
