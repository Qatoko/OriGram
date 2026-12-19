package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsFighterMotionTest {
    @Test public void envelopesAreBoundedForEveryClass() {
        for(CvsBattleModel.Kind k:CvsBattleModel.Kind.values()) {
            assertEquals(1f,CvsFighterMotion.action(k,0),.001f);
            assertEquals(0f,CvsFighterMotion.action(k,1),.001f);
            for(int i=0;i<=100;i++) {
                float v=CvsFighterMotion.action(k,i/100f);
                assertTrue(v>=0 && v<=1);
            }
        }
        assertEquals(0f,CvsFighterMotion.entrance(0),.001f);
        assertEquals(1f,CvsFighterMotion.entrance(.24f),.001f);
        assertEquals(0f,CvsFighterMotion.opacity(.6f),.001f);
        assertEquals(1f,CvsFighterMotion.fuse(0),.001f);
    }

    @Test public void defeatedPortraitDoesNotOccupyCellAndIsClearedOnReplacement() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        java.util.Arrays.fill(b.spawnTimers,999f);
        assertTrue(b.place(0,0,0));
        CvsBattleModel.Defender d=b.defenders[0][0];
        assertTrue(b.spawnEnemy(0));
        CvsBattleModel.Enemy e=b.enemies[0][0];
        e.x=e.previousX=1.1f;
        d.hp=1;d.timer=99;
        for(int i=0;i<24;i++)b.step(1f/60);
        assertEquals(-1,d.slot);assertEquals(0,d.defeatedSlot);
        e.active=false;
        b.balance=100;b.cooldowns[0]=0;
        assertTrue(b.place(0,0,0));
        assertEquals(-1,d.defeatedSlot);
        assertEquals(0f,d.placeAge,.001f);
    }
}
