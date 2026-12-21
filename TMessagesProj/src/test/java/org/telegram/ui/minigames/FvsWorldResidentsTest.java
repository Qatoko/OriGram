package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsWorldResidentsTest {
    @Test public void meetChatAndResume(){
        FvsWorldResidents m=new FvsWorldResidents(FvsWorldCamera.Zone.CENTER);
        boolean met=false,resumed=false;
        for(int i=0;i<1200;i++){
            m.step(1f/60);
            if(m.people[0].state==FvsWorldResidents.State.CHAT){
                assertEquals(FvsWorldResidents.State.CHAT,m.people[1].state);met=true;
            }
            if(met&&m.people[0].state==FvsWorldResidents.State.WALK)resumed=true;
        }
        assertTrue(met);assertTrue(resumed);
    }
    @Test public void touchInterruptsBothAndReturnsToWalk(){
        FvsWorldResidents m=new FvsWorldResidents(FvsWorldCamera.Zone.ALMANAC);
        for(int i=0;i<600&&m.people[0].state!=FvsWorldResidents.State.CHAT;i++)m.step(1f/60);
        assertEquals(FvsWorldResidents.State.CHAT,m.people[0].state);
        m.react(0);
        assertEquals(FvsWorldResidents.State.REACT,m.people[0].state);
        assertEquals(FvsWorldResidents.State.REST,m.people[1].state);
        for(int i=0;i<75;i++)m.step(1f/60);
        assertEquals(FvsWorldResidents.State.WALK,m.people[0].state);
    }
    @Test public void boundedAndDeterministic(){
        for(FvsWorldCamera.Zone z:FvsWorldCamera.Zone.values()){
            FvsWorldResidents a=new FvsWorldResidents(z),b=new FvsWorldResidents(z);
            assertTrue(a.people.length<=4);
            for(int i=0;i<3600;i++){a.step(1f/60);b.step(1f/60);}
            for(int i=0;i<a.people.length;i++){
                FvsWorldResidents.Resident r=a.people[i];
                assertTrue(r.x>=r.left&&r.x<=r.right);
                assertEquals(r.x,b.people[i].x,.001f);
                assertEquals(r.state,b.people[i].state);
            }
        }
    }
    @Test public void residentsKeepTheirPersonalSpaceEvenWhenInterrupted(){
        for(FvsWorldCamera.Zone zone:FvsWorldCamera.Zone.values()){
            FvsWorldResidents m=new FvsWorldResidents(zone);
            for(int frame=0;frame<7200;frame++){
                if(m.people.length>0&&frame%137==0)m.react((frame/137)%m.people.length);
                m.step(1f/60);
                for(int i=0;i<m.people.length;i+=2){
                    assertTrue(m.people[i+1].x-m.people[i].x>=FvsWorldResidents.MIN_GAP-.01f);
                }
            }
        }
    }
    @Test public void objectInteractionsOnlyOccurWithinReach(){
        for(FvsWorldCamera.Zone zone:new FvsWorldCamera.Zone[]{FvsWorldCamera.Zone.FREEDOM,FvsWorldCamera.Zone.SAFETY}){
            FvsWorldResidents m=new FvsWorldResidents(zone);
            FvsWorldProps.Placement[] props=FvsWorldProps.forZone(zone);
            final int[] visits={0};
            m.setPropEvent(index->{
                FvsWorldProps.Placement p=props[index];
                boolean found=false;
                for(FvsWorldResidents.Resident r:m.people)if(r.prop==index){
                    assertEquals(FvsWorldResidents.State.INTERACT,r.state);
                    assertTrue(Math.abs(p.x-r.x)<=p.width*.5f+44+.01f);
                    assertTrue(Math.abs(p.y-r.y)<=14);
                    found=true;
                }
                assertTrue(found);visits[0]++;
            });
            for(int frame=0;frame<7200;frame++)m.step(1f/60);
            assertTrue(visits[0]>0);
        }
    }
}
