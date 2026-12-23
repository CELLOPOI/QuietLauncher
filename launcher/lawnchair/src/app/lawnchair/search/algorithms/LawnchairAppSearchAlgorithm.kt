// Modified by CELLOPOI for QuietLauncher (2026). See NOTICE for license scope.
package app.lawnchair.search.algorithms

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.LauncherApps
import app.lawnchair.preferences.PreferenceManager
import app.quietlauncher.catalog.CatalogStore
import app.quietlauncher.catalog.Entry
import app.quietlauncher.settings.QuietPrefs
import com.android.launcher3.LauncherAppState
import com.android.launcher3.allapps.BaseAllAppsAdapter
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.ItemInfoWithIcon.FLAG_INSTALL_SESSION_ACTIVE
import com.android.launcher3.search.SearchCallback
import com.android.launcher3.util.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job

class LawnchairAppSearchAlgorithm(context: Context) : LawnchairSearchAlgorithm(context),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private val model = LauncherAppState.getInstance(context).model
    private val store = CatalogStore(context)
    private val settings = QuietPrefs(context)
    private val names = PreferenceManager.getInstance(context).customAppName
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val scope = CoroutineScope(Dispatchers.Default)
    private var pending: Job? = null
    private var generation = 0L
    private var lastQuery: String? = null
    private var lastCallback: SearchCallback<AdapterItem>? = null

    init {
        store.prefs.registerOnSharedPreferenceChangeListener(this)
        settings.prefs.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) {
        if (key != "state" && key != "oneRow") return
        doSearch(lastQuery ?: return, lastCallback ?: return)
    }

    override fun doSearch(query: String, callback: SearchCallback<AdapterItem>) {
        cancel(true)
        lastCallback = callback
        lastQuery = query
        val token = generation
        pending = model.runWhenModelLoaded(scope) { apps ->
            val state = store.snapshot()
            val serials = mutableMapOf<android.os.UserHandle, Long>()
            val entries = apps.data.mapNotNull { app ->
                val component = app.componentName ?: return@mapNotNull null
                if (app.isDisabled || app.isArchived || app.runtimeStatusFlags and FLAG_INSTALL_SESSION_ACTIVE != 0 ||
                    app.intent?.component == null
                ) return@mapNotNull null
                val serial = serials.getOrPut(app.user) { CatalogStore.serial(context, app.user) }
                val id = CatalogStore.key(serial, component)
                if (state.hidden[id] == false) return@mapNotNull null
                val label = app.title?.toString().orEmpty()
                val original = if (names[app.toComponentKey()].isNullOrEmpty()) label else {
                    try {
                        launcherApps?.resolveActivity(app.intent, app.user)?.label?.toString() ?: label
                    } catch (_: SecurityException) {
                        return@mapNotNull null
                    }
                }
                Entry(id, label, app, original)
            }
            val hits = CatalogStore.index.search(entries, query, state)
            // 直接复用已加载图标的 AppInfo，避免在主线程为每个匹配项重新解析组件。
            val limit = if (settings.oneRow) settings.drawerColumns.coerceAtLeast(1) else hits.size
            val items = hits.asSequence().take(limit).mapTo(ArrayList()) { AdapterItem.asApp(it) }
            if (items.isEmpty()) {
                items.add(AdapterItem(BaseAllAppsAdapter.VIEW_TYPE_EMPTY_SEARCH).apply {
                    itemInfo = AppInfo().apply { title = query }
                })
            }
            Executors.MAIN_EXECUTOR.execute {
                if (token == generation) callback.onSearchResult(query, items)
            }
        }
    }

    override fun cancel(interruptActiveRequests: Boolean) {
        generation++
        pending?.cancel()
        pending = null
        lastCallback = null
        lastQuery = null
    }
}
