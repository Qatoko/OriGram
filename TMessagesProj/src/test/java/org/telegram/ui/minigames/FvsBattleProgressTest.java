package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsBattleProgressTest {
    @Test public void actualPurchasesAndSequence(){
        FvsBattleProgress p=new FvsBattleProgress();
        for(int i=0;i<20;i++)p.advance(.05f);
        assertEquals(1f,p.secondsWithoutPurchase(),.001f);
        p.purchase(FvsUnit.MOTH,75);
        assertEquals(0f,p.secondsWithoutPurchase(),.001f);
        p.purchase(FvsUnit.SPAMMER,100);
        assertEquals(2,p.uniqueUnits());assertEquals(2,p.differentInSequence());
        p.purchase(FvsUnit.MOTH,75);
        assertEquals(2,p.uniqueUnits());assertEquals(1,p.differentInSequence());
        assertEquals(250,p.amount(FvsBattleProgress.Event.PURCHASE));
        assertEquals(3,p.count(FvsBattleProgress.Event.PURCHASE));
    }
    @Test public void resultFreezesFacts(){
        FvsBattleProgress p=new FvsBattleProgress();
        p.advance(.05f);p.record(FvsBattleProgress.Event.WIN,1);
        p.advance(.05f);p.purchase(FvsUnit.MOTH,75);p.record(FvsBattleProgress.Event.LOSS,1);
        assertTrue(p.finished());assertEquals(.05f,p.elapsed(),.001f);
        assertEquals(0,p.count(FvsBattleProgress.Event.PURCHASE));
        assertEquals(0,p.count(FvsBattleProgress.Event.LOSS));
        assertEquals(1,p.count(FvsBattleProgress.Event.WIN));
    }
    @Test public void campaignRecordsOnlySuccessfulPurchases(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        assertTrue(b.buy(FvsUnit.MOTH,0,0));
        assertFalse(b.buy(FvsUnit.MOTH,0,1));
        assertFalse(b.buy(FvsUnit.SPAMMER,0,0));
        assertEquals(1,b.progress.count(FvsBattleProgress.Event.PURCHASE));
        assertTrue(b.removeAt(0,.5f));
        assertEquals(1,b.progress.count(FvsBattleProgress.Event.ALLY_REMOVED));
        assertEquals(0,b.progress.count(FvsBattleProgress.Event.ALLY_LOST));
    }
}
