package app.quietlauncher.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridPlanTest {
    private val normal = GridSpec(5, 7, true, 5, 1)
    private val whole = normal.copy(half = false)
    private fun icon(id: Int, x: Int, y: Int) = Placement(id, false, 1, x, y, 1, 1)

    @Test
    fun referenceHalfRowRemainsExactAcrossRebind() {
        val a = icon(1, 2, 9)
        val plan = GridPlan(normal, normal, listOf(a))
        assertTrue(plan.moves.isEmpty())
        assertEquals(288, 1440 * a.x / (normal.cols * normal.unit))
        assertEquals(1944, 144 + 2800 * a.y / (normal.rows * normal.unit))
        val preview = GridPlan(normal, whole, listOf(a))
        assertEquals(icon(1, 1, 4), preview.visibleMoves.single().after)
        assertEquals(a, preview.snapshot.single())
    }

    @Test
    fun wholeToHalfChangesRepresentationOnly() {
        val a = icon(1, 4, 6)
        val change = GridPlan(whole, normal, listOf(a))
        assertTrue(change.visibleMoves.isEmpty())
        assertEquals(icon(1, 8, 12), change.moves.single().after)
        assertEquals(a, GridPlan(normal, whole, listOf(change.moves.single().after)).moves.single().after)
    }

    @Test
    fun nearestFreeSpacePreservesExistingWidgetAndIcons() {
        val widget = icon(1, 2, 2).copy(width = 2, height = 2)
        val half = icon(2, 3, 6)
        val other = icon(3, 2, 6)
        val result = GridPlan(normal, whole, listOf(half, widget, other))
        assertEquals(icon(2, 2, 3), result.visibleMoves.single().after)
        assertEquals(0, result.newPages)
    }

    @Test
    fun reducingDockReusesFreeSlotsAndAllocatesNewPageForOverflow() {
        val before = normal.copy(pages = 2)
        val after = normal.copy(slots = 2)
        val dock = listOf(1, 4, 6, 9).map { Placement(it, true, it, it % 5, 0, 1, 1) }
        val plan = GridPlan(before, after, dock)
        assertEquals(3, plan.visibleMoves.size)
        assertEquals(1, plan.newPages)
        assertEquals(0, plan.moves.first().after.screen)
        assertEquals(listOf(0, 2), plan.moves.map { it.after }.filterNot { it.dock }.map { it.x })
    }

    @Test
    fun smallerFullGridDoesNotDisplaceInBoundsCells() {
        val before = List(35) { icon(it, it % 5 * 2, it / 5 * 2) }
        val plan = GridPlan(normal, whole.copy(cols = 2, rows = 2), before)
        assertEquals(31, plan.visibleMoves.size)
        assertEquals(8, plan.newPages)
        val moved = plan.moves.associate { it.after.id to it.after }
        val after = before.map { moved[it.id] ?: it }
        assertEquals(before.size, after.map { Triple(it.screen, it.x, it.y) }.toSet().size)
    }

    @Test
    fun changingDockOnlyKeepsWidgetLayersAndHalfCoordinates() {
        val bottom = icon(1, 2, 3).copy(width = 2, height = 2, widget = true)
        val top = icon(2, 3, 4).copy(widget = true)
        val plan = GridPlan(normal, normal.copy(pages = 2), listOf(bottom, top))
        assertTrue(plan.moves.isEmpty())
    }

    @Test
    fun invalidIconOverlapIsResolvedEvenWhenWidgetLayersArePresent() {
        val bottom = icon(1, 2, 3).copy(width = 2, height = 2, widget = true)
        val top = icon(2, 3, 4).copy(widget = true)
        val conflict = icon(3, 5, 6)
        val plan = GridPlan(normal, normal, listOf(bottom, top, conflict))
        val relocated = plan.visibleMoves.single().after
        assertEquals(3, relocated.id)
        assertTrue(relocated.x >= 6 || relocated.y >= 7)
    }

    @Test
    fun changingColumnsRetainsDockPagesAndRemapsRank() {
        val app = Placement(1, true, 8, 3, 0, 1, 1)
        val plan = GridPlan(normal.copy(pages = 2), normal.copy(slots = 4, pages = 2), listOf(app))
        assertEquals(7, plan.moves.single().after.screen)
        assertTrue(plan.visibleMoves.isEmpty())
    }

    @Test
    fun randomizedGridChangesAreLosslessAndRebindWithoutFurtherMoves() {
        val random = kotlin.random.Random(286)
        repeat(100) {
            val before = (0 until 35).map { icon(it, (it % 5) * 2, (it / 5) * 2) }
                .shuffled(random).take(random.nextInt(36)) +
                (0 until 10).map { Placement(it + 36, true, it, it % 5, 0, 1, 1) }.shuffled(random).take(random.nextInt(11))
            val target = GridSpec(random.nextInt(2, 8), random.nextInt(2, 10), random.nextBoolean(),
                random.nextInt(1, 8), random.nextInt(1, 4))
            val plan = GridPlan(normal.copy(pages = 2), target, before)
            val updates = plan.moves.associate { it.after.id to it.after }
            val after = before.map { updates[it.id] ?: it }
            assertEquals(before.map { it.id }, after.map { it.id })
            assertTrue(GridPlan(target, target, after).moves.isEmpty())
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun oversizedWidgetDoesNotGetDropped() {
        GridPlan(normal, normal.copy(cols = 2), listOf(icon(1, 0, 0).copy(width = 3)))
    }
}
