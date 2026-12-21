package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsDamageTest {
    @Test public void partsAreIndependentAndPersistent(){
        FvsDamage d=new FvsDamage(FvsUnit.REGULATOR,FvsUnit.Role.ATTACK);assertTrue(d.detach(0));assertFalse(d.detach(0));
        assertTrue(d.lost(0));assertFalse(d.lost(1));assertEquals(.48f,d.movement(),0);assertEquals(1f,d.action(),0);
        d.step(2);assertEquals(1f,d.detachProgress(0),0);assertTrue(d.lost(0));
        assertTrue(d.detach(1));assertEquals(0f,d.detachProgress(1),0);assertEquals(.42f,d.action(),0);
    }
    @Test public void resetRestoresBothParts(){
        FvsDamage d=new FvsDamage(FvsUnit.REGULATOR,FvsUnit.Role.ATTACK);d.detach(0);d.detach(1);d.step(2);d.reset();
        assertFalse(d.lost(0));assertFalse(d.lost(1));assertEquals(1f,d.movement(),0);assertEquals(1f,d.action(),0);
        assertFalse(d.detach(-1));assertFalse(d.detach(2));
    }
    @Test public void zeroStagesAreValid(){
        FvsDamage d=new FvsDamage();
        assertEquals(0,d.count());assertFalse(d.applyHealth(.01f));assertFalse(d.detach(0));
        assertEquals(1f,d.movement(),0);assertEquals(1f,d.action(),0);
    }
    @Test public void arbitraryStagesAndModifiersAreIndependent(){
        FvsDamage.Stage[] stages=new FvsDamage.Stage[40];
        for(int i=0;i<stages.length;i++)stages[i]=new FvsDamage.Stage("part"+i,.95f-i*.02f,i==0?.8f:1,i==39?.5f:1);
        FvsDamage a=new FvsDamage(stages),b=new FvsDamage(stages);
        assertEquals(40,a.count());assertTrue(a.applyHealth(.1f));
        assertTrue(a.lost(39));assertFalse(b.lost(39));assertFalse(a.applyHealth(.99f));
        assertEquals(.8f,a.movement(),0);assertEquals(.5f,a.action(),0);
        a.reset();assertFalse(a.lost(39));assertEquals(1f,a.action(),0);
    }
    @Test public void bearFormsHaveDifferentCosmeticDamage(){
        FvsDamage d=new FvsDamage(FvsUnit.GLUTTON,FvsUnit.Role.DEFENSE);
        FvsDamage a=new FvsDamage(FvsUnit.GLUTTON,FvsUnit.Role.ATTACK);
        assertEquals(3,d.count());assertEquals(4,a.count());
        assertTrue(a.applyHealth(.1f));assertTrue(a.lost(3));
        assertEquals(1f,a.movement(),0);assertEquals(1f,a.action(),0);
        assertFalse(d.lost(3));
    }
}
