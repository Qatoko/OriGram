package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

/** Conservative bounds: labels, touch areas, props and moving residents. */
public class FvsAccountHomeLayoutTest {
    private static boolean overlaps(float[] a,float[] b){
        return a[0]-a[2]/2<b[0]+b[2]/2&&b[0]-b[2]/2<a[0]+a[2]/2
                &&a[1]-a[3]<b[1]&&b[1]-b[3]<a[1];
    }
    private static void bounds(float[] a){
        assertTrue(a[0]-a[2]/2>=0);
        assertTrue(a[0]+a[2]/2<=1000);
        assertTrue(a[1]-a[3]>=0);
        assertTrue(a[1]<=500);
    }
    @Test public void centralLandmarksAndPropsDoNotIntersect(){
        float[][] a=FvsAccountHomeLayout.ANCHORS;
        FvsWorldProps.Placement[] props=FvsWorldProps.forZone(FvsWorldCamera.Zone.CENTER);
        for(int i=0;i<a.length;i++){
            bounds(a[i]);
            for(int j=i+1;j<a.length;j++)assertFalse(overlaps(a[i],a[j]));
            for(FvsWorldProps.Placement p:props)assertFalse(overlaps(a[i],new float[]{p.x,p.y,p.width,p.height}));
        }
        for(int i=0;i<props.length;i++){
            FvsWorldProps.Placement p=props[i];
            float[] r={p.x,p.y,p.width,p.height};bounds(r);
            for(int j=i+1;j<props.length;j++){
                FvsWorldProps.Placement q=props[j];assertFalse(overlaps(r,new float[]{q.x,q.y,q.width,q.height}));
            }
        }
    }
    @Test public void residentsStayClearOfLandmarksAtLandscapeAspects(){
        FvsWorldResidents residents=new FvsWorldResidents(FvsWorldCamera.Zone.CENTER);
        for(float aspect:new float[]{16f/9,2,20f/9,22f/9}){
            for(FvsWorldResidents.Resident p:residents.people){
                float[] walk={(p.left+p.right)/2,p.y,p.right-p.left+116/aspect,72.5f};
                for(float[] a:FvsAccountHomeLayout.ANCHORS)assertFalse(overlaps(a,walk));
                for(FvsWorldProps.Placement prop:FvsWorldProps.forZone(FvsWorldCamera.Zone.CENTER))
                    assertFalse(overlaps(walk,new float[]{prop.x,prop.y,prop.width,prop.height}));
            }
        }
    }
    @Test public void entranceHitAreaContainsDoor(){
        float[] a=FvsAccountHomeLayout.ANCHORS[0];
        assertTrue(a[0]-a[2]/2<=FvsAccountHomeLayout.DOOR_LEFT);
        assertTrue(a[0]+a[2]/2>=FvsAccountHomeLayout.DOOR_RIGHT);
        assertTrue(a[1]-a[3]<=FvsAccountHomeLayout.DOOR_TOP);
        assertEquals(FvsAccountHomeLayout.HOUSE_FOOT,a[1],0);
    }
}
