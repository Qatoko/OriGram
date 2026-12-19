package org.telegram.ui.minigames;

/** Stateless visual envelopes, sampled from simulation time. */
final class CvsBossMotion {
    private CvsBossMotion() {}
    static final float ENTRANCE_DURATION=CvsSoundCue.BOSS.durationMs/1000f;
    static float entrance(float age) { return CvsSkeleton.ease((age-.20f)/1.70f); }
    static float startupPort(float age,int lane) {
        float distance=Math.abs(lane-2);
        return CvsSkeleton.ease((age-1.35f-distance*.27f)/.48f);
    }
    static float charge(float remaining) {
        return CvsSkeleton.ease(1 - remaining / CvsBossState.WARNING_DURATION);
    }
    static float pulse(float age) { return 1 - CvsSkeleton.ease(age / .55f); }
    static float summon(float age) { return 1 - CvsSkeleton.ease(age / .65f); }
    static float recoil(float age) { return 1 - CvsSkeleton.ease(age / .18f); }
    static float phaseFlash(float age) { return 1 - CvsSkeleton.ease(age / .8f); }
    static float death(float age) { return CvsSkeleton.ease(age / CvsBossState.DEATH_DURATION); }
    static float opacity(float age) { return 1 - CvsSkeleton.ease((age - .65f) / .95f); }
    static float portOpen(CvsBossState b, int lane) {
        if (!b.active) return 0;
        float value = 0;
        if (b.warningLane == lane) value = .35f + .65f * charge(b.warningTime);
        if (b.pulseLane == lane) value = Math.max(value, pulse(b.pulseAge));
        if (b.summonLane == lane) value = Math.max(value, summon(b.summonAge));
        return CvsSkeleton.clamp01(value);
    }
}
