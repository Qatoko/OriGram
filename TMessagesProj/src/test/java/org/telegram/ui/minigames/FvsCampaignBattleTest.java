package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsCampaignBattleTest {
    @Test public void routeUsesItsOwnArmyAndChargesOnlySuccessfulPlacement(){
        for(FvsUnit.Faction faction:FvsUnit.Faction.values()){
            FvsCampaignBattle b=new FvsCampaignBattle(faction,FvsUnit.Role.DEFENSE);
            FvsUnit u=b.deck[0];int before=b.wallet;
            assertTrue(b.buy(u,2,2));assertEquals(before-FvsCampaignBattle.cost(u,b.role),b.wallet);
            int after=b.wallet;assertFalse(b.buy(u,2,2));assertEquals(after,b.wallet);
            assertEquals(faction,b.trial.defenders);
        }
    }
    @Test public void wifiRequiresMinimumAndPreservesRemainder(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.SAFETY,FvsUnit.Role.ATTACK);
        b.addReserve(99);assertFalse(b.drain());b.addReserve(1);b.wallet=9990;
        assertTrue(b.drain());assertEquals(91,b.reserve);b.wallet=9900;assertTrue(b.drain());assertEquals(0,b.reserve);
    }
    @Test public void productionReportsOnlyTheActualAcceptedWifi(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.ATTACK);
        assertTrue(b.buy(FvsUnit.CONDUCTOR,0,0));
        FvsTrial.Actor actor=b.trial.actors.get(b.trial.actors.size()-1);
        b.reserve=990;
        assertEquals(10,b.produce(actor));
        assertEquals(1000,b.reserve);
        assertEquals(0,b.produce(actor));
    }
    @Test public void farmsKeepGeneratingAfterFinalWave(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.ATTACK);
        assertTrue(b.buy(FvsUnit.CONDUCTOR,0,0));
        b.wave=3;for(int i=0;i<110;i++)b.step(.05f);
        assertTrue(b.reserve>=25);
    }
    @Test public void secondFarmPushesFirstWithoutChargingFailedPlacement(){
        FvsTrial m=new FvsTrial();m.defenders=FvsUnit.Faction.SAFETY;
        assertTrue(m.spawnFarm(FvsUnit.CONDUCTOR,0));FvsTrial.Actor first=m.actors.get(0);
        assertTrue(m.spawnFarm(FvsUnit.CONDUCTOR,0));assertTrue(first.farmTarget<first.x);
        for(int i=0;i<20;i++)m.step(.05f);
        assertTrue(first.x<10.75f);
    }
}
