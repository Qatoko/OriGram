package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsDamageArtTest {
    @Test public void damageStagesAndArmReset() {
        assertEquals(0,CvsDamageArt.stage(76,100));
        assertEquals(1,CvsDamageArt.stage(75,100));
        assertEquals(2,CvsDamageArt.stage(50,100));
        assertEquals(3,CvsDamageArt.stage(25,100));
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.spawnEnemy(0));
        CvsBattleModel.Enemy e=b.enemies[0][0];
        b.hurt(e,99,false);
        assertEquals(99,e.armLossAge,.01f);
        b.hurt(e,1,false);
        assertEquals(0,e.armLossAge,.01f);
        b.step(.05f);
        b.hurt(e,1,false);
        assertTrue(e.armLossAge>0);
        b.hurt(e,999,false);
        for(int i=0;i<100;i++)b.step(1f/60);
        assertTrue(b.spawnEnemy(0));
        assertEquals(99,b.enemies[0][0].armLossAge,.01f);
    }
}
