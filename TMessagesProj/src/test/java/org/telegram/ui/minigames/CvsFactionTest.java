package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsFactionTest {
    private static CvsBattleModel defense(CvsRoute route){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER,CvsBattleModel.Kind.ADMIN});
        b.enableStory(CvsStoryLevel.DAY_3,CvsBattleUpgrades.NONE,route);
        return b;
    }
    private static void ally(CvsBattleModel b,int r,int c,int slot){
        b.defenders[r][c].slot=slot;b.defenders[r][c].hp=100;
    }
    @Test public void writerRewardsIsolationOnlyForFreedom(){
        CvsBattleModel b=defense(CvsRoute.FREEDOM_DEFENSE);
        ally(b,2,2,0);
        ally(b,1,1,1);
        assertEquals(1.2f,b.factionFireRate(2,2,CvsBattleModel.Kind.WRITER),0f);
        ally(b,2,3,1);
        assertEquals(1f,b.factionFireRate(2,2,CvsBattleModel.Kind.WRITER),0f);
        b.defenders[2][3].hp=0;
        assertEquals(1.2f,b.factionFireRate(2,2,CvsBattleModel.Kind.WRITER),0f);
        assertEquals(1f,b.factionFireRate(2,2,CvsBattleModel.Kind.ADMIN),0f);
        assertEquals(1f,defense(CvsRoute.SAFETY_DEFENSE).factionFireRate(2,2,CvsBattleModel.Kind.WRITER),0f);
        assertEquals(1f,defense(null).factionFireRate(2,2,CvsBattleModel.Kind.WRITER),0f);
    }
    @Test public void adminsProtectWithoutStacking(){
        CvsBattleModel b=defense(CvsRoute.SAFETY_DEFENSE);
        ally(b,2,2,0);ally(b,1,1,1);
        assertEquals(20,b.factionIncomingDamage(2,2,20));
        ally(b,2,1,1);ally(b,2,3,1);
        assertEquals(16,b.factionIncomingDamage(2,2,20));
        b.defenders[2][1].asleep=true;b.defenders[2][3].hp=0;
        assertEquals(20,b.factionIncomingDamage(2,2,20));
        CvsBattleModel other=defense(CvsRoute.FREEDOM_DEFENSE);
        ally(other,2,1,1);
        assertEquals(20,other.factionIncomingDamage(2,2,20));
    }
    private static CvsRaid attack(CvsRoute route){
        CvsRaid r=new CvsRaid(1,CvsCampaignProgress.empty(CvsCampaign.BOTS),route);
        for(CvsRaid.Bot b:r.bots)b.hp=0;
        return r;
    }
    private static CvsRaid.Bot bot(CvsRaid r,int i,CvsRaid.Unit unit,int lane,float x){
        CvsRaid.Bot b=r.bots[i];b.unit=unit;b.hp=unit.hp;b.lane=lane;b.x=x;return b;
    }
    @Test public void pingIgnoresFarmsButNotNearbyMobileAllies(){
        CvsRaid r=attack(CvsRoute.FREEDOM_ATTACK);
        CvsRaid.Bot ping=bot(r,0,CvsRaid.Unit.PING,2,4);
        bot(r,1,CvsRaid.Unit.FARM,2,4);
        bot(r,2,CvsRaid.Unit.RAM,3,4);
        assertEquals(1.2f,r.factionSpeed(ping),0f);
        CvsRaid.Bot ram=bot(r,3,CvsRaid.Unit.RAM,2,5);
        assertEquals(1f,r.factionSpeed(ping),0f);
        ram.x=5.26f;
        assertEquals(1.2f,r.factionSpeed(ping),0f);
    }
    @Test public void ramCoverIsLocalAndDoesNotStack(){
        CvsRaid r=attack(CvsRoute.SAFETY_ATTACK);
        CvsRaid.Bot ping=bot(r,0,CvsRaid.Unit.PING,2,4);
        CvsRaid.Bot ram=bot(r,1,CvsRaid.Unit.RAM,2,5);
        CvsRaid.Bot second=bot(r,2,CvsRaid.Unit.RAM,2,3);
        CvsRaid.Bot farm=bot(r,3,CvsRaid.Unit.FARM,2,4);
        assertEquals(15,r.factionIncomingDamage(ping,20));
        assertEquals(20,r.factionIncomingDamage(ram,20));
        assertEquals(20,r.factionIncomingDamage(farm,20));
        ram.hp=0;second.lane=1;
        assertEquals(20,r.factionIncomingDamage(ping,20));
        CvsRaid neutral=attack(null);
        CvsRaid.Bot n=bot(neutral,0,CvsRaid.Unit.PING,2,4);
        bot(neutral,1,CvsRaid.Unit.RAM,2,5);
        assertEquals(20,neutral.factionIncomingDamage(n,20));
    }
}
