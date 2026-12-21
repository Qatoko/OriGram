package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class FvsBookProfileTest {
    @Test public void allCurrentFormsHaveRealStatsAndFeatures(){
        for(FvsUnit unit:FvsUnit.values())for(FvsUnit.Role role:FvsUnit.Role.values()){
            FvsTrial.Stats s=FvsTrial.stats(unit,role);
            assertTrue(s.hp>0);
            assertTrue(s.damage>=0);
            assertTrue(FvsBookProfile.features(unit,role).length>0);
        }
    }
    @Test public void bearHasDistinctFormsAndSharedDeathBlast(){
        assertArrayEquals(new FvsBookProfile.Feature[]{FvsBookProfile.Feature.WHEEL,FvsBookProfile.Feature.BLAST},
            FvsBookProfile.features(FvsUnit.GLUTTON,FvsUnit.Role.DEFENSE));
        assertArrayEquals(new FvsBookProfile.Feature[]{FvsBookProfile.Feature.CRUSH,FvsBookProfile.Feature.BLAST},
            FvsBookProfile.features(FvsUnit.GLUTTON,FvsUnit.Role.ATTACK));
        assertArrayEquals(new FvsBookProfile.Feature[]{FvsBookProfile.Feature.SPLASH},
            FvsBookProfile.features(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE));
    }
    @Test public void attackFarmsDoNotAdvertiseUnusedAttackDamage(){
        for(FvsUnit unit:new FvsUnit[]{FvsUnit.CONDUCTOR,FvsUnit.RELAY}){
            assertFalse(FvsBookProfile.showsDamage(unit,FvsUnit.Role.ATTACK));
            assertTrue(FvsBookProfile.showsDamage(unit,FvsUnit.Role.DEFENSE));
            assertArrayEquals(new FvsBookProfile.Feature[]{FvsBookProfile.Feature.WIFI},
                FvsBookProfile.features(unit,FvsUnit.Role.ATTACK));
        }
    }
}
