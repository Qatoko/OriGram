package org.telegram.ui.minigames;
import org.junit.Test;
import java.util.HashSet;
import static org.junit.Assert.*;
public class FvsUnitTest {
    @Test public void stableIdentitiesHaveTwoDifferentForms(){
        HashSet<String> ids=new HashSet<>();
        HashSet<FvsUnit.Ability> abilities=new HashSet<>();
        for(FvsUnit u:FvsUnit.values()){
            assertTrue(ids.add(u.id));assertSame(u,FvsUnit.byId(u.id));
            assertEquals(FvsUnit.Movement.STATIONARY,u.defense.movement);
            assertNotEquals(FvsUnit.Movement.STATIONARY,u.attack.movement);
            assertTrue(abilities.add(u.defense.ability));assertTrue(abilities.add(u.attack.ability));
            assertSame(u.defense,u.form(FvsUnit.Role.DEFENSE));assertSame(u.attack,u.form(FvsUnit.Role.ATTACK));
        }
        assertEquals(16,ids.size());assertEquals(32,abilities.size());
    }
    @Test public void routeRoleNeverChangesArmy(){
        for(CvsRoute r:CvsRoute.values()){
            assertEquals(r.mentor==CvsCampaign.CHATS?FvsUnit.Faction.FREEDOM:FvsUnit.Faction.SAFETY,FvsUnit.faction(r));
            assertEquals(r.mode==CvsCampaign.CHATS?FvsUnit.Role.DEFENSE:FvsUnit.Role.ATTACK,FvsUnit.role(r));
            assertEquals(8,FvsUnit.army(FvsUnit.faction(r)).size());
        }
    }
}
