package org.telegram.ui.minigames;

/** Mix calibration; sliders remain linear within their independently calibrated buses. */
final class CvsAudioBalance {
    static final float MUSIC_BUS=.144f;
    static final float AMBIENCE_BUS=.16f;
    static final int DEFAULT_MUSIC=40,DEFAULT_EFFECTS=90,DEFAULT_AMBIENCE=65;
    static final double EFFECT_PEAK=.64;
    static final float EFFECTS_BUS=.82f;
    private CvsAudioBalance(){}
    static int migrateMusic(int oldPercent){
        return Math.max(0,Math.min(100,Math.max(0,Math.min(100,oldPercent))*5));
    }
    // These limits are derived from the decoded peaks/RMS of the installed
    // Kenney groups and the mechanical entrance candidates. No extra decode
    // or disk scan at playback time.
    static float groupedGain(CvsSoundCue cue,int tier){
        if(cue==CvsSoundCue.FIGHTER_HIT)return tier==2?.70f:.58f;
        if(cue==CvsSoundCue.IMPACT)return tier==2?.68f:.71f;
        if(cue==CvsSoundCue.ARMOR_HIT)return .72f;
        if(cue==CvsSoundCue.ARMOR_BREAK)return .68f;
        if(cue==CvsSoundCue.BOT_DOWN)return .71f;
        if(cue.spawn()||cue==CvsSoundCue.BOSS)return .67f;
        return .65f;
    }
    static double effectGain(double rms,double peak,CvsSoundCue cue){
        if(rms<=0||peak<=0)return 1;
        double target=cue.resourceChime()?.14:cue.priority>=4?.21:.19;
        return Math.min(EFFECT_PEAK/peak,Math.min(2.8,Math.max(1,target/rms)));
    }
}
