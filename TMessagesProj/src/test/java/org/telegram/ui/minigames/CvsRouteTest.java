package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.HashSet;
import static org.junit.Assert.*;

public class CvsRouteTest {
    @Test public void allFourRoutesHaveDistinctOpeningsAndSaveKeys(){
        HashSet<String> openings=new HashSet<>(),keys=new HashSet<>();
        for(CvsRoute route:CvsRoute.values()){
            assertTrue(openings.add(route.opening()));
            assertTrue(keys.add(route.keySuffix(route.mode)));
        }
        assertEquals(4,openings.size());
        assertEquals(4,keys.size());
    }

    @Test public void battleRoleAndIdeologyAreIndependent(){
        assertEquals(CvsRoute.FREEDOM_DEFENSE.ideology(),CvsRoute.FREEDOM_ATTACK.ideology());
        assertEquals(CvsRoute.SAFETY_DEFENSE.ideology(),CvsRoute.SAFETY_ATTACK.ideology());
        assertEquals(CvsRoute.FREEDOM_DEFENSE.role(),CvsRoute.SAFETY_DEFENSE.role());
        assertEquals(CvsRoute.FREEDOM_ATTACK.role(),CvsRoute.SAFETY_ATTACK.role());
        assertNotEquals(CvsRoute.FREEDOM_DEFENSE.ideology(),CvsRoute.SAFETY_DEFENSE.ideology());
        assertNotEquals(CvsRoute.FREEDOM_DEFENSE.role(),CvsRoute.FREEDOM_ATTACK.role());
    }

    @Test public void legacySaveKeysRemainStable(){
        assertEquals("chats",CvsRoute.FREEDOM_DEFENSE.keySuffix(CvsCampaign.CHATS));
        assertEquals("bots",CvsRoute.SAFETY_ATTACK.keySuffix(CvsCampaign.BOTS));
        assertEquals("bots_freedom",CvsRoute.FREEDOM_ATTACK.keySuffix(CvsCampaign.BOTS));
        assertEquals("chats_safety",CvsRoute.SAFETY_DEFENSE.keySuffix(CvsCampaign.CHATS));
    }
}
