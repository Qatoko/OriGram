package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;
import static org.telegram.messenger.OriGramMainTabOrder.*;

public class OriGramMainTabOrderTest {
    @Test public void stableKeysRestoreMissingAndIgnoreDuplicates() {
        assertArrayEquals(new int[]{NEWS, CHATS, CONTACTS, SETTINGS, CALLS, PROFILE}, parse(""));
        int[] order = parse("profile,garbage,chats,profile");
        assertArrayEquals(new int[]{PROFILE, CHATS, NEWS, CONTACTS, SETTINGS, CALLS}, order);
        assertArrayEquals(order, parse(encode(order)));
    }

    @Test public void moveSkipsUnavailableWithoutDroppingThem() {
        int[] order = parse("");
        assertFalse(move(order, CHATS, -1, false, false));
        assertTrue(move(order, PROFILE, -1, false, false));
        assertArrayEquals(new int[]{NEWS, CHATS, PROFILE, SETTINGS, CALLS, CONTACTS}, order);
        assertFalse(move(order, NEWS, 1, false, false));
        assertTrue(available(NEWS, true, false));
        assertFalse(available(SETTINGS, true, true));
    }
}
