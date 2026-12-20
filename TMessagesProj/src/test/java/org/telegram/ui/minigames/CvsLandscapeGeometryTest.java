package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsLandscapeGeometryTest {
    @Test public void allDefenseCellsRoundTrip(){
        for(int[] size:new int[][]{{720,360},{1200,420},{420,720}}){
            CvsBoardGeometry g=new CvsBoardGeometry();g.setHorizontal(true);g.resize(size[0],size[1]);
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++)for(int col=0;col<CvsBoardGeometry.COLS;col++){
                float x=g.offsetX()+g.scale()*g.x(col+.5f,lane+.5f),y=g.offsetY()+g.scale()*g.y(col+.5f,lane+.5f);
                assertEquals(lane*CvsBoardGeometry.COLS+col,g.hit(x,y));
            }
            assertTrue(g.x(0,2)<g.x(11,2));assertTrue(g.y(0,0)<g.y(0,5));
            assertEquals(-1,g.hit(g.offsetX()+g.scale()*g.x(-.1f,2),g.offsetY()+g.scale()*g.y(0,2)));
        }
    }
    @Test public void offenseMovesLeftAndLaneInputUsesY(){
        int w=800,h=300;
        assertTrue(CvsRaidGeometry.x(0,w)>CvsRaidGeometry.x(10,w));
        for(int lane=0;lane<5;lane++)assertEquals(lane,CvsRaidGeometry.laneAt(w*.5f,CvsRaidGeometry.y(lane+.5f,h),w,h));
        assertEquals(-1,CvsRaidGeometry.laneAt(w*.5f,0,w,h));
        assertEquals(-1,CvsRaidGeometry.laneAt(w*.5f,CvsRaidGeometry.band(h)-1,w,h));
        assertEquals(-1,CvsRaidGeometry.laneAt(w*.5f,h-CvsRaidGeometry.bottomBand(h),w,h));
        assertEquals(4,CvsRaidGeometry.laneAt(w*.5f,h-CvsRaidGeometry.bottomBand(h)-1,w,h));
        assertEquals(-1,CvsRaidGeometry.laneAt(w,h*.5f,w,h));
    }
}
