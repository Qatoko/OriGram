package org.telegram.ui.minigames;

/** Short local game sounds, not Telegram notification sounds. */
enum CvsSoundCue {
    SELECT(65,480,620,.18f,65,1),
    PLACE(125,230,390,.26f,90,2),
    REJECT(105,220,145,.17f,160,1),
    COLLECT(180,660,1100,.22f,70,2),
    REMOVE(100,420,190,.18f,110,1),
    WAVE(330,260,520,.22f,600,3),
    BOSS(410,125,240,.25f,900,4);

    final int durationMs, startHz, endHz, minGapMs, priority;
    final float amplitude;
    CvsSoundCue(int durationMs,int startHz,int endHz,float amplitude,int minGapMs,int priority) {
        this.durationMs=durationMs;this.startHz=startHz;this.endHz=endHz;
        this.amplitude=amplitude;this.minGapMs=minGapMs;this.priority=priority;
    }
}
