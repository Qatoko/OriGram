package org.telegram.ui.minigames;

/** Authorable object placements in scene coordinates, independent of Android rendering. */
final class FvsWorldProps {
    enum Kind { SIGN, BENCH, DUCK, BIN, CRATE, CHIME, BOOK }
    static final class Placement {
        final Kind kind;
        final float x,y,width,height;
        final int tint;
        Placement(Kind kind,float x,float y,float width,float height,int tint){
            this.kind=kind;this.x=x;this.y=y;this.width=width;this.height=height;this.tint=tint;
        }
    }
    private static Placement p(Kind kind,float x,float y,float width,float height,int tint){
        return new Placement(kind,x,y,width,height,tint);
    }
    // Back-to-front; coordinates denote the ground anchor, not the top-left.
    private static final Placement[] CENTER={
        p(Kind.SIGN,115,322,90,116,0xff658a77),
        p(Kind.CHIME,887,323,70,119,0xffa18468),
        p(Kind.BENCH,170,448,154,83,0xff96775f),
        p(Kind.BIN,807,448,74,87,0xff64847e),
        p(Kind.DUCK,934,467,76,58,0xffe6bc62)
    };
    private static final Placement[] FREEDOM={
        p(Kind.SIGN,128,320,100,118,0xff658a77),
        p(Kind.CHIME,878,330,74,118,0xff7c9f8d),
        p(Kind.CRATE,142,448,100,90,0xffa4876d),
        p(Kind.DUCK,864,460,79,64,0xffe6bc62)
    };
    private static final Placement[] SAFETY={
        p(Kind.SIGN,129,320,100,118,0xffa18468),
        p(Kind.CHIME,881,328,74,118,0xffa18468),
        p(Kind.CRATE,151,448,105,90,0xffa4876d),
        p(Kind.BIN,861,458,83,98,0xff73837f)
    };
    private static final Placement[] ALMANAC={
        p(Kind.BENCH,156,432,150,78,0xff96775f),
        p(Kind.BOOK,850,440,108,90,0xff708b9b)
    };
    static Placement[] forZone(FvsWorldCamera.Zone zone){
        switch(zone){
            case FREEDOM:return FREEDOM.clone();
            case SAFETY:return SAFETY.clone();
            case ALMANAC:return ALMANAC.clone();
            default:return CENTER.clone();
        }
    }
    /** Exact underdamped spring integration; time and impulses are bounded. */
    static final class Spring {
        float position,velocity;
        void kick(float impulse){velocity=Math.max(-36,Math.min(36,velocity+impulse));}
        void reset(){position=velocity=0;}
        boolean step(float seconds){
            if(!(seconds>0)||!Float.isFinite(seconds))return active();
            float t=Math.min(seconds,.1f);
            double a=5,b=12,e=Math.exp(-a*t),s=Math.sin(b*t),c=Math.cos(b*t);
            double x=position,v=velocity,q=(v+a*x)/b;
            position=(float)(e*(x*c+q*s));
            velocity=(float)(e*((-a*x+b*q)*c+(-a*q-b*x)*s));
            if(!active()){reset();return false;}
            return true;
        }
        boolean active(){return Math.abs(position)>.002f||Math.abs(velocity)>.025f;}
    }
}
