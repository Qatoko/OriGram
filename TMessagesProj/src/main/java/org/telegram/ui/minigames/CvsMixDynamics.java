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
    // Playback multipliers, applied after sample normalization to both recorded
    // and synthesized versions. Relative mix, not measured acoustic loudness.
    static boolean routineAttack(CvsSoundCue cue){
        switch(cue){
            case SHOT:case FLOODER_SHOT:case MODERATOR_SHOT:case REPOSTER_SHOT:
            case SILENT_SHOT:case REACTOR_SHOT:case STICKER_THROW:case PIERCE:
            case REACTOR_CHAIN:case VOICE_WAVE:case SPAM_STRIKE:case SCAM_STRIKE:
            case AD_STRIKE:case PREMIUM_STRIKE:case THIEF_STRIKE:case CHANNEL_STRIKE:
            case GHOST_STRIKE:case BAIT_STRIKE:case DIG_STRIKE:return true;
            default:return false;
        }
    }
    static boolean attentionCue(CvsSoundCue cue){
        switch(cue){
            case WAVE:case WAVE_CLEAR:case BOSS:case BOSS_CHARGE:case BOSS_PULSE:
            case BOSS_DOWN:case COUNTDOWN:case BATTLE_START:case DEFEAT:
            case STAR_READY:case COLLECT:case WIFI_COLLECT:case BATTERY:case EYE:
            case BATTERY_DROP:case EYE_DROP:case ARMOR_BREAK:case SCAM_REVEAL:
            case THIEF_STEAL:case CHANNEL_SUMMON:case GHOST_PHASE:case DIG_START:
            case DIG_EMERGE:case BAIT_MESSAGE:return true;
            default:return false;
        }
    }
    static float baseGain(CvsSoundCue cue){
        if(attentionCue(cue))return 1f;
        if(routineAttack(cue)){
            switch(cue){
                case VOICE_WAVE:case REACTOR_CHAIN:return .25f;
                case SILENT_SHOT:return .12f;
                default:return .18f;
            }
        }
        switch(cue){
            case IMPACT:case FIGHTER_HIT:case SHIELD_HIT:case ARMOR_HIT:
            case STICKER_LAND:case GIANT_STRIKE:return .72f;
            case BOT_DOWN:case FIGHTER_DOWN:return .66f;
            case HEAL:case REDIRECT:return .55f;
            case SELECT:case PLACE:case REJECT:case REMOVE:return .82f;
            case BLAST:case SWEEP:case MINE_POP:return .88f;
            default:return .68f;
        }
    }
    static boolean skipRoutine(CvsSoundCue cue,float pressure,boolean contactPending){
        return routineAttack(cue)&&contactPending&&pressure>=6f;
    }
    static boolean protectedCue(CvsSoundCue cue){
        return attentionCue(cue)||cue==CvsSoundCue.BLAST||cue==CvsSoundCue.SWEEP||cue==CvsSoundCue.MINE_POP||cue==CvsSoundCue.COLLECT||cue==CvsSoundCue.WIFI_COLLECT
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
        return 1f-(routineAttack(cue)?.80f:cue.contact()?.26f:cue.priority>=3?.28f:.48f)*crowd;
    }
    static boolean allowLayer(CvsSoundCue cue,float pressure){
        return pressure<=(cue.priority>=5||cue==CvsSoundCue.WIFI_COLLECT?8f:5f);
    }
    static int priority(CvsSoundCue cue){
        if(cue==CvsSoundCue.COLLECT||cue==CvsSoundCue.WIFI_COLLECT)return 4;
        if(cue==CvsSoundCue.BATTERY||cue==CvsSoundCue.EYE)return 5;
        if(attentionCue(cue))return Math.max(5,cue.priority);
        if(routineAttack(cue))return 1;
        if(cue.contact())return Math.max(3,cue.priority);
        return cue.priority;
    }
}
