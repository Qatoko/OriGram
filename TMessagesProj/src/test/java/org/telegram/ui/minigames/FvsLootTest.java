package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsLootTest {
    @Test public void currenciesAreFactionBased(){
        assertSame(FvsCurrency.KEYS,FvsCurrency.of(FvsUnit.Faction.FREEDOM));
        assertSame(FvsCurrency.EYES,FvsCurrency.of(FvsUnit.Faction.SAFETY));
        assertEquals("keys",CvsCampaign.CHATS.wallet());
        assertEquals("eyes",CvsCampaign.BOTS.wallet());
    }
    @Test public void strongerEnemiesHaveGreaterRewardAndChance(){
        assertEquals(1,FvsLoot.reward(75,.1f));
        assertEquals(0,FvsLoot.reward(75,.3f));
        assertEquals(2,FvsLoot.reward(165,.3f));
        assertEquals(0,FvsLoot.reward(165,.5f));
        assertEquals(3,FvsLoot.reward(370,.5f));
        assertEquals(0,FvsLoot.reward(370,.7f));
    }
    @Test public void onlyOpposingCombatDeathsCanEarnLoot(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        assertTrue(b.trial.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,0,1.5f));
        b.trial.hurt(b.trial.actors.get(0),10000);
        assertEquals(0,b.loot.earned());
        assertTrue(b.trial.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,1,8.5f));
        b.trial.fall(b.trial.actors.get(1));
        assertEquals(0,b.loot.earned());
    }
}
