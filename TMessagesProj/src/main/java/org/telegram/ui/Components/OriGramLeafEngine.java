package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;
import java.util.Random;

/** Bounded, shared screen-space leaf simulation, rendered on the weather clock. */
public final class OriGramLeafEngine {
    private static final String[] KEYS = {"enabled", "accumulate", "touch", "media", "motion"};
    private static final boolean[] options = {false, true, true, false, true};
    private static final String[] VALUE_KEYS = {"density", "wind", "size", "opacity"};
    private static final int[] values = {50, 30, 30, 60};
    private static boolean loaded;
    private static int types = 1, palette = 4;
    private static final int MAX = 96;
    private static final Leaf[] leaves = new Leaf[MAX];
    private static int count, width, height, originX, originY;
    private static final int[] location = new int[2];
    private static final android.graphics.Point screen = new android.graphics.Point();
    private static final Random random = new Random();
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path[] shapes = new Path[6];
    private static final Path[] veins = new Path[6];
    private static final Path[] petals = new Path[6];
    private static final int[] PETAL_COLORS = {0xffffe8ef,0xffffd6e5,0xfff8bfd4,0xfff3a9c5,0xfffbe0eb,0xfffff1f5};
    private static final int[][] colors = {
        {0xffcc542e,0xffe99432,0xffe9bd42,0xff9f512e,0xffae6b30},
        {0xff87ba65,0xffb7d77c,0xffe9a1b7,0xffe7c2d0,0xff9fc870},
        {0xff477d3c,0xff72a64a,0xff4b9959,0xff93ad45,0xff619044}
    };
    private static long lastTick, lastFrameSerial = Long.MIN_VALUE;
    private static long fadeStart, fadeDuration = 500L;
    private static float fadeFrom, fadeTo;
    private static boolean seedOnDraw;
    private static final long FADE_IN_MS = 500L, FADE_OUT_MS = 350L;
    // Keep the shared clock alive briefly at zero alpha so the final clear
    // frame reaches every host, even with a reduced weather frame rate.
    private static final long CLEAR_FRAME_MS = 250L;
    private static float elapsed, tiltX, tiltY = 1f, impulseX, impulseY;
    private static final int LEFT=0, RIGHT=1, TOP=2, BOTTOM=3;
    private static float spawnCredit;
    private static final float[] water = new float[6];
    private OriGramLeafEngine() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_leaves", Context.MODE_PRIVATE);
    }
    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i=0;i<options.length;i++) options[i]=p.getBoolean(KEYS[i],options[i]);
        for (int i=0;i<values.length;i++) values[i]=Math.max(0,Math.min(100,p.getInt(VALUE_KEYS[i],values[i])));
        options[2] = true;
        types=p.getInt("types",1)&63; if(types==0)types=1;
        palette=OriGramDecorColors.isDefault(OriGramDecorColors.LEAVES)?3:4;
        loaded=true;
        if (options[0]) {
            fadeTo=1f;
            fadeStart=SystemClock.uptimeMillis();
            seedOnDraw=true;
        }
    }
    public static boolean enabled(){return getOption(0);}

    private static float visibility(long now) {
        float t=Math.max(0f,Math.min(1f,(now-fadeStart)/(float)Math.max(1L,fadeDuration)));
        return fadeFrom+(fadeTo-fadeFrom)*t*t*(3f-2f*t);
    }

    /** Actual drawing lifetime, distinct from the user's saved toggle. */
    public static boolean visible() {
        load();
        long now=SystemClock.uptimeMillis();
        return options[0] || fadeFrom>0f && now-fadeStart<fadeDuration+CLEAR_FRAME_MS;
    }

    private static void clearLeaves() {
        count=0;
        spawnCredit=0f;
        seedOnDraw=false;
        pause();
    }
    public static boolean getOption(int i){load();return options[i];}
    public static void setOption(int i,boolean value){
        load(); if (i == 2 || options[i]==value) return;
        long now=SystemClock.uptimeMillis();
        if(i==0){
            float current=visibility(now);
            // Reverse from the currently displayed opacity without replacing
            // particles when toggled again during the fade.
            if(value && current<=0f) {
                clearLeaves();
                seedOnDraw=true;
            }
            fadeFrom=current;
            fadeTo=value?1f:0f;
            fadeDuration=Math.max(1L,Math.round((value?FADE_IN_MS:FADE_OUT_MS)*Math.abs(fadeTo-fadeFrom)));
            fadeStart=now;
            if(!value) {
                spawnCredit=0f;
                seedOnDraw=false;
                OriGramWeatherAudio.leafMotion(0f);
                if(current<=0f) clearLeaves();
            }
        }
        options[i]=value; prefs().edit().putBoolean(KEYS[i],value).apply();
        if(i==1&&!value) for(int j=0;j<count;j++) leaves[j].rest=false;
        if(i==4&&!value){tiltX=0;tiltY=1;}
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static boolean hasType(int i){load();return (types&(1<<i))!=0;}
    public static void toggleType(int i){
        load(); int next=types^(1<<i); if(next==0)return;
        types=next; prefs().edit().putInt("types",types).apply(); count=0; spawnCredit=0;
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getPalette(){load();return palette;}
    public static void setPalette(int v){load();palette=Math.max(0,Math.min(4,v));prefs().edit().putInt("palette",palette).apply();
        for(int i=0;i<count;i++)leaves[i].color=color(leaves[i].type);OriGramSnowEngine.invalidateWeatherHosts();}
    public static int getValue(int i){load();return values[i];}
    public static void setValue(int i,int v){load();values[i]=Math.max(0,Math.min(100,v));prefs().edit().putInt(VALUE_KEYS[i],values[i]).apply();OriGramSnowEngine.invalidateWeatherHosts();}
    static void pause(){lastTick=0;lastFrameSerial=Long.MIN_VALUE;impulseX=impulseY=0;tiltX=0;tiltY=1;OriGramWeatherAudio.leafMotion(0f);}
    static void tilt(float x,float y){if(enabled()&&getOption(4)){tiltX=x;tiltY=y;}}
    static void shake(float force){
        if(!enabled())return;
        if(count>0) OriGramWeatherAudio.leafShake(Math.min(1f, force / 20f));
        for(int i=0;i<count;i++){Leaf l=leaves[i];if(l.frozen)continue;l.rest=false;float kick=dp(60+Math.min(20,force)*6+random.nextFloat()*60);
            float side=(random.nextFloat()-.5f)*dp(180);
            l.vx=-tiltX*kick-tiltY*side;l.vy=-tiltY*kick+tiltX*side;}
    }
    static void scroll(float dx,float dy){
        if(!enabled()||!getOption(2))return;
        impulseX=clamp(impulseX+dx*3,dp(220));impulseY=clamp(impulseY+dy*2,dp(160));
        if(Math.abs(dy)+Math.abs(dx)>dp(12))for(int i=0;i<count;i++){Leaf l=leaves[i];if(l.rest){l.rest=false;float kick=dp(25+random.nextFloat()*70);l.vx=-tiltX*kick;l.vy=-tiltY*kick;}}
    }
    static void touch(View host,MotionEvent event){
        if(!enabled()||!getOption(2)||width==0)return;
        if(host instanceof android.view.View && !host.isShown())return;
        int action=event.getActionMasked();
        if(action!=MotionEvent.ACTION_DOWN&&action!=MotionEvent.ACTION_MOVE)return;
        float x=OriGramSnowEngine.weatherTouchX(host,event)-originX,y=OriGramSnowEngine.weatherTouchY(host,event)-originY,r=dp(68);
        float touched=0f;
        for(int i=0;i<count;i++){
            Leaf l=leaves[i];float dx=l.x-x,dy=l.y-y,dist=(float)Math.sqrt(dx*dx+dy*dy);
            if(dist>=r || l.frozen)continue;
            touched+=(1-dist/r)*(l.type==4?.45f:1f)*(1f-.85f*l.immersion);
            float kick=(1-dist/r)*dp(115)*(1f-.65f*l.moisture),safe=Math.max(dp(4),dist);
            l.vx=clamp(l.vx+dx/safe*kick,dp(240));l.vy=clamp(l.vy+dy/safe*kick-tiltY*dp(20),dp(180));l.vx=clamp(l.vx-tiltX*dp(20),dp(240));l.rest=false;
        }
        if(touched>.08f) OriGramWeatherAudio.leafTouch(Math.min(1f,touched/3f),x/Math.max(1f,width));
    }
    private static float dp(float v){return AndroidUtilities.dp(v);}
    private static float clamp(float x,float max){return Math.max(-max,Math.min(max,x));}
    private static final class Leaf{
        float x,y,vx,vy,angle,spin,phase,size,age,restAge,depth,floatAge;
        float moisture, saturationRate, sinkThreshold, immersion, sinkAge, bottomAge, opacityFactor;
        int type,color,petal,edge;final int colorSeed=random.nextInt();boolean rest,floating,frozen,sinking;
    }
    private static int color(int type){
        if(palette==4)return OriGramDecorColors.color(OriGramDecorColors.LEAVES);
        if(type==4)return PETAL_COLORS[random.nextInt(PETAL_COLORS.length)];
        int[] p=colors[palette==3?random.nextInt(3):palette];
        return p[random.nextInt(p.length)];
    }
    private static int pickType(){
        int n=random.nextInt(Integer.bitCount(types));
        for(int i=0;i<6;i++)if((types&(1<<i))!=0&&n--==0)return i;
        return 0;
    }
    private static void spawn(boolean spread){
        if(count==MAX)return;
        Leaf l=leaves[count];if(l==null)leaves[count]=l=new Leaf();count++;
        l.type=pickType();l.petal=random.nextInt(petals.length);l.color=color(l.type);
        l.depth=.55f+random.nextFloat()*.75f;
        l.opacityFactor=.65f+random.nextFloat()*.35f;
        l.size=dp(l.type==4?7+random.nextFloat()*10:9+random.nextFloat()*15)*l.depth;
        l.x=random.nextFloat()*width;l.y=random.nextFloat()*height;
        if(!spread){
            // Inflow is proportional to the projected length of each upwind edge.
            // At a diagonal both upstream edges can supply leaves without a hard switch.
            float margin=l.size*(.55f+values[2]/100f)*.9f;
            float sideWeight=Math.abs(tiltX)*height, verticalWeight=Math.abs(tiltY)*width;
            if(random.nextFloat()*(sideWeight+verticalWeight)<sideWeight){
                l.x=tiltX>0?-margin:width+margin;
            }else{
                l.y=tiltY>=0?-margin:height+margin;
            }
        }
        float initialSpeed=dp(25+random.nextFloat()*25)*l.depth;
        l.vx=tiltX*initialSpeed;l.vy=tiltY*initialSpeed;l.angle=random.nextFloat()*360;
        l.spin=(random.nextFloat()-.5f)*(l.type==4?70:110);l.phase=random.nextFloat()*6.28f;
        l.rest=l.floating=l.frozen=l.sinking=false;
        l.age=l.restAge=l.floatAge=l.moisture=l.immersion=l.sinkAge=l.bottomAge=0f;
        // A little variation in thickness and waxiness prevents every leaf
        // from sinking in unison. Petals absorb water a little faster.
        l.saturationRate=(l.type==4?.105f:.068f)*(.75f+random.nextFloat()*.65f);
        l.sinkThreshold=.73f+random.nextFloat()*.19f;
    }
    private static void remove(int i){Leaf old=leaves[i];leaves[i]=leaves[--count];leaves[count]=old;}
    private static float edgeGravity(int edge){
        switch(edge){case LEFT:return -tiltX;case RIGHT:return tiltX;case TOP:return -tiltY;default:return tiltY;}
    }
    private static void settle(Leaf l,int edge,float inset){
        l.rest=true;l.edge=edge;l.restAge=0;l.vx=l.vy=0;
        l.x=Math.max(inset,Math.min(width-inset,l.x));
        l.y=Math.max(inset,Math.min(height-inset,l.y));
        switch(edge){case LEFT:l.x=inset;break;case RIGHT:l.x=width-inset;break;case TOP:l.y=inset;break;default:l.y=height-inset;}
        if(l.type==4)l.angle=(edge==LEFT||edge==RIGHT?0:90)+(random.nextBoolean()?0:180)+(random.nextFloat()-.5f)*70;
    }
    private static void slideResting(Leaf l,float dt,float inset){
        // Keep contact on the current wall while gravity points into it or along it.
        // Release naturally when that wall becomes the upper edge.
        if(edgeGravity(l.edge)<-.08f){l.rest=false;l.vx=tiltX*dp(14);l.vy=tiltY*dp(14);return;}
        if(l.edge==LEFT||l.edge==RIGHT){
            l.x=l.edge==LEFT?inset:width-inset;
            l.y+=tiltY*dp(26)*dt;
            if(l.y<=inset&&tiltY<0){l.y=inset;l.edge=TOP;}
            else if(l.y>=height-inset&&tiltY>0){l.y=height-inset;l.edge=BOTTOM;}
        }else{
            l.y=l.edge==TOP?inset:height-inset;
            l.x+=tiltX*dp(26)*dt;
            if(l.x<=inset&&tiltX<0){l.x=inset;l.edge=LEFT;}
            else if(l.x>=width-inset&&tiltX>0){l.x=width-inset;l.edge=RIGHT;}
        }
        l.x=Math.max(inset,Math.min(width-inset,l.x));
        l.y=Math.max(inset,Math.min(height-inset,l.y));
    }
    private static void advance(long now, View host, float offsetX, float offsetY, boolean waterVisible, boolean frostVisible){
        if(lastTick==0){lastTick=now;return;}
        if(now==lastTick)return;
        float dt=Math.min(.05f,Math.max(0,now-lastTick)/1000f);lastTick=now;elapsed+=dt;
        // No synthetic wind: lateral drift follows the device's gravity vector.
        float breeze=tiltX*dp(75);
        float rain=OriGramFloodEngine.activeRainStrength();
        int target=values[0]==0?0:4+values[0]*52/100;
        if(target==0){count=0;spawnCredit=0;OriGramWeatherAudio.leafMotion(0f);return;}
        int flying=0;for(int i=0;i<count;i++)if(!leaves[i].rest&&!leaves[i].floating&&!leaves[i].frozen)flying++;
        if(options[0]){
            spawnCredit=Math.min(3f,spawnCredit+dt*(2+values[0]*.15f));
            while(spawnCredit>=1&&flying<target&&count<MAX){spawn(false);spawnCredit--;flying++;}
        }
        for(int i=count-1;i>=0;i--){
            Leaf l=leaves[i];l.age+=dt;
            float radius=l.size*(.55f+values[2]/100f);
            boolean solid = frostVisible && OriGramFrostEngine.solidAt(host, l.x+originX, l.y+originY);
            if(l.frozen){
                if(solid)continue;
                l.frozen=false;
            }
            boolean wet = waterVisible && OriGramFloodEngine.leafSurface(host, l.x+offsetX, l.y+offsetY, water);
            // Rain moistens exposed leaves slowly; water contact saturates them
            // much more quickly. Frozen leaves keep their current state.
            if(rain>0f && !l.floating) l.moisture=Math.min(1f,l.moisture+dt*.014f*rain);
            else if(!l.floating && (!wet || water[0]<-radius*.18f))
                l.moisture=Math.max(0f,l.moisture-dt*.017f);
            if(l.floating && !wet){
                // A different drawing host may temporarily have no geometry.
                // Frozen volume alone must not keep leaves stuck in liquid mode.
                if(waterVisible && OriGramFloodEngine.hasLiquidWater())continue;
                l.floating=l.sinking=false;l.floatAge=l.sinkAge=l.bottomAge=0f;l.rest=false;
            }
            if(wet && (l.floating || water[0]>=-radius*.18f)){
                if(!l.floating){l.floating=true;l.floatAge=0;l.rest=false;}
                l.floatAge+=dt;
                if(solid){l.frozen=true;l.vx=l.vy=0;continue;}
                l.moisture=Math.min(1f,l.moisture+dt*l.saturationRate);
                if(l.moisture>=l.sinkThreshold)l.sinking=true;
                if(l.sinking)l.sinkAge+=dt;
                float nx=water[1],ny=water[2],tx=ny,ty=-nx;
                boolean full=water[4]>.5f, draining=water[5]>.5f;
                float immersionTarget=full?1f:Math.min(1f,.12f+l.moisture*.52f+(l.sinking?l.sinkAge*.6f:0f));
                l.immersion+=(immersionTarget-l.immersion)*Math.min(1f,dt*2.7f);
                float tangent=l.vx*tx+l.vy*ty;
                float targetFlow=(water[3]+breeze*.38f*tx+impulseX*.2f*tx+impulseY*.2f*ty)*(1f-.68f*l.immersion);
                tangent+=(targetFlow-tangent)*Math.min(1f,dt*2.4f);
                // A wet leaf rides lower before losing buoyancy. Once sinking,
                // it slowly travels with gravity instead of remaining pinned
                // to the wave. Full-screen water has no visible free surface.
                float normal=l.vx*nx+l.vy*ny;
                float targetNormal;
                if(l.sinking){
                    float sinkSpeed=dp(12f+22f*l.moisture);
                    targetNormal=full?sinkSpeed:Math.max(-dp(32f),Math.min(sinkSpeed,(radius*.25f+l.sinkAge*sinkSpeed-water[0])*2.4f));
                }else if(full){
                    targetNormal=dp(3f+6f*l.moisture);
                }else{
                    float desiredDepth=radius*(-.12f+.48f*l.moisture);
                    targetNormal=Math.max(-dp(150f),Math.min(dp(150f),(desiredDepth-water[0])*7f));
                }
                normal+=(targetNormal-normal)*Math.min(1f,dt*5f);
                l.vx=tx*tangent+nx*normal;l.vy=ty*tangent+ny*normal;
                l.x+=l.vx*dt;l.y+=l.vy*dt;
                float inset=radius*.25f;
                float boundedX=Math.max(inset,Math.min(width-inset,l.x));
                float boundedY=Math.max(inset,Math.min(height-inset,l.y));
                boolean atBottom=(Math.abs(boundedX-l.x)>.01f&&Math.signum(l.x-boundedX)==Math.signum(nx))
                        ||(Math.abs(boundedY-l.y)>.01f&&Math.signum(l.y-boundedY)==Math.signum(ny));
                l.x=boundedX;l.y=boundedY;
                if(l.sinking && atBottom)l.bottomAge+=dt;
                else l.bottomAge=Math.max(0f,l.bottomAge-dt*.5f);
                float surfaceAngle=(float)Math.toDegrees(Math.atan2(ty,tx))+90f;
                float desired=surfaceAngle+(float)Math.sin(elapsed*1.7f+l.phase)*(18f+25f*l.immersion);
                float delta=(desired-l.angle)%360f;if(delta>180f)delta-=360f;if(delta<-180f)delta+=360f;
                l.angle+=delta*Math.min(1f,dt*(4f-2f*l.immersion));
                // When liquid drains past a leaf, let it fall/settle on the
                // dry glass rather than teleporting it to a remote waterline.
                if(draining&&!full&&OriGramFloodEngine.leafSurface(host,l.x+offsetX,l.y+offsetY,water)
                        &&water[0]<-radius*.8f){
                    l.floating=l.sinking=false;l.floatAge=l.sinkAge=l.bottomAge=0f;l.rest=false;
                }
                if(l.bottomAge>=4f || l.sinkAge>=22f){remove(i);continue;}
                continue;
            }
            l.immersion=Math.max(0f,l.immersion-dt*1.8f);
            if(l.rest){
                l.restAge+=dt;
                if(l.restAge>20||!options[1]){remove(i);continue;}
                slideResting(l,dt,radius*.38f);
                if(l.rest)continue;
            }
            float sway=(float)Math.sin(elapsed*(1.4f+l.depth)+l.phase)*dp(24)*l.depth;
            float gravitySpeed=dp((32+28*l.depth)*(l.type==4?.64f:1f))*(1f+.24f*l.moisture);
            float targetX=tiltX*gravitySpeed+tiltY*sway+impulseX;
            float targetY=tiltY*gravitySpeed-tiltX*sway+impulseY;
            l.vx+=(targetX-l.vx)*Math.min(1,dt*1.8f);l.vy+=(targetY-l.vy)*Math.min(1,dt*2);
            l.x+=l.vx*dt;l.y+=l.vy*dt;l.angle+=l.spin*dt;
            if(options[1]){
                float inset=radius*.38f;
                // The inlet is never a resting surface. Require movement toward a
                // wall as well as a nontrivial outward gravity component.
                if(l.x<=inset&&l.vx<0&&tiltX<-.08f)settle(l,LEFT,inset);
                else if(l.x>=width-inset&&l.vx>0&&tiltX>.08f)settle(l,RIGHT,inset);
                else if(l.y<=inset&&l.vy<0&&tiltY<-.08f)settle(l,TOP,inset);
                else if(l.y>=height-inset&&l.vy>0&&tiltY>.08f)settle(l,BOTTOM,inset);
            }
            if(!l.rest&&(l.x<-radius*2||l.x>width+radius*2||l.y<-radius*2||l.y>height+radius*2))remove(i);
        }
        // Subtract normal falling/sway so a motionless phone does not constantly rustle.
        float movement=0f;
        for(int i=0;i<count;i++){
            Leaf l=leaves[i];if(l.frozen)continue;
            float naturalY=dp((32+28*l.depth)*(l.type==4?.64f:1f));
            float extra=l.rest?(l.edge==LEFT||l.edge==RIGHT?Math.abs(tiltY):Math.abs(tiltX))*dp(26):l.floating?(float)Math.hypot(l.vx,l.vy):
                    Math.max(0f,Math.abs(l.vx)-dp(28)) + Math.max(0f,Math.abs(l.vy-naturalY)-dp(16));
            movement+=Math.min(1f,extra/Math.max(1f,dp(100)))*(l.type==4?.45f:1f)*(1f-.85f*l.immersion);
        }
        OriGramWeatherAudio.leafMotion(options[0]?Math.min(1f,movement/Math.max(4f,count*.38f)):0f);
        impulseX*=Math.max(0,1-dt*4);impulseY*=Math.max(0,1-dt*4);
        // A lower density limits future spawns; already visible leaves finish their flight.
    }
    private static int wetColor(Leaf l){
        float dark=1f-.30f*l.moisture;
        float blend=.25f*l.immersion;
        int r=(int)(((l.color>>16)&255)*dark*(1f-blend)+48f*blend);
        int g=(int)(((l.color>>8)&255)*dark*(1f-blend)+95f*blend);
        int b=(int)((l.color&255)*dark*(1f-blend)+115f*blend);
        return 0xff000000|(r<<16)|(g<<8)|b;
    }
    private static void initShapes(){
        if(shapes[0]!=null)return;
        for(int i=0;i<6;i++){shapes[i]=new Path();veins[i]=new Path();}
        Path p=shapes[0];float[] points={0,-1,.19f,-.46f,.49f,-.7f,.44f,-.24f,.94f,-.39f,.69f,.04f,.93f,.26f,.37f,.46f,.16f,.64f,0,.49f,-.16f,.64f,-.37f,.46f,-.93f,.26f,-.69f,.04f,-.94f,-.39f,-.44f,-.24f,-.49f,-.7f,-.19f,-.46f};
        p.moveTo(points[0],points[1]);for(int i=2;i<points.length;i+=2)p.lineTo(points[i],points[i+1]);p.close();
        p=shapes[1];p.moveTo(0,-1);p.cubicTo(.48f,-1,.6f,-.6f,.37f,-.48f);p.cubicTo(.99f,-.55f,.83f,-.04f,.42f,.02f);p.cubicTo(.9f,.22f,.64f,.57f,.24f,.5f);p.quadTo(.4f,.8f,0,.78f);p.quadTo(-.4f,.8f,-.24f,.5f);p.cubicTo(-.64f,.57f,-.9f,.22f,-.42f,.02f);p.cubicTo(-.83f,-.04f,-.99f,-.55f,-.37f,-.48f);p.cubicTo(-.6f,-.6f,-.48f,-1,0,-1);p.close();
        p=shapes[2];p.moveTo(0,-1);p.lineTo(.18f,-.65f);p.lineTo(.37f,-.62f);p.lineTo(.31f,-.42f);p.lineTo(.58f,-.31f);p.lineTo(.45f,-.12f);p.lineTo(.63f,.05f);p.lineTo(.47f,.22f);p.lineTo(.48f,.42f);p.quadTo(0,1,-.48f,.42f);p.lineTo(-.47f,.22f);p.lineTo(-.63f,.05f);p.lineTo(-.45f,-.12f);p.lineTo(-.58f,-.31f);p.lineTo(-.31f,-.42f);p.lineTo(-.37f,-.62f);p.lineTo(-.18f,-.65f);p.close();
        p=shapes[3];p.moveTo(0,.66f);p.cubicTo(-.2f,.25f,-1,.17f,-.93f,-.45f);p.quadTo(-.65f,-1,-.06f,-.62f);p.lineTo(0,-.43f);p.lineTo(.06f,-.62f);p.quadTo(.65f,-1,.93f,-.45f);p.cubicTo(1,.17f,.2f,.25f,0,.66f);p.close();
        // Cherry petals with rounded lobes, narrow attachment and a shallow notch.
        for(int i=0;i<petals.length;i++){
            Path petal=petals[i]=new Path();
            float w=.76f+(i%3)*.10f, notch=.07f+(i%3)*.045f, skew=(i-2.5f)*.035f;
            petal.moveTo(skew,.88f);
            petal.cubicTo(-.38f,.60f,-w,.10f,-w,-.44f);
            petal.cubicTo(-w,-.89f,-.30f,-1.03f,-.10f,-.88f);
            petal.quadTo(0,-.88f+notch,.10f,-.88f);
            petal.cubicTo(.35f,-1.02f,w,-.86f,w,-.43f);
            petal.cubicTo(w,.10f,.37f,.59f,skew,.88f);
            petal.close();
        }
        shapes[4].set(petals[0]);
        p=shapes[5];p.moveTo(0,-1);p.cubicTo(.35f,-.35f,.48f,.37f,0,1);p.cubicTo(-.48f,.37f,-.35f,-.35f,0,-1);p.close();
        for(int i=0;i<6;i++){p=veins[i];p.moveTo(0,i==3?.94f:.98f);p.lineTo(0,i==3?-.43f:-.76f);if(i==4)continue;for(int j=0;j<3;j++){float y=.38f-j*.32f;float x=i==5?.18f:i==3?.55f:.34f;p.moveTo(0,y);p.lineTo(x,y-.23f);p.moveTo(0,y);p.lineTo(-x,y-.23f);}}
    }
    static void draw(Canvas canvas, View host, float top,float bottom, boolean waterVisible, boolean frostVisible){
        draw(canvas,host,top,bottom,waterVisible,frostVisible,true);
    }
    static void draw(Canvas canvas, View host, float top,float bottom, boolean waterVisible, boolean frostVisible, boolean advanceSimulation){
        if(!visible()||host.getWidth()<=0||bottom<=top)return;
        long now=SystemClock.uptimeMillis();
        float effectAlpha=visibility(now);
        if(!options[0] && effectAlpha<=0f){
            if(count>0)clearLeaves();
            return;
        }
        if(options[0])OriGramFloodEngine.ensureLeafSensor(host);
        OriGramSnowEngine.weatherScreenSize(host, screen);
        int w=screen.x,h=screen.y;
        if(width==0||height==0){
            width=w;height=h;originX=originY=0;count=0;spawnCredit=0;lastTick=0;
            if(options[0])seedOnDraw=true;
        } else if(w!=width||h!=height){
            float sx=w/(float)width,sy=h/(float)height;
            for(int i=0;i<count;i++){Leaf l=leaves[i];l.x*=sx;l.y*=sy;}
            width=w;height=h;
        }
        if(seedOnDraw && options[0]){
            seedOnDraw=false;
            if(values[0]>0)for(int i=0;i<Math.min(12,4+values[0]*52/100);i++)spawn(true);
        }
        OriGramSnowEngine.weatherLocation(host, location);
        initShapes();
        long serial = OriGramSnowEngine.weatherFrameSerial();
        if (advanceSimulation && (lastFrameSerial != serial || lastTick == 0)) {
            lastFrameSerial = serial;
            advance(now, host, originX-location[0], originY-location[1], waterVisible, frostVisible);
        }
        int save=canvas.save();canvas.clipRect(0,top,host.getWidth(),bottom);canvas.translate(originX-location[0],originY-location[1]);
        final float sizeScale = .55f + values[2]/100f;
        final boolean flashing = OriGramStormEngine.flash() > .001f;
        for(int i=0;i<count;i++){
            Leaf l=leaves[i];float scale=l.size*sizeScale;
            float flip=l.frozen?.85f:l.floating?.85f-.20f*l.immersion+.10f*l.immersion*(float)Math.sin(elapsed*1.2f+l.phase):l.rest?1f:.22f+.78f*Math.abs((float)Math.cos(elapsed*(1.3f+l.depth)+l.phase));
            int alpha=l.rest?Math.min(220,Math.max(0,(int)((20-l.restAge)*100))):235;
            float fade=Math.min(1f,Math.min(Math.max(0f,(4f-l.bottomAge)/1.8f),Math.max(0f,(22f-l.sinkAge)/3f)));
            alpha = Math.round(alpha * values[3] / 100f * l.opacityFactor * (1f-.47f*l.immersion) * fade * effectAlpha);
            if (alpha <= 0) continue;
            int leafSave=canvas.save();canvas.translate(l.x,l.y);canvas.rotate(l.angle);canvas.scale(scale*flip*.64f,scale*.64f);
            float lit=flashing ? OriGramStormEngine.lightAt(l.x+originX,l.y+originY)*(1f-.52f*l.immersion) : 0f;
            int baseColor = palette==4?androidx.core.graphics.ColorUtils.blendARGB(OriGramDecorColors.color(OriGramDecorColors.LEAVES,l.colorSeed),0xff000000,l.immersion*.35f):wetColor(l);
            paint.setStyle(Paint.Style.FILL);paint.setColor(flashing ? OriGramStormEngine.litColor(baseColor,lit*.8f) : baseColor);paint.setAlpha(alpha);canvas.drawPath(l.type==4?petals[l.petal]:shapes[l.type],paint);
            if(l.type!=4){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(.045f);paint.setColor(0x664a3824);paint.setAlpha(Math.round(102f*alpha/235f));canvas.drawPath(veins[l.type],paint);}
            canvas.restoreToCount(leafSave);
        }
        canvas.restoreToCount(save);
    }
}
