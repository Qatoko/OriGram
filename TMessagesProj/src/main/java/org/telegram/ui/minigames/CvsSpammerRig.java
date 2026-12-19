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
        sample(distancePixels, speed, time, attack, hit, fall, CvsEnemyMotion.SPAM);
    }

    void sample(float distancePixels, float speed, float time, float attack, float hit, float fall,
                CvsEnemyMotion motion) {
        float weight = CvsSkeleton.ease(speed);
        float phase = wrap(distancePixels / motion.cycle);
        float swing = (float) Math.sin(phase * 2 * Math.PI);
        float bob = (float) Math.cos(phase * 4 * Math.PI);
        float breath = (float) Math.sin(time * 2 * Math.PI / 2.4);
        upperBody(idle, motion.root + .7f * breath, -2f, breath * 2f, 0f,0f);
        // Positive arm angle moves its hand left. The arm must go left
        // when the same-side foot moves right, and vice versa.
        float nearSwing=motion.armSwing*footTravel(phase,motion);
        float farSwing=motion.armSwing*footTravel(wrap(phase+.5f),motion);
        upperBody(walk, motion.root + motion.bob * bob, motion.lean,
                -motion.headSwing * swing, nearSwing,farSwing);
        CvsSkeleton.blend(idle, walk, weight, mixed);
        solveLeg(FAR_THIGH, FAR_SHIN, FAR_FOOT, 5f, wrap(phase + .5f), weight, -4f, motion);
        solveLeg(NEAR_THIGH, NEAR_SHIN, NEAR_FOOT, -3f, phase, weight, 3f, motion);
        applyAction(attack, hit, fall, motion);
        skeleton.resolve(mixed);
    }

    private void applyAction(float attack, float hit, float fall, CvsEnemyMotion motion) {
        // Additive upper-body layers; leg IK remains independent of attacks.
        mixed.angle[BODY] += motion.bodyStrike * attack + motion.recoil * hit + 14f * fall;
        mixed.angle[HEAD] += (motion == CvsEnemyMotion.CHANNEL ? -18f : 9f) * attack
                + motion.recoil * (17f / 18f) * hit - 12f * fall;
        mixed.angle[NEAR_ARM] += motion.nearStrike * attack - 30f * hit + 38f * fall;
        mixed.angle[NEAR_FOREARM] += motion.nearStrike * (38f / 84f) * attack + 12f * hit - 18f * fall;
        mixed.angle[FAR_ARM] += motion.farStrike * attack - 16f * hit - 26f * fall;
        mixed.angle[FAR_FOREARM] += motion.farStrike * (12f / 32f) * attack - 15f * fall;
        // Windup and impact may straighten the elbow, never bend it backward.
        mixed.angle[NEAR_FOREARM] = Math.max(0f, Math.min(135f,mixed.angle[NEAR_FOREARM]));
        mixed.angle[FAR_FOREARM] = Math.max(0f, Math.min(135f,mixed.angle[FAR_FOREARM]));
    }

    private static void upperBody(CvsSkeleton.Pose pose, float rootY, float lean,
                                  float headAngle, float nearSwing,float farSwing) {
        pose.set(ROOT, 0, rootY, 0);
        pose.set(BODY, 0, 0, lean);
        pose.set(HEAD, 0, -31, headAngle);
        // Both characters' arms face left: positive relative elbow rotation
        // bends the hand toward the front, negative rotation hyperextends it.
        // Match the resting shoulder angles and let the opposite foot drive
        // the swing; relax the elbow on the backward half of the stride.
        pose.set(FAR_ARM, 13, -23, 5 + farSwing);
        pose.set(FAR_FOREARM, 0, 19, 13 + Math.max(0,farSwing*.50f));
        pose.set(NEAR_ARM, -10, -23, 7 + nearSwing);
        pose.set(NEAR_FOREARM, 0, 19, 15 + Math.max(0,nearSwing*.50f));
    }

    static float footTravel(float phase,CvsEnemyMotion motion) {
        if(phase<motion.stance) return -1+2*phase/motion.stance;
        return CvsSkeleton.lerp(1,-1,CvsSkeleton.ease((phase-motion.stance)/(1-motion.stance)));
    }

    private void solveLeg(int thigh, int shin, int foot, float hipX,
                          float phase, float weight, float idleX, CvsEnemyMotion motion) {
        // During stance the foot moves opposite to world travel; swing returns it.
        float stride = motion.cycle * motion.stance;
        float x=footTravel(phase,motion)*stride*.5f;
        float lift=phase<motion.stance?0:motion.lift*(float)Math.sin(Math.PI*(phase-motion.stance)/(1-motion.stance));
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
