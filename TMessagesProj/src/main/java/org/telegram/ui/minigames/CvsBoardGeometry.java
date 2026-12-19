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
    private int hudHeight, bottomHudHeight;
    private boolean portrait;
    private float portraitHeight=760f,farY=120f,nearY=650f;
    void setPortrait(boolean value){portrait=value;}
    boolean portrait(){return portrait;}
    void setBottomHudHeight(int pixels){bottomHudHeight=Math.max(0,pixels);}
    float designHeight(){return portrait?portraitHeight:DESIGN_HEIGHT;}
    float waveY(){return portrait?Math.max(22f,(hudHeight-offsetY)/scale+16f):406f;}
    float skyY(){return portrait?waveY()+26f:-24f;}
    float starScale(){return portrait?.67f:1f;}
    float depthScale(float column,float row){
        return portrait?.43f+.37f*CvsSkeleton.clamp01(1-column/COLS):actorScale(row);
    }
    // Mild perspective compression: far tiles shorter, near tiles taller.
    // The inverse is analytic, so drag, taps and animation share the exact same projection.
    private static float portraitDepth(float d){return .72f*d+.28f*d*d;}
    private static float inversePortraitDepth(float d){
        return 2*d/(.72f+(float)Math.sqrt(Math.max(0,.72f*.72f+1.12f*d)));
    }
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
        if(portrait) {
            scale=Math.min(width/420f,height/680f);
            if(scale<=0)scale=1;
            designWidth=420f;portraitHeight=Math.max(680f,height/scale);
            offsetX=(width-designWidth*scale)*.5f;offsetY=(height-portraitHeight*scale)*.5f;
            float upper=Math.max(0,(hudHeight-offsetY)/scale);
            float lower=Math.max(0,(bottomHudHeight-offsetY)/scale);
            farY=Math.max(136f,upper+112f);
            nearY=Math.max(farY+180f,portraitHeight-lower-49f);
            // Keep the entire board within the reserved area even during orientation changes.
            nearY=Math.min(nearY,portraitHeight-lower-32f);
            farY=Math.min(farY,nearY-100f);
            return;
        }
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
        if(portrait) {
            float depth=CvsSkeleton.clamp01(1-column/COLS);
            float span=designWidth*(.66f+.26f*depth);
            return (designWidth-span)*.5f+span*row/ROWS;
        }
        float depth = row / ROWS;
        float left = 92f - 25f * depth;
        float right = designWidth-78f+24f*depth;
        return left + (right - left) * column / COLS;
    }

    float y(float column,float row) {
        if(portrait)return farY+(nearY-farY)*portraitDepth(1-column/COLS);
        return y(row);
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
        if(portrait) {
            if(py<=farY || py>nearY)return -1;
            float col=(1-inversePortraitDepth((py-farY)/(nearY-farY)))*COLS;
            if(col<0 || col>=COLS)return -1;
            float left=x(col,0),right=x(col,ROWS);
            if(px<left || px>=right)return -1;
            int lane=Math.min(ROWS-1,(int)((px-left)*ROWS/(right-left)));
            return lane*COLS+Math.min(COLS-1,(int)col);
        }
        float row = (py - top) * ROWS / (BOTTOM - top);
        if (row < 0 || row >= ROWS) return -1;
        float left = x(0, row);
        float right = x(COLS, row);
        if (px < left || px >= right) return -1;
        int col = Math.min(COLS - 1, (int) ((px - left) * COLS / (right - left)));
        return (int) row * COLS + col;
    }
}
