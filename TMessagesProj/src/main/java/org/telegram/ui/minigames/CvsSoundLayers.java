package org.telegram.ui.minigames;

/** Low-priority, bounded second voices. The original effect always works alone. */
final class CvsSoundLayers {
    static final long MIN_GAP_MS=240;
    private CvsSoundLayers(){}
    static float bodyGain(CvsSoundCue cue){
        switch(cue){
            case GIANT_STRIKE:return .30f;
            case MINE_POP:return .25f;
            case BLAST:return .32f;
            case BOSS:return .34f;
            case BOSS_DOWN:return .34f;
            case BOSS_PULSE:return .22f;
            case ARMOR_BREAK:return .18f;
            case BOT_SPAWN_HEAVY:return .20f;
            case WIFI_COLLECT:return .30f;
            default:return 0;
        }
    }
    static float mainGain(CvsSoundCue cue,boolean layered){
        return layered&&cue!=CvsSoundCue.WIFI_COLLECT&&cue!=CvsSoundCue.BOSS?.82f:1f;
    }
    static boolean allow(CvsSoundCue cue,long now,long nextLayer,boolean recordedReady,boolean baseReady){
        return recordedReady&&baseReady&&now>=nextLayer&&bodyGain(cue)>0;
    }
}
