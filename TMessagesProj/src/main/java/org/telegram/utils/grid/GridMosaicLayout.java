package org.telegram.utils.grid;

import java.util.function.IntToDoubleFunction;

/**
 * Aspect-aware, justified rows with the same item order and number of slots per row as the square grid.
 * All dimensions and span sizes are integer pixels; a span includes the trailing separator.
 * Special cells use aspect zero and keep their entire row square (camera, avatar, camera spacer).
 */
public final class GridMosaicLayout {
    private final int count, columns, header, headerHeight, stride;
    private final int[] spans, starts, heights, offsets;

    public GridMosaicLayout(int count, int columns, int baseSize, int gap, int header, int headerHeight,
                            IntToDoubleFunction aspectAt) {
        this.count = Math.max(0, count);
        this.columns = Math.max(1, columns);
        this.header = Math.min(this.count, Math.max(0, header));
        this.headerHeight = this.header == 0 ? 0 : Math.max(0, headerHeight);
        this.stride = Math.max(1, baseSize + gap);
        final int rows = (this.count - this.header + this.columns - 1) / this.columns;
        spans = new int[this.count];
        starts = new int[this.count];
        heights = new int[rows];
        offsets = new int[rows + 1];
        offsets[0] = this.headerHeight;
        final double[] ratios = new double[this.columns];
        for (int row = 0; row < rows; row++) {
            final int first = this.header + row * this.columns;
            final int n = Math.min(this.columns, this.count - first);
            boolean square = false;
            double sum = 0;
            for (int i = 0; i < n; i++) {
                final double a = aspectAt.applyAsDouble(first + i);
                if (a <= 0) square = true;
                ratios[i] = Double.isFinite(a) && a > 0 ? Math.max(.55, Math.min(2.1, a)) : 1;
                sum += ratios[i];
            }
            final int available = Math.max(n, n * Math.max(1, baseSize));
            final int height = square ? Math.max(1, baseSize) : Math.max(1, (int) Math.round(available / sum));
            double prefix = 0;
            int x = 0, used = 0;
            for (int i = 0; i < n; i++) {
                prefix += ratios[i];
                final int end = square ? (i + 1) * Math.max(1, baseSize)
                        : i == n - 1 ? available
                        : Math.max(used + 1, Math.min(available - (n - i - 1), (int) Math.round(available * prefix / sum)));
                starts[first + i] = x;
                spans[first + i] = end - used + gap;
                x += spans[first + i];
                used = end;
            }
            heights[row] = height;
            offsets[row + 1] = offsets[row] + height + gap;
        }
    }

    /** Rotation from MediaStore is in degrees; missing dimensions retain the usual square shape. */
    public static double aspect(int width, int height, int rotation) {
        if (width <= 0 || height <= 0) return 1;
        return Math.abs(rotation % 180) == 90 ? (double) height / width : (double) width / height;
    }

    public int spanCount() { return columns * stride; }
    public int spanSize(int position) { return position < header || position >= count ? spanCount() : spans[position]; }
    public int spanIndex(int position) { return position < header || position >= count ? 0 : starts[position]; }
    public int groupIndex(int position) {
        if (position < header) return 0;
        if (position >= count) return header + heights.length;
        return header + (position - header) / columns;
    }
    public int height(int position) {
        return position < header || position >= count ? 0 : heights[(position - header) / columns];
    }
    public int top(int position) {
        if (position < header) return 0;
        return position >= count ? contentHeight() : offsets[(position - header) / columns];
    }
    public int contentHeight() { return offsets[offsets.length - 1]; }
    public int positionAt(float offset) {
        if (count == 0 || offset < headerHeight || heights.length == 0) return 0;
        int lo = 0, hi = heights.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (offsets[mid] <= offset) lo = mid; else hi = mid - 1;
        }
        return header + lo * columns;
    }
    public int fitHeight(int cap) {
        if (heights.length == 0) return Math.min(cap, headerHeight);
        int height = headerHeight;
        for (int i = 1; i < offsets.length && offsets[i] <= cap; i++) height = offsets[i];
        return height > 0 ? height : Math.min(cap, offsets[1]);
    }
}
