package org.telegram.ui.minigames;

/** Outcome is fixed before the result UI opens. Only foreground simulation
 * time counts, so pausing or leaving the Activity cannot complete this delay. */
final class CvsFinishDelay {
    static final float DURATION=2.5f;
    private float elapsed;
    void step(float dt){if(Float.isFinite(dt)&&dt>0&&dt<=.1f)elapsed=Math.min(DURATION,elapsed+dt);}
    boolean ready(){return elapsed>=DURATION-.0001f;}
}
