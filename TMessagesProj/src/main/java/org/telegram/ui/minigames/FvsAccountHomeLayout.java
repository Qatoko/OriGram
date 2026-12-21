package org.telegram.ui.minigames;

/** Canonical account-home composition in the same 1000 x 500 world as the camera.
 * Every anchor is a bottom-centre attachment or ground contact, not a free overlay. */
final class FvsAccountHomeLayout {
    static final float HOUSE_LEFT=230,HOUSE_RIGHT=770,HOUSE_TOP=122,HOUSE_FOOT=305;
    static final float DOOR_LEFT=450,DOOR_RIGHT=550,DOOR_TOP=182;
    static final float STREET_TOP=354;
    static final float[][] ANCHORS={
        {500,305,120,165},  // whole library entrance, including its fixed plaque
        {110,325,170,104},  // left roadside sign on a post
        {890,325,170,104},  // right roadside sign on a post
        {341,287,192,140},  // statistics on the left wing of the facade
        {608,280,76,58},    // mounted exit
        {704,280,76,58},    // mounted settings
        {680,395,192,60},   // hatch beside the main approach
        {500,119,232,19}    // house name on the roof fascia
    };
    static final float WALK_Y=490;
    static final float LEFT_WALK_MIN=108,LEFT_WALK_MAX=420,RIGHT_WALK_MIN=575,RIGHT_WALK_MAX=735;
    private FvsAccountHomeLayout(){}
}
