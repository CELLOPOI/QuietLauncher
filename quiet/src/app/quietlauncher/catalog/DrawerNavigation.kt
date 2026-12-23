package app.quietlauncher.catalog

internal data class DrawerPage(val tab: String?, val page: Int) {
    fun step(
        direction: Int,
        pageCount: Int,
        tabs: List<String>,
        isolate: Boolean,
        loop: Boolean,
    ): DrawerPage {
        val next = page + direction
        if (next in 0 until pageCount) return copy(page = next)
        if (!isolate && tabs.isNotEmpty()) {
            val sections = listOf(null) + tabs
            val target = sections.indexOf(tab) + direction
            if (!loop && target !in sections.indices) return this
            val index = (target + sections.size) % sections.size
            // 上一组的页数取决于成员与隐藏规则，在目标列表刷新后再确定末页。
            return DrawerPage(sections[index], if (direction > 0) 0 else Int.MAX_VALUE)
        }
        if (!loop || pageCount <= 1) return this
        return copy(page = if (direction > 0) 0 else pageCount - 1)
    }
}

internal fun nearestAnchor(previous: List<String>, current: List<String>, anchor: Int): Int {
    if (current.isEmpty() || previous.isEmpty()) return 0
    val start = anchor.coerceIn(previous.indices)
    val positions = current.withIndex().associate { it.value to it.index }
    for (delta in previous.indices) {
        previous.getOrNull(start + delta)?.let { positions[it] }?.let { return it }
        previous.getOrNull(start - delta)?.let { positions[it] }?.let { return it }
    }
    return start.coerceIn(current.indices)
}
