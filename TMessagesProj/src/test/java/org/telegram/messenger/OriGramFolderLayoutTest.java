package org.telegram.messenger;

import org.junit.Test;
import java.util.Arrays;
import java.util.Random;
import static org.junit.Assert.*;

public class OriGramFolderLayoutTest {
    @Test public void elementTogglesAlwaysKeepANameOrIcon() {
        assertEquals(OriGramFolderLayout.TEXT, OriGramFolderLayout.toggleName(OriGramFolderLayout.TEXT));
        assertEquals(OriGramFolderLayout.ICONS, OriGramFolderLayout.toggleIcon(OriGramFolderLayout.ICONS));
        assertEquals(OriGramFolderLayout.TEXT_AND_ICONS, OriGramFolderLayout.toggleName(OriGramFolderLayout.ICONS));
        assertEquals(OriGramFolderLayout.TEXT_AND_ICONS, OriGramFolderLayout.toggleIcon(OriGramFolderLayout.TEXT));
        assertEquals(OriGramFolderLayout.ICONS, OriGramFolderLayout.toggleName(OriGramFolderLayout.TEXT_AND_ICONS));
        assertEquals(OriGramFolderLayout.TEXT, OriGramFolderLayout.toggleIcon(OriGramFolderLayout.TEXT_AND_ICONS));
    }

    @Test public void allArrangementsKeepFullSizeAndFitTheirBounds() {
        for (int mode = 0; mode <= 2; mode++) {
            for (int name = 0; name <= 3; name++) {
                for (int counter = 0; counter <= 7; counter++) {
                    if (counter == 2 || counter == 3) continue;
                    for (boolean visible : new boolean[]{true, false}) {
                        OriGramFolderLayout.Geometry g = OriGramFolderLayout.arrange(
                                mode == 0 ? 0 : 18, mode == 0 ? 0 : 18, mode == 2 ? 0 : 60, mode == 2 ? 0 : 17,
                                visible ? 32 : 0, visible ? 13 : 0, 4, name, counter);
                        assertEquals(mode == 0 ? 0 : 18, g.icon.width, .01f);
                        assertEquals(mode == 0 ? 0 : 18, g.icon.height, .01f);
                        for (OriGramFolderLayout.Element item : new OriGramFolderLayout.Element[]{g.icon, g.name, g.counter}) {
                            if (!item.visible()) continue;
                            assertTrue(item.x >= 0 && item.y >= 0);
                            assertTrue(item.x + item.width <= g.width + .01f);
                            assertTrue(item.y + item.height <= g.height + .01f);
                        }
                        if (g.icon.visible() && g.name.visible()) {
                            assertTrue(name == 0 ? g.name.x + g.name.width <= g.icon.x
                                    : name == 1 ? g.name.x >= g.icon.x + g.icon.width
                                    : name == 2 ? g.name.y + g.name.height <= g.icon.y
                                    : g.name.y >= g.icon.y + g.icon.height);
                        }
                        if (g.name.visible() && g.counter.visible()) {
                            assertTrue(g.name.x + g.name.width <= g.counter.x || g.counter.x + g.counter.width <= g.name.x
                                    || g.name.y + g.name.height <= g.counter.y || g.counter.y + g.counter.height <= g.name.y);
                        }
                    }
                }
            }
        }
    }

    @Test public void cornerCounterDoesNotChangeHeightOrShrinkIcon() {
        for (int name = 0; name <= 3; name++) {
            for (int corner = 4; corner <= 7; corner++) {
                for (int width : new int[]{13, 19, 29, 34}) {
                    for (int nameWidth : new int[]{0, 60}) {
                        float nameHeight = nameWidth == 0 ? 0 : 17;
                        OriGramFolderLayout.Geometry plain = OriGramFolderLayout.arrange(
                                29, 29, nameWidth, nameHeight, 0, 0, 2, name, corner);
                        OriGramFolderLayout.Geometry badge = OriGramFolderLayout.arrange(
                                29, 29, nameWidth, nameHeight, width, 13, 2, name, corner);
                        assertEquals(plain.height, badge.height, .01f);
                        assertEquals(29, badge.icon.height, .01f);
                        assertTrue(badge.counter.y >= badge.icon.y);
                        assertTrue(badge.counter.y + badge.counter.height <= badge.icon.y + badge.icon.height);
                        assertTrue(badge.counter.x < badge.icon.x + badge.icon.width);
                        assertTrue(badge.counter.x + badge.counter.width > badge.icon.x);
                        if (width <= 29) assertEquals(plain.width, badge.width, .01f);
                    }
                }
            }
        }
    }

    @Test public void fitsExactlyWithoutChangingSource() {
        int[] widths = {18, 30, 60, 82};
        int[] before = widths.clone();
        int[] padding = OriGramFolderLayout.fit(260, widths, 12, 44);
        assertNotNull(padding);
        int total = 0;
        for (int i = 0; i < widths.length; i++) {
            assertTrue(padding[i] >= 12);
            assertTrue(widths[i] + padding[i] >= 44);
            total += widths[i] + padding[i];
        }
        assertEquals(260, total);
        assertArrayEquals(before, widths);
        assertNull(OriGramFolderLayout.fit(253, widths, 12, 44));
    }

    @Test public void overflowAndExactBoundary() {
        Random random = new Random(20261215L);
        for (int density = 1; density <= 4; density++) {
            for (int n = 1; n <= 24; n++) {
                for (int iteration = 0; iteration < 50; iteration++) {
                    int[] widths = new int[n];
                    int pad = 12 * density;
                    int touch = 44 * density;
                    int min = 0;
                    for (int i = 0; i < n; i++) {
                        widths[i] = (16 + random.nextInt(140)) * density;
                        min += Math.max(widths[i] + pad, touch);
                    }
                    assertNull(OriGramFolderLayout.fit(min - 1, widths, pad, touch));
                    int available = min + random.nextInt(100);
                    int[] fitted = OriGramFolderLayout.fit(available, widths, pad, touch);
                    assertNotNull(fitted);
                    assertEquals(available, Arrays.stream(widths).sum() + Arrays.stream(fitted).sum());
                    int firstExtra = fitted[0] - Math.max(pad, touch - widths[0]);
                    for (int i = 0; i < n; i++) {
                        int extra = fitted[i] - Math.max(pad, touch - widths[i]);
                        assertTrue(extra >= 0);
                        assertTrue(Math.abs(extra - firstExtra) <= 1);
                    }
                }
            }
        }
        assertNull(OriGramFolderLayout.fit(100, new int[0], 12, 44));
        assertNull(OriGramFolderLayout.fit(-1, new int[]{20}, 12, 44));
        assertNull(OriGramFolderLayout.fit(100, new int[]{-1}, 12, 44));
        assertEquals(0, OriGramFolderLayout.normalize(-1));
        assertEquals(0, OriGramFolderLayout.normalize(3));
        assertEquals(1, OriGramFolderLayout.normalize(1));
        assertEquals(2, OriGramFolderLayout.normalize(2));
    }
}
