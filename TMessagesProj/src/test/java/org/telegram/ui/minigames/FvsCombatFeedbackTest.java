package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsCombatFeedbackTest {
    @Test public void actualDamageAndDeathEmitOnce(){
        FvsTrial f=new FvsTrial();
        assertTrue(f.spawn(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,0,2));
        FvsTrial.Actor a=f.actors.get(0);
        java.util.ArrayList<FvsTrial.Event> events=new java.util.ArrayList<>();
        float[] total={0};
        f.setFeedback((event,source,target,amount)->{events.add(event);if(event==FvsTrial.Event.HIT)total[0]+=amount;});
        f.hurt(a,45);f.hurt(a,1000);f.hurt(a,1000);
        assertEquals(105f,total[0],.001f);
        assertEquals(2,java.util.Collections.frequency(events,FvsTrial.Event.HIT));
        assertEquals(1,java.util.Collections.frequency(events,FvsTrial.Event.BREAK));
        assertEquals(1,java.util.Collections.frequency(events,FvsTrial.Event.DEATH));
    }
    @Test public void strikeCoincidesWithDamage(){
        FvsTrial f=new FvsTrial();
        assertTrue(f.spawnAt(FvsUnit.SPAMMER,FvsUnit.Role.DEFENSE,0,2.5f));
        assertTrue(f.spawnAt(FvsUnit.CENSOR,FvsUnit.Role.ATTACK,0,4.5f));
        java.util.ArrayList<FvsTrial.Event> events=new java.util.ArrayList<>();
        f.setFeedback((event,source,target,amount)->events.add(event));
        f.step(.05f);assertFalse(events.contains(FvsTrial.Event.STRIKE));
        for(int i=0;i<10;i++)f.step(.05f);
        assertTrue(events.contains(FvsTrial.Event.STRIKE));assertTrue(events.contains(FvsTrial.Event.HIT));
        assertTrue(events.indexOf(FvsTrial.Event.STRIKE)<events.indexOf(FvsTrial.Event.HIT));
    }
}
