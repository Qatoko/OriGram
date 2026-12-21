package org.telegram.ui.minigames;

/** Camera coordinates in viewport units. Five connected anchors, no diagonal shortcuts. */
final class FvsWorldCamera {
    enum Zone {
        CENTER(0,0), FREEDOM(-1,0), SAFETY(1,0), ALMANAC(0,-1), ROOTS(0,1);
        final float x,y;
        Zone(float x,float y){this.x=x;this.y=y;}
    }
    float x,y;
    private float startX,startY;
    private boolean horizontal;
    FvsWorldCamera(Zone initial){set(initial);}
    void set(Zone zone){x=zone.x;y=zone.y;}
    void begin(float dx,float dy){
        startX=x;startY=y;
        horizontal=Math.abs(x)>.001f || (Math.abs(y)<.001f&&Math.abs(dx)>=Math.abs(dy));
    }
    void drag(float dx,float dy){
        if(horizontal){x=clamp(startX-dx,-1,1);y=0;}
        else{x=0;y=clamp(startY-dy,-1,1);}
    }
    // Library exit is restricted to the edge connecting it with the home.
    // Positive travel always means toward home, independent of finger direction.
    void dragLibraryExit(float travel){x=0;y=clamp(-1+travel,-1,0);}
    Zone releaseLibraryExit(float velocityTowardHome){
        return FvsRoomPassage.projection(y,-velocityTowardHome)>-.5f?Zone.CENTER:Zone.ALMANAC;
    }
    Zone release(float vx,float vy){
        if(horizontal){
            float projected=FvsRoomPassage.projection(x,vx);
            return projected<-.5f?Zone.FREEDOM:projected>.5f?Zone.SAFETY:Zone.CENTER;
        }
        float projected=FvsRoomPassage.projection(y,vy);
        return projected<-.5f?Zone.ALMANAC:projected>.5f?Zone.ROOTS:Zone.CENTER;
    }
    Zone nearest(){
        if(y<-.5f)return Zone.ALMANAC;
        if(y>.5f)return Zone.ROOTS;
        if(x<-.5f)return Zone.FREEDOM;
        if(x>.5f)return Zone.SAFETY;
        return Zone.CENTER;
    }
    void interpolate(float fromX,float fromY,Zone target,float t){
        t=clamp(t,0,1);
        boolean corner=(Math.abs(fromX)>.001f&&target.y!=0)||(Math.abs(fromY)>.001f&&target.x!=0);
        if(corner){
            float first=Math.abs(fromX)+Math.abs(fromY);
            float split=first/(first+Math.abs(target.x)+Math.abs(target.y));
            if(t<split){float p=1-ease(t/split);x=fromX*p;y=fromY*p;}
            else{float p=ease((t-split)/(1-split));x=target.x*p;y=target.y*p;}
        }else{x=fromX+(target.x-fromX)*t;y=fromY+(target.y-fromY)*t;}
    }
    private static float ease(float t){t=clamp(t,0,1);return t*t*(3-2*t);}
    private static float clamp(float value,float min,float max){return Math.max(min,Math.min(max,value));}
}
