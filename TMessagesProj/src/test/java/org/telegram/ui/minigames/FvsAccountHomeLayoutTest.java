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
        assertTrue(a[0]-a[2]/2<=FvsAccountHomeLayout.LIBRARY_LEFT);
        assertTrue(a[0]+a[2]/2>=FvsAccountHomeLayout.LIBRARY_RIGHT);
        assertTrue(a[1]-a[3]<=FvsAccountHomeLayout.LIBRARY_TOP);
        assertEquals(FvsAccountHomeLayout.LIBRARY_BOTTOM,a[1],0);
    }
    @Test public void onlyDoorInDirectionOfTravelOpensAndReverses(){
        assertEquals(0,FvsAccountHomeLayout.opening(0,false),0);
        assertEquals(0,FvsAccountHomeLayout.opening(0,true),0);
        float previous=0;
        for(int i=1;i<=100;i++){
            float x=i/100f;
            float open=FvsAccountHomeLayout.opening(x,true);
            assertTrue(open>=previous&&open<=1);
            assertEquals(0,FvsAccountHomeLayout.opening(x,false),0);
            assertEquals(open,FvsAccountHomeLayout.opening(-x,false),0);
            assertEquals(0,FvsAccountHomeLayout.opening(-x,true),0);
            previous=open;
        }
        assertEquals(1,previous,0);
        assertTrue(FvsAccountHomeLayout.opening(.2f,true)<FvsAccountHomeLayout.opening(.4f,true));
        assertEquals(0,FvsAccountHomeLayout.opening(0,true),0);
    }
    @Test public void sideDoorHitAreasContainTheFrames(){
        float[] left=FvsAccountHomeLayout.ANCHORS[1],right=FvsAccountHomeLayout.ANCHORS[2];
        assertTrue(left[0]-left[2]/2<=FvsAccountHomeLayout.SIDE_OUTER-7);
        assertTrue(left[0]+left[2]/2>=FvsAccountHomeLayout.SIDE_INNER+7);
        assertTrue(left[1]-left[3]<=FvsAccountHomeLayout.SIDE_TOP_OUTER-8);
        assertTrue(left[1]>=FvsAccountHomeLayout.SIDE_BOTTOM_OUTER+7);
        assertEquals(1000-left[0],right[0],0);
    }
    @Test public void outsideDoorsMirrorAndFollowTheCamera(){
        assertEquals(930,FvsAccountHomeLayout.campX(true,FvsAccountHomeLayout.CAMP_DOOR_X),0);
        assertEquals(70,FvsAccountHomeLayout.campX(false,FvsAccountHomeLayout.CAMP_DOOR_X),0);
        assertEquals(0,FvsAccountHomeLayout.outsideOpening(-1,true),0);
        assertEquals(0,FvsAccountHomeLayout.outsideOpening(1,false),0);
        assertEquals(1,FvsAccountHomeLayout.outsideOpening(0,true),0);
        assertEquals(1,FvsAccountHomeLayout.outsideOpening(0,false),0);
        float previous=0;
        for(int i=0;i<=100;i++){
            float x=-1+i/100f;
            float open=FvsAccountHomeLayout.outsideOpening(x,true);
            assertTrue(open>=previous&&open<=1);
            assertEquals(open,FvsAccountHomeLayout.outsideOpening(-x,false),.0001f);
            previous=open;
        }
    }
    @Test public void exteriorDoorsAreClearOfPropsAndPatrols(){
        for(FvsWorldCamera.Zone zone:new FvsWorldCamera.Zone[]{FvsWorldCamera.Zone.FREEDOM,FvsWorldCamera.Zone.SAFETY}){
            boolean freedom=zone==FvsWorldCamera.Zone.FREEDOM;
            float[] door={FvsAccountHomeLayout.campX(freedom,FvsAccountHomeLayout.CAMP_DOOR_X),
                FvsAccountHomeLayout.CAMP_DOOR_BOTTOM,FvsAccountHomeLayout.CAMP_DOOR_W,FvsAccountHomeLayout.CAMP_DOOR_H};
            bounds(door);
            for(FvsWorldProps.Placement prop:FvsWorldProps.forZone(zone)){
                assertFalse(overlaps(door,new float[]{prop.x,prop.y,prop.width,prop.height}));
                assertNotEquals(FvsWorldProps.Kind.SIGN,prop.kind);
            }
            for(FvsWorldResidents.Resident p:new FvsWorldResidents(zone).people){
                for(float aspect:new float[]{16f/9,2,20f/9,22f/9}){
                    assertFalse(overlaps(door,new float[]{(p.left+p.right)/2,p.y,p.right-p.left+116/aspect,72.5f}));
                }
            }
        }
    }
    @Test public void campBuildingsAndInteractiveStationsHaveSeparateGroundedBounds(){
        for(FvsWorldCamera.Zone zone:new FvsWorldCamera.Zone[]{FvsWorldCamera.Zone.FREEDOM,FvsWorldCamera.Zone.SAFETY}){
            boolean freedom=zone==FvsWorldCamera.Zone.FREEDOM;
            float[][] areas={
                {FvsAccountHomeLayout.campX(freedom,FvsAccountHomeLayout.RESIDENCE_X),FvsAccountHomeLayout.residenceY(freedom),FvsAccountHomeLayout.RESIDENCE_W,FvsAccountHomeLayout.RESIDENCE_H},
                {FvsAccountHomeLayout.campX(freedom,FvsAccountHomeLayout.SHOP_X),FvsAccountHomeLayout.shopY(freedom),FvsAccountHomeLayout.SHOP_W,FvsAccountHomeLayout.SHOP_H},
                {FvsAccountHomeLayout.campX(freedom,FvsAccountHomeLayout.CAMP_DOOR_X),FvsAccountHomeLayout.CAMP_DOOR_BOTTOM,FvsAccountHomeLayout.CAMP_DOOR_W,FvsAccountHomeLayout.CAMP_DOOR_H},
                {383,FvsAccountHomeLayout.ROUTE_Y,FvsAccountHomeLayout.ROUTE_W,FvsAccountHomeLayout.ROUTE_H},
                {617,FvsAccountHomeLayout.ROUTE_Y,FvsAccountHomeLayout.ROUTE_W,FvsAccountHomeLayout.ROUTE_H},
                {500,190,180,60}
            };
            assertTrue(FvsAccountHomeLayout.residenceY(freedom)>=276);
            assertTrue(FvsAccountHomeLayout.shopY(freedom)>=FvsAccountHomeLayout.STREET_TOP);
            assertTrue(FvsAccountHomeLayout.shopY(freedom)-FvsAccountHomeLayout.SHOP_H>FvsAccountHomeLayout.residenceY(freedom));
            for(int i=0;i<areas.length;i++){
                bounds(areas[i]);
                for(int j=i+1;j<areas.length;j++)assertFalse(overlaps(areas[i],areas[j]));
                for(FvsWorldProps.Placement prop:FvsWorldProps.forZone(zone))
                    assertFalse(overlaps(areas[i],new float[]{prop.x,prop.y,prop.width,prop.height}));
                for(FvsWorldResidents.Resident p:new FvsWorldResidents(zone).people)
                    for(float aspect:new float[]{16f/9,2,20f/9,22f/9})
                        assertFalse(overlaps(areas[i],new float[]{(p.left+p.right)/2,p.y,p.right-p.left+116/aspect,72.5f}));
            }
        }
    }
    @Test public void patrolPairsUseDifferentDepthsAndSeparateCorridors(){
        for(FvsWorldCamera.Zone zone:new FvsWorldCamera.Zone[]{FvsWorldCamera.Zone.CENTER,FvsWorldCamera.Zone.FREEDOM,FvsWorldCamera.Zone.SAFETY}){
            FvsWorldResidents.Resident[] r=new FvsWorldResidents(zone).people;
            assertEquals(4,r.length);
            assertEquals(r[0].y,r[1].y,0);assertEquals(r[2].y,r[3].y,0);
            assertTrue(Math.abs(r[0].y-r[2].y)>=20);
            for(float aspect:new float[]{16f/9,2,20f/9,22f/9}){
                float[] a={(r[0].left+r[0].right)/2,r[0].y,r[0].right-r[0].left+116/aspect,72.5f};
                float[] b={(r[2].left+r[2].right)/2,r[2].y,r[2].right-r[2].left+116/aspect,72.5f};
                assertFalse(overlaps(a,b));
            }
        }
    }
}
