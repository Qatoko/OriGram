package org.telegram.ui.minigames;

/** Sound-only strength: never changes damage, HP or collision. */
final class CvsImpactAudio {
    private CvsImpactAudio(){}
    static float strength(float damage){
        if(!Float.isFinite(damage)||damage<=0)return 0;
        return Math.min(1,(float)Math.sqrt(damage/100f));
    }
    static int tier(float strength){
        return strength<.40f?0:strength<.70f?1:2;
    }
    static float gain(float strength){return .48f+.44f*Math.max(0,Math.min(1,strength));}
    static float rate(float strength){return 1.07f-.23f*Math.max(0,Math.min(1,strength));}
}
