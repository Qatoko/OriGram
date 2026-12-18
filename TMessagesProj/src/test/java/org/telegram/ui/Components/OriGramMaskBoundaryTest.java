package org.telegram.ui.Components;

import org.junit.Test;
import java.util.Arrays;
import java.util.Random;
import static org.junit.Assert.*;

public class OriGramMaskBoundaryTest {
    @Test public void fullAndEmptyMasks() {
        byte[] mask = new byte[96 * 96 / 8];
        assertEquals(0, OriGramMaskBoundary.segments(mask, 96).length);
        Arrays.fill(mask, (byte) 0xff);
        assertEquals(16, OriGramMaskBoundary.segments(mask, 96).length);
        checkEdges(mask, 96);
    }

    @Test public void holesIslandsAndTouchingCornersKeepExactlyTheSameEdges() {
        byte[] mask = new byte[8];
        Arrays.fill(mask, (byte) 0x55);
        for (int i = 0; i < mask.length; i += 2) mask[i] = (byte) 0xaa;
        checkEdges(mask, 8);
        Random random = new Random(91);
        for (int i = 0; i < 500; i++) {
            random.nextBytes(mask);
            checkEdges(mask, 8);
        }
    }

    private static void checkEdges(byte[] mask, int side) {
        // Toggle the four edges of each filled cell. Shared interior edges cancel.
        boolean[][] vertical = new boolean[side + 1][side];
        boolean[][] horizontal = new boolean[side + 1][side];
        for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
            int bit = y * side + x;
            if ((mask[bit / 8] & (1 << (bit % 8))) == 0) continue;
            vertical[x][y] ^= true;
            vertical[x + 1][y] ^= true;
            horizontal[y][x] ^= true;
            horizontal[y + 1][x] ^= true;
        }
        float[] edges = OriGramMaskBoundary.segments(mask, side);
        for (int i = 0; i < edges.length; i += 4) {
            int x = Math.round(edges[i] * side), y = Math.round(edges[i + 1] * side);
            int x2 = Math.round(edges[i + 2] * side), y2 = Math.round(edges[i + 3] * side);
            assertTrue(x == x2 && y < y2 || y == y2 && x < x2);
            for (int row = y; row < y2; row++) {
                assertTrue(vertical[x][row]);
                vertical[x][row] = false;
            }
            for (int col = x; col < x2; col++) {
                assertTrue(horizontal[y][col]);
                horizontal[y][col] = false;
            }
        }
        for (int i = 0; i <= side; i++) {
            assertArrayEquals(new boolean[side], horizontal[i]);
            assertArrayEquals(new boolean[side], vertical[i]);
        }
    }
}
