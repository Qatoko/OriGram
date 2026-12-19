package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBattleVisualEventsTest {
    @Test public void boundedRingExpiresAndReusesSlots(){
        CvsBattleVisualEvents v=new CvsBattleVisualEvents();
        for(int i=0;i<80;i++)v.add(CvsBattleVisualEvents.Type.STICKER_LAND,2,i,i);
        int n=0;
        for(CvsBattleVisualEvents.Event e:v.events)if(e.active())n++;
        assertEquals(24,n);
        v.step(.2f);assertTrue(v.events[0].active());
        v.step(.3f);
        for(CvsBattleVisualEvents.Event e:v.events)assertFalse(e.active());
        v.add(CvsBattleVisualEvents.Type.REACTOR_CHAIN,1,4,5);
        n=0;
        for(CvsBattleVisualEvents.Event e:v.events)if(e.active()){
            n++;assertEquals(1,e.lane);assertEquals(4f,e.from,0);assertEquals(5f,e.to,0);
        }
        assertEquals(1,n);
    }
    @Test public void stickerLandingEventExistsEvenWithoutEnemy(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.STICKER});
        CvsBattleModel.Shot s=b.shots[0];
        s.active=true;s.lane=2;s.slot=0;s.startX=1;s.endX=4;s.x=1;s.duration=.1f;s.damage=32;
        b.step(.05f);b.step(.06f);
        assertFalse(s.active);
        CvsBattleVisualEvents.Event e=b.visuals.events[0];
        assertTrue(e.active());
        assertEquals(CvsBattleVisualEvents.Type.STICKER_LAND,e.type);
        assertEquals(4f,e.from,0);
        assertEquals(2,e.lane);
    }
}
