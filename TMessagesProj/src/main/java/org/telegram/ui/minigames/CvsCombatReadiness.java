package org.telegram.ui.minigames;

/** Startup and target acquisition run independently of the weapon reload. */
final class CvsCombatReadiness {
    static final float LOST_TARGET_GRACE=.7f;
    private float setup,setupTotal,aim,aimTotal,absence,reaction;
    private boolean tracking;
    static boolean isShooter(CvsBattleModel.Kind k){
        return k.damage>0&&k!=CvsBattleModel.Kind.MINE&&k!=CvsBattleModel.Kind.ARGUMENT;
    }
    static float setupTime(CvsBattleModel.Kind k){
        switch(k){
            case FLOODER:return .35f;
            case WRITER:return .55f;
            case REACTOR:case MODERATOR:return .65f;
            case REPOSTER:case VOICE:return .8f;
            case STICKER:return 1.05f;
            case SILENT:case PIERCER:return 1.15f;
            default:return 0;
        }
    }
    static float reactionTime(CvsBattleModel.Kind k){
        switch(k){
            case FLOODER:return .20f;
            case WRITER:return .35f;
            case REACTOR:case MODERATOR:return .45f;
            case VOICE:case REPOSTER:return .55f;
            case STICKER:return .70f;
            case SILENT:case PIERCER:return .85f;
            default:return 0;
        }
    }
    void reset(CvsBattleModel.Kind kind,float variation,boolean newlyPlaced){
        float factor=Math.max(.85f,Math.min(1.15f,variation));
        setupTotal=setupTime(kind)*factor;setup=newlyPlaced?setupTotal:0;
        reaction=reactionTime(kind)*factor;
        aim=aimTotal=absence=0;tracking=false;
    }
    boolean step(boolean target,float dt){
        setup=Math.max(0,setup-dt);
        if(!target){
            absence+=dt;
            if(absence>=LOST_TARGET_GRACE){tracking=false;aim=aimTotal=0;}
            return false;
        }
        absence=0;
        if(!tracking){tracking=true;aim=aimTotal=reaction;}
        // Acquisition overlaps setup; neither repeats for successive shots.
        aim=Math.max(0,aim-dt);
        return setup<=0&&aim<=0;
    }
    float preparing(){
        float a=setupTotal>0?setup/setupTotal:0,b=aimTotal>0?aim/aimTotal:0;
        return Math.max(a,b);
    }
}
