package org.telegram.ui.minigames;

/** Shared state for a fictional, multi-lane boss encounter. */
final class CvsBossState {
    static final String DISPLAY_NAME = "MIN";
    static final int MAX_HP = 2400;
    static final float X = 9.5f;
    boolean active, defeated;
    float hp, attackTimer, spawnTimer, warningTime, hitAge, deathAge, pulseAge;
    int phase, warningLane = -1, pulseLane = -1, nextLane, reinforcementLane;

    void start() {
        active = true;
        hp = MAX_HP;
        phase = 1;
        attackTimer = 5f;
        spawnTimer = 3f;
        warningLane = pulseLane = -1;
        hitAge = pulseAge = 99;
        deathAge = 0;
        nextLane = reinforcementLane = 0;
    }
}
