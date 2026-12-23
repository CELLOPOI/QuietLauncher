package app.quietlauncher.catalog

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.LauncherApps
import android.icu.text.Transliterator
import android.os.UserHandle
import android.os.UserManager
import org.json.JSONArray
import org.json.JSONObject

data class CatalogApp(
    val id: String,
    val label: String,
    val original: String,
    val component: ComponentName,
    val user: UserHandle,
)

class CatalogStore(context: Context) {
    private val app = context.applicationContext
    internal val prefs: SharedPreferences = app.getSharedPreferences("quiet_catalog", Context.MODE_PRIVATE)

    fun apps(): List<CatalogApp> {
        val launcher = app.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val apps = launcher.profiles.flatMap { user ->
            val serial = serial(app, user)
            val activities = try {
                launcher.getActivityList(null, user)
            } catch (_: SecurityException) {
                emptyList()
            }
            activities.map { info ->
                val name = info.label.toString()
                val key = key(serial, info.componentName)
                CatalogApp(key, name, name, info.componentName, info.user)
            }
        }
        return search(apps, "")
    }

    fun search(apps: List<CatalogApp>, query: String): List<CatalogApp> =
        index.search(apps.map { Entry(it.id, it.label, it, it.original) }, query, snapshot(), management = true)

    fun snapshot(): CatalogState = synchronized(lock) {
        val raw = prefs.getString("state", null) ?: return CatalogState()
        if (raw == cachedRaw) return cachedState
        decode(raw).also {
            cachedRaw = raw
            cachedState = it
        }
    }

    private fun update(edit: (CatalogState) -> CatalogState) = synchronized(lock) {
        val old = snapshot()
        val next = edit(old)
        if (old != next) {
            // 隐藏权限与成员关系在一次编辑中落盘，观察者只看到完整状态。
            prefs.edit().putString("state", encode(next)).apply()
        }
    }

    fun setHidden(ids: Collection<String>, hidden: Boolean) = update { it.setHidden(ids, hidden) }
    fun setSearchable(id: String, enabled: Boolean) = update { it.setSearchable(id, enabled) }
    fun setAliases(id: String, aliases: List<String>) = update { it.setAliases(id, aliases) }
    fun setGroups(groups: List<DrawerGroup>) = update { it.setGroups(groups) }
    fun restore(state: CatalogState) = update { state }

    companion object {
        private val lock = Any()
        private var cachedRaw: String? = null
        private var cachedState = CatalogState()

        @JvmStatic
        fun id(context: Context, component: ComponentName, user: UserHandle): String =
            key(serial(context, user), component)

        internal fun key(serial: Long, component: ComponentName): String =
            "${serial}#${component.flattenToString()}"

        internal fun serial(context: Context, user: UserHandle): Long =
            context.getSystemService(UserManager::class.java)!!.getSerialNumberForUser(user)
                .takeIf { it >= 0 } ?: (-user.hashCode().toLong() - 1)

        private val pinyin by lazy { Transliterator.getInstance("Han-Latin") }
        internal val index = CatalogIndex { label ->
            if (label.all { it.code < 128 }) label
            else synchronized(indexLock) { pinyin.transliterate(label) }
        }
        private val indexLock = Any()

        @JvmStatic
        fun warm(label: CharSequence?) {
            if (!label.isNullOrEmpty()) index.section(label.toString())
        }

        private fun encode(state: CatalogState) = JSONObject().apply {
            put("hidden", JSONObject(state.hidden))
            put("aliases", JSONObject().apply {
                state.aliases.forEach { (id, values) -> put(id, JSONArray(values)) }
            })
            put("groups", JSONArray().apply {
                state.groups.forEach { group ->
                    put(JSONObject().apply {
                        put("id", group.id)
                        put("name", group.name)
                        put("kind", group.kind.name)
                        put("members", JSONArray(group.members))
                        put("showInAll", group.showInAll)
                    })
                }
            })
        }.toString()

        private fun JSONArray.strings() = List(length()) { getString(it) }

        private fun decode(raw: String): CatalogState {
            val root = JSONObject(raw)
            val hidden = root.getJSONObject("hidden")
            val aliases = root.getJSONObject("aliases")
            val groups = root.getJSONArray("groups")
            return CatalogState(
                hidden.keys().asSequence().associateWith(hidden::getBoolean),
                aliases.keys().asSequence().associateWith { aliases.getJSONArray(it).strings() },
                List(groups.length()) { i ->
                    with(groups.getJSONObject(i)) {
                        DrawerGroup(
                            getString("name"),
                            GroupKind.valueOf(getString("kind")),
                            getJSONArray("members").strings().toSet(),
                            getBoolean("showInAll"),
                            getString("id"),
                        )
                    }
                },
            )
        }
    }
}
