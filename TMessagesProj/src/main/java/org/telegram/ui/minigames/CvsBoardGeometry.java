package org.telegram.ui.minigames;

/** World coordinates: columns run left to right, rows run far to near.
 * Projection and inverse use the same lane depth; no Android dependencies. */
final class CvsBoardGeometry {
    static final int COLS = 11;
    static final int ROWS = 5;
    static final float DESIGN_WIDTH = 1000f;
    static final float DESIGN_HEIGHT = 420f;
    private static final float BOTTOM = 380f;
    private float top=125f, designWidth=DESIGN_WIDTH;
    private int hudHeight;
    void setHudHeight(int pixels){hudHeight=Math.max(0,pixels);}
    float designWidth(){return designWidth;}
    float top(){return top;}

    private float scale = 1f;
    private float offsetX;
    private float offsetY;
    private int width;
    private int height;

    void resize(int width, int height) {
        this.width = width;
        this.height = height;
        scale = Math.min(width / 900f, height / DESIGN_HEIGHT);
        if (scale <= 0f) scale = 1f;
        designWidth=Math.max(900f,width/scale);
        offsetX = (width - designWidth * scale) * .5f;
        offsetY = (height - DESIGN_HEIGHT * scale) * .5f;
        // Reserve headroom below the overlay; hit testing shares this projection.
        top=Math.max(112f,Math.min(170f,(hudHeight-offsetY)/scale+53f));
    }

    float scale() { return scale; }
    float offsetX() { return offsetX; }
    float offsetY() { return offsetY; }

    float x(float column, float row) {
        float depth = row / ROWS;
        float left = 92f - 25f * depth;
        float right = designWidth-78f+24f*depth;
        return left + (right - left) * column / COLS;
    }

    float y(float row) {
        return top + (BOTTOM - top) * row / ROWS;
    }

    float actorScale(float row) {
        return .80f + .15f * row / ROWS;
    }

    /** Returns row * COLS + column, or -1 outside the half-open board. */
    int hit(float screenX, float screenY) {
        if (width <= 0 || height <= 0 || !Float.isFinite(screenX) || !Float.isFinite(screenY)) return -1;
        float px = (screenX - offsetX) / scale;
        float py = (screenY - offsetY) / scale;
        float row = (py - top) * ROWS / (BOTTOM - top);
        if (row < 0 || row >= ROWS) return -1;
        float left = x(0, row);
        float right = x(COLS, row);
        if (px < left || px >= right) return -1;
        int col = Math.min(COLS - 1, (int) ((px - left) * COLS / (right - left)));
        return (int) row * COLS + col;
    }
}
