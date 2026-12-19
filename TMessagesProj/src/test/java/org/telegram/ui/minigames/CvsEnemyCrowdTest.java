package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsEnemyCrowdTest {
    private static CvsBattleModel battle() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
        java.util.Arrays.fill(b.spawnTimers, 999f);
        return b;
    }

    private static void run(CvsBattleModel b, float seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) b.step(1f / 60f);
    }

    @Test public void fastEnemyOvertakesSlowEnemy() {
        CvsBattleModel b = battle();
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.AD));
        CvsBattleModel.Enemy slow = b.enemies[0][0];
        slow.x = slow.previousX = CvsBattleModel.SPAWN_X-.65f;
        assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.FLOOD));
        CvsBattleModel.Enemy fast = b.enemies[0][1];
        run(b, 3f);
        assertTrue(fast.x < slow.x);
    }

    @Test public void threeEnemiesAttackOneDefenderTogether() {
        CvsBattleModel b = battle();
        assertTrue(b.place(0, CvsBattleModel.COLS-1, 0));
        for (int i = 0; i < 3; i++)
            assertTrue(b.spawnEnemy(0, CvsBattleModel.EnemyKind.SPAM));
        run(b, 2.8f);
        for (int i = 0; i < 3; i++) {
            CvsBattleModel.Enemy e = b.enemies[0][i];
            assertEquals(CvsBattleModel.COLS+.1f, e.x, .001f);
            assertEquals(CvsBattleModel.COLS-1, e.target);
            assertTrue(e.struck);
        }
        assertEquals(CvsBattleModel.Kind.ADMIN.hp - 3 * CvsBattleModel.EnemyKind.SPAM.damage, b.defenders[0][CvsBattleModel.COLS-1].hp, .001f);
    }

    @Test public void crowdSpawnIsLimitedOnlyByPoolAtEntrance() {
        CvsBattleModel b = battle();
        for (int i = 0; i < CvsBattleModel.ENEMIES_PER_LANE; i++)
            assertTrue(b.spawnEnemy(0));
        assertFalse(b.spawnEnemy(0));
        assertTrue(b.spawnEnemy(1));
    }
}
