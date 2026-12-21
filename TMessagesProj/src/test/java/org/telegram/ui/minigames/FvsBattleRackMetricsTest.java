package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsBattleRackMetricsTest {
    @Test public void wideAndCompactScreensLeaveRoomForFieldAndCards(){
        for(float h:new float[]{240,300,360,420,600}){
            int rack=FvsLayoutMetrics.battleRackHeight(h);
            assertTrue(rack>=56&&rack<=86);
            assertTrue(h-rack-FvsLayoutMetrics.battleHeader(h)>=h*.55f);
            assertTrue(FvsLayoutMetrics.battleCardWidth(rack)>=44);
        }
        for(float w:new float[]{400,600,800,1000}){
            for(boolean attack:new boolean[]{false,true}){
                assertTrue(w-FvsLayoutMetrics.battleEconomyWidth(w,attack)>=w*.65f);
            }
        }
    }
}
