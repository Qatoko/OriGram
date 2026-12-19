package org.telegram.ui.minigames;

/** Cosmetic only: immediate combat eligibility; a hit completes materialization. */
final class CvsSpawnMotion {
    static final float DURATION=.42f;
    private CvsSpawnMotion(){}
    static CvsSoundCue cue(CvsBattleModel.EnemyKind kind){
        switch(kind){
            case GIANT:case AD:return CvsSoundCue.BOT_SPAWN_HEAVY;
            case PREMIUM:case CHANNEL:case DIGGER:return CvsSoundCue.BOT_SPAWN_MEDIUM;
            default:return CvsSoundCue.BOT_SPAWN_LIGHT;
        }
    }
    static float duration(CvsBattleModel.EnemyKind kind){
        return cue(kind).durationMs/1000f;
    }
    static float reveal(float age,boolean interrupted){
        return interrupted?1:CvsSkeleton.ease(age/DURATION);
    }
    static float reveal(CvsBattleModel.EnemyKind kind,float age,boolean interrupted){
        return interrupted?1:CvsSkeleton.ease(age/duration(kind));
    }
    static float glow(float age){
        return 1-CvsSkeleton.ease(age/.65f);
    }
}
