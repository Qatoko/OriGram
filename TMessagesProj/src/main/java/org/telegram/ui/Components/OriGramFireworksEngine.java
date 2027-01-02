package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.os.SystemClock;
import android.view.View;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;
import java.util.Random;

/** Bounded, silent fireworks on the shared weather clock. All live surfaces
 * paint the same screen-space bursts; no sensor, thread, timer or bitmap of our own. */
public final class OriGramFireworksEngine {
    private static final String[] KEYS = {"enabled"};
    private static final boolean[] DEFAULTS = {false}, options = DEFAULTS.clone();
    private static final String[] VALUES = {"period_half_seconds", "density", "size", "opacity", "volley", "palette"};
    private static final int[] DEFAULT_VALUES = {12, 40, 100, 65, 4, 3};
    private static final int[] MIN = {1, 20, 50, 20, 2, 3}, MAX = {60, 80, 150, 100, 6, 3};
    private static final int[] values = DEFAULT_VALUES.clone();
    private static final int[] NATURAL_COLORS = {0xffff797e, 0xfff9d66d, 0xff77e1ca, 0xffa995ff, 0xff82c8ff, 0xffef9add};
    public static final int RARE=0, MEDIUM=1, FREQUENT=2;
    private static int frequency=MEDIUM;
    // Bound the number of simultaneous rockets and sparks even in frequent mode.
    private static final int CAP=12, PARTICLES=64;
    private static final Burst[] bursts = new Burst[CAP];
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path drop = new Path();
    private static final Random random = new Random();
    private static final int[] location = new int[2];
    private static final Point screen = new Point();
    private static final float[] frozenHsv = new float[3];
    private static final float[] frozenX = new float[52], frozenY = new float[52];
    private static long nextAuto;
    private static boolean loaded;
    static {
        for (int i=0;i<CAP;i++) bursts[i]=new Burst();
        for (int i=0;i<frozenX.length;i++) {
            double angle=i*2.399963229728653;
            frozenX[i]=(float)Math.cos(angle);
            frozenY[i]=(float)Math.sin(angle);
        }
    }
    private OriGramFireworksEngine() {}
    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_fireworks", Context.MODE_PRIVATE);
    }
    private static void load() {
        if (loaded) return;
        SharedPreferences p=prefs();
        for(int i=0;i<options.length;i++) options[i]=p.getBoolean(KEYS[i],DEFAULTS[i]);
        for(int i=0;i<values.length;i++) values[i]=Math.max(MIN[i],Math.min(MAX[i],p.getInt(VALUES[i],DEFAULT_VALUES[i])));
        // Migrate the old integer-second preference without changing saved intervals.
        if(!p.contains(VALUES[0])) values[0]=Math.max(MIN[0],Math.min(MAX[0],p.getInt("period",6)*2));
        int oldInterval=values[0];
        int migrated=oldInterval<=3?FREQUENT:oldInterval>=16?RARE:MEDIUM;
        frequency=Math.max(RARE,Math.min(FREQUENT,p.getInt("frequency",migrated)));
        loaded=true;
    }
    public static int getFrequency(){load();return frequency;}
    public static void setFrequency(int value){
        load();value=Math.max(RARE,Math.min(FREQUENT,value));
        frequency=value;
        prefs().edit().putInt("frequency",value).apply();
        nextAuto=SystemClock.uptimeMillis()+intervalMillis();
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static boolean enabled() { return getOption(0); }
    public static boolean getOption(int i) { load(); return options[i]; }
    public static void setOption(int i,boolean v) {
        load();
        if(options[i]==v)return;
        options[i]=v; prefs().edit().putBoolean(KEYS[i],v).apply();
        if(i==0){pause(); if(v) {long now=SystemClock.uptimeMillis();launch(now);nextAuto=now+intervalMillis();}}
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getValue(int i){load();return values[i];}
    public static void setValue(int i,int v){
        load();v=Math.max(MIN[i],Math.min(MAX[i],v));
        if(values[i]==v)return;
        values[i]=v;prefs().edit().putInt(VALUES[i],v).apply();
        if(i==0){prefs().edit().putInt(VALUES[0],v).apply();nextAuto=SystemClock.uptimeMillis()+intervalMillis();}
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static void resetOption(int i){setOption(i,DEFAULTS[i]);}
    public static void resetValue(int i){setValue(i,DEFAULT_VALUES[i]);}
    static void pause(){
        // During a host handoff cancel future cues but let audible bursts decay.
        OriGramWeatherAudio.stopFireworks(enabled());
        for(Burst b:bursts)b.start=0;
        nextAuto=0;
    }
    private static float range(float min,float max){return min+random.nextFloat()*(max-min);}
    private static float clamp(float v,float min,float max){return Math.max(min,Math.min(max,v));}

    private static final class Burst {
        long start, flight, life;
        float x,y,origin,scale,opacity,stretch,gravity,hue,tone;
        int naturalColor,count,cachedBase,cachedMode,ink,colorSeed;
        boolean colorsReady, riseSent, bloomSent;
        int form;
        final float[] dx=new float[PARTICLES],dy=new float[PARTICLES],radius=new float[PARTICLES],
                brightness=new float[PARTICLES],delay=new float[PARTICLES],decay=new float[PARTICLES],
                shimmer=new float[PARTICLES],sparkStart=new float[PARTICLES],
                sparkDuration=new float[PARTICLES],sparkPeriod=new float[PARTICLES];
        final int[] inks=new int[PARTICLES];
        final float[] hsv=new float[3];
        void init(long at){
            start=at;
            x=range(.16f,.84f);y=range(.16f,.55f);
            origin=clamp(x+range(-.17f,.17f),.04f,.96f);
            flight=Math.round(range(1150,1650)*1.25f);life=Math.round(range(1850,2600));
            scale=range(.58f,1.48f);
            opacity=range(.72f,.96f);stretch=range(.85f,1.15f);gravity=range(.25f,.48f);
            hue=range(-9,9);tone=range(-.12f,.18f);
            naturalColor=NATURAL_COLORS[random.nextInt(NATURAL_COLORS.length)];colorSeed=random.nextInt();
            count=Math.min(PARTICLES,Math.round(20+scale*24+range(-5,9)));
            riseSent=bloomSent=false;
            form=random.nextInt(5);
            if(form==4){gravity=.76f;life+=360;stretch=1.04f;}
            float rotation=range(0,6.283185f);
            colorsReady=false;
            for(int i=0;i<count;i++){
                double angle=rotation+i*2.399963229728653+range(-.13f,.13f);
                float speed;
                if(form==0) speed=range(.2f,1f); // dense core with loose outer sparks
                else if(form==1) speed=i%4==0?range(.24f,.55f):range(.70f,1f);
                else if(form==3){
                    // Two concentric rings, with the smaller one opening later.
                    angle=rotation+4*Math.PI*(i/2)/count;
                    speed=(i&1)==0?.96f:.53f;
                }else if(form==4){
                    // Golden willow. Individual trails fan out and sink under gravity.
                    angle=rotation+i*2.399963229728653;
                    speed=range(.68f,1.01f);
                }else speed=range(.34f,1.16f);
                dx[i]=(float)Math.cos(angle)*speed*stretch;
                dy[i]=(float)Math.sin(angle)*speed/stretch;
                radius[i]=range(.72f,1.56f);
                brightness[i]=range(.55f,1f);
                delay[i]=form==3 && (i&1)!=0?.105f:(i%5==0?range(0,.045f):0);
                decay[i]=range(.65f,1f);
                shimmer[i]=range(0,6.283185f);
                // A sparse second layer outlives the fading teardrops. Seed it once
                // per burst so every host draws identical, asynchronous flashes.
                sparkStart[i]=life*(delay[i]+(1-delay[i])*decay[i]*.58f);
                sparkDuration[i]=i%3==0?Math.min(range(700,1300),life-sparkStart[i]):0;
                sparkPeriod[i]=range(150,330);
            }
        }
        long total(){return flight+life;}
        void updateColors(int base,int mode){
            if(colorsReady&&base==cachedBase&&mode==cachedMode)return;
            cachedBase=base;cachedMode=mode;colorsReady=true;
            Color.colorToHSV(base,hsv);
            if(mode==OriGramDecorColors.ACCENT)hsv[0]=(hsv[0]+hue+360f)%360f;
            if(mode!=OriGramDecorColors.CUSTOM)hsv[1]=clamp(hsv[1]-tone*.25f,0,1);
            hsv[2]=clamp(hsv[2]+tone,.12f,1f);
            ink=Color.HSVToColor(hsv);
            for(int i=0;i<count;i++)inks[i]=androidx.core.graphics.ColorUtils.blendARGB(
                    ink,0xffffffff,(i%7)*.055f);
        }
    }
    private static void launch(long at){
        for(Burst b:bursts)if(b.start==0||at-b.start>=b.total()){b.init(at);return;}
    }
    private static long intervalMillis(){
        // Frequent averages 500 ms, rather than a fixed or maximum 500 ms interval.
        if(frequency==FREQUENT)return 400+random.nextInt(201);
        if(frequency==RARE)return 8500+random.nextInt(7001);
        return 2500+random.nextInt(3501);
    }
    static boolean needsFrame(long now){
        if(!enabled())return false;
        if(nextAuto==0||now>=nextAuto)return true;
        for(Burst b:bursts)if(b.start!=0&&now-b.start<b.total())return true;
        return false;
    }
    private static void advance(long now){
        if(nextAuto==0||now>=nextAuto){launch(now);nextAuto=now+intervalMillis();}
    }
    // A single filled silhouette: rounded leading head, tapered trailing tip.
    // Reuse the path and orient it with the particle's instantaneous velocity.
    private static void drawDrop(Canvas canvas,float x,float y,float vx,float vy,float radius,float tail){
        drawDrop(canvas,x,y,vx,vy,radius,tail,0f);
    }

    private static void drawDrop(Canvas canvas,float x,float y,float vx,float vy,float radius,float tail,float round){
        paint.setStyle(Paint.Style.FILL);
        if(round>=1f){
            canvas.drawCircle(x,y,radius,paint);
            return;
        }
        float speed=(float)Math.sqrt(vx*vx+vy*vy);
        if(speed<.001f){vx=0;vy=-1;}else{vx/=speed;vy/=speed;}
        float nx=-vy,ny=vx;
        // Morph the taper and both control handles toward the circular head.
        float rear=tail+(radius-tail)*round;
        float backHandle=tail*.38f+(radius-tail*.38f)*round;
        float frontHandle=radius*round;
        float backSide=radius*(.85f+(4f/3f-.85f)*round);
        float frontSide=radius*(1f+round/3f);
        drop.rewind();
        drop.moveTo(x-vx*rear,y-vy*rear);
        drop.cubicTo(x-vx*backHandle+nx*backSide,y-vy*backHandle+ny*backSide,
                x+vx*frontHandle+nx*frontSide,y+vy*frontHandle+ny*frontSide,x+vx*radius,y+vy*radius);
        drop.cubicTo(x+vx*frontHandle-nx*frontSide,y+vy*frontHandle-ny*frontSide,
                x-vx*backHandle-nx*backSide,y-vy*backHandle-ny*backSide,
                x-vx*rear,y-vy*rear);
        drop.close();
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(drop,paint);
    }

    private static float rise(float t){return t*(2f-t);}

    private static void drawAfterglow(Canvas canvas,Burst b,int i,float elapsed,
                                      float px,float py,float size){
        float duration=b.sparkDuration[i];
        float age=elapsed-b.sparkStart[i];
        if(duration<=0||age<0||age>=duration)return;
        float s=age/duration;
        float envelope=Math.min(1f,s*9f)*(1f-s);
        float pulse=.5f+.5f*(float)Math.cos(b.shimmer[i]+age*6.283185f/b.sparkPeriod[i]);
        pulse*=pulse; pulse*=pulse;
        float intensity=envelope*(.045f+.955f*pulse);
        int alpha=Math.round(255*b.opacity*b.brightness[i]*intensity);
        if(alpha<3)return;
        // A tiny detached ember drifts away from its parent and falls a little faster.
        float drift=size*.045f*s;
        float sx=px-b.dy[i]*drift,sy=py+b.dx[i]*drift+size*.055f*s*s;
        float radius=AndroidUtilities.dpf2(.48f+b.radius[i]*.24f)*(.7f+.3f*pulse);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(b.inks[i]);
        paint.setAlpha(alpha);
        canvas.drawCircle(sx,sy,radius,paint);
    }

    static void draw(Canvas canvas, View host, float top,float bottom){
        if(!enabled())return;
        long now=SystemClock.uptimeMillis();advance(now);
        OriGramSnowEngine.weatherScreenSize(host,screen);
        OriGramSnowEngine.weatherLocation(host,location);
        if(screen.x<=0||screen.y<=0)return;
        int save=canvas.save();canvas.clipRect(0,top,host.getWidth(),bottom);
        canvas.translate(-location[0],-location[1]);
        float baseSize=Math.min(screen.x,screen.y)*.25f*1.18f;
        int mode=OriGramDecorColors.mode(OriGramDecorColors.FIREWORKS);
        for(Burst b:bursts){
            long age=now-b.start;
            if(b.start==0||age<0||age>=b.total())continue;
            // A burst is shared by the foreground and background hosts.
            // Send each cue once, skipping expired phases after a pause.
            if(!b.riseSent){
                b.riseSent=true;
                if(age<175) OriGramWeatherAudio.firework(false,b.origin,b.scale);
            }
            if(age>=b.flight && !b.bloomSent){
                b.bloomSent=true;
                if(age-b.flight<175) OriGramWeatherAudio.firework(true,b.x,b.scale);
            }
            float x=b.x*screen.x,y=b.y*screen.y,size=baseSize*b.scale;
            b.updateColors(mode==OriGramDecorColors.DEFAULT?b.naturalColor:OriGramDecorColors.color(OriGramDecorColors.FIREWORKS,b.colorSeed),mode);
            if(age<b.flight){
                float t=age/(float)b.flight;
                float origin=b.origin*screen.x, height=y-screen.y;
                float px=origin+(x-origin)*rise(t),py=screen.y+height*rise(t);
                float vx=x-origin,vy=height;
                // During the final ascent, the rocket contracts into a round hot core.
                float round=clamp((t-.82f)/.14f,0f,1f);
                round=round*round*(3f-2f*round);
                // The fading exhaust follows the actual ascent, not a rigid line.
                for(int j=3;j>=1;j--){
                    float earlier=t-j*.027f;
                    if(earlier<0)continue;
                    paint.setColor(b.ink);paint.setAlpha(Math.round(100*b.opacity*(1-j*.21f)*(1-t*.6f)*(1-round)));
                    float r=AndroidUtilities.dpf2((1.05f-j*.15f)*1.15f);
                    drawDrop(canvas,origin+(x-origin)*rise(earlier),screen.y+height*rise(earlier),
                            vx,vy,r,AndroidUtilities.dpf2(3.5f*1.15f));
                }
                paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(b.ink,0xffffffff,.28f));
                paint.setAlpha(Math.round(255*b.opacity*(1f-t*.12f)));
                drawDrop(canvas,px,py,vx,vy,AndroidUtilities.dpf2(1.8f*1.15f),
                        AndroidUtilities.dpf2((5f+8f*(1f-t))*1.15f),round);
            }else{
                float t=(age-b.flight)/(float)b.life;
                // A short, soft hot core bridges the rocket and the expanding spark cloud.
                if(t<.075f){
                    float glow=1-t/.075f;
                    paint.setStyle(Paint.Style.FILL);paint.setColor(b.ink);
                    paint.setAlpha(Math.round(48*b.opacity*glow*glow));
                    canvas.drawCircle(x,y,AndroidUtilities.dpf2(3)+size*.055f*(1-glow),paint);
                    paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(b.ink,0xffffffff,.72f));
                    paint.setAlpha(Math.round(210*b.opacity*glow*glow));
                    canvas.drawCircle(x,y,AndroidUtilities.dpf2(2.2f)*glow,paint);
                }
                for(int i=0;i<b.count;i++){
                    if(t<b.delay[i])continue;
                    float p=(t-b.delay[i])/(1-b.delay[i]);
                    float elapsed=age-b.flight;
                    boolean main=p<b.decay[i];
                    boolean afterglow=b.sparkDuration[i]>0&&elapsed>=b.sparkStart[i]
                            &&elapsed<b.sparkStart[i]+b.sparkDuration[i];
                    if(!main&&!afterglow)continue;
                    float expand=1f-(float)Math.exp(-3.1f*p);
                    float px=x+b.dx[i]*size*expand,py=y+b.dy[i]*size*expand+size*b.gravity*p*p;
                    if(main){
                        float rate=3.1f*(1-expand);
                        float f=p/b.decay[i];
                        float fade=1f-f*f;
                        fade*=fade;
                        float flicker=.88f+.12f*(float)Math.sin(b.shimmer[i]+p*22f);
                        paint.setColor(b.inks[i]);
                        paint.setAlpha(Math.round(255*b.opacity*b.brightness[i]*fade*flicker));
                        float vx=b.dx[i]*rate,vy=b.dy[i]*rate+2*b.gravity*p;
                        float r=AndroidUtilities.dpf2(b.radius[i])*(1f-.45f*p);
                        if(b.form==4 && (i&1)==0 && p>.04f){
                            int alpha=paint.getAlpha();
                            for(int j=1;j<=3;j++){
                                float past=p-.013f*j;
                                float extent=1f-(float)Math.exp(-3.1f*past);
                                paint.setAlpha(Math.round(alpha*(.62f-j*.15f)));
                                canvas.drawCircle(x+b.dx[i]*size*extent,
                                        y+b.dy[i]*size*extent+size*b.gravity*past*past,
                                        r*(1f-j*.18f),paint);
                            }
                            paint.setAlpha(alpha);
                        }
                        drawDrop(canvas,px,py,vx,vy,r,r*(2f+1.6f*(1f-p)));
                    }
                    if(afterglow)drawAfterglow(canvas,b,i,elapsed,px,py,size);
                }
            }
        }
        canvas.restoreToCount(save);
    }
    static void drawFrozen(Canvas canvas,float width,float height){
        if(!enabled())return;
        float size=Math.min(width,height)*.21f*1.18f;
        int mode=OriGramDecorColors.mode(OriGramDecorColors.FIREWORKS);
        float[] hsv=frozenHsv;
        for(int n=0;n<2;n++){
            int ink=mode==OriGramDecorColors.DEFAULT?NATURAL_COLORS[n]:OriGramDecorColors.color(OriGramDecorColors.FIREWORKS,n+217);
            if(mode==OriGramDecorColors.ACCENT){
                Color.colorToHSV(ink,hsv);hsv[0]=(hsv[0]+(n==0?-7:7)+360)%360;
                hsv[2]=clamp(hsv[2]+(n==0?.12f:-.10f),.12f,1f);
                ink=Color.HSVToColor(hsv);
            }
            int count=n==0?29:52;
            for(int i=0;i<count;i++){
                paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(ink,0xffffffff,(i%7)*.055f));
                paint.setAlpha(70+(i*29+n*17)%125);
                float radius=size*(n==0?.67f:1.28f)*(.18f+.82f*((i*17)%19)/18f);
                float vx=frozenX[i],vy=frozenY[i];
                float r=AndroidUtilities.dpf2(.7f+(i%7)*.14f);
                drawDrop(canvas,width*(n==0?.28f:.70f)+vx*radius,
                        height*(n==0?.25f:.60f)+vy*radius,vx,vy,r,r*2.4f);
            }
        }
    }
}
