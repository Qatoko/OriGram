package org.telegram.ui.minigames;

/** Semantic sound routing, independent of Android and rendering.
 * Passive roles have no periodic sound: their real actions provide cues. */
final class CvsCharacterAudio {
    private CvsCharacterAudio() {}
    static CvsSoundCue attack(CvsBattleModel.Kind k) {
        switch(k) {
            case MINE:return CvsSoundCue.MINE_POP;
            case PIERCER:return CvsSoundCue.PIERCE;
            case MEDIC:return CvsSoundCue.HEAL;
            case ROUTER:return CvsSoundCue.REDIRECT;
            case WRITER:return CvsSoundCue.SHOT;
            case FLOODER:return CvsSoundCue.FLOODER_SHOT;
            case VOICE:return CvsSoundCue.VOICE_WAVE;
            case STICKER:return CvsSoundCue.STICKER_THROW;
            case MODERATOR:return CvsSoundCue.MODERATOR_SHOT;
            case REPOSTER:return CvsSoundCue.REPOSTER_SHOT;
            case SILENT:return CvsSoundCue.SILENT_SHOT;
            case REACTOR:return CvsSoundCue.REACTOR_SHOT;
            case BLOGGER:return CvsSoundCue.STAR_READY;
            case ARGUMENT:return CvsSoundCue.BLAST;
            case ADMIN:return CvsSoundCue.SHIELD_HIT;
            default:return null; // Editor's passive boost is intentionally quiet.
        }
    }
    static CvsSoundCue strike(CvsBattleModel.EnemyKind k) {
        switch(k) {
            case SPAM:return CvsSoundCue.SPAM_STRIKE;
            case SCAM:return CvsSoundCue.SCAM_STRIKE;
            case FLOOD:return CvsSoundCue.FLOOD_JAM;
            case AD:return CvsSoundCue.AD_STRIKE;
            case PREMIUM:return CvsSoundCue.PREMIUM_STRIKE;
            case THIEF:return CvsSoundCue.THIEF_STRIKE;
            case CHANNEL:return CvsSoundCue.CHANNEL_STRIKE;
            case GHOST:return CvsSoundCue.GHOST_STRIKE;
            case GIANT:return CvsSoundCue.GIANT_STRIKE;
            case BAIT:return CvsSoundCue.BAIT_STRIKE;
            case DIGGER:return CvsSoundCue.DIG_STRIKE;
            default:return CvsSoundCue.BOSS_PULSE;
        }
    }
}
