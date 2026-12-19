package org.telegram.ui.minigames;

/** Shared state for a fictional, multi-lane boss encounter. */
final class CvsBossState {
    static final String DISPLAY_NAME = "MIN";
    static final int MAX_HP = 6000;
    static final float X = CvsBoardGeometry.COLS+.5f;
    static final float WARNING_DURATION = 2.4f, DEATH_DURATION = 1.6f;
    boolean finalBoss;
    int maxHp(){return finalBoss?9000:MAX_HP;}
    boolean active, defeated;
    float hp, attackTimer, spawnTimer, warningTime, hitAge, deathAge, pulseAge;
    int phase, warningLane = -1, pulseLane = -1, nextLane, reinforcementLane;
    float entranceAge, phaseAge, summonAge;
    int summonLane = -1;
    void advanceVisuals(float dt) {
        entranceAge = Math.min(99, entranceAge + dt);
        phaseAge = Math.min(99, phaseAge + dt);
        summonAge = Math.min(99, summonAge + dt);
    }

    void updatePhase() {
        int next = hp <= maxHp() * .30f ? 3 : hp <= maxHp() * .65f ? 2 : 1;
        if (phase != next) { phase = next; phaseAge = 0; }
    }

    int pulseDamage() { return phase==3?35:phase==2?25:18; }
    float pulseJam() { return phase==3?6f:phase==2?5f:4f; }

    void start() {
        active = true;
        hp = maxHp();
        phase = 1;
        attackTimer = 5f;
        spawnTimer = 3f;
        warningLane = pulseLane = -1;
        hitAge = pulseAge = phaseAge = summonAge = 99;
        entranceAge = 0;
        summonLane = -1;
        deathAge = 0;
        nextLane = reinforcementLane = 0;
    }
}
