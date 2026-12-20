package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsBankPayoutTest {
    @Test public void payoutIsFieldTokensAndRemainderWaits(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        for(int i=0;i<14;i++)assertTrue(b.deposit());
        assertTrue(b.bankAction());b.bank.step(30);b.emitBankStars();
        assertEquals(0,b.wallet);assertEquals(10,b.stars.size());assertEquals(450,b.bank.payout());
        FvsCampaignBattle.Star s=b.stars.get(0);s.age=1;
        assertTrue(b.collectAt(s.x,s.lane+.5f));assertEquals(25,b.wallet);
        b.emitBankStars();assertEquals(10,b.stars.size());assertEquals(425,b.bank.payout());
    }
    @Test public void sweptCollectionUsesCurrentFlightPosition(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        assertTrue(b.deposit());assertTrue(b.bankAction());b.bank.step(30);b.emitBankStars();
        FvsCampaignBattle.Star s=b.stars.get(0);s.age=.30f;
        float x=s.displayX(),y=s.displayLane();
        assertNotNull(b.takeStarAlong(x-.10f,y,x+.10f,y));
        assertEquals(350,b.wallet);assertEquals(1,b.stars.size());
    }
    @Test public void swipeCannotCreditSameStarTwice(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        b.stars.add(new FvsCampaignBattle.Star(.5f,2));
        assertNotNull(b.takeStarAlong(.1f,2.5f,.9f,2.5f));
        assertNull(b.takeStarAlong(.1f,2.5f,.9f,2.5f));
        assertEquals(375,b.wallet);
    }
    @Test public void fullWalletDoesNotDestroyBankStar(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        assertTrue(b.deposit());assertTrue(b.bankAction());b.bank.step(30);b.emitBankStars();
        b.wallet=FvsCampaignBattle.CAP;FvsCampaignBattle.Star s=b.stars.get(0);s.age=1;
        assertFalse(b.collectAt(s.x,s.lane+.5f));assertEquals(2,b.stars.size());
    }
}
