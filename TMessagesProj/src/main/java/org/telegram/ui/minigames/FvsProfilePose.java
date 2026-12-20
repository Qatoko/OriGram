package org.telegram.ui.minigames;

/** Normalized joint motion, independent of screen, frame rate and renderer. */
final class FvsProfilePose {
    private static final float TAU=(float)(Math.PI*2);
    static float phase(float progress,boolean far){
        float p=progress+(far?.5f:0);return p-(float)Math.floor(p);
    }
    static float footX(float progress,boolean far,float stride){
        float p=phase(progress,far);
        if(p<.5f)return stride*(1-4*p);
        float q=(p-.5f)*2;
        return stride*(-1+2*q*q*(3-2*q));
    }
    static float footLift(float progress,boolean far,float lift){
        float p=phase(progress,far);
        return p<.5f?0:lift*(float)Math.sin((p-.5f)*TAU);
    }
    static float idle(float time){return (float)Math.sin(time*TAU/1.6f);}
    static float bob(float progress){return (float)Math.cos(progress*TAU*2)*1.5f;}
    // Knee is on the forward side of the hip-foot line. No stretching at the joints.
    static float kneeX(float hx,float hy,float fx,float fy,float upper,float lower){
        float dx=fx-hx,dy=fy-hy,d=Math.max(.001f,(float)Math.hypot(dx,dy));
        float r=Math.min(d,upper+lower-.001f);
        float along=(upper*upper-lower*lower+r*r)/(2*r);
        float side=(float)Math.sqrt(Math.max(0,upper*upper-along*along));
        return hx+dx/d*along+dy/d*side;
    }
    static float kneeY(float hx,float hy,float fx,float fy,float upper,float lower){
        float dx=fx-hx,dy=fy-hy,d=Math.max(.001f,(float)Math.hypot(dx,dy));
        float r=Math.min(d,upper+lower-.001f);
        float along=(upper*upper-lower*lower+r*r)/(2*r);
        float side=(float)Math.sqrt(Math.max(0,upper*upper-along*along));
        return hy+dy/d*along-dx/d*side;
    }
}
