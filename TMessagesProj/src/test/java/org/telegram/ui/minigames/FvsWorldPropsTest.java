package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsWorldPropsTest {
    @Test public void stableAnchorsAndDepth(){
        for(FvsWorldCamera.Zone zone:FvsWorldCamera.Zone.values()){
            float previous=0;
            FvsWorldProps.Placement[] items=FvsWorldProps.forZone(zone);
            if(zone==FvsWorldCamera.Zone.ROOTS){assertEquals(0,items.length);continue;}
            assertTrue(items.length>0);
            for(FvsWorldProps.Placement p:items){
                assertTrue(p.y>=previous);previous=p.y;
                assertTrue(p.x-p.width/2>=0&&p.x+p.width/2<=1000);
                assertTrue(p.y-p.height>=0&&p.y<=500);
            }
            items[0]=null;
            assertNotNull(FvsWorldProps.forZone(zone)[0]);
        }
    }
    @Test public void springSettlesAndRepeatedTapsAreBounded(){
        FvsWorldProps.Spring s=new FvsWorldProps.Spring();
        for(int i=0;i<100;i++)s.kick(17);
        assertEquals(36f,s.velocity,.001f);
        s.step(1f/60);assertTrue(s.position>0);
        for(int i=0;i<180;i++)s.step(1f/60);
        assertFalse(s.active());assertEquals(0,s.position,.001f);
    }
    @Test public void springIndependentOfFrameRate(){
        FvsWorldProps.Spring a=new FvsWorldProps.Spring(),b=new FvsWorldProps.Spring();
        a.kick(12);b.kick(12);
        for(int i=0;i<6;i++)a.step(1f/60);
        for(int i=0;i<12;i++)b.step(1f/120);
        assertEquals(a.position,b.position,.001f);
        assertEquals(a.velocity,b.velocity,.001f);
    }
}
