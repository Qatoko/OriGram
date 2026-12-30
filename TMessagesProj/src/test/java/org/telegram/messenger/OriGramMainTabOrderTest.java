package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;
import static org.telegram.messenger.OriGramMainTabOrder.*;

public class OriGramMainTabOrderTest {
    @Test public void stableKeysRestoreMissingAndIgnoreDuplicates() {
        assertArrayEquals(new int[]{NEWS, CHATS, CONTACTS, SETTINGS, CALLS, PROFILE, SAVED, DRAFTS}, parse(""));
        int[] order = parse("profile,garbage,chats,profile");
        assertArrayEquals(new int[]{PROFILE, CHATS, NEWS, CONTACTS, SETTINGS, CALLS, SAVED, DRAFTS}, order);
        assertArrayEquals(order, parse(encode(order)));
    }

    @Test public void optionalActionsMigrateDisabledAndDoNotChangeNativeAvailability() {
        int[] oldOrder = parse("news,chats,contacts,settings,calls,profile");
        assertArrayEquals(parse(""), oldOrder);
        int overrides = setVisible(setVisible(0, CONTACTS, false), SETTINGS, true);
        overrides = setVisible(overrides, SAVED, true);
        assertEquals(1 << CONTACTS, normalizeHidden(overrides));
        assertEquals((1 << SETTINGS) | (1 << SAVED), normalizeActions(overrides));
        assertTrue(visible(SETTINGS, false, true, overrides));
        assertTrue(visible(SAVED, false, true, overrides));
        assertFalse(visible(CONTACTS, false, true, overrides));
        assertFalse(visible(SAVED, false, true, 0));
        assertTrue(moveTo(oldOrder, SAVED, CHATS, false, true, overrides));
        assertArrayEquals(new int[]{NEWS, SAVED, CONTACTS, CHATS, SETTINGS, CALLS, PROFILE, DRAFTS}, oldOrder);
        assertFalse(visible(SETTINGS, false, true, setVisible(overrides, SETTINGS, false)));
        assertTrue(isAction(SAVED));
        assertFalse(isAction(PROFILE));
    }

    @Test public void retiredDraftShortcutCannotBeRestoredButOldOrdersSurvive() {
        int[] oldOrder = parse("profile,saved,chats,news,contacts,settings,calls");
        assertArrayEquals(new int[]{PROFILE, SAVED, CHATS, NEWS, CONTACTS, SETTINGS, CALLS, DRAFTS}, oldOrder);
        int[] custom = parse("drafts,profile,saved,chats,news,contacts,settings,calls");
        assertEquals(DRAFTS, custom[0]);
        assertArrayEquals(custom, parse(encode(custom)));
        assertTrue(isAction(DRAFTS));
        for (boolean news : new boolean[]{false, true}) {
            for (boolean calls : new boolean[]{false, true}) {
                int legacy = (1 << DRAFTS) | (1 << SAVED);
                assertFalse(available(DRAFTS, news, calls));
                assertFalse(visible(DRAFTS, news, calls, legacy));
                assertFalse(moveTo(custom, DRAFTS, PROFILE, news, calls, legacy));
                assertFalse(move(custom, DRAFTS, 1, news, calls, legacy));
                assertTrue(visible(SAVED, news, calls, legacy));
            }
        }
        assertEquals(1 << SAVED, normalizeActions((1 << SAVED) | (1 << DRAFTS)));
        assertEquals(1 << SAVED, setVisible(1 << SAVED, DRAFTS, true));
        assertEquals(1 << SAVED, setVisible((1 << SAVED) | (1 << DRAFTS), DRAFTS, false));
    }

    @Test public void everyBottomItemCanBeHiddenAndRestored() {
        for (boolean news : new boolean[]{false, true}) {
            for (boolean calls : new boolean[]{false, true}) {
                int hidden = allHidden();
                assertFalse(anyVisible(news, calls, hidden));
                assertFalse(settingsRouteVisible(news, calls, hidden));
                for (int id = 0; id < COUNT; id++) {
                    if (!available(id, news, calls)) continue;
                    int one = setVisible(hidden, id, true);
                    assertTrue(visible(id, news, calls, one));
                    assertTrue(anyVisible(news, calls, one));
                    assertEquals(hidden, setVisible(one, id, false));
                }
            }
        }
        assertFalse(visible(CHATS, false, false, setVisible(0, CHATS, false)));
        assertFalse(visible(PROFILE, false, false, setVisible(0, PROFILE, false)));
        assertEquals(allHidden(), normalizeHidden(-1));
    }

    @Test public void lastSettingsRouteIsProtectedOnlyWhenNecessary() {
        int profileAndChats = setVisible(setVisible(allHidden(), PROFILE, true), CHATS, true);
        int chatsOnly = setVisible(profileAndChats, PROFILE, false);
        assertFalse(canChangeVisibility(false, false, profileAndChats, chatsOnly, false));
        assertTrue(canChangeVisibility(false, false, profileAndChats, chatsOnly, true));
        int bothRoutes = setVisible(profileAndChats, SETTINGS, true);
        assertTrue(canChangeVisibility(false, false, bothRoutes, setVisible(bothRoutes, PROFILE, false), false));
        assertTrue(canChangeVisibility(false, false, bothRoutes, setVisible(bothRoutes, SETTINGS, false), false));
        int settingsOnly = setVisible(allHidden(), SETTINGS, true);
        assertTrue(canChangeVisibility(false, false, settingsOnly, allHidden(), false));
        assertTrue(canChangeVisibility(false, false, chatsOnly, allHidden(), false));
    }

    @Test public void dragInsertsAcrossVisibleSlotsAndPreservesHiddenSlots() {
        int[] order = parse("");
        assertTrue(moveTo(order, CHATS, PROFILE, false, true));
        assertArrayEquals(new int[]{NEWS, CONTACTS, CALLS, SETTINGS, PROFILE, CHATS, SAVED, DRAFTS}, order);
        assertTrue(moveTo(order, CHATS, CONTACTS, false, true));
        assertArrayEquals(parse(""), order);
        assertFalse(moveTo(order, CHATS, NEWS, false, true));
        assertFalse(moveTo(order, CHATS, CHATS, false, true));
    }

    @Test public void moveSkipsUnavailableWithoutDroppingThem() {
        int[] order = parse("");
        assertFalse(move(order, CHATS, -1, false, false));
        assertTrue(move(order, PROFILE, -1, false, false));
        assertArrayEquals(new int[]{NEWS, CHATS, PROFILE, SETTINGS, CALLS, CONTACTS, SAVED, DRAFTS}, order);
        assertFalse(move(order, NEWS, 1, false, false));
        assertTrue(available(NEWS, true, false));
        assertTrue(available(SETTINGS, true, true));
        assertFalse(visible(SETTINGS, true, true, 0));
    }
}
