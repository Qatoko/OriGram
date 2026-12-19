package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class CvsUpgradeTest {
    @Test public void purchaseUsesCurrentRankAndNeverDuplicates(){
        CvsCampaignProgress p=CvsCampaignProgress.empty(CvsCampaign.CHATS);
        assertNull(p.buy(CvsUpgrade.RESERVE,0));
        p=p.complete(1,1000,Collections.singletonMap("WRITER","cat:1"));
        assertNull(p.buy(CvsUpgrade.RELOAD,0));
        p=p.buy(CvsUpgrade.RESERVE,0);
        assertEquals(975,p.balance);assertEquals(1,p.rank(CvsUpgrade.RESERVE));
        assertNull(p.buy(CvsUpgrade.RESERVE,0));
        p=p.buy(CvsUpgrade.RESERVE,1).buy(CvsUpgrade.RESERVE,2);
        assertEquals(815,p.balance);assertNull(p.buy(CvsUpgrade.RESERVE,3));
        p=p.complete(2,40,Collections.emptyMap()).reroll("WRITER","cat:2");
        assertEquals(3,p.rank(CvsUpgrade.RESERVE));
        assertEquals(855,p.balance);
        assertEquals(0,p.rank(CvsUpgrade.RELOAD));
        assertNotNull(p.buy(CvsUpgrade.RELOAD,0));
    }
    @Test public void insufficientFundsAndOtherCampaignReject(){
        CvsCampaignProgress p=CvsCampaignProgress.empty(CvsCampaign.CHATS).complete(1,24,Collections.emptyMap());
        assertNull(p.buy(CvsUpgrade.RESERVE,0));
        assertNull(CvsCampaignProgress.empty(CvsCampaign.BOTS).complete(1,100,Collections.emptyMap()).buy(CvsUpgrade.RESERVE,0));
    }
    @Test public void snapshotAffectsStoryOnly(){
        CvsCampaignProgress p=CvsCampaignProgress.empty(CvsCampaign.CHATS)
                .complete(1,100,Collections.emptyMap()).complete(2,100,Collections.emptyMap())
                .buy(CvsUpgrade.RESERVE,0).buy(CvsUpgrade.RELOAD,0);
        CvsBattleUpgrades u=CvsBattleUpgrades.from(p);
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableStory(CvsStoryLevel.DAY_1,u);
        assertEquals(175,b.balance);assertTrue(b.place(2,0,0));
        assertEquals(3.8f,b.cooldowns[0],.001f);
        CvsBattleModel sandbox=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        sandbox.enableLevel();assertTrue(sandbox.place(2,0,0));assertEquals(4f,sandbox.cooldowns[0],.001f);
    }
}
