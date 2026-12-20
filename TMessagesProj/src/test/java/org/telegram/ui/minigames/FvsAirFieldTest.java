package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsAirFieldTest {
    @Test public void flyingActorsDoNotLoadTheBridgeOrFallWhenItBreaks(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.AIR);
        assertTrue(f.spawnAt(FvsUnit.OBSERVER,FvsUnit.Role.ATTACK,0,8.4f));
        FvsTrial.Actor flying=f.actors.get(0);flying.x=7.8f;
        f.environment.air.health[0][1]=100;
        f.environment.air.step(f,.05f);
        assertEquals(100f,f.environment.air.health[0][1],0);
        f.environment.air.damage(f,0,1,100);
        assertTrue(flying.alive());
    }
    @Test public void bridgeLoadStaysLocalToItsLane(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.AIR);
        assertTrue(f.spawnAt(FvsUnit.ISOLATOR,FvsUnit.Role.ATTACK,0,8.4f));
        FvsTrial.Actor heavy=f.actors.get(0);heavy.x=7.8f;
        f.environment.air.health[0][1]=100;
        f.environment.air.health[1][1]=100;
        f.environment.air.step(f,.05f);
        assertEquals(95.75f,f.environment.air.health[0][1],.001f);
        assertEquals(100f,f.environment.air.health[1][1],0);
        f.removeAt(0,heavy.x,FvsUnit.Role.ATTACK);
        f.environment.air.step(f,.05f);
        assertEquals(95.75f,f.environment.air.health[0][1],.001f);
    }
    @Test public void defenderCannotBePlacedInGap(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.AIR);
        assertFalse(f.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,0,3.5f));
        assertTrue(f.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,0,5.5f));
        FvsTrial.Actor a=f.actors.get(0);float x=a.x;f.step(.05f);assertTrue(a.x>x);
    }
    @Test public void groundAttackerBuildsSharedLadder(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.AIR);
        assertTrue(f.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,8.4f));
        for(int i=0;i<40;i++)f.step(.05f);
        assertTrue(f.environment.air.ready(0,1));assertTrue(f.actors.get(0).x<8.4f);
    }
    @Test public void flyingAttackerDoesNotNeedLadder(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.AIR);
        assertTrue(f.spawnAt(FvsUnit.OBSERVER,FvsUnit.Role.ATTACK,0,8.4f));
        for(int i=0;i<10;i++)f.step(.05f);
        assertTrue(f.actors.get(0).x<8.4f);assertEquals(0,f.environment.air.progress[0][1],0);
    }
    @Test public void damagedLadderDropsGroundUnit(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.AIR);
        FvsAirField a=f.environment.air;
        assertTrue(f.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,8.4f));
        f.actors.get(0).x=7.8f;a.health[0][1]=100;
        a.damage(f,0,1,100);assertFalse(f.actors.get(0).alive());assertFalse(a.ready(0,1));
    }
}
