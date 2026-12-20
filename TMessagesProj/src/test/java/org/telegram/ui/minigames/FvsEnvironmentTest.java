package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsEnvironmentTest {
    @Test public void weakIceIsNotAutomaticDeathAndBreakResetsCell(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.SNOW);
        assertTrue(f.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,1,3.5f));
        assertTrue(f.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,1,4.5f));
        f.environment.cracks[1][3]=3;f.step(.05f);
        assertTrue(f.actors.get(0).alive());
        f.environment.breakCell(f,1,3);f.environment.breakCell(f,1,4);
        assertFalse(f.actors.get(0).alive());assertFalse(f.actors.get(1).alive());
        assertEquals(0,f.environment.cracks[1][3]);
    }
    @Test public void frozenActorNeedsThreeTaps(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.SNOW);
        assertTrue(f.spawn(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,0));
        FvsTrial.Actor a=f.actors.get(0);a.ice=3;float x=a.x;f.step(.05f);
        assertEquals(x,a.x,0);
        for(int i=0;i<3;i++)assertTrue(f.environment.thaw(f,0,x));
        assertEquals(0,a.ice);f.step(.05f);assertTrue(a.x<x);
    }
    @Test public void chaosChangesEnvironmentWithoutClearingActors(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.CHAOS);
        assertTrue(f.spawn(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,2,2));
        FvsTrial.Actor a=f.actors.get(0);
        for(int i=0;i<410;i++)f.step(.05f);
        assertNotEquals(FvsEnvironment.Mode.DAY,f.environment.active);
        assertTrue(f.actors.contains(a));
    }
    @Test public void blizzardSlowsMovement(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.SNOW);
        f.environment.startBlizzard();assertTrue(f.spawn(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,0));
        FvsTrial.Actor a=f.actors.get(0);float x=a.x;f.step(.05f);
        assertEquals(a.stats.speed*.05f*FvsEnvironment.BLIZZARD_RATE,x-a.x,.001f);
    }
    @Test public void windDoesNotBlockActorsOnAdjacentLanes(){
        FvsTrial f=new FvsTrial();
        assertTrue(f.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,0,8.5f));
        assertTrue(f.spawnAt(FvsUnit.TROLL,FvsUnit.Role.DEFENSE,1,9.5f));
        f.environment.applyWind(f,1);
        assertEquals(9.5f,f.actors.get(0).x,.001f);
        assertEquals(9.5f,f.actors.get(1).x,.001f);
        f.environment.applyWind(f,-1);
        assertEquals(8.5f,f.actors.get(0).x,.001f);
        assertEquals(8.5f,f.actors.get(1).x,.001f);
    }
    @Test public void windCanMoveAnOverlappingCrowdTogether(){
        FvsTrial f=new FvsTrial();
        assertTrue(f.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,1,6.5f));
        assertTrue(f.spawnAt(FvsUnit.ISOLATOR,FvsUnit.Role.ATTACK,1,6.5f));
        f.environment.applyWind(f,-1);
        assertEquals(5.5f,f.actors.get(0).x,.001f);
        assertEquals(5.5f,f.actors.get(1).x,.001f);
    }
    @Test public void windPreservesSpacingAndBounds(){
        FvsTrial f=new FvsTrial();assertTrue(f.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,0,3.5f));
        assertTrue(f.spawnAt(FvsUnit.TROLL,FvsUnit.Role.DEFENSE,0,4.5f));
        f.environment.applyWind(f,1);assertEquals(4.5f,f.actors.get(0).x,.001f);assertEquals(5.5f,f.actors.get(1).x,.001f);
        f.environment.applyWind(f,-1);assertEquals(3.5f,f.actors.get(0).x,.001f);
    }
    @Test public void leafPileCanRevealAnActualActor(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.AUTUMN);
        assertTrue(f.environment.reveal(f));assertEquals(1,f.actors.size());
        FvsTrial.Actor a=f.actors.get(0);assertFalse(f.environment.leaves[a.lane][(int)a.x]);
    }
}
