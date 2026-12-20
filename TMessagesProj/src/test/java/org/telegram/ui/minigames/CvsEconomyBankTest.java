package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsEconomyBankTest {
    @Test public void smallestDepositDoublesOnlyAfterWait(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertFalse(b.startBank());assertTrue(b.depositStars());assertEquals(125,b.balance);
        assertTrue(b.startBank());assertFalse(b.depositStars());assertFalse(b.startBank());
        b.bank.step(29);assertFalse(b.claimBank());b.bank.step(1);
        assertTrue(b.claimBank());assertEquals(175,b.balance);assertFalse(b.claimBank());
    }
    @Test public void largeDepositHasSameDurationAndCannotExceedCapacity(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});b.balance=2000;
        for(int i=0;i<40;i++)assertTrue(b.depositStars());
        assertFalse(b.depositStars());assertEquals(1000,b.balance);assertTrue(b.startBank());
        b.bank.step(30);assertEquals(2000,b.bank.payout());assertTrue(b.claimBank());assertEquals(3000,b.balance);
    }
    @Test public void fullWalletRetainsBankPayout(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.depositStars());assertTrue(b.startBank());b.bank.step(30);
        b.balance=9990;assertTrue(b.claimBank());assertEquals(9999,b.balance);assertEquals(41,b.bank.payout());
        assertFalse(b.claimBank());assertFalse(b.depositStars());b.balance=9900;
        assertTrue(b.claimBank());assertEquals(9941,b.balance);assertEquals(0,b.bank.payout());
    }
    @Test public void wifiCapAndPartialDrainPreserveRemainder(){
        CvsRaid b=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        b.earnWifi(1200);assertEquals(1000,b.storedWifi);
        b.wifi=9050;assertTrue(b.drainWifi());assertEquals(9999,b.wifi);assertEquals(51,b.storedWifi);
        assertFalse(b.drainWifi());b.wifi=9900;assertTrue(b.drainWifi());assertEquals(9951,b.wifi);assertEquals(0,b.storedWifi);
        b.earnWifi(99);assertFalse(b.drainWifi());b.earnWifi(1);assertTrue(b.canDrainWifi());
    }
}
