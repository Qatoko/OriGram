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
    @Test public void fullWalletDoesNotDestroyBankStar(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        assertTrue(b.deposit());assertTrue(b.bankAction());b.bank.step(30);b.emitBankStars();
        b.wallet=FvsCampaignBattle.CAP;FvsCampaignBattle.Star s=b.stars.get(0);s.age=1;
        assertFalse(b.collectAt(s.x,s.lane+.5f));assertEquals(2,b.stars.size());
    }
}
