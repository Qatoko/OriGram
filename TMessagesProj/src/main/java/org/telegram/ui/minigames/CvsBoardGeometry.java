package org.telegram.ui.minigames;

/** Vertical world: logical column zero is near the player, rows are lanes
 * from left to right. Rendering and input share the analytic projection. */
final class CvsBoardGeometry {
    static final int COLS=11, ROWS=5;
    private static final float DESIGN_WIDTH=420f, MIN_HEIGHT=680f;
    private int hudHeight,bottomHudHeight;
    private float designHeight=760f,farY=120f,nearY=650f;
    private float scale=1f,offsetX,offsetY;
    private int width,height;
    private boolean horizontal;
    private float wide=680f, left,right,top,bottom;
    void setHorizontal(boolean value){horizontal=value;}
    boolean horizontal(){return horizontal;}
    void setHudHeight(int pixels){hudHeight=Math.max(0,pixels);}
    void setBottomHudHeight(int pixels){bottomHudHeight=Math.max(0,pixels);}
    float designWidth(){return horizontal?wide:DESIGN_WIDTH;}
    float designHeight(){return designHeight;}
    float waveY(){if(horizontal)return 18f;return Math.max(22f,(hudHeight-offsetY)/scale+16f);}
    float skyY(){return waveY()+26f;}
    float starScale(){return horizontal?.58f:.67f;}
    float depthScale(float column,float row){
        return horizontal?.48f+.13f*CvsSkeleton.clamp01(row/ROWS):.43f+.37f*CvsSkeleton.clamp01(1-column/COLS);
    }
    private static float portraitDepth(float d){return .72f*d+.28f*d*d;}
    private static float inversePortraitDepth(float d){
        return 2*d/(.72f+(float)Math.sqrt(Math.max(0,.72f*.72f+1.12f*d)));
    }
    void resize(int width,int height){
        this.width=width;this.height=height;
        if(horizontal){
            scale=Math.min(width/680f,height/420f);if(scale<=0)scale=1;
            wide=Math.max(680f,width/scale);designHeight=Math.max(420f,height/scale);
            offsetX=(width-wide*scale)*.5f;offsetY=(height-designHeight*scale)*.5f;
            left=42;right=wide-62;top=Math.max(64f,hudHeight/scale+48f);bottom=designHeight-bottomHudHeight/scale-22f;
            if(bottom<top+100)bottom=top+100;
            return;
        }
        scale=Math.min(width/DESIGN_WIDTH,height/MIN_HEIGHT);
        if(scale<=0)scale=1;
        designHeight=Math.max(MIN_HEIGHT,height/scale);
        offsetX=(width-DESIGN_WIDTH*scale)*.5f;
        offsetY=(height-designHeight*scale)*.5f;
        float upper=Math.max(0,(hudHeight-offsetY)/scale);
        float lower=Math.max(0,(bottomHudHeight-offsetY)/scale);
        farY=Math.max(136f,upper+112f);
        nearY=Math.max(farY+180f,designHeight-lower-49f);
        nearY=Math.min(nearY,designHeight-lower-32f);
        farY=Math.min(farY,nearY-100f);
    }
    float scale(){return scale;}
    float offsetX(){return offsetX;}
    float offsetY(){return offsetY;}
    float x(float column,float row){
        if(horizontal)return left+(right-left)*column/COLS;
        float depth=CvsSkeleton.clamp01(1-column/COLS);
        float span=DESIGN_WIDTH*(.66f+.26f*depth);
        return (DESIGN_WIDTH-span)*.5f+span*row/ROWS;
    }
    float y(float column,float row){
        if(horizontal)return top+(bottom-top)*row/ROWS;
        return farY+(nearY-farY)*portraitDepth(1-column/COLS);
    }
    /** Returns lane * COLS + column, or -1 outside the half-open board. */
    int hit(float screenX,float screenY){
        if(width<=0||height<=0||!Float.isFinite(screenX)||!Float.isFinite(screenY))return -1;
        float px=(screenX-offsetX)/scale,py=(screenY-offsetY)/scale;
        if(horizontal){
            if(px<left||px>=right||py<top||py>=bottom||screenY<hudHeight||screenY>=height-bottomHudHeight)return -1;
            int col=Math.min(COLS-1,(int)((px-left)*COLS/(right-left)));
            int lane=Math.min(ROWS-1,(int)((py-top)*ROWS/(bottom-top)));
            return lane*COLS+col;
        }
        if(screenY<hudHeight||screenY>=height-bottomHudHeight||py<=farY||py>nearY)return -1;
        float col=(1-inversePortraitDepth((py-farY)/(nearY-farY)))*COLS;
        if(col<0||col>=COLS)return -1;
        float left=x(col,0),right=x(col,ROWS);
        if(px<left||px>=right)return -1;
        int lane=Math.min(ROWS-1,(int)((px-left)*ROWS/(right-left)));
        return lane*COLS+Math.min(COLS-1,(int)col);
    }
}
