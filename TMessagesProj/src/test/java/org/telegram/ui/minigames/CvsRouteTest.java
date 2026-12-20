package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.HashSet;
import static org.junit.Assert.*;

public class CvsRouteTest {
    @Test public void fourDistinctFactionRolePairs(){
        HashSet<String> keys=new HashSet<>();
        for(CvsRoute r:CvsRoute.values())assertTrue(keys.add(r.ideology()+":"+r.role()));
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

}
