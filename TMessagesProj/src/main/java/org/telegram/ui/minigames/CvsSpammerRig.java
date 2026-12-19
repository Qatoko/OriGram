package org.telegram.ui.minigames;

/** Side-facing test character, with planted/swing feet solved by two-bone IK.
 * All coordinates are local to the ground contact point. Artwork is replaceable. */
final class CvsSpammerRig {
    static final int ROOT = 0, BODY = 1, HEAD = 2,
            FAR_ARM = 3, FAR_FOREARM = 4, NEAR_ARM = 5, NEAR_FOREARM = 6,
            FAR_THIGH = 7, FAR_SHIN = 8, FAR_FOOT = 9,
            NEAR_THIGH = 10, NEAR_SHIN = 11, NEAR_FOOT = 12;
    static final int COUNT = 13;
    private static final float LEG = 22f;
    private static final float CYCLE_TRAVEL = 80f;
    final CvsSkeleton skeleton = new CvsSkeleton(-1, ROOT, BODY,
            BODY, FAR_ARM, BODY, NEAR_ARM, ROOT, FAR_THIGH, FAR_SHIN,
            ROOT, NEAR_THIGH, NEAR_SHIN);
    private final CvsSkeleton.Pose idle = new CvsSkeleton.Pose(COUNT);
    private final CvsSkeleton.Pose walk = new CvsSkeleton.Pose(COUNT);
    private final CvsSkeleton.Pose mixed = new CvsSkeleton.Pose(COUNT);

    private static float wrap(float x) { return x - (float) Math.floor(x); }

    void sample(float distancePixels, float speed, float time) {
        sample(distancePixels, speed, time, CvsActionTimeline.attack(time),
                CvsActionTimeline.hit(time), CvsActionTimeline.fall(time));
    }

    void sample(float distancePixels, float speed, float time, float attack, float hit, float fall) {
        float weight = CvsSkeleton.ease(speed);
        float phase = wrap(distancePixels / CYCLE_TRAVEL);
        float swing = (float) Math.sin(phase * 2 * Math.PI);
        float bob = (float) Math.cos(phase * 4 * Math.PI);
        float breath = (float) Math.sin(time * 2 * Math.PI / 2.4);
        upperBody(idle, -39f + .7f * breath, -2f, breath * 2f, 0f);
        upperBody(walk, -39f + 1.6f * bob, -8f, -3f * swing, 28f * swing);
        CvsSkeleton.blend(idle, walk, weight, mixed);
        solveLeg(FAR_THIGH, FAR_SHIN, FAR_FOOT, 5f, wrap(phase + .5f), weight, -4f);
        solveLeg(NEAR_THIGH, NEAR_SHIN, NEAR_FOOT, -3f, phase, weight, 3f);
        applyAction(attack, hit, fall);
        skeleton.resolve(mixed);
    }

    private void applyAction(float attack, float hit, float fall) {
        // Additive upper-body layers; leg IK remains independent of attacks.
        mixed.angle[BODY] += -16f * attack + 18f * hit + 14f * fall;
        mixed.angle[HEAD] += 9f * attack + 17f * hit - 12f * fall;
        mixed.angle[NEAR_ARM] += 84f * attack - 30f * hit + 38f * fall;
        mixed.angle[NEAR_FOREARM] += 38f * attack + 12f * hit - 18f * fall;
        mixed.angle[FAR_ARM] += 32f * attack - 16f * hit - 26f * fall;
        mixed.angle[FAR_FOREARM] += 12f * attack - 15f * fall;
    }

    private static void upperBody(CvsSkeleton.Pose pose, float rootY, float lean,
                                  float headAngle, float armSwing) {
        pose.set(ROOT, 0, rootY, 0);
        pose.set(BODY, 0, 0, lean);
        pose.set(HEAD, 0, -31, headAngle);
        pose.set(FAR_ARM, 13, -23, -12 + armSwing);
        pose.set(FAR_FOREARM, 0, 19, -20 - Math.max(0, armSwing * .35f));
        pose.set(NEAR_ARM, -10, -23, 10 - armSwing);
        pose.set(NEAR_FOREARM, 0, 19, -25 - Math.max(0, -armSwing * .35f));
    }

    private void solveLeg(int thigh, int shin, int foot, float hipX,
                          float phase, float weight, float idleX) {
        // First 55% of a step is stance: foot moves backwards relative to
        // the body at approximately the same speed as forward travel.
        float stride = CYCLE_TRAVEL * .55f;
        float x, lift;
        if (phase < .55f) {
            x = -stride * .5f + CYCLE_TRAVEL * phase;
            lift = 0;
        } else {
            float t = (phase - .55f) / .45f;
            x = CvsSkeleton.lerp(stride * .5f, -stride * .5f, CvsSkeleton.ease(t));
            lift = 11f * (float) Math.sin(Math.PI * t);
        }
        float dx = CvsSkeleton.lerp(idleX, x, weight);
        float dy = -4f - mixed.y[ROOT] - lift * weight;
        float d = (float) Math.hypot(dx, dy);
        d = Math.max(.001f, Math.min(2f * LEG - .001f, d));
        double base = Math.atan2(-dx, dy);
        double bend = Math.acos(d / (2f * LEG));
        float a = (float) Math.toDegrees(base + bend);
        float k = (float) Math.toDegrees(-2 * bend);
        mixed.set(thigh, hipX, 0, a);
        mixed.set(shin, 0, LEG, k);
        mixed.set(foot, 0, LEG, -a - k);
    }
}
