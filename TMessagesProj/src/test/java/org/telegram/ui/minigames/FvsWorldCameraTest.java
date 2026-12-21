package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class FvsWorldCameraTest {
    @Test public void horizontalDragAndFling(){
        FvsWorldCamera c=new FvsWorldCamera(FvsWorldCamera.Zone.CENTER);
        c.begin(50,1);c.drag(.7f,0);assertEquals(-.7f,c.x,.001f);
        assertEquals(FvsWorldCamera.Zone.FREEDOM,c.release(0,0));
        c.set(FvsWorldCamera.Zone.FREEDOM);c.begin(-1,0);c.drag(-.15f,0);
        assertEquals(FvsWorldCamera.Zone.CENTER,c.release(-1,0));
    }
    @Test public void lowerZoneAndNoDiagonalShortcut(){
        FvsWorldCamera c=new FvsWorldCamera(FvsWorldCamera.Zone.CENTER);
        c.begin(1,-50);c.drag(0,-2);assertEquals(1,c.y,.001f);assertEquals(FvsWorldCamera.Zone.ROOTS,c.nearest());
        c.set(FvsWorldCamera.Zone.CENTER);
        c.begin(1,50);c.drag(.4f,2);assertEquals(-1,c.y,.001f);assertEquals(0,c.x,.001f);
        c.set(FvsWorldCamera.Zone.CENTER);c.begin(0,-50);c.drag(0,-.7f);
        assertEquals(FvsWorldCamera.Zone.ROOTS,c.release(0,0));
        c.interpolate(1,0,FvsWorldCamera.Zone.ROOTS,.75f);assertEquals(0,c.x,.001f);assertEquals(.5f,c.y,.001f);
        c.interpolate(-1,0,FvsWorldCamera.Zone.ALMANAC,.25f);assertEquals(-.5f,c.x,.001f);assertEquals(0,c.y,.001f);
        c.interpolate(-1,0,FvsWorldCamera.Zone.ALMANAC,.75f);assertEquals(0,c.x,.001f);assertEquals(-.5f,c.y,.001f);
    }
    @Test public void cornerTransitionPassesThroughHomeWithoutDiagonalMotion(){
        FvsWorldCamera c=new FvsWorldCamera(FvsWorldCamera.Zone.SAFETY);
        for(int i=0;i<=100;i++){
            float t=i/100f;
            c.interpolate(1,0,FvsWorldCamera.Zone.ALMANAC,t);
            assertEquals(0,c.x*c.y,.0001f);
            if(i==50){assertEquals(0,c.x,.0001f);assertEquals(0,c.y,.0001f);}
        }
        c.interpolate(1,0,FvsWorldCamera.Zone.ALMANAC,.499f);
        assertTrue(Math.abs(c.x)<.001f);
        c.interpolate(1,0,FvsWorldCamera.Zone.ALMANAC,.501f);
        assertTrue(Math.abs(c.y)<.001f);
    }
    @Test public void libraryReturnStaysOnTheHomeEdgeAndCanBeCancelled(){
        FvsWorldCamera c=new FvsWorldCamera(FvsWorldCamera.Zone.ALMANAC);
        c.dragLibraryExit(.2f);assertEquals(-.8f,c.y,.0001f);
        assertEquals(FvsWorldCamera.Zone.ALMANAC,c.releaseLibraryExit(0));
        c.dragLibraryExit(.7f);assertEquals(FvsWorldCamera.Zone.CENTER,c.releaseLibraryExit(0));
        assertEquals(FvsWorldCamera.Zone.ALMANAC,c.releaseLibraryExit(-2));
        c.dragLibraryExit(.1f);assertEquals(FvsWorldCamera.Zone.CENTER,c.releaseLibraryExit(2));
        c.dragLibraryExit(3);assertEquals(0,c.y,0);assertEquals(0,c.x,0);
        c.dragLibraryExit(-1);assertEquals(-1,c.y,0);
    }
}
