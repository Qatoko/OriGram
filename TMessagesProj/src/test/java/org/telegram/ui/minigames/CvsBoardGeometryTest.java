package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBoardGeometryTest {
    @Test public void centersRoundTripAtDifferentAspectRatios(){
        CvsBoardGeometry b=new CvsBoardGeometry();
        // Wide screens retain a letterboxed vertical board, never the old layout.
        for(int[] size:new int[][]{{408,907},{1224,2720},{720,1280},{768,1024},{1000,420},{3000,600}}){
            b.resize(size[0],size[1]);
            assertEquals(420f,b.designWidth(),.001f);
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++)
                for(int col=0;col<CvsBoardGeometry.COLS;col++)
                    assertEquals(lane*CvsBoardGeometry.COLS+col,
                        b.hit(b.x(col+.5f,lane+.5f)*b.scale()+b.offsetX(),
                              b.y(col+.5f,lane+.5f)*b.scale()+b.offsetY()));
        }
    }
    @Test public void hudAndOutsideBoardRejected(){
        CvsBoardGeometry b=new CvsBoardGeometry();
        assertEquals(-1,b.hit(10,10));
        b.setHudHeight(44);b.setBottomHudHeight(104);b.resize(408,907);
        assertEquals(-1,b.hit(204,43));
        assertEquals(-1,b.hit(204,803));
        assertEquals(-1,b.hit(0,400));
        assertEquals(-1,b.hit(407,400));
        assertEquals(-1,b.hit(Float.NaN,400));
        assertTrue(b.depthScale(0,2.5f)>b.depthScale(11,2.5f));
        assertTrue(b.x(0,5)-b.x(0,0)>b.x(11,5)-b.x(11,0));
    }
}
