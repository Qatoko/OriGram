package org.telegram.ui.minigames;

/** Camera coordinates in viewport units. Only the four connected anchors exist. */
final class FvsWorldCamera {
    enum Zone {
        CENTER(0,0), FREEDOM(-1,0), SAFETY(1,0), ALMANAC(0,-1);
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
        else{x=0;y=clamp(startY-dy,-1,0);}
    }
    Zone release(float vx,float vy){
        if(horizontal&&Math.abs(vx)>.65f){
            int from=Math.round(startX);
            int next=Math.max(-1,Math.min(1,from+(vx<0?1:-1)));
            return next<0?Zone.FREEDOM:next>0?Zone.SAFETY:Zone.CENTER;
        }
        if(!horizontal&&Math.abs(vy)>.65f)return vy>0?Zone.ALMANAC:Zone.CENTER;
        return nearest();
    }
    Zone nearest(){
        if(y<-.5f)return Zone.ALMANAC;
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
            if(t<split){float p=1-t/split;x=fromX*p;y=fromY*p;}
            else{float p=(t-split)/(1-split);x=target.x*p;y=target.y*p;}
        }else{x=fromX+(target.x-fromX)*t;y=fromY+(target.y-fromY)*t;}
    }
    private static float clamp(float value,float min,float max){return Math.max(min,Math.min(max,value));}
}
