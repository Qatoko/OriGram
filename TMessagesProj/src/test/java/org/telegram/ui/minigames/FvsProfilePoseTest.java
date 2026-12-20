package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsProfilePoseTest {
    @Test public void feetAlternateContactAndLift(){
        assertEquals(0,FvsProfilePose.footLift(.25f,false,8),.001f);
        assertEquals(8,FvsProfilePose.footLift(.25f,true,8),.001f);
        assertEquals(10,FvsProfilePose.footX(0,false,10),.001f);
        assertEquals(-10,FvsProfilePose.footX(.5f,false,10),.001f);
        assertEquals(FvsProfilePose.footX(0,false,10),FvsProfilePose.footX(1,false,10),.001f);
    }
    @Test public void kneePreservesSegmentLengthsForReachableFoot(){
        float x=FvsProfilePose.kneeX(0,-24,5,-2,14,14);
        float y=FvsProfilePose.kneeY(0,-24,5,-2,14,14);
        assertEquals(14,Math.hypot(x,y+24),.001);
        assertEquals(14,Math.hypot(x-5,y+2),.001);
    }
}
