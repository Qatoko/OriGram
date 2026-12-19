package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBattleInputTest {
    @Test public void initialAndSuccessfulPlacementAreIdle() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        CvsBattleInput input=new CvsBattleInput();
        assertFalse(input.apply(b,0,0));
        assertEquals(150,b.balance);
        assertTrue(input.select(b,0));
        assertTrue(input.apply(b,0,0));
        assertEquals(-1,input.fighter());
        b.balance=200;b.cooldowns[0]=0;
        assertFalse(input.apply(b,0,1));
        assertEquals(-1,b.defenders[0][1].slot);
        assertEquals(200,b.balance);
    }
    @Test public void rejectionAndExplicitCancellationDoNotSpend() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER,CvsBattleModel.Kind.STICKER});
        CvsBattleInput input=new CvsBattleInput();
        assertTrue(input.select(b,0));
        b.balance=80;
        assertFalse(input.select(b,1));
        assertFalse(input.hasAction());
        b.balance=200;b.cooldowns[0]=1;
        assertFalse(input.select(b,0));
        b.cooldowns[0]=0;
        assertTrue(input.select(b,0));
        assertTrue(input.select(b,0));
        assertFalse(input.hasAction());
    }
    @Test public void failedOccupiedCellRetainsSelectionAndRemovalIsOneShot() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.place(0,0,0));
        b.balance=200;b.cooldowns[0]=0;
        CvsBattleInput input=new CvsBattleInput();
        assertTrue(input.select(b,0));
        assertFalse(input.apply(b,0,0));
        assertEquals(0,input.fighter());
        input.setRemoving(true);
        assertEquals(-1,input.fighter());
        assertTrue(input.apply(b,0,0));
        assertFalse(input.hasAction());
    }
}
