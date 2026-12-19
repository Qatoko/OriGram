package org.telegram.ui.minigames;
import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;
public class CvsRerollTest {
    @Test public void rerollChangesOnlyIdentity() {
        CvsCampaignProgress original=CvsCampaignProgress.empty(CvsCampaign.CHATS)
                .unlock(Collections.singletonMap("WRITER","cat:1"))
                .complete(1,25,Collections.singletonMap("BLOGGER","cat:2"));
        CvsCampaignProgress next=original.reroll("WRITER","cat:3");
        assertEquals(1,next.completed);assertEquals(25,next.balance);
        assertEquals(original.classes.keySet(),next.classes.keySet());
        assertEquals("cat:2",next.classes.get("BLOGGER"));
        assertEquals("cat:3",next.classes.get("WRITER"));
        assertEquals("cat:1",original.classes.get("WRITER"));
    }
    @Test public void cannotStealAnotherClassIdentityOrUnlockByReroll() {
        CvsCampaignProgress p=CvsCampaignProgress.empty(CvsCampaign.CHATS)
                .unlock(Collections.singletonMap("WRITER","cat:1"))
                .complete(1,25,Collections.singletonMap("BLOGGER","cat:2"));
        try {p.reroll("WRITER","cat:2");fail();}catch(IllegalArgumentException expected){}
        try {p.reroll("ADMIN","cat:3");fail();}catch(IllegalArgumentException expected){}
    }
}
