package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;

public class CvsLevelTest {
    private static CvsBattleModel model() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableLevel();
        return b;
    }
    private static void run(CvsBattleModel b, float seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) b.step(1f / 60f);
    }
    @Test public void markersFollowDeploymentAndIndividualClear() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_1);
        CvsLevel l=b.level;
        assertEquals(CvsLevel.WaveMark.UPCOMING,l.waveMark(1));
        assertEquals(0f,l.waveProgress(),.001f);
        l.timer=0;l.advance(b,.02f);
        assertEquals(CvsLevel.WaveMark.SPAWNING,l.waveMark(1));
        assertEquals(.5f,l.waveProgress(),.001f);
        l.timer=0;l.advance(b,.02f);
        assertEquals(CvsLevel.WaveMark.DEPLOYED,l.waveMark(1));
        assertEquals(1f,l.waveProgress(),.001f);
        l.timer=0;l.advance(b,.02f);
        assertEquals(2,l.wave);
        assertEquals(CvsLevel.WaveMark.DEPLOYED,l.waveMark(1));
        assertEquals(CvsLevel.WaveMark.SPAWNING,l.waveMark(2));
        l.advance(b,.02f);
        assertTrue(l.waveProgress()>1f);
        for(CvsBattleModel.Enemy e:b.enemies[2])
            if(e.originWave==1)e.active=false;
        l.advance(b,.02f);
        assertEquals(CvsLevel.WaveMark.CLEARED,l.waveMark(1));
        assertEquals(CvsLevel.WaveMark.SPAWNING,l.waveMark(2));
        assertEquals(1,l.cleared);
    }
    @Test public void hudRailMovesDuringPreparationAndEarlyClearCatchesUp(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_1);
        CvsLevel l=b.level;
        run(b,5);
        assertTrue(l.hudProgress()>0 && l.hudProgress()<.20f);
        run(b,23);
        assertTrue(l.waitingForClear);
        float before=l.hudProgress();
        run(b,.25f);
        float normal=l.hudProgress()-before;
        for(CvsBattleModel.Enemy e:b.enemies[2])e.active=false;
        before=l.hudProgress();
        run(b,.25f);
        assertEquals(2,l.wave);
        assertTrue(l.hudProgress()-before>normal*3);
        assertTrue(l.hudProgress()<l.hudSegments());
    }
    @Test public void hudRailNeverFinishesBeforeVictory(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_1);
        CvsLevel l=b.level;
        float last=0;
        for(int i=0;i<12000 && b.running();i++){
            b.step(1f/60f);
            assertTrue(l.hudProgress()>=last);
            if(b.running())assertTrue(l.hudProgress()<l.hudSegments());
            last=l.hudProgress();
            for(CvsBattleModel.Enemy[] row:b.enemies)for(CvsBattleModel.Enemy e:row)
                if(CvsBattleModel.alive(e))b.hurt(e,2000,false);
        }
        assertEquals(CvsLevel.Result.WON,l.result);
        assertEquals((float)l.hudSegments(),l.hudProgress(),0f);
    }
    @Test public void initialPreparationThenFirstWave() {
        CvsBattleModel b = model();
        run(b, 17);
        assertFalse(b.hasOrdinaryEnemies());
        run(b, 1.2f);
        assertEquals(1, b.level.wave);
        assertTrue(b.hasOrdinaryEnemies());
    }
    @Test public void emergencySweepKillsCrowdAndSecondBreachLoses() {
        CvsBattleModel b = model();
        for (int i = 0; i < 3; i++) {
            assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.PREMIUM));
            CvsBattleModel.Enemy e = b.enemies[0][i];
            e.x = e.previousX = i == 0 ? CvsBattleModel.SWEEP_CONTACT+.001f : i + .5f;
        }
        run(b, .05f);
        assertTrue(b.sweeps[0].active);
        assertTrue(b.enemies[0][0].x > CvsBattleModel.BREACH_X);
        run(b, (CvsBattleModel.COLS+2)/6f);
        assertTrue(b.sweeps[0].used);
        assertFalse(b.sweeps[0].active);
        assertEquals(3, b.kills);
        assertEquals(0, b.breaches);
        assertTrue(b.spawnEnemy(0));
        for (CvsBattleModel.Enemy e : b.enemies[0]) if (CvsBattleModel.alive(e)) e.x = e.previousX = -.46f;
        run(b, .1f);
        assertEquals(CvsLevel.Result.LOST, b.level.result);
        assertEquals(1, b.breaches);
        assertFalse(b.canPlace(0));
    }
    @Test public void wavesOverlapWithoutGrantingUnearnedRewards() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_1);
        run(b,30);
        assertEquals(1,b.level.wave);
        assertTrue(b.level.waitingForClear);
        CvsBattleModel.Enemy old=b.enemies[2][0];
        assertTrue(CvsBattleModel.alive(old));
        run(b,CvsLevel.OVERLAP_WAIT);
        assertEquals(2,b.level.wave);
        assertTrue(CvsBattleModel.alive(old));
        assertEquals(0,b.level.cleared);
        assertEquals(150,b.balance);
        for(CvsBattleModel.Enemy e:b.enemies[2])if(e.originWave==1 && CvsBattleModel.alive(e))b.hurt(e,9999,false);
        run(b,2);
        assertEquals(1,b.level.cleared);
        assertEquals(200,b.balance);
        run(b,1);
        assertEquals(200,b.balance);
    }
    @Test public void finiteWavesLeadToBossAndVictory() {
        CvsBattleModel b = model();
        for (int i = 0; i < 60 * 200 && !b.boss.active; i++) {
            b.step(1f / 60f);
            for (CvsBattleModel.Enemy[] lane : b.enemies)
                for (CvsBattleModel.Enemy e : lane)
                    if (e.kind != CvsBattleModel.EnemyKind.MAX && CvsBattleModel.alive(e)) {
                        e.phased = false; b.hurt(e, 9999, false);
                    }
        }
        assertEquals(CvsLevel.WAVES, b.level.wave);
        assertTrue(b.boss.active);
        b.hurt(b.enemies[0][CvsBattleModel.BOSS_SLOT], 9999, false);
        run(b, 2);
        assertEquals(CvsLevel.Result.WON, b.level.result);
    }
}
