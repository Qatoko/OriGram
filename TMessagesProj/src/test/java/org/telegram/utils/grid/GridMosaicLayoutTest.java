package org.telegram.utils.grid;

import org.junit.Test;
import static org.junit.Assert.*;

public class GridMosaicLayoutTest {
    @Test public void portraitAndLandscapeInOneColumn() {
        GridMosaicLayout m = new GridMosaicLayout(3, 1, 200, 2, 0, 0, p -> new double[]{2, .5, 1}[p]);
        assertEquals(100, m.height(0));
        assertEquals(364, m.height(1));
        assertEquals(200, m.height(2));
        assertEquals(102, m.top(1));
        assertEquals(1, m.positionAt(103));
    }

    @Test public void exactSpansAndIdenticalGaps() {
        for (int columns = 1; columns <= 6; columns++) {
            for (int gap = 0; gap <= 8; gap++) {
                for (int size = 23; size <= 250; size++) {
                    GridMosaicLayout m = new GridMosaicLayout(columns * 4 + 1, columns, size, gap, 0, 0, p -> .55 + p % 5 * .37);
                    for (int row = 0; row < 4; row++) {
                        int x = 0;
                        for (int i = 0; i < columns; i++) {
                            int p = row * columns + i;
                            assertEquals(x, m.spanIndex(p));
                            assertEquals(m.height(row * columns), m.height(p));
                            x += m.spanSize(p);
                        }
                        assertEquals(m.spanCount(), x);
                        assertEquals(gap, m.top((row + 1) * columns) - m.top(row * columns) - m.height(row * columns));
                    }
                }
            }
        }
    }

    @Test public void specialRowsAndHeaderStayFixed() {
        GridMosaicLayout m = new GridMosaicLayout(8, 3, 100, 4, 1, 44, p -> p == 1 ? 0 : 2);
        assertEquals(312, m.spanSize(0));
        assertEquals(44, m.top(1));
        assertEquals(104, m.spanSize(1));
        assertEquals(104, m.spanSize(2));
        assertEquals(100, m.height(3));
        assertEquals(148, m.top(4));
        assertEquals(50, m.height(4));
        assertEquals(1, m.positionAt(147));
        assertEquals(4, m.positionAt(148));
        assertEquals(2.0, GridMosaicLayout.aspect(100, 200, 90), .001);
    }
}
