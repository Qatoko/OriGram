package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsSoundEventsTest {
    @Test public void burstCoalescesAndDrainsExactlyOnce() {
        CvsSoundEvents e=new CvsSoundEvents();
        for(int i=0;i<100;i++)e.emit(CvsSoundCue.IMPACT);
        e.emit(CvsSoundCue.ARMOR_BREAK);
        long mask=e.drain();
        assertEquals(2,Long.bitCount(mask));
        assertEquals(CvsSoundCue.ARMOR_BREAK,CvsSoundEvents.highest(mask));
        assertEquals(0L,e.drain());
    }
    @Test public void positionalBurstsAverageAndNewBatchesReset(){
        CvsSoundEvents e=new CvsSoundEvents();
        e.emit(CvsSoundCue.IMPACT,-.8f);e.emit(CvsSoundCue.IMPACT,.8f);
        assertEquals(CvsSoundEvents.bit(CvsSoundCue.IMPACT),e.drain());
        assertEquals(0,e.pan(CvsSoundCue.IMPACT),.001f);
        e.emit(CvsSoundCue.IMPACT,-.6f);e.drain();
        assertEquals(-.6f,e.pan(CvsSoundCue.IMPACT),.001f);
        assertTrue(CvsSoundEvents.left(-.8f)>CvsSoundEvents.right(-.8f));
        assertTrue(CvsSoundEvents.right(.8f)>CvsSoundEvents.left(.8f));
        assertEquals(1,CvsSoundEvents.left(0),.001f);
        assertEquals(1,CvsSoundEvents.right(0),.001f);
        assertEquals(-1f,CvsSoundEvents.fieldPan(0),.001f);
        assertEquals(0f,CvsSoundEvents.fieldPan(FvsTrial.COLS/2f),.001f);
        assertEquals(1f,CvsSoundEvents.fieldPan(FvsTrial.COLS),.001f);
    }
    @Test public void materialStrengthUsesActualDamageAndResetsBetweenBatches(){
        CvsSoundEvents e=new CvsSoundEvents();
        e.impact(CvsSoundCue.FIGHTER_HIT,-.8f,8);
        e.impact(CvsSoundCue.FIGHTER_HIT,.8f,100);
        assertEquals(CvsSoundEvents.bit(CvsSoundCue.FIGHTER_HIT),e.drain());
        assertEquals(1f,e.strength(CvsSoundCue.FIGHTER_HIT),.001f);
        assertEquals(0f,e.pan(CvsSoundCue.FIGHTER_HIT),.001f);
        e.impact(CvsSoundCue.FIGHTER_HIT,0,8);
        e.drain();
        assertEquals(0,CvsImpactAudio.tier(e.strength(CvsSoundCue.FIGHTER_HIT)));
        assertEquals(1,CvsImpactAudio.tier(CvsImpactAudio.strength(24)));
        assertEquals(2,CvsImpactAudio.tier(CvsImpactAudio.strength(100)));
        assertTrue(CvsImpactAudio.rate(0)>CvsImpactAudio.rate(1));
        assertTrue(CvsImpactAudio.gain(0)<CvsImpactAudio.gain(1));
        // Ordinal 63 remains a valid bit even though the signed long is negative.
        assertEquals(CvsSoundCue.FIGHTER_HIT,CvsSoundEvents.highest(CvsSoundEvents.bit(CvsSoundCue.FIGHTER_HIT)));
    }
}
