package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsTrialTest {
    @Test public void laneIndexDoesNotMixTargetsOrBlockMovementAcrossLanes(){
        FvsTrial m=new FvsTrial();
        assertTrue(m.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,0,8.5f));
        assertTrue(m.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,1,10.75f));
        FvsTrial.Actor attacker=m.actors.get(1);
        float before=attacker.x;
        m.step(.05f);
        assertTrue(attacker.x<before);
        assertNull(attacker.target);
        assertTrue(m.spawnAt(FvsUnit.TROLL,FvsUnit.Role.DEFENSE,1,9.5f));
        m.step(.05f);
        assertSame(m.actors.get(2),attacker.target);
    }
    @Test public void externalDamageStillUsesCurrentLaneAndLiveShield(){
        FvsTrial m=new FvsTrial();
        m.defenders=FvsUnit.Faction.SAFETY;
        assertTrue(m.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.DEFENSE,2,4.5f));
        assertTrue(m.spawnAt(FvsUnit.ISOLATOR,FvsUnit.Role.DEFENSE,2,5.5f));
        FvsTrial.Actor target=m.actors.get(0);
        m.step(.05f);
        float before=target.hp;
        m.hurt(target,20);assertEquals(before-13,target.hp,.001f);
        assertTrue(m.removeAt(2,5.5f,FvsUnit.Role.DEFENSE));
        before=target.hp;m.hurt(target,20);assertEquals(before-20,target.hp,.001f);
    }
    @Test public void farmPreviewDoesNotMoveExistingFarms(){
        FvsTrial m=new FvsTrial();m.defenders=FvsUnit.Faction.SAFETY;
        assertTrue(m.spawnFarm(FvsUnit.CONDUCTOR,0));
        FvsTrial.Actor first=m.actors.get(0);
        float before=first.farmTarget;
        for(int i=0;i<20;i++)assertTrue(m.canSpawnFarm(FvsUnit.CONDUCTOR,0));
        assertEquals(before,first.farmTarget,0);assertEquals(1,m.actors.size());
        assertTrue(m.spawnFarm(FvsUnit.CONDUCTOR,0));
        assertEquals(before-1.05f,first.farmTarget,.001f);
    }
    @Test public void defenderCanBePlacedDirectlyUnderACrowd(){
        FvsTrial f=new FvsTrial();
        assertTrue(f.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,2,4.1f));
        assertTrue(f.spawnAt(FvsUnit.ISOLATOR,FvsUnit.Role.ATTACK,2,4.1f));
        assertTrue(f.spawn(FvsUnit.TROLL,FvsUnit.Role.DEFENSE,2,4));
        assertFalse(f.spawn(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,2,4));
        FvsTrial.Actor defender=f.actors.get(2);
        f.step(.05f);
        assertSame(defender,f.actors.get(0).target);
        assertSame(defender,f.actors.get(1).target);
        assertNotNull(defender.target);
    }
    @Test public void attackersCanLaunchTogetherAndOvertake(){
        FvsTrial f=new FvsTrial();
        assertTrue(f.spawn(FvsUnit.ISOLATOR,FvsUnit.Role.ATTACK,0,0));
        assertTrue(f.spawn(FvsUnit.OBSERVER,FvsUnit.Role.ATTACK,0,0));
        assertTrue(f.spawn(FvsUnit.ISOLATOR,FvsUnit.Role.ATTACK,0,0));
        for(int i=0;i<20;i++)f.step(.05f);
        assertTrue(f.actors.get(1).x<f.actors.get(0).x);
        assertEquals(f.actors.get(0).x,f.actors.get(2).x,.001f);
    }
    @Test public void twoArmiesCanSwitchRoles(){
        FvsTrial m=new FvsTrial();
        assertTrue(m.spawn(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,2,5));
        assertFalse(m.spawn(FvsUnit.CENSOR,FvsUnit.Role.DEFENSE,2,4));
        assertTrue(m.spawn(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,2,0));
        m.flip();assertTrue(m.actors.isEmpty());
        assertTrue(m.spawn(FvsUnit.CENSOR,FvsUnit.Role.DEFENSE,2,5));
        assertTrue(m.spawn(FvsUnit.SPAMMER,FvsUnit.Role.ATTACK,2,0));
    }
    @Test public void damageChangesActualMovementAndAction(){
        FvsTrial m=new FvsTrial();m.spawn(FvsUnit.REGULATOR,FvsUnit.Role.ATTACK,1,0);
        FvsTrial.Actor a=m.actors.get(0);m.hurt(a,50);assertTrue(a.damage.lost(0));
        for(int i=0;i<9;i++)m.step(.05f);float old=a.x;m.step(.05f);assertEquals(a.stats.speed*.48f*.05f,old-a.x,.001f);
        m.hurt(a,40);assertTrue(a.damage.lost(1));assertEquals(.42f,a.damage.action(),0);
    }
    @Test public void contactDealsDamageAfterWindup(){
        FvsTrial m=new FvsTrial();m.spawn(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,2,8);
        m.spawn(FvsUnit.ISOLATOR,FvsUnit.Role.ATTACK,2,0);
        FvsTrial.Actor b=m.actors.get(1);m.step(.05f);assertEquals(b.stats.hp,b.hp,0);
        for(int i=0;i<15;i++)m.step(.05f);assertTrue(b.hp<b.stats.hp);
    }
    @Test public void allSixteenNewIdentitiesArePlayableInBothRoles(){
        for(FvsUnit.Faction faction:FvsUnit.Faction.values()){
            FvsTrial m=new FvsTrial();m.defenders=faction;
            FvsUnit[] defenders=FvsTrial.roster(faction),attackers=FvsTrial.roster(m.attackers());
            assertEquals(8,defenders.length);assertEquals(8,attackers.length);
            for(int i=0;i<8;i++){
                assertTrue(m.spawn(defenders[i],FvsUnit.Role.DEFENSE,i%5,i/5+2));
                FvsTrial attackTrial=new FvsTrial();attackTrial.defenders=faction;
                assertTrue(attackTrial.spawn(attackers[i],FvsUnit.Role.ATTACK,i%5,0));
                assertTrue(FvsTrial.stats(attackers[i],FvsUnit.Role.ATTACK).speed>0);
            }
            for(int i=0;i<80;i++)m.step(.05f);
        }
    }
}
