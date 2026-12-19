package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CvsBoardGeometryTest {
    @Test public void centersRoundTripAtDifferentAspectRatios() {
        CvsBoardGeometry b = new CvsBoardGeometry();
        for (int[] size : new int[][]{{1000,420},{2720,1224},{1920,1080},{408,907},{3000,600}}) {
            b.resize(size[0], size[1]);
            for (int r = 0; r < CvsBoardGeometry.ROWS; r++) {
                for (int c = 0; c < CvsBoardGeometry.COLS; c++) {
                    float depth = r + .5f;
                    assertEquals(r * CvsBoardGeometry.COLS + c,
                        b.hit(b.x(c + .5f, depth) * b.scale() + b.offsetX(),
                              b.y(depth) * b.scale() + b.offsetY()));
                }
            }
        }
    }

    @Test public void wideFieldUsesViewportAndHudKeepsProjectionConsistent() {
        CvsBoardGeometry b=new CvsBoardGeometry();
        b.setHudHeight(120);
        b.resize(1536,630);
        assertEquals(11,CvsBoardGeometry.COLS);
        assertEquals(1536,b.designWidth()*b.scale(),.01f);
        assertEquals(0,b.offsetX(),.01f);
        assertEquals(-1,b.hit(768,119));
        float row=2.5f;
        assertEquals(2*CvsBoardGeometry.COLS+10,b.hit(b.x(10.5f,row)*b.scale()+b.offsetX(),b.y(row)*b.scale()+b.offsetY()));
    }
    @Test public void outsideBoardRejectedAndNearObjectsBigger() {
        CvsBoardGeometry b = new CvsBoardGeometry();
        assertEquals(-1, b.hit(10, 10));
        b.resize(1000, 420);
        assertEquals(-1, b.hit(500, 99));
        assertEquals(-1, b.hit(500, 400));
        assertEquals(-1, b.hit(0, 220));
        assertEquals(-1, b.hit(1000, 220));
        assertEquals(-1, b.hit(Float.NaN, 220));
        assertTrue(b.actorScale(4.5f) > b.actorScale(.5f));
        assertTrue(b.x(9, 5) - b.x(0, 5) > b.x(9, 0) - b.x(0, 0));
    }
}
