package org.telegram.ui.minigames;

/** The account's interior and its door openings share one 1000 x 500 coordinate space. */
final class FvsAccountHomeLayout {
    static final float STREET_TOP=354;
    static final float SIDE_OUTER=36,SIDE_INNER=129;
    static final float SIDE_TOP_OUTER=150,SIDE_TOP_INNER=168;
    static final float SIDE_BOTTOM_OUTER=369,SIDE_BOTTOM_INNER=340;
    static final float LIBRARY_LEFT=187,LIBRARY_RIGHT=313,LIBRARY_TOP=133,LIBRARY_BOTTOM=330;
    static final float[][] ANCHORS={
        {250,330,134,204}, // library entrance
        {72,380,144,239},  // left door, no sign
        {928,380,144,239}, // right door, no sign
        {500,239,220,128}, // wall-mounted statistics
        {780,280,62,54},   // exit
        {500,410,180,68}   // floor hatch
    };
    static final float WALK_Y=490;
    static final float LEFT_WALK_MIN=180,LEFT_WALK_MAX=410,RIGHT_WALK_MIN=630,RIGHT_WALK_MAX=735;
    static final float RIGHT_WALK_Y=468;
    /** Opening follows the actual camera, including cancelled/reversed gestures. */
    static float opening(float cameraX,boolean right){
        float t=Math.max(0,Math.min(1,(right?cameraX:-cameraX)/.55f));
        return t*t*(3-2*t);
    }
    // Each outside camp has the same house on its inward edge. Only the
    // building and functional anchors are mirrored; artwork is independent.
    // Shared outdoor stations: facade openings and ground contact points.
    static final float RESIDENCE_X=125,RESIDENCE_Y=318,RESIDENCE_W=220,RESIDENCE_H=154;
    static final float SHOP_X=125,SHOP_Y=410,SHOP_W=180,SHOP_H=88;
    static final float ROUTE_Y=346,ROUTE_W=212,ROUTE_H=137;
    static final float CAMP_DOOR_X=930,CAMP_DOOR_W=100,CAMP_DOOR_BOTTOM=344,CAMP_DOOR_H=190;
    static float residenceY(boolean freedom){return freedom?RESIDENCE_Y:338;}
    static float shopY(boolean freedom){return freedom?SHOP_Y:430;}
    static float campX(boolean freedom,float freedomX){return freedom?freedomX:1000-freedomX;}
    static float outsideOpening(float cameraX,boolean freedom){
        float distance=freedom?1+cameraX:1-cameraX;
        return opening(Math.max(0,Math.min(1,distance)),true);
    }
    private FvsAccountHomeLayout(){}
}
