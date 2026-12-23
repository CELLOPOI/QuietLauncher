package app.quietlauncher.catalog

internal data class UsageHit(val owner: String, val shortcut: String? = null) {
    val key get() = if (shortcut == null) owner else "${owner}:${shortcut}"
}

internal fun frequentEntries(
    counts: Map<String, *>,
    eligible: Set<String>,
    apps: Boolean,
    shortcuts: Boolean,
    limit: Int,
): List<UsageHit> = counts.entries.asSequence()
    .filter { (it.value as? Int ?: 0) > 0 }
    .sortedWith(compareByDescending<Map.Entry<String, *>> { it.value as Int }.thenBy { it.key })
    .mapNotNull { (key) ->
        val id = key.substringBefore(':')
        val shortcut = key.substringAfter(':', "").ifEmpty { null }
        if (id !in eligible || (if (shortcut == null) !apps else !shortcuts)) null
        else UsageHit(id, shortcut)
    }.take(limit).toList()

internal fun smartFolders(visibleCategories: Map<String, String>): List<DrawerGroup> =
    visibleCategories.entries.groupBy({ it.value }, { it.key }).mapNotNull { (title, members) ->
        if (members.size < 2) null else DrawerGroup(title, GroupKind.FOLDER, members.toSet(), id = "auto:$title")
    }
