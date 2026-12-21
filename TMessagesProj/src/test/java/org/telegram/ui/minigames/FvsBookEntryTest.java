package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class FvsBookEntryTest {
    @Test public void allFormsHaveClassStatsAndCurrentAbilities(){
        for(FvsUnit unit:FvsUnit.values())for(FvsUnit.Role role:FvsUnit.Role.values()){
            assertNotNull(FvsBookEntry.classKey(unit));
            assertTrue(FvsTrial.stats(unit,role).hp>0);
            assertTrue(FvsBookEntry.abilities(unit,role).length>0);
        }
    }
    @Test public void bearAndPlukhShowTheirOwnAbilities(){
        assertArrayEquals(new FvsBookEntry.Symbol[]{FvsBookEntry.Symbol.WHEEL,FvsBookEntry.Symbol.BLAST},
            FvsBookEntry.abilities(FvsUnit.GLUTTON,FvsUnit.Role.DEFENSE));
        assertArrayEquals(new FvsBookEntry.Symbol[]{FvsBookEntry.Symbol.CRUSH,FvsBookEntry.Symbol.BLAST},
            FvsBookEntry.abilities(FvsUnit.GLUTTON,FvsUnit.Role.ATTACK));
        assertArrayEquals(new FvsBookEntry.Symbol[]{FvsBookEntry.Symbol.SPLASH},
            FvsBookEntry.abilities(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE));
    }
    @Test public void offensiveFarmsHideUnusedDamage(){
        for(FvsUnit unit:new FvsUnit[]{FvsUnit.CONDUCTOR,FvsUnit.RELAY}){
            assertFalse(FvsBookEntry.showsDamage(unit,FvsUnit.Role.ATTACK));
            assertTrue(FvsBookEntry.showsDamage(unit,FvsUnit.Role.DEFENSE));
        }
    }
}
