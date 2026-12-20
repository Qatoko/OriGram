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
    private float age;
    Clip clip(){return clip;}
    float progress(){return Math.min(1,age/clip.duration);}
    float age(){return age;}
    void play(Clip next){clip=next;age=0;}
    void step(float dt){
        if(!Float.isFinite(dt)||dt<=0)return;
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
        return t<.24f?-.35f*t/.24f:t<.42f?-.35f+1.35f*(t-.24f)/.18f:Math.max(0,1-(t-.42f)/.58f);
    }
    static float hit(float progress){
        return (float)Math.sin(Math.PI*Math.min(1,progress))* (1-progress*.55f);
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
