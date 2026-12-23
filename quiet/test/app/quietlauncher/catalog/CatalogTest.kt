package app.quietlauncher.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    private val pinyin = mapOf("计算器" to "jì suàn qì", "算账" to "suàn zhàng", "工具" to "gōng jù")
    private val index = CatalogIndex { pinyin[it] ?: it }
    private val a = Entry("1#calc/Main", "计算器", "a")
    private val b = Entry("2#calc/Main", "计算器", "b")
    private val c = Entry("1#pure/Main", "Pure 轻雨", "c")
    private val d = Entry("1#abc/Main", "Abc", "d")
    private val entries = listOf(b, a, c, d)
    private val folder = DrawerGroup("工具", GroupKind.FOLDER, setOf(a.id, b.id))
    private val tab = DrawerGroup("Work", GroupKind.TAB, setOf(b.id, d.id), false)
    private val state = CatalogState(groups = listOf(tab, folder))
        .setAliases(a.id, listOf(" 算账 ", "Sum", "sum ", ""))

    @Test fun searchUsesAliasesOriginalLabelAndPinyinAcrossGroups() {
        for (query in listOf("计算器", "ji suan qi", "JSQ", "suanqi", "算器")) {
            assertEquals(listOf("a", "b"), index.search(entries + a, query, state))
        }
        assertEquals(listOf("算账", "Sum"), state.aliases[a.id])
        for (query in listOf(" 算账", "sz", "SUANZHANG", "sum")) {
            assertEquals(listOf("a"), index.search(entries, query, state))
        }
        assertEquals(listOf("c"), index.search(entries, "PURE", state))
        assertEquals(listOf("a"), index.search(listOf(a.copy(label = "Math")), "jsq", state))
        assertEquals(emptyList<String>(), index.search(entries, "工具", state))
        assertEquals(emptyList<String>(), index.search(entries, "   ", state))
    }

    @Test fun exactBeforePrefixBeforePinyinBeforeSubstring() {
        val input = listOf(a, d.copy(label = "aJSQ"), b.copy(label = "JSQ Pro"), c.copy(label = "jsq"))
        assertEquals(listOf("c", "b", "a", "d"), index.search(input, "jsq", state))
        assertEquals(listOf("a", "d"), index.search(input, "sum", state.setAliases(d.id, listOf("sum all"))))
    }

    @Test fun hiddenPermissionsArePerEntryAndResetOnlyOnUnhide() {
        val hidden = state.setHidden(listOf(a.id, b.id), true)
            .setSearchable(a.id, false).setHidden(listOf(a.id), true)
        assertEquals(listOf("b"), index.search(entries, "jsq", hidden))
        assertEquals(emptyList<String>(), index.search(entries, "算账", hidden))
        assertEquals(listOf("a"), index.search(entries, "算账", hidden, management = true))
        assertEquals(listOf(c.id), index.drawer(entries, hidden).map { it.id })
        assertEquals(listOf(d.id), index.drawer(entries, hidden, tab.id).map { it.id })
        val restored = hidden.setHidden(listOf(a.id), false)
        assertEquals(state.groups, restored.groups)
        assertTrue(index.drawer(entries, restored).any { it.id == folder.id })
        assertEquals(true, restored.setHidden(listOf(a.id), true).hidden[a.id])
        assertFalse(restored.setSearchable(a.id, false).hidden.containsKey(a.id))
        assertTrue(index.search(listOf(b.copy(available = false)), "jsq", hidden).isEmpty())
    }

    @Test fun overlappingGroupsAndEmptyFolderUseVisibleMembersOnly() {
        val all = state.setGroups(listOf(folder, tab.copy(showInAll = true)))
        assertEquals(listOf(d.id, folder.id, a.id, b.id, c.id), index.drawer(entries, all).map { it.id })
        assertEquals(listOf(folder.id, d.id, a.id, b.id, c.id),
            index.drawer(entries, all, foldersFirst = true).map { it.id })
        assertEquals(listOf(folder.id, a.id, c.id), index.drawer(entries, state).map { it.id })
        val scoped = index.drawer(entries, state, tab.id)
        assertEquals(listOf(d.id, folder.id, b.id), scoped.map { it.id })
        assertEquals(listOf("b"), (scoped[1] as DrawerItem.Folder).apps)
        assertTrue(index.drawer(entries, state.setGroups(listOf(folder))).any { it.id == b.id })
        assertEquals(listOf(c.id), index.drawer(entries,
            state.setGroups(listOf(tab, folder.copy(showInAll = false)))).filterIsInstance<DrawerItem.App<*>>().map { it.id })
    }

    @Test fun validationAllowsSameNameAcrossKindsOnly() {
        assertTrue(runCatching { state.setGroups(listOf(folder.copy(name = " "))) }.isFailure)
        assertTrue(runCatching { state.setGroups(listOf(tab, tab.copy(id = "x", name = " WORK "))) }.isFailure)
        assertEquals(2, state.setGroups(listOf(tab, folder.copy(name = "Work"))).groups.size)
    }

    @Test fun sectionsAndCachedNamesStayStableAcrossRefreshes() {
        var calls = 0
        val cached = CatalogIndex { calls++; pinyin[it] ?: it }
        assertEquals("J", cached.section("计算器"))
        assertEquals("P", cached.section(c.label))
        assertEquals("#", cached.section("123"))
        assertEquals("#", cached.section("@"))
        repeat(30) { cached.search(entries, "jsq", state) }
        assertEquals(7, calls)
    }

    @Test fun contextCorrectsPolyphonicWordsWithoutDroppingFallback() {
        val raw = CatalogIndex { it.replace("银行", "yín xíng").replace("音乐", "yīn lè") }
        val input = listOf(a.copy(label = "银行"), b.copy(label = "音乐"))
        for (query in listOf("yinhang", "yh", "yinxing")) {
            assertEquals(listOf("a"), raw.search(input, query, state))
        }
        assertEquals(listOf("b"), raw.search(input, "yinyue", state))
    }

    @Test fun pageEdgesRespectIsolationAndLoop() {
        val first = DrawerPage(null, 0)
        val last = DrawerPage(null, 2)
        val tabs = listOf("one", "two")
        assertEquals(first, first.step(-1, 3, tabs, isolate = false, loop = false))
        assertEquals(last, first.step(-1, 3, tabs, isolate = true, loop = true))
        assertEquals(first, last.step(1, 3, tabs, isolate = true, loop = true))
        assertEquals(DrawerPage("one", 0), last.step(1, 3, tabs, isolate = false, loop = false))
        assertEquals(DrawerPage("two", Int.MAX_VALUE), first.step(-1, 3, tabs, isolate = false, loop = true))
        assertEquals(first, first.step(1, 1, emptyList(), isolate = false, loop = true))
    }

    @Test fun viewportFollowsComponentOrClosestSurvivor() {
        val old = listOf("a", "b", "c", "d")
        assertEquals(3, nearestAnchor(old, listOf("x", "a", "b", "c"), 2))
        assertEquals(1, nearestAnchor(old, listOf("b", "d"), 2))
        assertEquals(0, nearestAnchor(old, listOf("b", "a"), 3))
        assertEquals(0, nearestAnchor(old, emptyList(), 3))
    }

    @Test fun localUsageOnlyShowsEnabledAndEligibleEntries() {
        val sc = UsageHit(a.id, "compose:1")
        val counts = mapOf(a.id to 3, b.id to 9, sc.key to 5, c.id to 1)
        val visible = setOf(a.id, c.id)
        assertEquals(listOf(sc, UsageHit(a.id)), frequentEntries(counts, visible, true, true, 2))
        assertEquals(listOf(sc), frequentEntries(counts, visible, false, true, 5))
        assertEquals(listOf(UsageHit(a.id), UsageHit(c.id)), frequentEntries(counts, visible, true, false, 3))
        assertTrue(frequentEntries(counts, visible, false, false, 3).isEmpty())
        assertTrue(frequentEntries(emptyMap<String, Int>(), visible, true, true, 5).isEmpty())
    }

    @Test fun categoriesDoNotModifyUserGroupsOrCreateSingletons() {
        val auto = smartFolders(mapOf(a.id to "工具", b.id to "工具", c.id to "图像"))
        assertEquals(setOf(a.id, b.id), auto.single().members)
        assertTrue(auto.single().showInAll)
        assertEquals(listOf(tab, folder), state.groups)
    }
}
