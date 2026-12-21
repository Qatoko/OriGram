package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsPortalGeometryTest {
    @Test public void allRoutesUseMatchingTerritoryAndDoor(){
        for(CvsRoute route:CvsRoute.values()){
            assertEquals(route.mentor==CvsCampaign.CHATS?FvsWorldCamera.Zone.FREEDOM:FvsWorldCamera.Zone.SAFETY,FvsPortalGeometry.routeZone(route));
            assertEquals(route.mode==CvsCampaign.CHATS?.383f:.617f,FvsPortalGeometry.routeX(route),.001f);
        }
    }
    @Test public void zoomMovesAnchorToCenterAndResetsExactly(){
        for(float x:new float[]{0,.383f,.617f,1}){
            assertEquals(0,FvsPortalGeometry.translation(1000,x,0),0);
            assertEquals(500,x*1000+FvsPortalGeometry.translation(1000,x,1),.001f);
        }
        assertEquals(1,FvsPortalGeometry.scale(2.15f,0),0);
        assertEquals(2.15f,FvsPortalGeometry.scale(2.15f,1),.001f);
        assertEquals(0,FvsPortalGeometry.cover(.2f),0);
        assertEquals(1,FvsPortalGeometry.cover(1),0);
        float previous=0;
        for(int i=0;i<=100;i++){
            float current=FvsPortalGeometry.cover(i/100f);
            assertTrue(current>=previous);previous=current;
        }
    }
}
