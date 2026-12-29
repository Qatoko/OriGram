package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;
import static org.telegram.messenger.OriGramMainTabOrder.*;

public class OriGramMainTabOrderTest {
    @Test public void stableKeysRestoreMissingAndIgnoreDuplicates() {
        assertArrayEquals(new int[]{NEWS, CHATS, CONTACTS, SETTINGS, CALLS, PROFILE, SAVED}, parse(""));
        int[] order = parse("profile,garbage,chats,profile");
        assertArrayEquals(new int[]{PROFILE, CHATS, NEWS, CONTACTS, SETTINGS, CALLS, SAVED}, order);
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
        assertArrayEquals(new int[]{NEWS, SAVED, CONTACTS, CHATS, SETTINGS, CALLS, PROFILE}, oldOrder);
        assertFalse(visible(SETTINGS, false, true, setVisible(overrides, SETTINGS, false)));
        assertTrue(isAction(SAVED));
        assertFalse(isAction(PROFILE));
    }

    @Test public void hiddenButtonsRemainRestorableAndAnchorsStayVisible() {
        int hidden = setVisible(0, CONTACTS, false);
        hidden = setVisible(hidden, CHATS, false);
        hidden = setVisible(hidden, PROFILE, false);
        assertTrue(visible(CHATS, false, true, hidden));
        assertTrue(visible(PROFILE, false, true, hidden));
        assertFalse(visible(CONTACTS, false, true, hidden));
        assertTrue(available(CONTACTS, false, true));
        assertEquals(hidden, normalizeHidden(hidden | (1 << PROFILE) | (1 << SETTINGS)));
        int[] order = parse("");
        assertTrue(move(order, CHATS, 1, false, true, hidden));
        assertArrayEquals(new int[]{NEWS, CALLS, CONTACTS, SETTINGS, CHATS, PROFILE, SAVED}, order);
        assertFalse(moveTo(order, PROFILE, CONTACTS, false, true, hidden));
        assertTrue(visible(CONTACTS, false, true, setVisible(hidden, CONTACTS, true)));
        assertFalse(visible(NEWS, false, true, 0));
    }

    @Test public void dragInsertsAcrossVisibleSlotsAndPreservesHiddenSlots() {
        int[] order = parse("");
        assertTrue(moveTo(order, CHATS, PROFILE, false, true));
        assertArrayEquals(new int[]{NEWS, CONTACTS, CALLS, SETTINGS, PROFILE, CHATS, SAVED}, order);
        assertTrue(moveTo(order, CHATS, CONTACTS, false, true));
        assertArrayEquals(parse(""), order);
        assertFalse(moveTo(order, CHATS, NEWS, false, true));
        assertFalse(moveTo(order, CHATS, CHATS, false, true));
    }

    @Test public void moveSkipsUnavailableWithoutDroppingThem() {
        int[] order = parse("");
        assertFalse(move(order, CHATS, -1, false, false));
        assertTrue(move(order, PROFILE, -1, false, false));
        assertArrayEquals(new int[]{NEWS, CHATS, PROFILE, SETTINGS, CALLS, CONTACTS, SAVED}, order);
        assertFalse(move(order, NEWS, 1, false, false));
        assertTrue(available(NEWS, true, false));
        assertTrue(available(SETTINGS, true, true));
        assertFalse(visible(SETTINGS, true, true, 0));
    }
}
