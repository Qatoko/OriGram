package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsDamageMotionTest {
    @Test public void heavyAndLightComponentsHaveDifferentTrajectories(){
        assertTrue(Math.abs(FvsDamageMotion.detachX(FvsUnit.MOTH,0,.5f))>
                Math.abs(FvsDamageMotion.detachX(FvsUnit.ISOLATOR,0,.5f)));
        assertTrue(FvsDamageMotion.detachY(FvsUnit.MOTH,0,.25f,-40)<
                FvsDamageMotion.detachY(FvsUnit.ISOLATOR,0,.25f,-40));
        for(FvsUnit u:FvsUnit.values())for(int part=0;part<2;part++){
            assertEquals(0f,FvsDamageMotion.detachX(u,part,0),.001f);
            assertEquals(0f,FvsDamageMotion.detachY(u,part,0,-40),.001f);
            assertEquals(0f,FvsDamageMotion.detachAngle(u,part,0),.001f);
        }
    }
    @Test public void deathFadesMonotonicallyAndCompletely(){
        for(FvsMotion.Death type:FvsMotion.Death.values()){
            float previous=1;
            for(int i=0;i<=100;i++){
                float value=FvsDamageMotion.bodyOpacity(type,i/100f);
                assertTrue(value>=0&&value<=previous+.0001f);
                previous=value;
            }
            assertEquals(0,previous,.001f);
        }
        assertTrue(FvsDamageMotion.bodyOpacity(FvsMotion.Death.SHATTER,.65f)<
                FvsDamageMotion.bodyOpacity(FvsMotion.Death.SHUTDOWN,.65f));
    }
}
