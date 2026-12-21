package org.telegram.ui.minigames;

/** The central room touches three neighbours; there are no diagonal shortcuts. */
final class FvsRoomPassage {
    private FvsRoomPassage(){}
    static float seam(float camera){
        if(camera<=-1||camera>=1||camera==0)return -1;
        return (camera<0?-.5f:.5f)-camera+.5f;
    }
    static float visibility(float edge){
        if(edge<=0||edge>=1)return 0;
        float t=Math.min(1,Math.min(edge,1-edge)/.055f);
        return t*t*(3-2*t);
    }
    static int duration(float distance){
        return Math.max(100,Math.min(490,Math.round(270*distance)));
    }
    static float projection(float position,float velocity){
        if(!Float.isFinite(velocity)||Math.abs(velocity)<=.65f)return position;
        float distance=Math.min(.65f,Math.max(.5f,Math.abs(velocity)*.42f));
        return position-Math.copySign(distance,velocity);
    }
}
