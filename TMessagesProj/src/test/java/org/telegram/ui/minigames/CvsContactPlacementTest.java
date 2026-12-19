package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsContactPlacementTest {
    @Test public void defenderCanBePlacedUnderEnemyOnEitherHalfOfCell() {
        for(float x:new float[]{4.15f,4.5f,4.85f,5.08f}) {
            CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
            java.util.Arrays.fill(b.spawnTimers,999f);
            assertTrue(b.spawnEnemy(0));
            CvsBattleModel.Enemy e=b.enemies[0][0];
            e.x=e.previousX=x;
            assertTrue(b.place(0,4,0));
            for(int i=0;i<30;i++)b.step(1f/60);
            assertEquals(4,e.target);
            assertEquals(x,e.x,.001f);
            assertTrue(b.defenders[0][4].hp<CvsBattleModel.Kind.ADMIN.hp);
            assertTrue(b.remove(0,4));
            b.step(1f/60);
            assertTrue(e.x<x);
        }
    }
    @Test public void enemyAlreadyPastCellDoesNotTurnBack() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
        assertTrue(b.spawnEnemy(0));
        CvsBattleModel.Enemy e=b.enemies[0][0];e.x=e.previousX=3.98f;
        assertTrue(b.place(0,4,0));b.step(1f/60);
        assertEquals(-1,e.target);assertTrue(e.x<3.98f);
    }
    @Test public void oppositeArmPhaseUsesSameFootTrajectory() {
        for(CvsEnemyMotion motion:CvsEnemyMotion.values()) {
            assertEquals(-1f,CvsSpammerRig.footTravel(0,motion),.001f);
            assertEquals(1f,CvsSpammerRig.footTravel(motion.stance,motion),.001f);
            assertEquals(0f,CvsSpammerRig.footTravel(motion.stance*.5f,motion),.001f);
        }
    }
}
