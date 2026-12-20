package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsMotionTest {
    @Test public void actionAndHitReturnToIdle(){
        FvsMotion m=new FvsMotion();
        m.play(FvsMotion.Clip.ACTION);m.step(.4f);assertEquals(FvsMotion.Clip.ACTION,m.clip());
        m.step(1);assertEquals(FvsMotion.Clip.IDLE,m.clip());
        m.play(FvsMotion.Clip.HIT);m.step(1);assertEquals(FvsMotion.Clip.IDLE,m.clip());
    }
    @Test public void deathHoldsUntilExplicitReplay(){
        FvsMotion m=new FvsMotion();m.play(FvsMotion.Clip.DEATH);m.step(5);
        assertEquals(1f,m.progress(),0);m.step(10);assertEquals(FvsMotion.Clip.DEATH,m.clip());
        m.play(FvsMotion.Clip.DEATH);assertEquals(0f,m.progress(),0);
    }
    @Test public void loopAndContactAreBounded(){
        FvsMotion m=new FvsMotion();m.play(FvsMotion.Clip.MOVE);m.step(100);
        assertTrue(m.progress()>=0&&m.progress()<1);
        assertEquals(1f,FvsMotion.action(.42f),.001f);
        assertEquals(0f,FvsMotion.action(1),.001f);
    }
}
