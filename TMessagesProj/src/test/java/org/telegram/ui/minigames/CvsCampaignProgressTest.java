package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class CvsCampaignProgressTest {
    @Test public void replayDoesNotDuplicateRewardOrChangeCharacter() {
        CvsCampaignProgress initial=CvsCampaignProgress.empty(CvsCampaign.CHATS)
                .unlock(Collections.singletonMap("WRITER","cat:1"));
        CvsCampaignProgress next=initial.complete(1,25,Collections.singletonMap("BLOGGER","peer:123"));
        assertEquals(1,next.completed);assertEquals(25,next.balance);
        assertEquals("peer:123",next.classes.get("BLOGGER"));
        assertSame(next,next.complete(1,25,Collections.singletonMap("BLOGGER","cat:2")));
        assertEquals(0,initial.completed);
    }
    @Test public void rerollDoesNotChangeClassRewardOrOtherCampaign() {
        CvsCampaignProgress chats=CvsCampaignProgress.empty(CvsCampaign.CHATS)
                .unlock(Collections.singletonMap("WRITER","cat:1"));
        CvsCampaignProgress bots=CvsCampaignProgress.empty(CvsCampaign.BOTS)
                .complete(1,30,Collections.singletonMap("SPAM",""));
        CvsCampaignProgress changed=chats.reroll("WRITER","peer:-123");
        assertEquals(chats.completed,changed.completed);
        assertEquals(chats.balance,changed.balance);
        assertEquals(chats.classes.keySet(),changed.classes.keySet());
        assertEquals("peer:-123",changed.classes.get("WRITER"));
        assertEquals("cat:1",chats.classes.get("WRITER"));
        assertEquals(30,bots.balance);assertEquals("",bots.classes.get("SPAM"));
    }
    @Test(expected=IllegalArgumentException.class) public void cannotSkipLevels() {
        CvsCampaignProgress.empty(CvsCampaign.CHATS).complete(2,20,Collections.emptyMap());
    }
    @Test(expected=IllegalArgumentException.class) public void cannotRerollLockedClass() {
        CvsCampaignProgress.empty(CvsCampaign.CHATS).reroll("WRITER","cat:1");
    }
    @Test(expected=IllegalArgumentException.class) public void duplicateIdentityRejected() {
        Map<String,String> grants=new HashMap<>();
        grants.put("WRITER","cat:1");grants.put("BLOGGER","cat:1");
        CvsCampaignProgress.empty(CvsCampaign.CHATS).unlock(grants);
    }
    @Test(expected=IllegalArgumentException.class) public void botsNeverStorePeers() {
        CvsCampaignProgress.empty(CvsCampaign.BOTS).unlock(Collections.singletonMap("SPAM","peer:1"));
    }
}
