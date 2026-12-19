package org.telegram.ui.minigames;

/** Bounded combat-event density estimate, not a PCM compressor.
 * Main-thread only. No allocations, timer or queued playback. */
final class CvsMixDynamics {
    private static final float MAX_PRESSURE=12f;
    private static final double RELEASE_MS=450.0;
    private float pressure;
    private long updated=-1;

    void reset(){pressure=0;updated=-1;}
    float pressure(long now){
        if(updated>=0&&now>updated){
            pressure*=(float)Math.exp(-(now-updated)/RELEASE_MS);
            if(pressure<.001f)pressure=0;
        }
        if(now>=updated)updated=now;
        return pressure;
    }
    void observe(float weight,long now){
        pressure(now);
        pressure=Math.min(MAX_PRESSURE,pressure+Math.max(0,Math.min(6,weight)));
    }
    static boolean protectedCue(CvsSoundCue cue){
        return cue.priority>=4||cue==CvsSoundCue.COLLECT||cue==CvsSoundCue.WIFI_COLLECT
                ||cue==CvsSoundCue.WAVE||cue==CvsSoundCue.WAVE_CLEAR
                ||cue==CvsSoundCue.SELECT||cue==CvsSoundCue.PLACE
                ||cue==CvsSoundCue.REJECT||cue==CvsSoundCue.REMOVE;
    }
    static float weight(CvsSoundCue cue){
        if(cue.resourceEvent()||cue==CvsSoundCue.SELECT||cue==CvsSoundCue.PLACE
                ||cue==CvsSoundCue.REJECT||cue==CvsSoundCue.REMOVE)return 0;
        return cue.priority>=4?1.5f:1f;
    }
    static float gain(CvsSoundCue cue,float pressure){
        if(protectedCue(cue))return 1f;
        float crowd=Math.max(0,Math.min(1,(pressure-2)/8f));
        return 1f-(cue.priority>=3?.28f:.48f)*crowd;
    }
    static boolean allowLayer(CvsSoundCue cue,float pressure){
        return pressure<=(cue.priority>=5||cue==CvsSoundCue.WIFI_COLLECT?8f:5f);
    }
    static int priority(CvsSoundCue cue){
        if(cue==CvsSoundCue.COLLECT||cue==CvsSoundCue.WIFI_COLLECT)return 4;
        if(cue==CvsSoundCue.BATTERY||cue==CvsSoundCue.EYE)return 5;
        return cue.priority;
    }
}
