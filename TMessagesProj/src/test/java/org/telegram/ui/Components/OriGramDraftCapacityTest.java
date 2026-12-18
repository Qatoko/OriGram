package org.telegram.ui.Components;

import org.junit.Test;
import static org.junit.Assert.*;

public class OriGramDraftCapacityTest {
    @Test public void concurrentWindowsShareLastSlot() {
        assertTrue(OriGramDraftCapacity.canReserve(true, 31, 0, 0, false, false, 32));
        assertFalse(OriGramDraftCapacity.canReserve(true, 31, 0, 1, false, false, 32));
        assertTrue(OriGramDraftCapacity.canReserve(true, 31, 0, 1, true, false, 32));
    }
    @Test public void unopenedDiskIsNotEmpty() {
        assertFalse(OriGramDraftCapacity.canReserve(false, 0, 0, 0, false, false, 32));
    }
    @Test public void openedDraftKeepsItsOwnSlot() {
        assertTrue(OriGramDraftCapacity.canReserve(true, 31, 1, 0, false, true, 32));
        assertFalse(OriGramDraftCapacity.canReserve(true, 31, 1, 0, false, false, 32));
    }
    @Test public void existingOverflowCannotCreateMoreSlots() {
        assertFalse(OriGramDraftCapacity.canReserve(true, 35, 0, 1, true, false, 32));
        assertTrue(OriGramDraftCapacity.canReserve(true, 35, 1, 0, false, true, 32));
    }
    @Test public void cancellationFreesReservation() {
        assertFalse(OriGramDraftCapacity.canReserve(true, 30, 1, 1, false, false, 32));
        assertTrue(OriGramDraftCapacity.canReserve(true, 30, 1, 0, false, false, 32));
    }
}
