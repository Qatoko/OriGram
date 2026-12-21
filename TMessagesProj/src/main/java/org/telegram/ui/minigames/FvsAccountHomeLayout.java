package org.telegram.ui.minigames;

/** The account's interior and its door openings share one 1000 x 500 coordinate space. */
final class FvsAccountHomeLayout {
    static final float STREET_TOP=354;
    static final float SIDE_OUTER=24,SIDE_INNER=136;
    static final float SIDE_TOP_OUTER=105,SIDE_TOP_INNER=140;
    static final float SIDE_BOTTOM_OUTER=372,SIDE_BOTTOM_INNER=338;
    static final float LIBRARY_LEFT=187,LIBRARY_RIGHT=313,LIBRARY_TOP=133,LIBRARY_BOTTOM=330;
    static final float[][] ANCHORS={
        {250,330,134,239}, // library entrance
        {72,380,144,285},  // left door, no sign
        {928,380,144,285}, // right door, no sign
        {500,295,300,202}, // wall-mounted statistics
        {700,280,68,66},   // exit
        {500,407,180,65}   // floor hatch
    };
    static final float WALK_Y=490;
    static final float LEFT_WALK_MIN=180,LEFT_WALK_MAX=410,RIGHT_WALK_MIN=590,RIGHT_WALK_MAX=735;
    /** Opening follows the actual camera, including cancelled/reversed gestures. */
    static float opening(float cameraX,boolean right){
        float t=Math.max(0,Math.min(1,(right?cameraX:-cameraX)/.55f));
        return t*t*(3-2*t);
    }
    // Each outside camp has the same house on its inward edge. Only the
    // building and functional anchors are mirrored; artwork is independent.
    // Shared outdoor stations: facade openings and ground contact points.
    static final float RESIDENCE_X=125,RESIDENCE_Y=304,RESIDENCE_W=196,RESIDENCE_H=128;
    static final float SHOP_X=125,SHOP_Y=408,SHOP_W=180,SHOP_H=94;
    static final float ROUTE_Y=346,ROUTE_W=212,ROUTE_H=137;
    static final float CAMP_DOOR_X=930,CAMP_DOOR_W=120,CAMP_DOOR_BOTTOM=354,CAMP_DOOR_H=236;
    static float campX(boolean freedom,float freedomX){return freedom?freedomX:1000-freedomX;}
    static float outsideOpening(float cameraX,boolean freedom){
        float distance=freedom?1+cameraX:1-cameraX;
        return opening(Math.max(0,Math.min(1,distance)),true);
    }
    private FvsAccountHomeLayout(){}
}
