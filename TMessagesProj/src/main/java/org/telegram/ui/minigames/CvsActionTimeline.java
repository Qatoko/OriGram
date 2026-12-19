package org.telegram.ui.minigames;

/** Stateless sampling of one-shot animation clips. Durations are in simulation seconds.
 * Effects and poses can be sampled at arbitrary render times, without firing events twice. */
final class CvsActionTimeline {
    static final float ATTACK_START = 4.5f;
    static final float ATTACK_RELEASE = 4.85f;
    static final float ATTACK_END = 5.2f;
    static final float HIT_START = 6.65f;
    static final float HIT_END = 7.03f;
    static final float DEATH_START = 8.5f;
    static final float DEATH_END = 9.35f;

    private CvsActionTimeline() {}

    static float progress(float elapsed, float duration) {
        return CvsSkeleton.clamp01(elapsed / duration);
    }

    /** Signed wind-up and strike, followed by recovery to the original pose. */
    static float attack(float t) {
        if (t <= ATTACK_START || t >= ATTACK_END) return 0f;
        if (t < 4.72f) return -.38f * CvsSkeleton.ease(progress(t - ATTACK_START, .22f));
        if (t < ATTACK_RELEASE) return CvsSkeleton.lerp(-.38f, 1f,
                CvsSkeleton.ease(progress(t - 4.72f, ATTACK_RELEASE - 4.72f)));
        return 1f - CvsSkeleton.ease(progress(t - ATTACK_RELEASE, ATTACK_END - ATTACK_RELEASE));
    }

    static float hit(float t) {
        if (t <= HIT_START || t >= HIT_END) return 0f;
        if (t < HIT_START + .065f) return CvsSkeleton.ease(progress(t - HIT_START, .065f));
        return 1f - CvsSkeleton.ease(progress(t - HIT_START - .065f, HIT_END - HIT_START - .065f));
    }

    static float flash(float t) {
        return t < HIT_START ? 0f : 1f - CvsSkeleton.ease(progress(t - HIT_START, .15f));
    }

    static float fall(float t) {
        return CvsSkeleton.ease(progress(t - DEATH_START, DEATH_END - DEATH_START));
    }

    static float deathOpacity(float t) {
        return 1f - CvsSkeleton.ease(progress(t - DEATH_END, .42f));
    }

    static float effectAge(float time, float start, float duration) {
        float age = (time - start) / duration;
        return age >= 0f && age < 1f ? age : -1f;
    }
}
