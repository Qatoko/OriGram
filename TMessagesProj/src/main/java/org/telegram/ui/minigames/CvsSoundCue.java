package org.telegram.ui.minigames;

/** Short local game sounds, not Telegram notification sounds. */
enum CvsSoundCue {
    SELECT(65,480,620,.18f,65,1),
    PLACE(125,230,390,.26f,90,2),
    REJECT(105,220,145,.17f,160,1),
    COLLECT(320,523,784,.115f,80,2),
    REMOVE(100,420,190,.18f,110,1),
    WAVE(330,260,520,.22f,600,3),
    BOSS(2800,125,240,.26f,3000,6),
    SHOT(90,510,310,.19f,95,1),
    IMPACT(85,170,95,.23f,90,1),
    ARMOR_HIT(105,960,470,.20f,110,2),
    ARMOR_BREAK(230,730,180,.28f,240,4),
    BOT_DOWN(185,350,105,.24f,150,2),
    FIGHTER_DOWN(230,310,130,.23f,180,3),
    STAR_READY(250,392,587,.075f,170,1),
    BLAST(320,135,48,.32f,300,5),
    SWEEP(450,90,270,.28f,450,5),
    BOSS_CHARGE(450,130,320,.24f,600,4),
    BOSS_PULSE(280,380,85,.28f,350,5),
    BOSS_DOWN(620,220,48,.29f,750,6),
    WAVE_CLEAR(240,390,660,.20f,400,3),
    FLOODER_SHOT(70,760,480,.15f,100,1),
    VOICE_WAVE(245,165,245,.22f,170,2),
    STICKER_THROW(155,350,930,.17f,140,1),
    STICKER_LAND(125,210,90,.22f,120,2),
    MODERATOR_SHOT(185,1100,650,.16f,150,1),
    REPOSTER_SHOT(150,460,680,.17f,140,1),
    SILENT_SHOT(200,150,65,.24f,170,2),
    REACTOR_SHOT(140,650,430,.18f,120,1),
    REACTOR_CHAIN(120,920,1300,.16f,140,2),
    SHIELD_HIT(105,340,155,.20f,150,2),
    SPAM_STRIKE(90,180,120,.18f,140,1),
    SCAM_REVEAL(210,850,170,.20f,350,3),
    SCAM_STRIKE(110,390,150,.19f,150,1),
    FLOOD_JAM(170,680,340,.17f,180,2),
    AD_STRIKE(150,100,55,.24f,170,2),
    PREMIUM_STRIKE(140,570,230,.22f,170,2),
    THIEF_STRIKE(95,460,190,.17f,150,1),
    THIEF_STEAL(205,1050,250,.20f,250,3),
    CHANNEL_STRIKE(185,220,170,.20f,180,2),
    CHANNEL_SUMMON(260,240,470,.20f,350,3),
    GHOST_STRIKE(185,440,185,.17f,180,1),
    GHOST_PHASE(220,780,360,.15f,420,2),
    GIANT_STRIKE(290,115,42,.29f,320,4),
    MINE_POP(260,145,60,.26f,230,4),PIERCE(90,960,230,.16f,115,2),
    HEAL(160,450,710,.15f,220,2),REDIRECT(155,760,350,.16f,180,2),
    BATTERY(136,770,1230,.15f,65,4), EYE(160,280,580,.17f,65,4),
    DEFEAT(620,390,95,.43f,1200,7),
    COUNTDOWN(150,520,380,.24f,250,4),
    BATTLE_START(420,320,850,.33f,650,6),
    BAIT_STRIKE(145,740,490,.19f,150,2),
    BAIT_MESSAGE(235,660,990,.19f,300,3),
    DIG_STRIKE(170,145,85,.22f,150,2), DIG_START(460,220,85,.25f,350,4), DIG_EMERGE(300,100,310,.27f,350,4),
    BOT_SPAWN_LIGHT(460,260,115,.12f,180,2),
    BOT_SPAWN_MEDIUM(850,185,85,.15f,260,3),
    BOT_SPAWN_HEAVY(1200,125,55,.18f,450,4),
    BATTERY_DROP(240,340,155,.12f,140,3),
    EYE_DROP(320,270,115,.12f,140,3),
    WIFI_COLLECT(760,440,880,.105f,350,2),
    FIGHTER_HIT(135,135,65,.22f,100,1);

    boolean contact(){return this==IMPACT||this==FIGHTER_HIT||this==ARMOR_HIT||this==ARMOR_BREAK||this==SHIELD_HIT;}
    boolean materialVariants(){return this==IMPACT||this==FIGHTER_HIT;}
    boolean spawn(){return this==BOT_SPAWN_LIGHT||this==BOT_SPAWN_MEDIUM||this==BOT_SPAWN_HEAVY;}
    boolean resourceChime(){return this==COLLECT||this==STAR_READY||this==BATTERY||this==EYE||this==WIFI_COLLECT;}
    boolean resourceEvent(){return resourceChime()||this==BATTERY_DROP||this==EYE_DROP;}
    /** Approximate phone-speaker compensation; not a measured loudness calibration. */
    float playbackGain() {
        if(resourceChime())return 1f;
        float center=(startHz+endHz)*.5f;
        if(center<180)return 1f;
        if(center<350)return .98f;
        if(center<650)return .95f;
        return .90f;
    }

    final int durationMs, startHz, endHz, minGapMs, priority;
    final float amplitude;
    CvsSoundCue(int durationMs,int startHz,int endHz,float amplitude,int minGapMs,int priority) {
        this.durationMs=durationMs;this.startHz=startHz;this.endHz=endHz;
        this.amplitude=amplitude;this.minGapMs=minGapMs;this.priority=priority;
    }
}
