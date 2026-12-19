package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class CvsRhythmTest {
    @Test public void individualRhythmIsBoundedAndSeeded() {
        CvsBattleModel a=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER},123);
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER},123);
        for(int i=0;i<3;i++) {
            assertTrue(a.spawnEnemy(0));assertTrue(b.spawnEnemy(0));
            CvsBattleModel.Enemy e=a.enemies[0][i],other=b.enemies[0][i];
            assertEquals(e.speedFactor,other.speedFactor,0);
            assertTrue(e.speedFactor>=.91f && e.speedFactor<=1.09f);
            assertTrue(e.attackFactor>=.92f && e.attackFactor<=1.08f);
        }
        assertTrue(a.enemies[0][0].speedFactor!=a.enemies[0][1].speedFactor);
        a.balance=1000;
        assertTrue(a.place(0,0,0));
        a.cooldowns[0]=0;
        assertTrue(a.place(1,0,0));
        assertTrue(a.defenders[0][0].timer!=a.defenders[1][0].timer);
        assertTrue(a.defenders[0][0].timer>=.06f && a.defenders[0][0].timer<=1f);
    }
}
