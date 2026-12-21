package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsWorldActivityTest {
    @Test public void visitsAreLocalExclusiveAndEmitOnce(){
        for(FvsWorldCamera.Zone z:FvsWorldCamera.Zone.values()){
            FvsWorldResidents m=new FvsWorldResidents(z);
            FvsWorldProps.Placement[] props=FvsWorldProps.forZone(z);
            final int[] events={0};
            m.setPropEvent(index->{
                assertTrue(index>=0&&index<props.length);
                int owners=0;
                for(FvsWorldResidents.Resident r:m.people)if(r.prop==index){
                    owners++;assertEquals(FvsWorldResidents.State.INTERACT,r.state);
                    assertTrue(Math.abs(r.x-props[index].x)<=86);
                    assertTrue(Math.abs(r.y-props[index].y)<=64);
                }
                assertEquals(1,owners);events[0]++;
            });
            int activities=0;
            boolean[] interacting=new boolean[m.people.length];
            for(int i=0;i<7200;i++){
                m.step(1f/60);
                for(int j=0;j<m.people.length;j++){
                    FvsWorldResidents.Resident r=m.people[j];
                    boolean now=r.state==FvsWorldResidents.State.INTERACT;
                    if(now&&!interacting[j])activities++;
                    interacting[j]=now;
                    assertTrue(r.x>=r.left&&r.x<=r.right);
                }
            }
            if(z==FvsWorldCamera.Zone.ROOTS)assertEquals(0,events[0]);else assertTrue(z.name(),events[0]>0);assertEquals(activities,events[0]);
        }
    }
    @Test public void playerCanInterruptInspectionBeforeObjectMoves(){
        FvsWorldResidents m=new FvsWorldResidents(FvsWorldCamera.Zone.CENTER);
        final int[] events={0};m.setPropEvent(index->events[0]++);
        boolean interrupted=false;
        for(int i=0;i<6000&&!interrupted;i++){
            m.step(1f/60);
            for(FvsWorldResidents.Resident r:m.people)if(r.state==FvsWorldResidents.State.INSPECT){
                int before=events[0];m.react(r.id);
                assertEquals(-1,r.prop);assertNull(r.activity);
                assertEquals(FvsWorldResidents.State.REACT,r.state);assertEquals(before,events[0]);
                interrupted=true;break;
            }
        }
        assertTrue(interrupted);
    }
}
