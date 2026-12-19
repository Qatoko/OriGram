package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class CvsSpawnMotionTest {
    @Test public void revealMonotoneAndHitInterrupts(){
        float last=0;
        for(int i=0;i<=100;i++){
            float value=CvsSpawnMotion.reveal(i*.01f,false);
            assertTrue(value>=last&&value<=1);last=value;
        }
        assertEquals(1f,last,0f);
        assertEquals(1f,CvsSpawnMotion.reveal(0,true),0f);
    }
    @Test public void spawnedEnemyIsImmediatelyActive(){
        CvsBattleModel battle=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(battle.spawnEnemy(2));
        CvsBattleModel.Enemy e=battle.enemies[2][0];
        assertTrue(e.active);assertEquals(0f,e.spawnAge,0f);
        assertEquals(CvsBattleModel.SPAWN_X,e.spawnX,0f);
        battle.step(.05f);assertTrue(e.spawnAge>0);assertTrue(e.x<e.spawnX);
    }
}
