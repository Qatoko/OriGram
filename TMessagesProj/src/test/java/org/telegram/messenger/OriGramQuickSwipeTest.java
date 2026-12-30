package org.telegram.messenger;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramQuickSwipeTest {
    @Test public void recognizesOnlyIntentionalHorizontalMotion() {
        assertEquals(OriGramQuickSwipe.WAIT, OriGramQuickSwipe.classify(8, 1, 12, 50, 500));
        assertEquals(OriGramQuickSwipe.NEXT, OriGramQuickSwipe.classify(-24, 5, 12, 50, 500));
        assertEquals(OriGramQuickSwipe.PREVIOUS, OriGramQuickSwipe.classify(24, 5, 12, 50, 500));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classify(10, 24, 12, 50, 500));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classify(24, 1, 12, 500, 500));
        assertFalse(OriGramQuickSwipe.shouldCommit(1, -47, 0, 48));
        assertFalse(OriGramQuickSwipe.shouldCommit(1, 60, 0, 48));
        assertFalse(OriGramQuickSwipe.shouldCommit(1, -60, 40, 48));
        assertTrue(OriGramQuickSwipe.shouldCommit(1, -60, 5, 48));
        assertTrue(OriGramQuickSwipe.shouldCommit(-1, 60, 5, 48));
    }

    @Test public void headerDirectionsCanBeDisabledIndependently() {
        assertEquals(OriGramQuickSwipe.NEXT, OriGramQuickSwipe.classifyHeader(-24, 2, 12, 50, 500, true, false));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(-24, 2, 12, 50, 500, false, true));
        assertEquals(OriGramQuickSwipe.DOWN, OriGramQuickSwipe.classifyHeader(2, 24, 12, 50, 500, false, true));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(2, 24, 12, 50, 500, true, false));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(2, 24, 12, 50, 500, false, false));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(2, 24, 12, 500, 500, true, true));
        assertEquals(OriGramQuickSwipe.REJECT, OriGramQuickSwipe.classifyHeader(2, -24, 12, 50, 500, true, true));
        assertEquals(OriGramQuickSwipe.WAIT, OriGramQuickSwipe.classifyHeader(3, 5, 12, 50, 500, true, true));
    }

    @Test public void reversingNavigationChangesOnlyTheNeighborDirection() {
        assertEquals(OriGramQuickSwipe.NEXT, OriGramQuickSwipe.neighborDirection(OriGramQuickSwipe.NEXT, false));
        assertEquals(OriGramQuickSwipe.PREVIOUS, OriGramQuickSwipe.neighborDirection(OriGramQuickSwipe.NEXT, true));
        assertEquals(OriGramQuickSwipe.NEXT, OriGramQuickSwipe.neighborDirection(OriGramQuickSwipe.PREVIOUS, true));
        assertEquals(OriGramQuickSwipe.PREVIOUS, OriGramQuickSwipe.neighborDirection(OriGramQuickSwipe.PREVIOUS, false));
        assertEquals(OriGramQuickSwipe.DOWN, OriGramQuickSwipe.neighborDirection(OriGramQuickSwipe.DOWN, true));
        List<Integer> order = Arrays.asList(10, 20, 30);
        assertEquals(Integer.valueOf(10), OriGramQuickSwipe.neighbor(order, i -> i == 20, i -> true,
                OriGramQuickSwipe.neighborDirection(OriGramQuickSwipe.NEXT, true)));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 10, i -> true,
                OriGramQuickSwipe.neighborDirection(OriGramQuickSwipe.NEXT, true)));
        assertTrue(OriGramQuickSwipe.shouldCommit(OriGramQuickSwipe.NEXT, -60, 0, 48));
    }

    @Test public void unreadFilterKeepsReadAnchorAndSkipsReadCandidates() {
        assertTrue(OriGramQuickSwipe.matchesUnread(false, 0, 0, false));
        assertFalse(OriGramQuickSwipe.matchesUnread(true, 0, 0, false));
        assertTrue(OriGramQuickSwipe.matchesUnread(true, 1, 0, false));
        assertTrue(OriGramQuickSwipe.matchesUnread(true, 0, 1, false));
        assertTrue(OriGramQuickSwipe.matchesUnread(true, 0, 0, true));
        List<Integer> order = Arrays.asList(10, 20, 30, 40, 50);
        assertEquals(Integer.valueOf(40), OriGramQuickSwipe.neighbor(order, i -> i == 20,
                i -> OriGramQuickSwipe.matchesUnread(true, i == 40 ? 1 : 0, 0, false), OriGramQuickSwipe.NEXT));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 20,
                i -> OriGramQuickSwipe.matchesUnread(true, i == 40 ? 1 : 0, 0, false), OriGramQuickSwipe.PREVIOUS));
    }

    @Test public void panelSearchSupportsNamesAndPublicUsernamePrefixes() {
        List<String> usernames = Arrays.asList("origram_news", "news_alias");
        assertTrue(OriGramQuickSwipe.matchesPanelQuery("  NEWS  ", "новости origram", usernames));
        assertTrue(OriGramQuickSwipe.matchesPanelQuery("@ORI", "новости origram", usernames));
        assertTrue(OriGramQuickSwipe.matchesPanelQuery("@news_a", "новости origram", usernames));
        assertTrue(OriGramQuickSwipe.matchesPanelQuery("новости", "новости origram", usernames));
        assertFalse(OriGramQuickSwipe.matchesPanelQuery("@новости", "новости origram", usernames));
        assertFalse(OriGramQuickSwipe.matchesPanelQuery("@alias", "новости origram", usernames));
        assertTrue(OriGramQuickSwipe.matchesPanelQuery("@", "новости origram", usernames));
        assertFalse(OriGramQuickSwipe.matchesPanelQuery("@", "тема", java.util.Collections.emptyList()));
        assertTrue(OriGramQuickSwipe.matchesPanelQuery("", "тема", java.util.Collections.emptyList()));
    }

    @Test public void panelSearchMatchesAllTermsRegardlessOfOrder() {
        List<String> usernames = Arrays.asList("origram_news", "news_alias");
        String title = "новости проекта origram";
        assertTrue(new OriGramQuickSwipe.PanelQuery("ORIGRAM новости").matches(title, usernames));
        assertTrue(new OriGramQuickSwipe.PanelQuery("проекта @ori").matches(title, usernames));
        assertTrue(new OriGramQuickSwipe.PanelQuery("@news_a новости").matches(title, usernames));
        assertTrue(new OriGramQuickSwipe.PanelQuery("новости   проекта").matches(title, usernames));
        assertTrue(new OriGramQuickSwipe.PanelQuery("\u00a0новости\u2003origram\u00a0").matches(title, usernames));
        assertFalse(new OriGramQuickSwipe.PanelQuery("новости нет").matches(title, usernames));
        assertFalse(new OriGramQuickSwipe.PanelQuery("@новости проекта").matches(title, usernames));
        assertFalse(new OriGramQuickSwipe.PanelQuery("@gram").matches(title, usernames));
        assertFalse(new OriGramQuickSwipe.PanelQuery("@news_a нет").matches(title, usernames));
        assertTrue(new OriGramQuickSwipe.PanelQuery("тема").matches("тема", null));
        assertFalse(new OriGramQuickSwipe.PanelQuery("@").matches("тема", null));
        assertTrue(new OriGramQuickSwipe.PanelQuery("\u00a0\u2003").isEmpty());
        assertTrue(new OriGramQuickSwipe.PanelQuery(null).isEmpty());
    }

    @Test public void panelSearchExplainsPublicUsernameMatches() {
        List<String> usernames = Arrays.asList("origram_news", "news_alias");
        String title = "новости origram";
        assertNull(new OriGramQuickSwipe.PanelQuery("").matchingUsername(title, usernames));
        assertNull(new OriGramQuickSwipe.PanelQuery("origram").matchingUsername(title, usernames));
        assertNull(new OriGramQuickSwipe.PanelQuery("новости origram").matchingUsername(title, usernames));
        assertEquals("origram_news", new OriGramQuickSwipe.PanelQuery("@ori").matchingUsername(title, usernames));
        assertEquals("news_alias", new OriGramQuickSwipe.PanelQuery("новости @news").matchingUsername(title, usernames));
        assertEquals("news_alias", new OriGramQuickSwipe.PanelQuery("news").matchingUsername(title, usernames));
        assertEquals("origram_news", new OriGramQuickSwipe.PanelQuery("news @ori").matchingUsername(title, usernames));
        assertEquals("origram_news", new OriGramQuickSwipe.PanelQuery("@").matchingUsername(title, usernames));
        assertNull(new OriGramQuickSwipe.PanelQuery("тема").matchingUsername("тема", null));
    }

    @Test public void panelSearchAcceptsOnlySimplePublicLinksAsExactUsernames() {
        List<String> usernames = Arrays.asList("origram_news", "news_alias");
        String title = "новости origram";
        for (String link : Arrays.asList("t.me/origram_news", "https://t.me/ORIGRAM_NEWS/",
                "http://telegram.me/origram_news", "\u00a0https://t.me/origram_news\u2003")) {
            OriGramQuickSwipe.PanelQuery query = new OriGramQuickSwipe.PanelQuery(link);
            assertTrue(query.matches(title, usernames));
            assertEquals("origram_news", query.matchingUsername(title, usernames));
            assertFalse(query.matches(title, Arrays.asList("origram_news_extra")));
            assertFalse(query.matches(link, null));
        }
        assertTrue(new OriGramQuickSwipe.PanelQuery("https://t.me/news_alias").matches(title, usernames));
        assertFalse(new OriGramQuickSwipe.PanelQuery("t.me/ori").matches(title, usernames));
        for (String link : Arrays.asList("https://t.me/+origram_news", "https://t.me/joinchat/origram_news",
                "https://t.me/origram_news/42", "https://t.me/origram_news?start=1",
                "https://t.me.evil.org/origram_news", "https://evil.org/t.me/origram_news",
                "https://t.me@evil.org/origram_news", "https://t.me/%6frigram_news")) {
            OriGramQuickSwipe.PanelQuery query = new OriGramQuickSwipe.PanelQuery(link);
            assertFalse(query.matches(title, usernames));
            assertNull(query.matchingUsername(title, usernames));
        }
    }

    @Test public void searchRequiresDeliberateDownwardRelease() {
        assertFalse(OriGramQuickSwipe.shouldCommitDown(0, 47, 48));
        assertFalse(OriGramQuickSwipe.shouldCommitDown(0, -60, 48));
        assertFalse(OriGramQuickSwipe.shouldCommitDown(40, 60, 48));
        assertTrue(OriGramQuickSwipe.shouldCommitDown(0, 48, 48));
        assertTrue(OriGramQuickSwipe.shouldCommitDown(-15, 60, 48));
    }

    @Test public void screenDragFollowsDirectionAndStopsAtBound() {
        assertEquals(0f, OriGramQuickSwipe.screenDragOffset(1, -8, 12, 400, 104), .001f);
        assertEquals(-48f, OriGramQuickSwipe.screenDragOffset(1, -60, 12, 400, 104), .001f);
        assertEquals(48f, OriGramQuickSwipe.screenDragOffset(-1, 60, 12, 400, 104), .001f);
        assertEquals(-104f, OriGramQuickSwipe.screenDragOffset(1, -500, 12, 200, 104), .001f);
        assertEquals(-130f, OriGramQuickSwipe.screenDragOffset(1, -500, 12, 200, 200), .001f);
        assertEquals(0f, OriGramQuickSwipe.screenDragOffset(1, 60, 12, 400, 104), .001f);
    }

    @Test public void fullScreenReleaseUsesDistanceVelocityAndReversal() {
        assertEquals(132f, OriGramQuickSwipe.screenCommitDistance(400, 12, 48), .001f);
        assertFalse(OriGramQuickSwipe.shouldCommitScreen(1, -60, 0, 0, 0, 400, 12, 48, 900));
        assertTrue(OriGramQuickSwipe.shouldCommitScreen(1, -140, 0, 0, 0, 400, 12, 48, 900));
        assertTrue(OriGramQuickSwipe.shouldCommitScreen(1, -60, 4, -1200, 100, 400, 12, 48, 900));
        assertTrue(OriGramQuickSwipe.shouldCommitScreen(-1, 60, 4, 1200, 100, 400, 12, 48, 900));
        assertFalse(OriGramQuickSwipe.shouldCommitScreen(1, -140, 0, 1200, 0, 400, 12, 48, 900));
        assertFalse(OriGramQuickSwipe.shouldCommitScreen(1, -60, 40, -1200, 0, 400, 12, 48, 900));
        assertFalse(OriGramQuickSwipe.shouldCommitScreen(1, -60, 0, -1200, 1000, 400, 12, 48, 900));
        assertFalse(OriGramQuickSwipe.shouldCommitScreen(1, -20, 0, -4000, 0, 400, 12, 48, 900));
        assertEquals(260L, OriGramQuickSwipe.screenSettleDuration(400, 0, 0));
        assertEquals(195L, OriGramQuickSwipe.screenSettleDuration(400, 260, 0));
        assertEquals(140L, OriGramQuickSwipe.screenSettleDuration(400, 260, 3000));
    }

    @Test public void sampleVisitsFreezeSwipeOrderButUpdatePanelRanks() {
        OriGramQuickSwipe.SampleVisits visits = new OriGramQuickSwipe.SampleVisits(Arrays.asList(2, 4, 0, 3, 1));
        assertEquals(Integer.valueOf(4), visits.neighbor(2, i -> true, 1));
        visits.visit(4, false);
        assertEquals(0, visits.rank(4));
        assertEquals(Integer.valueOf(0), visits.neighbor(4, i -> true, 1));
        assertEquals(Integer.valueOf(2), visits.neighbor(4, i -> true, -1));
        assertNull(visits.neighbor(4, i -> i == 1, -1));
        visits.visit(1, true);
        assertEquals(Integer.valueOf(4), visits.neighbor(1, i -> true, 1));
        assertNull(visits.neighbor(1, i -> true, -1));
        visits.visit(4, false);
        visits.resetSequence();
        assertNull(visits.neighbor(4, i -> true, -1));
        assertEquals(Integer.valueOf(1), visits.neighbor(4, i -> true, 1));
    }

    @Test public void recentHistoryIsBoundedAndIsolated() {
        OriGramQuickSwipe.RecentHistory history = new OriGramQuickSwipe.RecentHistory();
        history.visit(0, 100, 0, 10);
        history.visit(0, 100, 0, 20);
        history.visit(0, 100, 0, 30);
        List<Long> order = history.snapshot(0, 100, 0);
        assertEquals(Arrays.asList(30L, 20L, 10L), order);
        history.visit(0, 100, 0, 20);
        assertEquals(Arrays.asList(20L, 30L, 10L), history.snapshot(0, 100, 0));
        assertEquals(Arrays.asList(30L, 20L, 10L), order);
        assertEquals(Long.valueOf(30), OriGramQuickSwipe.neighbor(order, i -> i == 20L, i -> true, -1));
        assertEquals(Long.valueOf(10), OriGramQuickSwipe.neighbor(order, i -> i == 20L, i -> true, 1));
        assertTrue(history.snapshot(0, 100, -500).isEmpty());
        assertTrue(history.snapshot(1, 200, 0).isEmpty());
        assertTrue(history.snapshot(0, 300, 0).isEmpty());
        for (long i = 1; i <= 40; i++) history.visit(0, 300, 0, i);
        assertEquals(30, history.snapshot(0, 300, 0).size());
        long generation = history.generation();
        history.clear();
        assertTrue(history.snapshot(0, 300, 0).isEmpty());
        assertTrue(history.generation() > generation);
    }

    @Test public void keepsOrderSkipsIneligibleAndNeverWraps() {
        List<Integer> order = Arrays.asList(10, 20, 30, 40, 50);
        assertEquals(Integer.valueOf(40), OriGramQuickSwipe.neighbor(order, i -> i == 20, i -> i != 30, 1));
        assertEquals(Integer.valueOf(20), OriGramQuickSwipe.neighbor(order, i -> i == 40, i -> i != 30, -1));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 10, i -> true, -1));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 50, i -> true, 1));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 99, i -> true, 1));
        assertNull(OriGramQuickSwipe.neighbor(order, i -> i == 20, i -> false, 1));
    }
}
