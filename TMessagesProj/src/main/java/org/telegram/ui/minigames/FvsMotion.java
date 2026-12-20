package org.telegram.ui.minigames;

/** Renderer-independent playback. One-shot clips finish in idle or a held death pose. */
final class FvsMotion {
    enum Clip {
        IDLE(1.6f,true), MOVE(.98f,true), ACTION(.90f,false), HIT(.38f,false), DEATH(1.25f,false);
        final float duration;final boolean loop;
        Clip(float duration,boolean loop){this.duration=duration;this.loop=loop;}
        String key(){return "fvs_motion_"+name().toLowerCase(java.util.Locale.ROOT);}
    }
    private Clip clip=Clip.IDLE;
    private float age,gaitPhase,gaitWeight;
    float gaitPhase(){return gaitPhase;}
    float gaitWeight(){return gaitWeight;}
    Clip clip(){return clip;}
    float progress(){return Math.min(1,age/clip.duration);}
    float age(){return age;}
    void play(Clip next){
        if(clip==Clip.DEATH&&next!=Clip.DEATH){gaitPhase=0;gaitWeight=0;}
        clip=next;age=0;
    }
    void step(float dt){
        if(!Float.isFinite(dt)||dt<=0)return;
        float target=clip==Clip.MOVE?1:0;
        float change=Math.min(1,dt/(target>gaitWeight?.14f:.18f));
        gaitWeight=target>gaitWeight?Math.min(target,gaitWeight+change):Math.max(target,gaitWeight-change);
        gaitPhase=(gaitPhase+dt*gaitWeight/Clip.MOVE.duration)%1f;
        age+=dt;
        if(clip.loop){age%=clip.duration;return;}
        if(age>=clip.duration){
            if(clip==Clip.DEATH)age=clip.duration;
            else {age=0;clip=Clip.IDLE;}
        }
    }
    static float action(float progress){
        // Wind-up, contact, recovery; the event marker is at 42% of the clip.
        float t=Math.max(0,Math.min(1,progress));
        if(t<.24f)return -.35f*smooth(t/.24f);
        if(t<.42f){float q=(t-.24f)/.18f;return -.35f+1.35f*q*q;}
        return 1-smooth((t-.42f)/.58f);
    }
    private static float smooth(float t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    static float actionTravel(FvsUnit unit){
        switch(unit){
            case GLUTTON:return 7;
            case TROLL:case PARASITE:return 6;
            case MOTH:case MULTIACCOUNT:case SHARD:return 4.5f;
            case CENSOR:case RELAY:case ISOLATOR:case REPAIR:return 1.8f;
            case OBSERVER:case CAPTCHA:case REGULATOR:return 2.2f;
            default:return 3.5f;
        }
    }
    static float actionTilt(FvsUnit unit){
        switch(unit){
            case GLUTTON:case TROLL:return 4.5f;
            case MOTH:case MULTIACCOUNT:return 3.5f;
            case CENSOR:case RELAY:case REPAIR:case ISOLATOR:return .8f;
            case OBSERVER:case CAPTCHA:case REGULATOR:return 1.4f;
            default:return 2.5f;
        }
    }
    static float recoilTravel(FvsUnit unit){
        switch(unit){
            case GLUTTON:case ISOLATOR:case CENSOR:return 3.5f;
            case MOTH:case OBSERVER:case CAPTCHA:return 9;
            case RELAY:case REPAIR:case CONDUCTOR:return 4.5f;
            default:return 6.5f;
        }
    }
    static float recoilTilt(FvsUnit unit){
        switch(unit){
            case GLUTTON:case CENSOR:case ISOLATOR:case REPAIR:return 3;
            case MOTH:case OBSERVER:case CAPTCHA:return 10;
            default:return 6;
        }
    }
    static float hit(float progress){
        float t=Math.max(0,Math.min(1,progress));
        return t<.18f?smooth(t/.18f):1-smooth((t-.18f)/.82f);
    }
    enum Death { COLLAPSE, SHATTER, FALL, SHUTDOWN }
    static Death death(FvsUnit unit){
        switch(unit){
            case SHARD:case MULTIACCOUNT:case CAPTCHA:return Death.SHATTER;
            case MOTH:case OBSERVER:case REGULATOR:return Death.FALL;
            case CENSOR:case RELAY:case REPAIR:case ISOLATOR:case CONDUCTOR:return Death.SHUTDOWN;
            default:return Death.COLLAPSE;
        }
    }
}
