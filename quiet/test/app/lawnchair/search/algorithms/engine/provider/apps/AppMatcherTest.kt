package app.lawnchair.search.algorithms.engine.provider.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class AppMatcherTest {
    @Test fun exactAndInitialsTakePrecedence() {
        assertEquals(MatchType.EXACT_MATCH, AppMatcher.match("Quiet Desk", "quiet desk").type)
        assertEquals(MatchType.INITIALS, AppMatcher.match("Quiet Desk", "qd").type)
    }

    @Test fun typoMatchesSingleWordInLongTitle() {
        assertEquals(MatchType.FUZZY, AppMatcher.match("Morning Calendar", "calndar").type)
    }

    @Test fun unrelatedNamesAreExcluded() {
        assertEquals(MatchType.NO_MATCH, AppMatcher.match("Calendar", "clock").type)
    }
}
