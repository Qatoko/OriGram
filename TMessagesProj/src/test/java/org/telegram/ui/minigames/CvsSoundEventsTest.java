package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsSoundEventsTest {
    @Test public void burstCoalescesAndDrainsExactlyOnce() {
        CvsSoundEvents e=new CvsSoundEvents();
        for(int i=0;i<100;i++)e.emit(CvsSoundCue.IMPACT);
        e.emit(CvsSoundCue.ARMOR_BREAK);
        long mask=e.drain();
        assertEquals(2,Long.bitCount(mask));
        assertEquals(CvsSoundCue.ARMOR_BREAK,CvsSoundEvents.highest(mask));
        assertEquals(0L,e.drain());
    }
    @Test public void positionalBurstsAverageAndNewBatchesReset(){
        CvsSoundEvents e=new CvsSoundEvents();
        e.emit(CvsSoundCue.IMPACT,-.8f);e.emit(CvsSoundCue.IMPACT,.8f);
        assertEquals(CvsSoundEvents.bit(CvsSoundCue.IMPACT),e.drain());
        assertEquals(0,e.pan(CvsSoundCue.IMPACT),.001f);
        e.emit(CvsSoundCue.IMPACT,-.6f);e.drain();
        assertEquals(-.6f,e.pan(CvsSoundCue.IMPACT),.001f);
        assertTrue(CvsSoundEvents.left(-.8f)>CvsSoundEvents.right(-.8f));
        assertTrue(CvsSoundEvents.right(.8f)>CvsSoundEvents.left(.8f));
        assertEquals(1,CvsSoundEvents.left(0),.001f);
        assertEquals(1,CvsSoundEvents.right(0),.001f);
        assertTrue(CvsSoundEvents.boardPan(0,.5f)<0);
        assertTrue(CvsSoundEvents.boardPan(0,4.5f)>0);
        assertTrue(Math.abs(CvsSoundEvents.boardPan(11,.5f))<Math.abs(CvsSoundEvents.boardPan(0,.5f)));
    }
    @Test public void damageAndArmorAreRealEvents() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.spawnEnemy(0,CvsBattleModel.EnemyKind.PREMIUM));
        CvsBattleModel.Enemy e=b.enemies[0][0];
        b.sounds.drain(); // Spawn is its own event, not an armor hit.
        b.hurt(e,20,false);
        assertEquals(CvsSoundEvents.bit(CvsSoundCue.ARMOR_HIT),b.sounds.drain());
        b.hurt(e,CvsBattleModel.EnemyKind.PREMIUM.armor-20,false);
        assertEquals(CvsSoundEvents.bit(CvsSoundCue.ARMOR_BREAK),b.sounds.drain());
        b.hurt(e,999,false);
        long death=b.sounds.drain();
        assertTrue((death&CvsSoundEvents.bit(CvsSoundCue.BOT_DOWN))!=0);
        b.hurt(e,999,false);
        assertEquals(0L,b.sounds.drain());
    }
    @Test public void bossDeathEmitsOnlyOnce() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.startBoss());
        b.hurt(b.enemies[0][CvsBattleModel.BOSS_SLOT],9999,false);
        assertEquals(CvsSoundCue.BOSS_DOWN,CvsSoundEvents.highest(b.sounds.drain()));
        b.hurt(b.enemies[1][CvsBattleModel.BOSS_SLOT],9999,false);
        assertEquals(0L,b.sounds.drain());
    }
}
