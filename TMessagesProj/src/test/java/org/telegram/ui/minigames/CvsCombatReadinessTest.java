package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class CvsCombatReadinessTest {
    @Test public void setupAndAcquisitionAreDistinctFromReload(){
        CvsCombatReadiness r=new CvsCombatReadiness();r.reset(CvsBattleModel.Kind.SILENT,1,true);
        assertFalse(r.step(true,.1f));assertTrue(r.preparing()>0);
        for(int i=0;i<12;i++)r.step(true,.1f);
        assertTrue(r.step(true,.1f));assertEquals(0f,r.preparing(),.001f);
        assertFalse(r.step(false,.2f));assertTrue(r.step(true,.1f));
        for(int i=0;i<8;i++)r.step(false,.1f);
        assertFalse(r.step(true,.1f));
        for(int i=0;i<9;i++)r.step(true,.1f);
        assertTrue(r.step(true,.1f));
    }
    @Test public void preplacedShooterStillNeedsToAcquireFirstEnemy(){
        CvsCombatReadiness r=new CvsCombatReadiness();r.reset(CvsBattleModel.Kind.WRITER,1,true);
        for(int i=0;i<20;i++)r.step(false,.1f);
        assertFalse(r.step(true,.1f));assertTrue(r.preparing()>0);
        for(int i=0;i<4;i++)r.step(true,.1f);
        assertTrue(r.step(true,.1f));
    }
    @Test public void placementNearEnemyCannotFireImmediately(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        java.util.Arrays.fill(b.spawnTimers,999f);
        assertTrue(b.place(0,0,0));assertTrue(b.spawnEnemy(0));
        CvsBattleModel.Enemy e=b.enemies[0][0];e.x=e.previousX=2;
        b.step(1f/60);
        for(CvsBattleModel.Shot shot:b.shots)assertFalse(shot.active);
        for(int i=0;i<100;i++)b.step(1f/60);
        assertTrue(e.hp<e.maxHp);
    }
}
