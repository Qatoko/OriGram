package org.telegram.ui.minigames;

/** Pure visual trajectories. No changes to damage, collision or combat time. */
final class FvsDamageMotion {
    private FvsDamageMotion(){}
    private static float clamp(float x){return Math.max(0,Math.min(1,x));}
    static float smooth(float x){float t=clamp(x);return t*t*(3-2*t);}
    static float mass(FvsUnit unit,int part){
        switch(unit){
            case MOTH:return .42f;
            case SHARD:case MULTIACCOUNT:case PAPERWORK:return .68f;
            case GLUTTON:case ISOLATOR:case CENSOR:return 1.65f;
            case RELAY:case REPAIR:case CONDUCTOR:return part==0?1.30f:.85f;
            default:return 1;
        }
    }
    static float detachX(FvsUnit unit,int part,float progress){
        float t=clamp(progress),side=part==0?-1:1;
        return side*(28+12/mass(unit,part))*(1-(1-t)*(1-t));
    }
    static float detachY(FvsUnit unit,int part,float progress,float anchorY){
        float t=clamp(progress),weight=mass(unit,part);
        float fall=Math.max(0,-anchorY-6)*t*t;
        return fall-(12+6/weight)*(float)Math.sin(Math.PI*t);
    }
    static float detachAngle(FvsUnit unit,int part,float progress){
        float t=clamp(progress);
        return (part==0?-1:1)*(105+55/mass(unit,part))*t;
    }
    static float collapse(float progress){return smooth((progress-.06f)/.66f);}
    static float landing(float progress){return smooth((progress-.10f)/.48f);}
    static float shutdown(float progress){return smooth(progress/.60f);}
    static float bodyOpacity(FvsMotion.Death type,float progress){
        return type==FvsMotion.Death.SHATTER?1-smooth((progress-.06f)/.59f):1-smooth((progress-.68f)/.32f);
    }
}
