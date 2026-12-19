package org.telegram.ui.minigames;

/** First finite test level. Only advances on simulation ticks. */
final class CvsLevel {
    enum Result { RUNNING, WON, LOST }
    static final int WAVES = 4;
    private static final float[] DELAYS = {18f, 9f, 9f, 8f};
    private static final CvsBattleModel.EnemyKind[][] TYPES = {
        {CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.SPAM,
         CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.SPAM},
        {CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.SCAM, CvsBattleModel.EnemyKind.FLOOD,
         CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.THIEF, CvsBattleModel.EnemyKind.SPAM},
        {CvsBattleModel.EnemyKind.AD, CvsBattleModel.EnemyKind.FLOOD, CvsBattleModel.EnemyKind.PREMIUM,
         CvsBattleModel.EnemyKind.SCAM, CvsBattleModel.EnemyKind.GHOST, CvsBattleModel.EnemyKind.SPAM},
        {CvsBattleModel.EnemyKind.CHANNEL, CvsBattleModel.EnemyKind.PREMIUM, CvsBattleModel.EnemyKind.FLOOD,
         CvsBattleModel.EnemyKind.THIEF, CvsBattleModel.EnemyKind.AD, CvsBattleModel.EnemyKind.GHOST,
         CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.FLOOD}
    };
    private static final int[][] LANES = {
        {2, 0, 4, 1, 3}, {1, 3, 0, 4, 2, 1},
        {4, 2, 0, 3, 1, 2}, {2, 2, 2, 0, 4, 1, 3, 3}
    };
    int wave, next;
    float timer = DELAYS[0];
    boolean waitingForClear, bossStarted;
    Result result = Result.RUNNING;

    void advance(CvsBattleModel battle, float dt) {
        if (result != Result.RUNNING) return;
        if (bossStarted) {
            if (battle.boss.defeated && battle.boss.deathAge >= 1.6f && !battle.hasOrdinaryEnemies())
                result = Result.WON;
            return;
        }
        if (waitingForClear) {
            if (battle.hasOrdinaryEnemies()) return;
            waitingForClear = false;
            if (wave == WAVES) {
                bossStarted = battle.startBoss();
                return;
            }
            timer = DELAYS[wave];
            wave++;
            return;
        }
        timer -= dt;
        if (timer > 0) return;
        if (wave == 0) wave = 1;
        if (battle.spawnEnemy(LANES[wave - 1][next], TYPES[wave - 1][next])) {
            next++;
            if (next >= TYPES[wave - 1].length) {
                waitingForClear = true;
                next = 0;
            } else timer = wave == 4 ? .8f : 2.8f;
        } else timer = .35f;
    }

    void lose() { result = Result.LOST; }
}
