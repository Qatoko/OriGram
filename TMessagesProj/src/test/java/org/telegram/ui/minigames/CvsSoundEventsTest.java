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
    @Test public void damageAndArmorAreRealEvents() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.spawnEnemy(0,CvsBattleModel.EnemyKind.PREMIUM));
        CvsBattleModel.Enemy e=b.enemies[0][0];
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
