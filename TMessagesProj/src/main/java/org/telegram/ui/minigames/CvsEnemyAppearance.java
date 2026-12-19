package org.telegram.ui.minigames;

/** Immutable art proportions and palette. Simulation scale/hitboxes are independent. */
enum CvsEnemyAppearance {
    SPAM(0xff75434b, 0xffc27074, 0xffe6aaa1, 0xffffd477, 1f, 1f),
    SCAM(0xff344b58, 0xff67818b, 0xffc4cbd0, 0xffe4bd8e, .82f, .9f),
    FLOOD(0xff805235, 0xffc58b4f, 0xfff0bc79, 0xfff9dfb0, .78f, .82f),
    AD(0xff726039, 0xffb7a16a, 0xffe6ca82, 0xffffe7a5, 1.65f, 1.35f),
    PREMIUM(0xff51476e, 0xff8e80ba, 0xffc0afe9, 0xffeadbff, 1.15f, 1.1f),
    THIEF(0xff3f655e, 0xff6fa79a, 0xffa5d4c3, 0xffffd477, .94f, .83f),
    CHANNEL(0xff3e5775, 0xff7694b7, 0xffabc8e2, 0xffd5efff, 1.12f, 1.13f),
    GHOST(0xff536578, 0xff92a6b8, 0xffc8d7e1, 0xffedf5f8, .83f, .75f),
    GIANT(0xff34475d, 0xff597897, 0xff9ec2db, 0xfff0a76c, 1.78f, 1.45f),
    BAIT(0xff713b67,0xffcf78b4,0xfff1b3dc,0xffffd6ed,.92f,.72f),
    DIGGER(0xff4b4339,0xffa38b67,0xffe0c49b,0xffedb760,1.25f,1.15f);

    final int dark, body, light, accent;
    final float torsoWidth, limbWidth;
    CvsEnemyAppearance(int dark, int body, int light, int accent, float torsoWidth, float limbWidth) {
        this.dark = dark; this.body = body; this.light = light; this.accent = accent;
        this.torsoWidth = torsoWidth; this.limbWidth = limbWidth;
    }

    static CvsEnemyAppearance forKind(CvsBattleModel.EnemyKind kind) {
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
}
