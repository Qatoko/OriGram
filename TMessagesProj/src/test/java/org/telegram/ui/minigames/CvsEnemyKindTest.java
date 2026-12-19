package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsEnemyKindTest {
    private static CvsBattleModel model() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
        java.util.Arrays.fill(b.spawnTimers, 999f);
        return b;
    }
    private static void run(CvsBattleModel b, float seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) b.step(1f / 60);
    }

    @Test public void armorAbsorbsDamageAndOverflowReachesHealth() {
        CvsBattleModel b = model();
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.PREMIUM));
        CvsBattleModel.Enemy e = b.enemies[0][0];
        b.hurt(e, CvsBattleModel.EnemyKind.PREMIUM.armor-25, false);
        assertEquals(25f, e.armor, .001f);
        assertEquals(CvsBattleModel.EnemyKind.PREMIUM.hp, e.hp, .001f);
        b.hurt(e, 40, false);
        assertEquals(0f, e.armor, .001f);
        assertEquals(CvsBattleModel.EnemyKind.PREMIUM.hp-15f, e.hp, .001f);
        assertEquals(0f, e.armorBreakAge, .001f);
    }

    @Test public void scamRevealsAndAccelerates() {
        CvsBattleModel b = model();
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.SCAM));
        CvsBattleModel.Enemy e = b.enemies[0][0];
        assertFalse(e.revealed);
        run(b, 1);
        float first = e.x;
        b.hurt(e, 1, false);
        assertTrue(e.revealed);
        run(b, 1);
        assertTrue(first - e.x > CvsBattleModel.EnemyKind.SCAM.speed * 1.3f);
    }

    @Test public void floodJamsDefender() {
        CvsBattleModel b = model();
        assertTrue(b.place(0, CvsBattleModel.COLS-1, 0));
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.FLOOD));
        run(b, 1.6f);
        assertTrue(b.defenders[0][CvsBattleModel.COLS-1].jam > 0);
        assertTrue(b.defenders[0][CvsBattleModel.COLS-1].hp < CvsBattleModel.Kind.ADMIN.hp);
    }

    @Test public void thiefTakesOnlyUncollectedStar() {
        CvsBattleModel b = model();
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.THIEF));
        CvsBattleModel.Star s = b.stars[0];
        s.active = true; s.x = CvsBattleModel.SPAWN_X-.1f; s.row = .24f;
        run(b, .1f);
        assertFalse(s.active);
        assertEquals(CvsBattleModel.START_STARS, b.balance);
        assertFalse(b.collect(0));
    }

    @Test public void channelSummonsAtMostTwoBots() {
        CvsBattleModel b = model();
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.CHANNEL));
        CvsBattleModel.Enemy e = b.enemies[0][0];
        run(b, 12f);
        assertEquals(2, e.summoned);
        assertEquals(CvsBattleModel.EnemyKind.SPAM, b.enemies[0][1].kind);
        run(b, 8f);
        assertEquals(2, e.summoned);
    }

    @Test public void reusedSlotResetsTypeSpecificState() {
        CvsBattleModel b = model();
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.PREMIUM));
        CvsBattleModel.Enemy e = b.enemies[0][0];
        b.hurt(e, 999, false);
        run(b, 2);
        assertFalse(e.active);
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.SPAM));
        assertEquals(0f, e.armor, .001f);
        assertEquals(CvsBattleModel.EnemyKind.SPAM.hp, e.hp, .001f);
        assertEquals(0, e.summoned);
        assertEquals(-1f, e.deathAge, .001f);
    }
}
