package org.telegram.ui.minigames;

/** Per-battle cooldown. Only fixed simulation steps advance the timer. */
final class CvsAbilityState {
    private int rank;
    private float remaining;
    static float durationAt(int rank){return rank<=0?0:2+2*Math.min(3,rank);}
    static float cooldownAt(int rank){return rank<=0?0:50-5*Math.min(3,rank);}
    void configure(int rank){this.rank=Math.max(0,Math.min(3,rank));remaining=cooldownAt(this.rank);}
    boolean owned(){return rank>0;}
    boolean ready(){return owned()&&remaining<=0;}
    float duration(){return durationAt(rank);}
    float cooldown(){return cooldownAt(rank);}
    float remaining(){return remaining;}
    void activate(){if(ready())remaining=cooldown();}
    void step(float dt){if(dt>0&&dt<=.1f)remaining=Math.max(0,remaining-dt);}
}
