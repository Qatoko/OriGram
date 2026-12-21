package org.telegram.ui.minigames;

/** Small deterministic ambient clock; independent of combat and wall-clock time. */
final class FvsAmbientMotion {
    private static final float PERIOD=120f;
    private float elapsed;
    float time(){return elapsed;}
    void step(float dt){
        if(!(dt>0)||!Float.isFinite(dt))return;
        elapsed=(elapsed+Math.min(.1f,dt))%PERIOD;
    }
    static float phase(float time,float period,float offset){
        float v=time/period+offset;
        return v-(float)Math.floor(v);
    }
    static float sway(float time,float offset){
        // 4 and 6 second cycles both join continuously at the clock wrap.
        return .72f*(float)Math.sin(time*Math.PI/2+offset)
                +.28f*(float)Math.sin(time*Math.PI/3+offset*2);
    }
    static float fade(float phase){
        return Math.max(0,Math.min(1,Math.min(phase*8,(1-phase)*8)));
    }
}
