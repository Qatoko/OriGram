package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import android.os.SystemClock;
import android.view.View;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;
import java.util.Random;

/** Bounded, silent fireworks on the shared weather clock. All live surfaces
 * paint the same screen-space bursts; no sensor, thread, timer or bitmap of our own. */
public final class OriGramFireworksEngine {
    private static final String[] KEYS = {"enabled", "automatic", "shake"};
    private static final boolean[] DEFAULTS = {false, true, true}, options = DEFAULTS.clone();
    private static final String[] VALUES = {"period", "density", "size", "opacity", "volley", "palette"};
    private static final int[] DEFAULT_VALUES = {6, 40, 100, 65, 4, 3};
    private static final int[] MIN = {2, 20, 50, 20, 2, 0}, MAX = {30, 80, 150, 100, 6, 3};
    private static final int[] values = DEFAULT_VALUES.clone();
    private static final int[][] PALETTES = {
        {0xffff797e, 0xfff9d66d, 0xff77e1ca, 0xffa995ff, 0xff82c8ff, 0xffef9add},
        {0xffffbb65, 0xffffe39c, 0xffff806c},
        {0xff85c9ff, 0xffa999ff, 0xff83e6dc}
    };
    private static final long FLIGHT = 720L, LIFE = 1750L, TOTAL = FLIGHT + LIFE;
    private static final int CAP = 8, PARTICLES = 80;
    private static final Burst[] bursts = new Burst[CAP];
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Random random = new Random();
    private static final int[] location = new int[2];
    private static final Point screen = new Point();
    private static long nextAuto, lastShake;
    private static boolean loaded;
    static { for (int i=0;i<CAP;i++) bursts[i]=new Burst(); }
    private OriGramFireworksEngine() {}
    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_fireworks", Context.MODE_PRIVATE);
    }
    private static void load() {
        if (loaded) return;
        SharedPreferences p=prefs();
        for(int i=0;i<options.length;i++) options[i]=p.getBoolean(KEYS[i],DEFAULTS[i]);
        for(int i=0;i<values.length;i++) values[i]=Math.max(MIN[i],Math.min(MAX[i],p.getInt(VALUES[i],DEFAULT_VALUES[i])));
        loaded=true;
    }
    public static boolean enabled() { return getOption(0); }
    public static boolean shakeEnabled() { return enabled() && getOption(2); }
    public static boolean getOption(int i) { load(); return options[i]; }
    public static void setOption(int i,boolean v) {
        load();
        if(options[i]==v)return;
        options[i]=v; prefs().edit().putBoolean(KEYS[i],v).apply();
        if(i==0){pause(); if(v && options[1]) launch(SystemClock.uptimeMillis());}
        if(i==1)nextAuto=0;
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getValue(int i){load();return values[i];}
    public static void setValue(int i,int v){
        load();v=Math.max(MIN[i],Math.min(MAX[i],v));
        if(values[i]==v)return;
        values[i]=v;prefs().edit().putInt(VALUES[i],v).apply();
        if(i==0)nextAuto=SystemClock.uptimeMillis()+v*1000L;
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static void resetOption(int i){setOption(i,DEFAULTS[i]);}
    public static void resetValue(int i){setValue(i,DEFAULT_VALUES[i]);}
    static void pause(){for(Burst b:bursts)b.start=0;nextAuto=0;lastShake=0;}
    private static final class Burst {
        long start;
        float x,y,origin,scale,opacity;
        int color;
        final float[] dx=new float[PARTICLES],dy=new float[PARTICLES],radius=new float[PARTICLES],brightness=new float[PARTICLES];
        void init(long at){
            start=at;x=.13f+random.nextFloat()*.74f;y=.16f+random.nextFloat()*.48f;
            origin=Math.max(.04f,Math.min(.96f,x+(random.nextFloat()-.5f)*.24f));
            scale=.65f+random.nextFloat()*.65f;
            opacity=.45f+random.nextFloat()*.35f;
            int[] palette=PALETTES[values[5]==3?0:values[5]];color=palette[random.nextInt(palette.length)];
            for(int i=0;i<PARTICLES;i++){
                double angle=i*2.399963229728653+random.nextFloat()*.13;
                float speed=.38f+.62f*(float)Math.sqrt(random.nextFloat());
                dx[i]=(float)Math.cos(angle)*speed;dy[i]=(float)Math.sin(angle)*speed;
                radius[i]=.65f+random.nextFloat()*1.25f;
                brightness[i]=.35f+random.nextFloat()*.65f;
            }
        }
    }
    private static void launch(long at){
        long now=SystemClock.uptimeMillis();
        for(Burst b:bursts)if(b.start==0||now-b.start>TOTAL){b.init(at);return;}
    }
    public static void volley(){
        if(!enabled()||ApplicationLoader.mainInterfacePaused||OriGramSnowEngine.cameraActive())return;
        long now=SystemClock.uptimeMillis();
        for(int i=0;i<values[4];i++)launch(now+i*190L);
        nextAuto=now+values[0]*1000L;
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    static void shake(float force){
        long now=SystemClock.uptimeMillis();
        if(!shakeEnabled()||force<8.5f||lastShake!=0&&now-lastShake<1600L)return;
        lastShake=now;volley();
    }
    static boolean needsFrame(long now){
        if(!enabled())return false;
        if(options[1]&&(nextAuto==0||now>=nextAuto))return true;
        for(Burst b:bursts)if(b.start!=0&&now-b.start<=TOTAL)return true;
        return false;
    }
    private static void advance(long now){
        if(!options[1])return;
        if(nextAuto==0){nextAuto=now+values[0]*1000L;return;}
        if(now>=nextAuto){launch(now);nextAuto=now+values[0]*1000L;}
    }
    static void draw(Canvas canvas, View host, float top,float bottom){
        if(!enabled())return;
        long now=SystemClock.uptimeMillis();advance(now);
        OriGramSnowEngine.weatherScreenSize(host,screen);
        OriGramSnowEngine.weatherLocation(host,location);
        if(screen.x<=0||screen.y<=0)return;
        int save=canvas.save();canvas.clipRect(0,top,host.getWidth(),bottom);
        canvas.translate(-location[0],-location[1]);
        float baseSize=Math.min(screen.x,screen.y)*.24f;
        int accent=OriGramDecorColors.color(OriGramDecorColors.FIREWORKS);
        for(Burst b:bursts){
            long age=now-b.start;
            if(b.start==0||age<0||age>TOTAL)continue;
            float x=b.x*screen.x,y=b.y*screen.y,size=baseSize*b.scale;
            int ink=values[5]==3?accent:b.color;
            if(age<FLIGHT){
                float t=age/(float)FLIGHT;
                float py=screen.y+(y-screen.y)*(1f-(1f-t)*(1f-t));
                float px=b.origin*screen.x+(x-b.origin*screen.x)*t;
                paint.setColor(ink);paint.setAlpha(Math.round(255*b.opacity));
                paint.setStrokeWidth(AndroidUtilities.dpf2(1.2f));paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(px,py,px-(x-b.origin*screen.x)*.04f,Math.min(screen.y,py+AndroidUtilities.dpf2(15)*(1-t*.6f)),paint);
                canvas.drawCircle(px,py,AndroidUtilities.dpf2(1.6f),paint);
            }else{
                float t=(age-FLIGHT)/(float)LIFE;
                float expand=1f-(float)Math.exp(-3.2f*t);
                float fade=(1f-t)*(1f-t);
                for(int i=0;i<values[1];i++){
                    paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(ink,0xffffffff,(i%7)*.035f));
                    paint.setAlpha(Math.round(255*b.opacity*b.brightness[i]*fade));
                    float px=x+b.dx[i]*size*expand,py=y+b.dy[i]*size*expand+size*.24f*t*t;
                    canvas.drawCircle(px,py,AndroidUtilities.dpf2(b.radius[i])*(1f-.4f*t),paint);
                }
            }
        }
        canvas.restoreToCount(save);
    }
    static void drawFrozen(Canvas canvas,float width,float height){
        if(!enabled())return;
        float size=Math.min(width,height)*.16f;
        for(int n=0;n<2;n++){
            int ink=values[5]==3?OriGramDecorColors.color(OriGramDecorColors.FIREWORKS):PALETTES[values[5]][n];
            for(int i=0;i<Math.min(values[1],40);i++){
                paint.setColor(ink);paint.setAlpha(45+(i*29+n*17)%115);
                double angle=i*2.399963229728653;
                float radius=size*(n==0?.85f:1.15f)*(.35f+.65f*((i*17)%19)/18f);
                canvas.drawCircle(width*(n==0?.28f:.73f)+(float)Math.cos(angle)*radius,
                        height*(n==0?.25f:.60f)+(float)Math.sin(angle)*radius,AndroidUtilities.dpf2(.7f+(i%7)*.17f),paint);
            }
        }
    }
}
