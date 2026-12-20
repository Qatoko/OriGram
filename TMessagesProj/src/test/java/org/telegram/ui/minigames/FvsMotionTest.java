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
    @Test public void shapedCurvesKeepTheSameContactAndRecovery(){
        assertEquals(0f,FvsMotion.action(0),.001f);
        assertEquals(-.35f,FvsMotion.action(.24f),.001f);
        assertEquals(1f,FvsMotion.action(.42f),.001f);
        assertEquals(0f,FvsMotion.action(1),.001f);
        assertEquals(0f,FvsMotion.hit(0),.001f);
        assertEquals(1f,FvsMotion.hit(.18f),.001f);
        assertEquals(0f,FvsMotion.hit(1),.001f);
        for(int i=0;i<=100;i++){
            float a=FvsMotion.action(i/100f),h=FvsMotion.hit(i/100f);
            assertTrue(a>=-.351f&&a<=1.001f);
            assertTrue(h>=0&&h<=1.001f);
        }
    }
    @Test public void gaitRampsAndPhaseSurvivesAStop(){
        FvsMotion m=new FvsMotion();
        m.play(FvsMotion.Clip.MOVE);
        assertEquals(0,m.gaitWeight(),.001f);
        m.step(.07f);assertEquals(.5f,m.gaitWeight(),.001f);
        m.step(.07f);assertEquals(1,m.gaitWeight(),.001f);
        float phase=m.gaitPhase();
        m.play(FvsMotion.Clip.ACTION);
        assertEquals(phase,m.gaitPhase(),.001f);
        m.step(.09f);assertEquals(.5f,m.gaitWeight(),.001f);
        m.step(.09f);assertEquals(0,m.gaitWeight(),.001f);
        float stopped=m.gaitPhase();
        m.step(.1f);assertEquals(stopped,m.gaitPhase(),.001f);
        m.play(FvsMotion.Clip.MOVE);
        assertEquals(stopped,m.gaitPhase(),.001f);
    }
    @Test public void heavyAndLightActorsDoNotShareTheSameRecoil(){
        assertTrue(FvsMotion.recoilTravel(FvsUnit.OBSERVER)>FvsMotion.recoilTravel(FvsUnit.ISOLATOR));
        assertTrue(FvsMotion.actionTravel(FvsUnit.GLUTTON)>FvsMotion.actionTravel(FvsUnit.REPAIR));
        for(FvsUnit unit:FvsUnit.values()){
            assertTrue(FvsMotion.actionTravel(unit)>0);
            assertTrue(FvsMotion.actionTilt(unit)>0);
            assertTrue(FvsMotion.recoilTravel(unit)>0);
            assertTrue(FvsMotion.recoilTilt(unit)>0);
        }
    }
    @Test public void loopAndContactAreBounded(){
        FvsMotion m=new FvsMotion();m.play(FvsMotion.Clip.MOVE);m.step(100);
        assertTrue(m.progress()>=0&&m.progress()<1);
        assertEquals(1f,FvsMotion.action(.42f),.001f);
        assertEquals(0f,FvsMotion.action(1),.001f);
    }
}
