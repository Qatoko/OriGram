package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsSurfaceMotionTest {
    @Test public void windStartsAtPreviousCellAndEndsAtLogicalCell(){
        assertEquals(-1f,FvsSurfaceMotion.windOffset(1,FvsSurfaceMotion.WIND_DURATION),.001f);
        assertEquals(1f,FvsSurfaceMotion.windOffset(-1,FvsSurfaceMotion.WIND_DURATION),.001f);
        assertEquals(0f,FvsSurfaceMotion.windOffset(1,0),.001f);
        assertEquals(0f,FvsSurfaceMotion.windTilt(1,0),.001f);
    }
    @Test public void fallingCurvesAreBounded(){
        for(int i=0;i<=100;i++){
            float age=i*.01f;
            assertTrue(FvsSurfaceMotion.airFall(age)>=0&&FvsSurfaceMotion.airFall(age)<=1);
            assertTrue(FvsSurfaceMotion.iceSink(age)>=0&&FvsSurfaceMotion.iceSink(age)<=1);
        }
        assertEquals(1f,FvsSurfaceMotion.airFall(1),.001f);
        assertEquals(1f,FvsSurfaceMotion.iceSink(1),.001f);
    }
}
