package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsTempoTest {
    private static CvsBattleModel model(CvsBattleModel.Kind... kinds) {
        CvsBattleModel b=new CvsBattleModel(kinds);
        java.util.Arrays.fill(b.spawnTimers,999f);
        b.balance=1000;
        return b;
    }
    private static void run(CvsBattleModel b,float seconds) {
        for(int i=0;i<Math.round(seconds*60);i++) b.step(1f/60f);
    }
    @Test public void writerPlacedNextToSpamCannotTankIt() {
        CvsBattleModel b=model(CvsBattleModel.Kind.WRITER);
        assertTrue(b.spawnEnemy(0));
        CvsBattleModel.Enemy e=b.enemies[0][0];
        e.x=e.previousX=5.36f;
        assertTrue(b.place(0,4,0));
        run(b,5f);
        assertEquals(-1,b.defenders[0][4].slot);
        assertTrue(CvsBattleModel.alive(e));
    }
    @Test public void rangedWriterCanWinWithDistance() {
        CvsBattleModel b=model(CvsBattleModel.Kind.WRITER);
        assertTrue(b.place(0,0,0));
        assertTrue(b.spawnEnemy(0));
        run(b,18f);
        assertEquals(1,b.kills);
        assertEquals(CvsBattleModel.Kind.WRITER.hp,b.defenders[0][0].hp,.001f);
    }
    @Test public void barrierProtectsAttacker() {
        CvsBattleModel b=model(CvsBattleModel.Kind.WRITER,CvsBattleModel.Kind.ADMIN);
        assertTrue(b.place(0,3,0));
        assertTrue(b.place(0,4,1));
        assertTrue(b.spawnEnemy(0));
        b.enemies[0][0].x=b.enemies[0][0].previousX=5.36f;
        run(b,18f);
        assertEquals(1,b.kills);
        assertEquals(CvsBattleModel.Kind.WRITER.hp,b.defenders[0][3].hp,.001f);
        assertTrue(b.defenders[0][4].hp>0);
        assertTrue(b.defenders[0][4].hp<CvsBattleModel.Kind.ADMIN.hp);
    }
    @Test public void bossStrikeTelegraphsAndScales() {
        CvsBattleModel b=model(CvsBattleModel.Kind.WRITER);
        assertTrue(b.place(0,0,0));
        assertTrue(b.startBoss());
        b.defenders[0][0].timer=999f;
        run(b,5.2f);
        assertEquals(0,b.boss.warningLane);
        assertEquals(CvsBattleModel.Kind.WRITER.hp,b.defenders[0][0].hp,.001f);
        run(b,CvsBossState.WARNING_DURATION);
        assertEquals(CvsBattleModel.Kind.WRITER.hp-18f,b.defenders[0][0].hp,.001f);
        assertTrue(b.defenders[0][0].jam>3f);
        b.boss.hp=CvsBossState.MAX_HP*.25f;
        b.boss.updatePhase();
        assertEquals(35,b.boss.pulseDamage());
        assertEquals(6f,b.boss.pulseJam(),.001f);
    }
}
