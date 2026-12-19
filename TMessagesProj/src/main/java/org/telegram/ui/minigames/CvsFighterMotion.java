package org.telegram.ui.minigames;

/** Cosmetic envelopes. A cell becomes available immediately on death;
 * the old portrait is only a short-lived visual, not a second defender. */
final class CvsFighterMotion {
    static final float DEATH_DURATION = .60f;
    private CvsFighterMotion() {}
    static float entrance(float age) { return CvsSkeleton.ease(age / .24f); }
    static float recoil(float age) { return 1f - CvsSkeleton.ease(age / .20f); }
    static float death(float age) { return CvsSkeleton.ease(age / DEATH_DURATION); }
    static float opacity(float age) { return 1f - CvsSkeleton.ease((age - .12f) / .48f); }
    static float action(CvsBattleModel.Kind kind, float age) {
        float duration;
        switch (kind) {
            case FLOODER: duration = .20f; break;
            case BLOGGER: duration = .60f; break;
            case STICKER: duration = .38f; break;
            case VOICE: duration = .35f; break;
            case SILENT: duration = .48f; break;
            default: duration = .28f;
        }
        return 1f - CvsSkeleton.ease(age / duration);
    }
    static float fuse(float timer) { return 1f - CvsSkeleton.clamp01(timer / .75f); }
}
