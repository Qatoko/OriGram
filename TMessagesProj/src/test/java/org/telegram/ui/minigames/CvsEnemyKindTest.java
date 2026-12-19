package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsEnemyKindTest {
    @Test public void diggerEmergesBehindDefenseAndAttacksFromRear(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.ADMIN});
        java.util.Arrays.fill(b.spawnTimers,999f);
        b.balance=1000;assertTrue(b.place(0,5,0));b.cooldowns[0]=0;assertTrue(b.place(0,0,0));
        assertTrue(b.spawnEnemy(0,CvsBattleModel.EnemyKind.DIGGER));
        CvsBattleModel.Enemy e=b.enemies[0][0];e.x=e.previousX=6.05f;
        run(b,.1f);assertEquals(1,e.digStage);
        run(b,.8f);assertEquals(2,e.digStage);assertTrue(e.phased);
        float hp=e.hp;b.hurt(e,100,false);assertEquals(hp,e.hp,0f);
        run(b,1.5f);assertEquals(3,e.digStage);assertFalse(e.phased);assertEquals(.08f,e.x,.01f);
        float rearHp=b.defenders[0][0].hp;
        run(b,1f);assertEquals(rearHp,b.defenders[0][0].hp,0f);
        run(b,2f);assertEquals(4,e.digStage);assertTrue(b.defenders[0][0].hp<rearHp);
        assertEquals(0,b.breaches);
    }
    @Test public void flooderCanFireBackwards(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.FLOODER});
        java.util.Arrays.fill(b.spawnTimers,999f);b.balance=1000;
        assertTrue(b.place(0,3,0));assertTrue(b.spawnEnemy(0,CvsBattleModel.EnemyKind.DIGGER));
        CvsBattleModel.Enemy e=b.enemies[0][0];e.x=e.previousX=1;e.digStage=3;e.digTimer=5;
        float hp=e.hp;b.defenders[0][3].timer=0;run(b,2);
        assertTrue(e.hp<hp);
    }
    @Test public void diggerIntroducedAfterRearDefenseClasses(){
        assertFalse(new CvsLevel(CvsStoryLevel.FOG_2).opponents().contains(CvsBattleModel.EnemyKind.DIGGER));
        assertTrue(new CvsLevel(CvsStoryLevel.FOG_3).opponents().contains(CvsBattleModel.EnemyKind.DIGGER));
    }
    @Test public void baitDistractsOneShooterButNotEconomyOrAreaAttack(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER,CvsBattleModel.Kind.BLOGGER,CvsBattleModel.Kind.VOICE});
        java.util.Arrays.fill(b.spawnTimers,999f);
        b.balance=1000;
        assertTrue(b.place(0,3,0));assertTrue(b.place(0,4,1));assertTrue(b.place(0,5,2));
        assertTrue(b.spawnEnemy(0,CvsBattleModel.EnemyKind.BAIT));
        CvsBattleModel.Enemy e=b.enemies[0][0];e.x=e.previousX=6;
        assertTrue(b.distract(0,e));
        assertTrue(b.defenders[0][3].distraction>0);
        assertEquals(0f,b.defenders[0][4].distraction,0f);
        assertEquals(0f,b.defenders[0][5].distraction,0f);
        assertFalse(b.distract(0,e));
        b.defenders[0][3].timer=0;
        for(int i=0;i<120&&b.defenders[0][3].distraction>0;i++)b.step(1f/60);
        assertEquals(0f,b.defenders[0][3].distraction,0f);
        for(CvsBattleModel.Shot shot:b.shots)assertFalse(shot.active);
        assertFalse(b.distract(0,e));
    }
    @Test public void baitAppearsAfterIntroduction(){
        assertFalse(new CvsLevel(CvsStoryLevel.DAY_6).opponents().contains(CvsBattleModel.EnemyKind.BAIT));
        assertTrue(new CvsLevel(CvsStoryLevel.NIGHT_3).opponents().contains(CvsBattleModel.EnemyKind.BAIT));
    }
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
