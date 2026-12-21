package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class FvsAmbientMotionTest {
    @Test public void boundedClockAndInvalidInputs(){
        FvsAmbientMotion m=new FvsAmbientMotion();
        m.step(Float.NaN);m.step(-5);m.step(Float.POSITIVE_INFINITY);
        assertEquals(0,m.time(),0);
        m.step(99);assertEquals(.1f,m.time(),.0001f);
        for(int i=0;i<2000;i++)m.step(.1f);
        assertTrue(m.time()>=0&&m.time()<120);
    }
    @Test public void phasesAndWindJoinAtWrap(){
        for(float period:new float[]{1.5f,2,10}){
            assertEquals(FvsAmbientMotion.phase(0,period,.3f),
                    FvsAmbientMotion.phase(120,period,.3f),.0001f);
        }
        assertEquals(FvsAmbientMotion.sway(0,1.3f),FvsAmbientMotion.sway(120,1.3f),.0001f);
        assertEquals(0,FvsAmbientMotion.fade(0),0);
        assertEquals(1,FvsAmbientMotion.fade(.5f),0);
        assertEquals(0,FvsAmbientMotion.fade(1),0);
    }
}
