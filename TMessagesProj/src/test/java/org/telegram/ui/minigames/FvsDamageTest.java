package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsDamageTest {
    @Test public void partsAreIndependentAndPersistent(){
        FvsDamage d=new FvsDamage();assertTrue(d.detach(0));assertFalse(d.detach(0));
        assertTrue(d.lost(0));assertFalse(d.lost(1));assertEquals(.48f,d.movement(),0);assertEquals(1f,d.action(),0);
        d.step(2);assertEquals(1f,d.detachProgress(0),0);assertTrue(d.lost(0));
        assertTrue(d.detach(1));assertEquals(0f,d.detachProgress(1),0);assertEquals(.42f,d.action(),0);
    }
    @Test public void resetRestoresBothParts(){
        FvsDamage d=new FvsDamage();d.detach(0);d.detach(1);d.step(2);d.reset();
        assertFalse(d.lost(0));assertFalse(d.lost(1));assertEquals(1f,d.movement(),0);assertEquals(1f,d.action(),0);
        assertFalse(d.detach(-1));assertFalse(d.detach(2));
    }
}
