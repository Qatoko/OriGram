package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;

public class FvsBearPhysicsTest {
    private static FvsTrial.Actor add(FvsTrial f,FvsUnit unit,FvsUnit.Role role,int lane,float x){
        FvsTrial.Actor a=new FvsTrial.Actor(unit,role,lane,x);
        f.actors.add(a);return a;
    }
    @Test public void wheelUsesSpatialOrderAndWeakensAfterKills(){
        FvsTrial f=new FvsTrial();
        FvsTrial.Actor bear=add(f,FvsUnit.GLUTTON,FvsUnit.Role.DEFENSE,0,1.5f);
        FvsTrial.Actor third=add(f,FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,5);
        FvsTrial.Actor first=add(f,FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,3);
        FvsTrial.Actor second=add(f,FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,4);
        first.hp=100;second.hp=100;
        f.bearPhysics.launch(bear);
        for(int i=0;i<30;i++)f.bearPhysics.step(f,.05f);
        assertFalse(first.alive());assertFalse(second.alive());
        assertEquals(165-170*.7f*.7f,third.hp,.001f);
        assertTrue(f.bearPhysics.rollers.isEmpty());
    }
    @Test public void survivingEnemyCausesHarmlessRebound(){
        FvsTrial f=new FvsTrial();
        FvsTrial.Actor bear=add(f,FvsUnit.GLUTTON,FvsUnit.Role.DEFENSE,0,1.5f);
        FvsTrial.Actor enemy=add(f,FvsUnit.ISOLATOR,FvsUnit.Role.ATTACK,0,3);
        FvsTrial.Actor next=add(f,FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,4);
        f.bearPhysics.launch(bear);
        for(int i=0;i<8;i++)f.bearPhysics.step(f,.05f);
        assertEquals(200,enemy.hp,.001f);assertTrue(f.bearPhysics.rollers.get(0).bouncing());
        float before=f.bearPhysics.rollers.get(0).x;
        f.bearPhysics.step(f,.05f);assertTrue(f.bearPhysics.rollers.get(0).x<before);
        for(int i=0;i<15;i++)f.bearPhysics.step(f,.05f);
        assertEquals(200,enemy.hp,.001f);assertEquals(165,next.hp,.001f);
        assertTrue(f.bearPhysics.rollers.isEmpty());
    }
    @Test public void destroyedCarRemainsHazardButNotLivingUnit(){
        FvsTrial f=new FvsTrial();f.defenders=FvsUnit.Faction.SAFETY;
        FvsTrial.Actor bear=add(f,FvsUnit.GLUTTON,FvsUnit.Role.ATTACK,0,8);
        FvsTrial.Actor enemy=add(f,FvsUnit.CENSOR,FvsUnit.Role.DEFENSE,0,7);
        f.hurt(bear,500);assertFalse(bear.alive());assertTrue(f.bearHazards());
        for(int i=0;i<25;i++)f.bearPhysics.step(f,.05f);
        assertTrue(enemy.hp<165);assertTrue(enemy.alive());
        float after=enemy.hp;
        for(int i=0;i<60;i++)f.bearPhysics.step(f,.05f);
        assertEquals(after,enemy.hp,.001f);assertFalse(f.bearHazards());assertEquals(0,f.breaches);
    }
    @Test public void liveVehicleKeepsMovingThroughContact(){
        FvsTrial f=new FvsTrial();f.defenders=FvsUnit.Faction.SAFETY;
        FvsTrial.Actor bear=add(f,FvsUnit.GLUTTON,FvsUnit.Role.ATTACK,0,5);
        FvsTrial.Actor enemy=add(f,FvsUnit.CENSOR,FvsUnit.Role.DEFENSE,0,4.5f);
        f.step(.05f);assertTrue(bear.x<5);assertTrue(enemy.hp<165);
    }
    @Test public void defensiveWreckDamagesEnemiesInAdjacentLanesOnlyOnce(){
        FvsTrial f=new FvsTrial();
        FvsTrial.Actor bear=add(f,FvsUnit.GLUTTON,FvsUnit.Role.DEFENSE,2,5);
        FvsTrial.Actor center=add(f,FvsUnit.CENSOR,FvsUnit.Role.ATTACK,2,5);
        FvsTrial.Actor adjacent=add(f,FvsUnit.CENSOR,FvsUnit.Role.ATTACK,3,5);
        FvsTrial.Actor outside=add(f,FvsUnit.CENSOR,FvsUnit.Role.ATTACK,4,5);
        FvsTrial.Actor ally=add(f,FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,1,5);
        f.hurt(bear,500);
        assertTrue(f.bearHazards());
        for(int n=0;n<20;n++)f.bearPhysics.step(f,.05f);
        assertEquals(165,center.hp,.001f);
        assertEquals(5,f.bearPhysics.rollers.get(0).x,.001f);
        for(int n=0;n<10;n++)f.bearPhysics.step(f,.05f);
        assertFalse(f.bearHazards());
        assertEquals(15,center.hp,.001f);
        assertTrue(adjacent.hp<165&&adjacent.hp>center.hp);
        assertEquals(165,outside.hp,.001f);
        assertEquals(105,ally.hp,.001f);
        float before=adjacent.hp;
        for(int n=0;n<20;n++)f.bearPhysics.step(f,.05f);
        assertEquals(before,adjacent.hp,.001f);
        assertTrue(f.bearPhysics.blasts.isEmpty());
    }
    @Test public void attackingWreckBlastsAtItsNewPosition(){
        FvsTrial f=new FvsTrial();f.defenders=FvsUnit.Faction.SAFETY;
        FvsTrial.Actor bear=add(f,FvsUnit.GLUTTON,FvsUnit.Role.ATTACK,2,8);
        FvsTrial.Actor enemy=add(f,FvsUnit.CENSOR,FvsUnit.Role.DEFENSE,3,4);
        f.hurt(bear,500);
        for(int n=0;n<50;n++)f.bearPhysics.step(f,.05f);
        assertFalse(f.bearHazards());assertEquals(1,f.bearPhysics.blasts.size());
        assertTrue(f.bearPhysics.blasts.get(0).x<6);
        assertTrue(enemy.hp<165);
        assertEquals(0,f.breaches);
    }
    @Test public void settledBattleCannotApplyPendingBlastDamage(){
        FvsTrial f=new FvsTrial();
        FvsTrial.Actor bear=add(f,FvsUnit.GLUTTON,FvsUnit.Role.DEFENSE,2,5);
        FvsTrial.Actor enemy=add(f,FvsUnit.CENSOR,FvsUnit.Role.ATTACK,2,5);
        f.hurt(bear,500);
        for(int n=0;n<40;n++)f.settle(.05f);
        assertFalse(f.bearHazards());assertEquals(165,enemy.hp,.001f);
    }
}
