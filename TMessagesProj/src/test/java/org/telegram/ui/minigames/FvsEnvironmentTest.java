package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsEnvironmentTest {
    @Test public void snowHoleAffectsBothRoles(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.SNOW);
        for(int i=0;i<FvsTrial.LANES;i++)java.util.Arrays.fill(f.environment.holes[i],false);
        f.environment.holes[1][3]=true;
        assertTrue(f.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,1,3.5f));
        assertTrue(f.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,1,4.5f));
        f.environment.holes[1][4]=true;f.step(.05f);
        assertFalse(f.actors.get(0).alive());assertFalse(f.actors.get(1).alive());
    }
    @Test public void blizzardSlowsMovement(){
        FvsTrial f=new FvsTrial();f.environment.configure(FvsEnvironment.Mode.SNOW);
        f.environment.startBlizzard();assertTrue(f.spawn(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,0));
        FvsTrial.Actor a=f.actors.get(0);float x=a.x;f.step(.05f);
        assertEquals(a.stats.speed*.05f*FvsEnvironment.BLIZZARD_RATE,x-a.x,.001f);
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
