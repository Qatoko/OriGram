package org.telegram.ui.minigames;

/** Short local game sounds, not Telegram notification sounds. */
enum CvsSoundCue {
    SELECT(65,480,620,.18f,65,1),
    PLACE(125,230,390,.26f,90,2),
    REJECT(105,220,145,.17f,160,1),
    COLLECT(180,660,1100,.22f,70,2),
    REMOVE(100,420,190,.18f,110,1),
    WAVE(330,260,520,.22f,600,3),
    BOSS(410,125,240,.25f,900,4),
    SHOT(90,510,310,.19f,95,1),
    IMPACT(85,170,95,.23f,90,1),
    ARMOR_HIT(105,960,470,.20f,110,2),
    ARMOR_BREAK(230,730,180,.28f,240,4),
    BOT_DOWN(185,350,105,.24f,150,2),
    FIGHTER_DOWN(230,310,130,.23f,180,3),
    STAR_READY(160,520,790,.16f,170,1),
    BLAST(320,135,48,.32f,300,5),
    SWEEP(450,90,270,.28f,450,5),
    BOSS_CHARGE(450,130,320,.24f,600,4),
    BOSS_PULSE(280,380,85,.28f,350,5),
    BOSS_DOWN(620,220,48,.29f,750,6),
    WAVE_CLEAR(240,390,660,.20f,400,3);

    final int durationMs, startHz, endHz, minGapMs, priority;
    final float amplitude;
    CvsSoundCue(int durationMs,int startHz,int endHz,float amplitude,int minGapMs,int priority) {
        this.durationMs=durationMs;this.startHz=startHz;this.endHz=endHz;
        this.amplitude=amplitude;this.minGapMs=minGapMs;this.priority=priority;
    }
}
