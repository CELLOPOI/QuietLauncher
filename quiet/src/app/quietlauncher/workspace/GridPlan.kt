package app.quietlauncher.workspace

/** 桌面原点以当前模式的最小步长存储，宽高始终用完整格。底栏用全局槽位序号。 */
internal data class GridSpec(
    val cols: Int,
    val rows: Int,
    val half: Boolean,
    val slots: Int,
    val pages: Int,
) {
    val unit = if (half) 2 else 1
}

internal data class Placement(
    val id: Int,
    val dock: Boolean,
    val screen: Int,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val widget: Boolean = false,
    val widgetId: Int = -1,
)

internal data class Move(val before: Placement, val after: Placement)

internal class GridPlan(
    val old: GridSpec,
    val target: GridSpec,
    val snapshot: List<Placement>,
) {
    val moves = mutableListOf<Move>()
    var newPages = 0
        private set
    private val dock = BooleanArray(target.slots * target.pages)
    private val occupied = mutableMapOf<Int, IntArray>()
    private val width = target.cols * target.unit
    private val height = target.rows * target.unit
    private val lastPage = snapshot.filterNot { it.dock }.maxOfOrNull { it.screen } ?: 0

    val visibleMoves get() = moves.filter { (a, b) ->
        if (a.dock) {
            !b.dock || a.screen / old.slots != b.screen / target.slots ||
                a.screen % old.slots != b.screen % target.slots
        } else {
            a.screen != b.screen || a.x * target.unit != b.x * old.unit ||
                a.y * target.unit != b.y * old.unit
        }
    }

    init {
        val displaced = mutableListOf<Placement>()
        // 先保留所有不必移动的位置，避免靠前的越界图标挤走原本合法的图标。
        for (p in snapshot) {
            require(p.width in 1..target.cols && p.height in 1..target.rows)
            val candidate = if (p.dock) {
                val page = p.screen / old.slots
                val col = p.screen % old.slots
                if (page < target.pages && col < target.slots) dockPosition(p, page * target.slots + col)
                else null
            } else {
                val x = p.x * target.unit
                val y = p.y * target.unit
                if (x % old.unit == 0 && y % old.unit == 0) {
                    p.copy(x = x / old.unit, y = y / old.unit).takeIf { vacant(it, preserveLayers = true) }
                } else null
            }
            if (candidate == null) displaced.add(p) else reserve(p, candidate)
        }
        for (p in displaced.sortedByDescending { it.width * it.height }) {
            val candidate = if (p.dock) {
                val rank = dock.indices.filterNot { dock[it] }.minByOrNull { kotlin.math.abs(it - p.screen) }
                rank?.let { dockPosition(p, it) }
            } else nearest(p, p.screen)
            reserve(p, candidate ?: overflow(p))
        }
    }

    private fun dockPosition(p: Placement, rank: Int) =
        p.copy(screen = rank, x = rank % target.slots, y = 0)

    private fun overflow(p: Placement): Placement {
        for (i in 1..newPages) nearest(p, lastPage + i)?.let { return it }
        newPages++
        return p.copy(dock = false, screen = lastPage + newPages, x = 0, y = 0)
    }

    private fun nearest(p: Placement, page: Int): Placement? {
        val x0 = if (p.dock) 0 else p.x * target.unit
        val y0 = if (p.dock) 0 else p.y * target.unit
        var best: Placement? = null
        var min = Int.MAX_VALUE
        for (y in 0..height - p.height * target.unit) {
            for (x in 0..width - p.width * target.unit) {
                val dx = x * old.unit - x0
                val dy = y * old.unit - y0
                val distance = dx * dx + dy * dy
                if (distance >= min) continue
                val candidate = p.copy(dock = false, screen = page, x = x, y = y)
                if (vacant(candidate)) {
                    min = distance
                    best = candidate
                }
            }
        }
        return best
    }

    private fun vacant(p: Placement, preserveLayers: Boolean = false): Boolean {
        if (p.x < 0 || p.y < 0 || p.x + p.width * target.unit > width ||
            p.y + p.height * target.unit > height
        ) return false
        val page = occupied[p.screen] ?: return true
        forCells(p) {
            if (page[it] != 0 && !(preserveLayers && p.widget && page[it] == 2)) return false
        }
        return true
    }

    private inline fun forCells(p: Placement, action: (Int) -> Unit) {
        for (y in p.y until p.y + p.height * target.unit) {
            for (x in p.x until p.x + p.width * target.unit) action(y * width + x)
        }
    }

    private fun reserve(before: Placement, after: Placement) {
        if (after.dock) {
            check(!dock[after.screen])
            dock[after.screen] = true
        } else {
            val page = occupied.getOrPut(after.screen) { IntArray(width * height) }
            forCells(after) { page[it] = if (after.widget) 2 else 1 }
        }
        if (before != after) moves.add(Move(before, after))
    }
}
