package org.telegram.ui.minigames;

/** World coordinates: columns run left to right, rows run far to near.
 * Projection and inverse use the same lane depth; no Android dependencies. */
final class CvsBoardGeometry {
    static final int COLS = 9;
    static final int ROWS = 5;
    static final float DESIGN_WIDTH = 1000f;
    static final float DESIGN_HEIGHT = 420f;
    private static final float TOP = 100f;
    private static final float BOTTOM = 375f;

    private float scale = 1f;
    private float offsetX;
    private float offsetY;
    private int width;
    private int height;

    void resize(int width, int height) {
        this.width = width;
        this.height = height;
        scale = Math.min(width / DESIGN_WIDTH, height / DESIGN_HEIGHT);
        if (scale <= 0f) scale = 1f;
        offsetX = (width - DESIGN_WIDTH * scale) * .5f;
        offsetY = (height - DESIGN_HEIGHT * scale) * .5f;
    }

    float scale() { return scale; }
    float offsetX() { return offsetX; }
    float offsetY() { return offsetY; }

    float x(float column, float row) {
        float depth = row / ROWS;
        float left = 130f - 43f * depth;
        float right = 903f + 36f * depth;
        return left + (right - left) * column / COLS;
    }

    float y(float row) {
        return TOP + (BOTTOM - TOP) * row / ROWS;
    }

    float actorScale(float row) {
        return .84f + .16f * row / ROWS;
    }

    /** Returns row * COLS + column, or -1 outside the half-open board. */
    int hit(float screenX, float screenY) {
        if (width <= 0 || height <= 0 || !Float.isFinite(screenX) || !Float.isFinite(screenY)) return -1;
        float px = (screenX - offsetX) / scale;
        float py = (screenY - offsetY) / scale;
        float row = (py - TOP) * ROWS / (BOTTOM - TOP);
        if (row < 0 || row >= ROWS) return -1;
        float left = x(0, row);
        float right = x(COLS, row);
        if (px < left || px >= right) return -1;
        int col = Math.min(COLS - 1, (int) ((px - left) * COLS / (right - left)));
        return (int) row * COLS + col;
    }
}
