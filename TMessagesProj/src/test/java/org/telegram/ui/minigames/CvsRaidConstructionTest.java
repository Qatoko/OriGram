package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsRaidConstructionTest {
    private static CvsRaid raid(){
        CvsRaid r=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS));
        for(CvsRaid.Bot b:r.bots)b.hp=0;
        for(CvsRaid.Guard[] lane:r.guards)for(CvsRaid.Guard g:lane)g.hp=0;
        return r;
    }
    private static CvsRaid.Bot bot(CvsRaid r,int i,int lane,CvsRaid.Unit unit,float x,float target){
        CvsRaid.Bot b=r.bots[i];
        b.lane=lane;b.unit=unit;b.hp=unit.hp;b.x=b.previous=x;b.farmTarget=target;
        b.timer=50;b.limbs.reset(unit.model(),i);
        return b;
    }
    @Test public void occupiedSitesCannotBeOrdered(){
        CvsRaid r=raid();
        for(int lane=0;lane<CvsRaid.LANES;lane++)for(int slot=0;slot<3;slot++)
            bot(r,lane*3+slot,lane,CvsRaid.Unit.FARM,CvsRaid.position(slot),CvsRaid.position(slot));
        int balance=r.defenderStars;
        r.buildDelay=0;r.step(.05f);
        assertEquals(-1,r.building);
        assertEquals(balance,r.defenderStars);
    }
    @Test public void farmPathReservesSitesInItsOwnLane(){
        CvsRaid r=raid();
        CvsRaid.Bot b=bot(r,0,1,CvsRaid.Unit.FARM,5.2f,8.0f);
        assertFalse(r.clearDefenseSite(1,0));
        assertFalse(r.clearDefenseSite(1,1));
        assertTrue(r.clearDefenseSite(1,2));
        assertTrue(r.clearDefenseSite(2,0));
        b.hp=0;
        assertTrue(r.clearDefenseSite(1,0));
    }
    @Test public void arrivingBotCancelsConstructionAndRefundsOnce(){
        CvsRaid r=raid();
        int balance=r.defenderStars;
        r.buildDelay=0;r.step(.05f);
        int lane=r.building,slot=r.slot;
        assertTrue(lane>=0);
        assertEquals(balance-CvsRaid.guardPrice(r.buildType),r.defenderStars);
        CvsRaid.Bot b=bot(r,0,lane,CvsRaid.Unit.PING,CvsRaid.position(slot),CvsRaid.position(slot));
        r.construction=.01f;r.step(.05f);
        assertEquals(-1,r.building);
        assertEquals(0,r.guards[lane][slot].hp);
        assertTrue(b.hp>0);
        assertEquals(balance,r.defenderStars);
        r.step(.05f);
        assertEquals(balance,r.defenderStars);
    }
    @Test public void unoccupiedConstructionStillCompletes(){
        CvsRaid r=raid();
        int balance=r.defenderStars;
        r.buildDelay=0;r.step(.05f);
        int lane=r.building,slot=r.slot,type=r.buildType;
        assertTrue(lane>=0);
        r.construction=.01f;r.step(.05f);
        assertEquals(-1,r.building);
        assertEquals(CvsRaid.guardHealth(type),r.guards[lane][slot].hp);
        assertEquals(balance-CvsRaid.guardPrice(type),r.defenderStars);
    }
}
