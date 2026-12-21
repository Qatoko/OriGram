package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class FvsRoomUpgradeTest {
    @Test public void keysAreIndependentForEveryFactionRoleAndObject(){
        java.util.Set<String> keys=new java.util.HashSet<>();
        for(FvsCurrency currency:FvsCurrency.values())
            for(FvsUnit.Role role:FvsUnit.Role.values())
                for(FvsRoomUpgrade.Kind kind:FvsRoomUpgrade.Kind.values())
                    assertTrue(keys.add(FvsRoomUpgrade.key(currency,role,kind)));
        assertEquals(8,keys.size());
    }
    @Test public void pricesAndEffectsAreBounded(){
        for(int i=0;i<3;i++)assertEquals(5*(i+1),FvsRoomUpgrade.price(i));
        assertEquals(0,FvsRoomUpgrade.price(3));assertEquals(0,FvsRoomUpgrade.price(-1));
        assertEquals(0,FvsRoomUpgrade.supply(-1));assertEquals(75,FvsRoomUpgrade.supply(99));
        assertEquals(2.75f,FvsRoomUpgrade.reload(3.5f,3),0);
        assertEquals(.5f,FvsRoomUpgrade.reload(.5f,3),0);
    }
    @Test public void selectedUpgradesActuallyAffectDefensePurchases(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        b.applyRoomUpgrades(2,2);
        assertEquals(400,b.wallet);
        assertTrue(b.buy(FvsUnit.MOTH,0,1));
        assertEquals(325,b.wallet);
        assertEquals(3f,b.cooldown[FvsUnit.MOTH.ordinal()],0);
        assertTrue(b.buy(FvsUnit.CONDUCTOR,1,1));
        assertEquals(1.5f,b.cooldown[FvsUnit.CONDUCTOR.ordinal()],0);
    }
    @Test public void unmodifiedBattleAndAttackHaveTheirOwnStart(){
        FvsCampaignBattle a=new FvsCampaignBattle(FvsUnit.Faction.SAFETY,FvsUnit.Role.ATTACK);
        assertEquals(200,a.wallet);
        a.applyRoomUpgrades(3,3);
        assertEquals(275,a.wallet);
        assertTrue(a.buy(FvsUnit.CAPTCHA,0,0));
        assertEquals(175,a.wallet);
        assertEquals(2.75f,a.cooldown[FvsUnit.CAPTCHA.ordinal()],0);
        FvsCampaignBattle other=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        assertEquals(350,other.wallet);
    }
}
