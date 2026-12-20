package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBattleModelTest {
    private static void run(CvsBattleModel b, float seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) b.step(1f / 60);
    }

    @Test public void placementIsAtomicAndRemovalDoesNotRefund() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.place(0, 0, 0));
        assertEquals(50, b.balance);
        assertFalse(b.place(0, 1, 0));
        assertFalse(b.place(0, 0, 0));
        assertTrue(b.remove(0, 0));
        assertEquals(50, b.balance);
        assertFalse(b.remove(0, 0));
        assertFalse(b.place(0, 0, 0));
    }

    @Test public void previewEligibilityNeverSpendsAndDropRechecks() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_1);
        assertFalse(b.canPlaceAt(0,0,0));
        assertFalse(b.canPlaceAt(2,-1,0));
        assertTrue(b.canPlaceAt(2,1,0));
        assertEquals(150,b.balance);
        b.balance=99;
        assertFalse(b.place(2,1,0));
        assertEquals(99,b.balance);
        b.balance=150;
        assertTrue(b.place(2,1,0));
        assertEquals(50,b.balance);
        assertFalse(b.canPlaceAt(2,1,0));
    }
    @Test public void starsAreCollectedOnceAndCooldownExpires() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.BLOGGER});
        assertTrue(b.place(0, 0, 0));
        run(b, 4.1f);
        int start = b.balance;
        int collected = 0;
        for (int i = 0; i < b.stars.length; i++) if (b.collect(i)) {
            collected++;
            assertFalse(b.collect(i));
        }
        assertTrue(collected >= 2);
        assertEquals(start + collected * 25, b.balance);
        assertTrue(b.canPlace(0));
    }

    @Test public void enemyStopsAtBarrierAndDamagesIt() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
        assertTrue(b.place(0, CvsBattleModel.COLS-1, 0));
        run(b, 12f);
        assertTrue(b.enemies[0][0].active);
        assertEquals(CvsBattleModel.COLS+.1f, b.enemies[0][0].x, .04f);
        assertTrue(b.defenders[0][CvsBattleModel.COLS-1].hp < CvsBattleModel.Kind.ADMIN.hp);
        assertTrue(b.defenders[0][CvsBattleModel.COLS-1].hp > 0);
    }

    @Test public void writerCanDefeatEnemy() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.place(0, 0, 0));
        run(b, 35f);
        assertTrue(b.kills >= 1);
    }
    private static CvsBattleModel.Enemy enemy(CvsBattleModel b, int lane, int slot, float x) {
        CvsBattleModel.Enemy e = b.enemies[lane][slot];
        e.active = true; e.hp = CvsBattleModel.ENEMY_HP;
        e.x = e.previousX = x;
        return e;
    }

    @Test public void multipleEnemiesCanShareLaneButSpawnIsBounded() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
        for (int i = 0; i < CvsBattleModel.ENEMIES_PER_LANE; i++) {
            assertTrue(b.spawnEnemy(0));
            b.enemies[0][i].x = i + .5f;
        }
        assertFalse(b.spawnEnemy(0));
        assertEquals(.5f, b.nearestAhead(0, 0).x, .001f);
    }

    @Test public void shotHitsNearestNotFirstAllocatedEnemy() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        CvsBattleModel.Enemy far = enemy(b, 0, 0, 4);
        CvsBattleModel.Enemy near = enemy(b, 0, 1, 2);
        assertTrue(b.place(0, 0, 0));
        b.defenders[0][0].timer=.1f;
        run(b, 2.0f);
        assertEquals(CvsBattleModel.ENEMY_HP, far.hp, .001f);
        assertEquals(CvsBattleModel.ENEMY_HP - CvsBattleModel.Kind.WRITER.damage, near.hp, .001f);
    }

    @Test public void voiceDamagesEveryEnemyInRange() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.VOICE});
        b.balance = 200;
        CvsBattleModel.Enemy a = enemy(b, 0, 0, 1.7f);
        CvsBattleModel.Enemy c = enemy(b, 0, 1, 2.4f);
        CvsBattleModel.Enemy far = enemy(b, 0, 2, 5f);
        assertTrue(b.place(0, 0, 0));
        b.defenders[0][0].timer=.1f;
        run(b, 1.8f);
        assertEquals(CvsBattleModel.ENEMY_HP - CvsBattleModel.Kind.VOICE.damage, a.hp, .001f);
        assertEquals(CvsBattleModel.ENEMY_HP - CvsBattleModel.Kind.VOICE.damage, c.hp, .001f);
        assertEquals(CvsBattleModel.ENEMY_HP, far.hp, .001f);
    }

    @Test public void reactorChainsAndStickerSplashes() {
        for (CvsBattleModel.Kind k : new CvsBattleModel.Kind[]{CvsBattleModel.Kind.REACTOR, CvsBattleModel.Kind.STICKER}) {
            CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{k});
            CvsBattleModel.Enemy a = enemy(b, 0, 0, 2.0f);
            CvsBattleModel.Enemy c = enemy(b, 0, 1, 2.65f);
            CvsBattleModel.Enemy far = enemy(b, 0, 2, 5f);
            assertTrue(b.place(0, 0, 0));
            b.defenders[0][0].timer=.1f;
            run(b, 2.5f);
            assertTrue(a.hp < CvsBattleModel.ENEMY_HP);
            assertTrue(c.hp < CvsBattleModel.ENEMY_HP);
            assertEquals(CvsBattleModel.ENEMY_HP, far.hp, .001f);
        }
    }

    @Test public void editorBuffIsOrthogonalAndDoesNotStack() {
        CvsBattleModel b = new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.EDITOR});
        b.balance = 1000;
        assertTrue(b.place(1, 1, 0));
        assertEquals(1.25f, b.support(1, 2), .001f);
        assertEquals(1f, b.support(2, 2), .001f);
        assertEquals(1f, b.support(1, 1), .001f);
    }
}
