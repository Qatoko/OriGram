package org.telegram.messenger;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramFolderUnreadTransitionTest {
    @Test public void existingUnreadDialogDoesNotAddAnotherBadge() {
        assertTrue(OriGramFolderUnreadTransition.isNewUnreadDialog(1, false, false));
        assertFalse(OriGramFolderUnreadTransition.isNewUnreadDialog(1361, true, false));
        assertFalse(OriGramFolderUnreadTransition.isNewUnreadDialog(1, false, true));
        assertFalse(OriGramFolderUnreadTransition.isNewUnreadDialog(1, true, true));
        assertFalse(OriGramFolderUnreadTransition.isNewUnreadDialog(0, false, false));
    }

    @Test public void onlyUnreadMarkBitCounts() {
        assertFalse(OriGramFolderUnreadTransition.isUnread(0, 0, 64));
        assertFalse(OriGramFolderUnreadTransition.isUnread(0, 0, 0));
        assertTrue(OriGramFolderUnreadTransition.isUnread(0, 0, 65));
        assertTrue(OriGramFolderUnreadTransition.isUnread(1, 0, 64));
        assertTrue(OriGramFolderUnreadTransition.isUnread(0, 1, 0));
    }
}
