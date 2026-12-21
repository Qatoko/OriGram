package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsLevelMarksTest {
    @Test public void repeatDoesNotAwardAgain(){
        int before=FvsLevelMarks.VICTORY;
        assertEquals(0,FvsLevelMarks.added(before,before));
        assertEquals(1,FvsLevelMarks.added(before,FvsLevelMarks.CHALLENGE_TWO));
        int after=FvsLevelMarks.merge(before,FvsLevelMarks.CHALLENGE_TWO);
        assertEquals(2,FvsLevelMarks.count(after));
        assertEquals(1,FvsLevelMarks.added(after,FvsLevelMarks.ALL));
        assertEquals(0,FvsLevelMarks.added(FvsLevelMarks.ALL,FvsLevelMarks.ALL));
    }
    @Test public void stableIdentifiers(){
        assertTrue(FvsLevelMarks.validId("freedom.defense.001"));
        assertFalse(FvsLevelMarks.validId(""));
        assertFalse(FvsLevelMarks.validId(null));
        assertFalse(FvsLevelMarks.validId("bad/key"));
    }
}
