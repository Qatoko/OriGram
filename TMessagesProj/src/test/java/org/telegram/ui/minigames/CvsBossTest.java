package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBossTest {
    private static CvsBattleModel model() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
        java.util.Arrays.fill(b.spawnTimers, 999f);
        return b;
    }
    private static void run(CvsBattleModel b, float seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) b.step(1f / 60);
    }

    @Test public void sharedHpAcrossLanesAndOneKill() {
        CvsBattleModel b = model();
        assertTrue(b.startBoss());
        assertFalse(b.startBoss());
        b.hurt(b.enemies[0][CvsBattleModel.BOSS_SLOT], 200, false);
        assertEquals(CvsBossState.MAX_HP - 200f, b.enemies[4][CvsBattleModel.BOSS_SLOT].hp, .001f);
        b.hurt(b.enemies[4][CvsBattleModel.BOSS_SLOT], 9999, false);
        assertTrue(b.boss.defeated);
        assertEquals(1, b.kills);
        for (int r = 0; r < CvsBattleModel.ROWS; r++)
            assertFalse(b.enemies[r][CvsBattleModel.BOSS_SLOT].active);
        assertFalse(b.startBoss());
    }

    @Test public void bossUsesReservedSlotAndTargetsFromEachLane() {
        CvsBattleModel b = model();
        assertTrue(b.startBoss());
        for (int i = 0; i < CvsBattleModel.ENEMIES_PER_LANE; i++)
            assertTrue(b.spawnEnemy(0));
        assertFalse(b.spawnEnemy(0));
        assertEquals(CvsBattleModel.EnemyKind.MAX, b.nearestAhead(4, 0).kind);
    }

    @Test public void phaseAndWarningThenJam() {
        CvsBattleModel b = model();
        assertTrue(b.place(0, 0, 0));
        assertTrue(b.startBoss());
        b.hurt(b.enemies[0][CvsBattleModel.BOSS_SLOT], CvsBossState.MAX_HP / 2, false);
        run(b, 5.2f);
        assertEquals(2, b.boss.phase);
        assertEquals(0, b.boss.warningLane);
        assertEquals(0f, b.defenders[0][0].jam, .001f);
        run(b, CvsBossState.WARNING_DURATION);
        assertEquals(-1, b.boss.warningLane);
        assertEquals(CvsBattleModel.Kind.ADMIN.hp-25f,b.defenders[0][0].hp,.001f);
        assertTrue(b.defenders[0][0].jam > 2f);
        b.hurt(b.enemies[4][CvsBattleModel.BOSS_SLOT], CvsBossState.MAX_HP / 4, false);
        run(b, .1f);
        assertEquals(3, b.boss.phase);
    }

    @Test public void ghostInvulnerabilityIsTemporary() {
        CvsBattleModel b = model();
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.GHOST));
        CvsBattleModel.Enemy e = b.enemies[0][0];
        run(b, 3f);
        assertTrue(e.phased);
        b.hurt(e, 40, false);
        assertEquals(CvsBattleModel.EnemyKind.GHOST.hp, e.hp, .001f);
        run(b, 1.2f);
        assertFalse(e.phased);
        b.hurt(e, 40, false);
        assertEquals(CvsBattleModel.EnemyKind.GHOST.hp-40f, e.hp, .001f);
    }
}
