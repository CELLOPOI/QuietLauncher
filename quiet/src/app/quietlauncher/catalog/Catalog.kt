package app.quietlauncher.catalog

import java.text.Normalizer
import java.util.UUID

enum class GroupKind { TAB, FOLDER }

data class DrawerGroup(
    val name: String,
    val kind: GroupKind,
    val members: Set<String> = emptySet(),
    val showInAll: Boolean = true,
    val id: String = UUID.randomUUID().toString(),
)

data class CatalogState(
    // 缺少键表示正常，隐藏后才有独立的搜索开关。
    val hidden: Map<String, Boolean> = emptyMap(),
    val aliases: Map<String, List<String>> = emptyMap(),
    val groups: List<DrawerGroup> = emptyList(),
) {
    fun setHidden(ids: Collection<String>, hide: Boolean): CatalogState {
        val updated = hidden.toMutableMap()
        ids.forEach { if (hide) updated.putIfAbsent(it, true) else updated.remove(it) }
        return copy(hidden = updated)
    }

    fun setSearchable(id: String, enabled: Boolean) =
        if (id in hidden) copy(hidden = hidden + (id to enabled)) else this

    fun setAliases(id: String, values: List<String>): CatalogState {
        val clean = values.map(String::trim).filter(String::isNotEmpty).distinctBy { it.lowercase() }
        return copy(aliases = if (clean.isEmpty()) aliases - id else aliases + (id to clean))
    }

    fun setGroups(values: List<DrawerGroup>): CatalogState {
        val clean = values.map { it.copy(name = it.name.trim(), members = it.members.toSet()) }
        require(clean.none { it.name.isBlank() }) { "Group name cannot be blank" }
        require(clean.distinctBy { it.kind to it.name.lowercase() }.size == clean.size) {
            "Group name already exists"
        }
        require(clean.distinctBy { it.id }.size == clean.size) { "Duplicate group ID" }
        return copy(groups = clean)
    }
}

data class Entry<T>(
    val id: String,
    val label: String,
    val value: T,
    val original: String = label,
    val available: Boolean = true,
)

sealed interface DrawerItem<T> {
    val id: String
    val label: String

    data class App<T>(val entry: Entry<T>) : DrawerItem<T> {
        override val id get() = entry.id
        override val label get() = entry.label
    }

    data class Folder<T>(val group: DrawerGroup, val apps: List<T>) : DrawerItem<T> {
        override val id get() = group.id
        override val label get() = group.name
    }
}

/** 拼音只与名称有关。应用增删、别名或权限变化时可以复用其余名称的索引。 */
class CatalogIndex(private val romanize: (String) -> String) {
    private data class Name(val raw: String, val full: String, val initials: String, val alternatives: List<String>) {
        val section = full.firstOrNull()?.takeIf { it in 'a'..'z' }?.uppercase() ?: "#"

        fun rank(query: String): Int = when {
            raw == query -> 0
            raw.startsWith(query) -> 1
            full == query || initials == query || query in alternatives -> 2
            full.startsWith(query) || initials.startsWith(query) || alternatives.any { it.startsWith(query) } -> 3
            query in raw -> 4
            query in full || query in initials || alternatives.any { query in it } -> 5
            else -> Int.MAX_VALUE
        }
    }

    private val names = object : LinkedHashMap<String, Name>(512, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Name>?) = size > 2048
    }
    private val spaces = Regex("\\s+")
    private val tones = Regex("\\p{M}+")
    // ICU 按单字转写，常用词保留两种读法，按词组读音排序。
    private val readings = mapOf(
        "银行" to "yin hang", "音乐" to "yin yue", "重庆" to "chong qing",
        "长沙" to "chang sha", "长安" to "chang an", "长城" to "chang cheng",
        "长江" to "chang jiang", "长春" to "chang chun", "快乐" to "kuai le",
    )
    private val phrases = Regex(readings.keys.joinToString("|"))

    private fun normalize(value: String) = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase().trim().replace(spaces, "")

    private fun name(label: String): Name {
        synchronized(names) { names[label]?.let { return it } }
        val raw = normalize(label)
        fun syllables(value: String) = Normalizer.normalize(romanize(value), Normalizer.Form.NFD)
            .replace(tones, "").trim().lowercase().split(spaces)
        fun initials(words: List<String>) = words.joinToString("") { it.take(1) }
        val corrected = phrases.replace(label) { " " + readings.getValue(it.value) + " " }
        val words = syllables(corrected)
        val alternatives = if (corrected == label) emptyList() else {
            val original = syllables(label)
            listOf(original.joinToString(""), initials(original))
        }
        val indexed = Name(raw, words.joinToString(""), initials(words), alternatives)
        synchronized(names) { names[label] = indexed }
        return indexed
    }

    fun section(label: String) = name(label).section

    private fun <T> order(label: (T) -> String, id: (T) -> String) =
        compareBy<T> { name(label(it)).section }
            .thenBy { name(label(it)).full }
            .thenBy { name(label(it)).raw }
            .thenBy { id(it).substringAfter('#') }
            .thenBy { id(it) }

    fun <T> search(
        entries: Iterable<Entry<T>>,
        query: String,
        state: CatalogState,
        management: Boolean = false,
    ): List<T> {
        val key = normalize(query)
        if (key.isEmpty() && !management) return emptyList()
        return entries.asSequence()
            .filter { management || (it.available && state.hidden[it.id] != false) }
            .distinctBy { it.id }
            .mapNotNull { entry ->
                var rank = name(entry.label).rank(key)
                if (entry.original != entry.label) rank = minOf(rank, name(entry.original).rank(key))
                for (alias in state.aliases[entry.id].orEmpty()) rank = minOf(rank, name(alias).rank(key))
                if (rank == Int.MAX_VALUE) null else entry to rank
            }
            .sortedWith(compareBy<Pair<Entry<T>, Int>> { it.second }
                .then(order({ it.first.label }, { it.first.id })))
            .map { it.first.value }.toList()
    }

    fun <T> drawer(
        entries: Iterable<Entry<T>>,
        state: CatalogState,
        tabId: String? = null,
        foldersFirst: Boolean = false,
    ): List<DrawerItem<T>> {
        val tab = state.groups.firstOrNull { it.kind == GroupKind.TAB && it.id == tabId }
        val excluded = if (tab == null) state.groups.filterNot { it.showInAll }
            .flatMapTo(hashSetOf()) { it.members } else emptySet()
        val visible = entries.filter { it.id !in state.hidden && (tab == null || it.id in tab.members) }
            .distinctBy { it.id }.sortedWith(order({ it.label }, { it.id }))
        val apps = visible.filterNot { it.id in excluded }.map { DrawerItem.App(it) }
        val folders = state.groups.filter { it.kind == GroupKind.FOLDER }.mapNotNull { group ->
            val members = visible.filter { it.id in group.members }.map { it.value }
            if (members.isEmpty()) null else DrawerItem.Folder(group, members)
        }
        val byName = order<DrawerItem<T>>({ it.label }, { it.id })
        return when {
            folders.isEmpty() -> apps
            foldersFirst -> folders.sortedWith(byName) + apps
            else -> (folders + apps).sortedWith(byName)
        }
    }
}
