package org.telegram.utils.grid;

import org.junit.Test;
import static org.junit.Assert.*;

public class GridOverlayScaleTest {
    @Test public void scalesWithDisplayedWidthAndDensity() {
        assertEquals(1f, GridOverlayScale.forCell(112, 112), .001f);
        assertEquals(.60f, GridOverlayScale.forCell(56, 112), .001f);
        assertEquals(1.45f, GridOverlayScale.forCell(360, 112), .001f);
        assertEquals(GridOverlayScale.forCell(84, 112), GridOverlayScale.forCell(252, 336), .001f);
        assertTrue(GridOverlayScale.forCell(84, 112) < GridOverlayScale.forCell(100, 112));
    }

    @Test public void longDurationFitsSmallCells() {
        assertEquals(.5f, GridOverlayScale.fit(.6f, 48, 96), .001f);
        assertEquals(1f, GridOverlayScale.fit(1f, 112, 64), .001f);
        assertEquals(.75f, GridOverlayScale.fit(1f, 30, 40), .001f);
    }

    @Test public void singleColumnIsAValidZoomCount() {
        GridZoomModel model = new GridZoomModel(1, 6);
        assertTrue(model.isCount(1));
        assertEquals(1, model.previousCount(2));
        assertEquals(2, model.nextCount(1));
        model.setContent(false, 0, 12, 0, 0);
        assertEquals(12, model.rowsAt(1));
        assertEquals(6, model.rowsAt(2));
        model.setContent(true, 0, 12, 0, 0);
        assertEquals(14, model.rowsAt(1));
    }
}
