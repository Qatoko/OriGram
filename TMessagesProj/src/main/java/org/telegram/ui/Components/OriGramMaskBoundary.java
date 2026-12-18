package org.telegram.ui.Components;

/** Normalized boundary of a row-major, least-significant-bit first binary avatar mask. */
final class OriGramMaskBoundary {
    private OriGramMaskBoundary() {}

    static float[] segments(byte[] mask, int side) {
        // Count before allocating. A plain square only needs four segments.
        float[] result = new float[scan(mask, side, null)];
        scan(mask, side, result);
        return result;
    }

    private static int scan(byte[] mask, int side, float[] out) {
        int n = 0;
        for (int axis = 0; axis < 2; axis++) {
            boolean vertical = axis == 0;
            int across = vertical ? 1 : side;
            int along = vertical ? side : 1;
            for (int line = 0; line <= side; line++) {
                int start = -1;
                for (int pos = 0, bit = line * across; pos <= side; pos++, bit += along) {
                    // A boundary separates a set pixel and an empty pixel. Merge
                    // adjacent collinear edges, including around holes and islands.
                    boolean edge = pos < side && ((line > 0 && filled(mask, bit - across))
                            != (line < side && filled(mask, bit)));
                    if (edge) {
                        if (start < 0) start = pos;
                    } else if (start >= 0) {
                        if (out != null) {
                            out[n] = (vertical ? line : start) / (float) side;
                            out[n + 1] = (vertical ? start : line) / (float) side;
                            out[n + 2] = (vertical ? line : pos) / (float) side;
                            out[n + 3] = (vertical ? pos : line) / (float) side;
                        }
                        n += 4;
                        start = -1;
                    }
                }
            }
        }
        return n;
    }

    private static boolean filled(byte[] mask, int bit) {
        return (mask[bit >> 3] & (1 << (bit & 7))) != 0;
    }
}
