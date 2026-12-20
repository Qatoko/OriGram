package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsLayoutMetricsTest {
    @Test public void sidePanelsLeaveMostOfTheWidthForTheField(){
        for(int w=360;w<=1600;w+=40)for(int h=220;h<=900;h+=40){
            int side=FvsLayoutMetrics.sideWidth(w,h);
            assertTrue(side>=48&&side<=144);
            assertTrue(w-2*side>=w*.65f);
        }
    }
    @Test public void compactHeightFreesVerticalSpace(){
        assertTrue(FvsLayoutMetrics.header(280)<FvsLayoutMetrics.header(400));
        assertTrue(FvsLayoutMetrics.footer(280)<FvsLayoutMetrics.footer(400));
        assertTrue(FvsLayoutMetrics.bankButton(280,true)<FvsLayoutMetrics.bankButton(400,true));
    }
}
