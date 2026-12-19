package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class CvsAbilityTest {
    @Test public void rankAndCooldownAreDeterministic(){
        CvsAbilityState a=new CvsAbilityState();
        assertFalse(a.owned());assertFalse(a.ready());
        a.configure(3);assertEquals(8f,a.duration(),0f);assertEquals(35f,a.remaining(),0f);
        for(int i=0;i<2200;i++)a.step(1f/60f);
        assertTrue(a.ready());a.activate();assertEquals(35f,a.remaining(),0f);
        a.step(1f);assertEquals(35f,a.remaining(),0f);
    }
    @Test public void onlyOwnedAbilitySlowsCurrentEnemiesAndDoesNotSpendStars(){
        CvsCampaignProgress p=CvsCampaignProgress.empty(CvsCampaign.CHATS)
                .complete(1,100,Collections.emptyMap()).complete(2,100,Collections.emptyMap())
                .buy(CvsUpgrade.THROTTLE,0);
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_3,CvsBattleUpgrades.from(p));
        assertFalse(b.activateThrottle(2,4));
        for(int i=0;i<2800;i++)b.throttle.step(1f/60f);
        assertFalse(b.activateThrottle(2,4));
        CvsBattleModel.Enemy e=b.enemies[2][0];e.active=true;e.hp=200;e.kind=CvsBattleModel.EnemyKind.SPAM;e.x=4.5f;
        CvsBattleModel.Enemy nearby=b.enemies[1][0];nearby.active=true;nearby.hp=200;nearby.x=5.5f;
        CvsBattleModel.Enemy far=b.enemies[4][0];far.active=true;far.hp=200;far.x=4.5f;
        CvsBattleModel.Enemy outside=b.enemies[2][1];outside.active=true;outside.hp=200;outside.x=6.01f;
        assertFalse(b.activateThrottle(0,0));assertTrue(b.throttle.ready());
        CvsBattleModel.Enemy boss=b.enemies[2][CvsBattleModel.BOSS_SLOT];boss.active=true;boss.hp=100;boss.kind=CvsBattleModel.EnemyKind.MAX;
        int balance=b.balance;
        assertTrue(b.activateThrottle(2,4));assertEquals(4f,e.slow,0f);assertEquals(0f,boss.slow,0f);
        assertEquals(4f,nearby.slow,0f);assertEquals(0f,far.slow,0f);assertEquals(0f,outside.slow,0f);
        assertTrue(b.throttleCell(0,0,1,1));assertFalse(b.throttleCell(0,0,2,0));
        assertEquals(balance,b.balance);assertFalse(b.activateThrottle(2,4));
        b.hurt(e,1,true);assertEquals(4f,e.slow,0f);
        CvsBattleModel sandbox=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        sandbox.enableLevel();assertFalse(sandbox.throttle.owned());assertFalse(sandbox.activateThrottle(2,4));
    }
}
