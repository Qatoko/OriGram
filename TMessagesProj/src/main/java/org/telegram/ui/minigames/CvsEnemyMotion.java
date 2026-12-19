package org.telegram.ui.minigames;

/** Cosmetic movement profiles. Distances are local art pixels, angles are degrees.
 * The strike peak remains at the model's actual damage event (.35 seconds). */
enum CvsEnemyMotion {
    SPAM(80, .55f, 11, 1.6f, -39, -8, 28, 3, 84, 32, -16, 18, 84, 0, .22f, .35f),
    SCAM(66, .58f, 8, 1.1f, -39, -5, 16, 5, 100, 12, -22, 24, 76, 2, .24f, .38f),
    FLOOD(44, .48f, 16, 4.1f, -36, -16, 44, 9, 66, 65, -12, 27, 105, 5, .15f, .25f),
    AD(54, .70f, 5, .9f, -39, -10, 9, 2, 65, 60, -26, 9, 65, 0, .29f, .50f),
    PREMIUM(62, .66f, 7, 1.1f, -39, -4, 17, 2, 100, 58, -20, 10, 80, 0, .27f, .43f),
    THIEF(56, .48f, 13, 2.8f, -37, -15, 23, 6, 112, 22, -13, 22, 100, 4, .18f, .30f),
    CHANNEL(60, .62f, 8, 1.8f, -38, -7, 15, 12, 34, 24, -32, 18, 74, 0, .25f, .45f),
    GHOST(72, .55f, 7, 1.4f, -38, -3, 8, 5, 45, 50, -9, 12, 18, 7, .23f, .38f),
    GIANT(96, .72f, 5, 1.2f, -39, -9, 10, 3, 125, 62, -30, 12, 72, 0, .68f, .66f),
    BAIT(58,.54f,8,2.1f,-36,-5,18,8,55,28,-12,16,65,0,.20f,.38f),
    DIGGER(64,.65f,6,1.2f,-39,-7,14,6,70,30,-15,19,78,0,.23f,.40f);

    static final float STRIKE = .35f;
    final float cycle, stance, lift, bob, root, lean, armSwing, headSwing;
    final float nearStrike, farStrike, bodyStrike, recoil, fallAngle, floatHeight, windup, recovery;
    CvsEnemyMotion(float cycle, float stance, float lift, float bob, float root, float lean,
                   float armSwing, float headSwing, float nearStrike, float farStrike,
                   float bodyStrike, float recoil, float fallAngle, float floatHeight,
                   float windup, float recovery) {
        this.cycle = cycle; this.stance = stance; this.lift = lift; this.bob = bob;
        this.root = root; this.lean = lean; this.armSwing = armSwing; this.headSwing = headSwing;
        this.nearStrike = nearStrike; this.farStrike = farStrike; this.bodyStrike = bodyStrike;
        this.recoil = recoil; this.fallAngle = fallAngle; this.floatHeight = floatHeight;
        this.windup = windup; this.recovery = recovery;
    }

    static CvsEnemyMotion forKind(CvsBattleModel.EnemyKind kind) {
        switch (kind) {
            case SCAM: return SCAM;
            case FLOOD: return FLOOD;
            case AD: return AD;
            case PREMIUM: return PREMIUM;
            case THIEF: return THIEF;
            case CHANNEL: return CHANNEL;
            case GHOST: return GHOST;
            case GIANT: return GIANT;
            case BAIT: return BAIT;
            case DIGGER: return DIGGER;
            default: return SPAM;
        }
    }

    float attack(float age, float interval) {
        float strike = this == GIANT ? CvsBattleModel.EnemyKind.GIANT.strikeTime() : STRIKE;
        if (age <= 0 || age >= interval) return 0;
        if (age < windup) return -.38f * CvsSkeleton.ease(age / windup);
        if (age < strike) return CvsSkeleton.lerp(-.38f, 1f,
                CvsSkeleton.ease((age - windup) / (strike - windup)));
        float duration = Math.min(recovery, interval - strike);
        return 1f - CvsSkeleton.ease((age - strike) / Math.max(.001f, duration));
    }

    float bodyLift(float time, float fall) {
        if (this != GHOST) return 0;
        return (3f + floatHeight * (.5f + .5f * (float) Math.sin(time * Math.PI))) * (1f - fall);
    }
}
