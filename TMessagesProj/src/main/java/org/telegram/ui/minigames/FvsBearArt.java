package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared vector art for both bear forms, rolling wheel and abandoned vehicle. */
final class FvsBearArt implements FvsCharacterBackend {
    private static final int INK=0xff333939, RUBBER=0xff343b40, RIM=0xffa4aaa2,
            BODY=0xffcc9960, DARK=0xff8a6045, LIGHT=0xffe6bb86,
            FUR=0xff956b50, MUZZLE=0xffd5aa80, GLASS=0xff9ec8c2;
    static final float THROW_X=48, THROW_Y=-91;
    private static float smooth(float t){t=clamp(t);return t*t*(3-2*t);}
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path(),cabWindow=new Path();
    FvsBearArt(){p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
    private static float clamp(float t){return Float.isFinite(t)?Math.max(0,Math.min(1,t)):0;}
    private void fill(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void stroke(int tint,float width){p.setColor(tint);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);}
    private void oval(Canvas c,float x,float y,float rx,float ry,int tint){
        fill(tint);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);
    }
    private void rounded(Canvas c,float l,float t,float r,float b,float rad,int tint){
        fill(tint);c.drawRoundRect(l,t,r,b,rad,rad,p);stroke(INK,2);c.drawRoundRect(l,t,r,b,rad,rad,p);
    }
    private void path(Canvas c,int tint){fill(tint);c.drawPath(q,p);stroke(INK,2);c.drawPath(q,p);}
    private void line(Canvas c,float x,float y,float xx,float yy,float width,int tint){
        stroke(tint,width);c.drawLine(x,y,xx,yy,p);
    }
    void wheel(Canvas c,float x,float y,float radius,float rotation){
        if(radius<=0)return;
        int n=c.save();c.translate(x,y);c.rotate(rotation);c.scale(radius/17,radius/17);
        oval(c,0,0,17,17,RUBBER);stroke(INK,1.8f);c.drawCircle(0,0,17,p);
        for(int i=0;i<8;i++){
            int s=c.save();c.rotate(i*45);line(c,-2,-15,2,-12,1.9f,0xff666d6b);c.restoreToCount(s);
        }
        oval(c,0,0,10.5f,10.5f,RIM);oval(c,0,0,7.8f,7.8f,0xff747f7c);
        for(int i=0;i<5;i++){
            int s=c.save();c.rotate(i*72);oval(c,0,-6,1.5f,1.5f,0xffd9d5bd);c.restoreToCount(s);
        }
        oval(c,0,0,3.8f,3.8f,INK);oval(c,0,0,2.1f,2.1f,RIM);c.restoreToCount(n);
    }
    private void head(Canvas c,float x,float y,float size,boolean blink){
        int n=c.save();c.translate(x,y);c.scale(size,size);
        oval(c,-13,-13,7,7,FUR);oval(c,11,-14,7,7,FUR);
        oval(c,-13,-13,3.6f,3.6f,DARK);oval(c,11,-14,3.6f,3.6f,DARK);
        oval(c,0,0,20,18,FUR);stroke(INK,2);c.drawOval(-20,-18,20,18,p);
        oval(c,10,7,12,8,MUZZLE);oval(c,20,4,4.7f,3.5f,INK);
        if(blink){line(c,3,-5,9,-5,2,INK);line(c,13,-4,17,-4,1.8f,INK);}
        else{oval(c,6,-6,2.5f,3.8f,INK);oval(c,15,-5,1.8f,3.1f,INK);oval(c,6.6f,-7, .8f,1,0xfff1debb);}
        q.rewind();q.moveTo(20,8);q.quadTo(15,13,9,10);stroke(INK,1.5f);c.drawPath(q,p);
        c.restoreToCount(n);
    }
    private void cabin(Canvas c,boolean driver,boolean wreck,float time,float movement){
        // Paint all interior parts inside the actual window opening. The mask
        // is separate from q, which head() and the other art helpers reuse.
        cabWindow.rewind();
        cabWindow.moveTo(-7,-69);cabWindow.quadTo(-5,-73,0,-73);
        cabWindow.lineTo(23,-73);cabWindow.lineTo(42,-43);
        cabWindow.lineTo(-12,-43);cabWindow.close();
        fill(0xff586c68);c.drawPath(cabWindow,p);
        int inside=c.save();c.clipPath(cabWindow);
        fill(GLASS);c.drawRect(-14,-75,44,-42,p);
        // Seat, headrest, dash and steering column are behind the door sill.
        rounded(c,-10,-65,-1,-43,3,0xff6d6055);
        rounded(c,30,-47,43,-38,3,0xff49544f);
        if(driver){
            float nod=(float)Math.sin(time*10-1.1f)*movement;
            float steer=(float)Math.sin(time*3.2f)*movement;
            oval(c,4,-43,11,13,FUR);
            int h=c.save();c.rotate(nod*3,3,-58);
            head(c,3,-59+nod*.75f,.63f,time%4.3f>4.18f);
            c.restoreToCount(h);
            line(c,9,-45,17,-48,5.4f,DARK);
            line(c,30,-41,24,-47,2.4f,INK);
            int rim=c.save();c.rotate(-24+steer*10,24,-48);
            stroke(INK,2.3f);c.drawOval(20,-55,28,-41,p);
            line(c,24,-54,24,-42,1.3f,INK);
            c.restoreToCount(rim);
            line(c,10,-44,22,-46+steer,5.2f,FUR);
            oval(c,22,-46+steer,3.2f,3.1f,MUZZLE);
            oval(c,26,-50-steer,2.8f,2.8f,FUR);
        }
        // Subtle glass reflection is clipped just like the occupants.
        fill(0x20e5f4dd);q.rewind();q.moveTo(11,-76);q.lineTo(17,-76);
        q.lineTo(0,-40);q.lineTo(-6,-40);q.close();c.drawPath(q,p);
        c.restoreToCount(inside);
        stroke(INK,2.2f);c.drawPath(cabWindow,p);
        // A narrow forward pillar and the sill sit IN FRONT of the interior.
        line(c,27,-66,40,-44,2.8f,wreck?DARK:BODY);
        line(c,-11,-42,42,-42,3.5f,wreck?DARK:BODY);
    }
    private void chassis(Canvas c,boolean driver,boolean wreck,float roll,int lost,float time,float movement,float suspension,float pitch){
        // The chassis oscillates on its suspension, but the tires remain on the ground.
        int shell=c.save();c.translate(0,suspension);c.rotate(pitch,0,-15);
        rounded(c,-64,-35,63,-12,6,wreck?DARK:BODY);
        rounded(c,-53,-19,52,-10,3,0xff555a52);
        rounded(c,-63,-51,-17,-32,4,wreck?DARK:BODY);
        line(c,-58,-47,-21,-47,2,LIGHT);
        line(c,-58,-42,-23,-42,2,DARK);line(c,-58,-38,-23,-38,1.3f,LIGHT);
        q.rewind();q.moveTo(-17,-36);q.lineTo(-12,-69);q.quadTo(-10,-78,0,-78);
        q.lineTo(25,-78);q.lineTo(48,-43);q.lineTo(62,-39);q.lineTo(62,-29);q.lineTo(-17,-29);q.close();
        path(c,wreck?DARK:BODY);
        cabin(c,driver,wreck,time,movement);
        rounded(c,-13,-38,43,-17,3,wreck?DARK:BODY);
        line(c,-8,-32,37,-32,1.5f,LIGHT);line(c,21,-36,21,-20,1.6f,DARK);
        rounded(c,9,-29,17,-26,1,0xff82634a);
        line(c,-50,-25,55,-25,2.4f,0xff97704d);
        rounded(c,45,-34,61,-22,2,wreck?DARK:BODY);
        rounded(c,57,-33,64,-25,2,wreck?0xff7f796a:0xfff4dfa4);
        rounded(c,57,-19,69,-12,2,0xff858c86);
        rounded(c,59,-31,65,-21,2,0xff555b54);
        for(int i=0;i<3;i++)line(c,60,-29+i*3,64,-29+i*3,1,0xffaeb2a6);
        if(!wreck){oval(c,-57,-30,3,4,0xffb87354);line(c,31,-68,37,-59,1.4f,0xffd9e8d2);}
        if((lost&1)==0)rounded(c,-68,-20,-55,-13,2,0xff858c86);
        if((lost&2)==0&&!wreck){rounded(c,-61,-55,-43,-49,2,0xff738b80);}
        c.restoreToCount(shell);
        wheel(c,-43,-15,15,roll);wheel(c,43,-15,15,roll);
    }
    void wreck(Canvas c,float x,float y,float scale,float rotation,float age){
        if(scale<=0)return;
        int n=c.save();c.translate(x,y);c.scale(-scale,scale);
        oval(c,0,2,62,5,0x50202a2e);
        chassis(c,false,true,-rotation,3,age,0,(float)Math.sin(age*12)*1.5f,(float)Math.sin(age*15)*2);c.restoreToCount(n);
    }
    private void loosePart(Canvas c,int i,float phase){
        float t=clamp(phase);if(t>=1)return;
        int n=c.save();c.translate((i==0?-58:-51)-24*t,-28-20*t+62*t*t);c.rotate(100*t);
        rounded(c,-7,-4,7,4,2,i==0?0xff858c86:0xff738b80);c.restoreToCount(n);
    }
    @Override public boolean draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,
            float time,FvsMotion.Clip clip,float progress,float gaitWeight,float gaitPhase,int lostParts,
            float detach0,float detach1,boolean previewEffects){
        if(unit!=FvsUnit.GLUTTON)return false;
        if(scale<=0||!Float.isFinite(scale))return true;
        boolean attack=role==FvsUnit.Role.ATTACK,dead=clip==FvsMotion.Clip.DEATH;
        float t=clamp(progress);
        if(dead&&t>=1)return true;
        float fade=dead?1-clamp((t-.55f)/.45f):1;
        int n=c.save();c.translate(x,y);c.scale(attack?-scale:scale,scale);
        int layer=fade<1?c.saveLayerAlpha(-115,-160,140,75,Math.round(255*fade)):c.save();
        oval(c,0,2,62,5,0x50202a2e);
        if(dead&&attack){
            // The wreck is an independent simulation object. Only the ejected bear remains here.
            c.translate(-25*t,-55-42*(float)Math.sin(Math.PI*t)+62*t*t);
            c.rotate(-110*t);oval(c,0,0,15,18,FUR);head(c,5,-18,.9f,true);
        }else{
            float movement=attack?clamp(gaitWeight):0;
            float shock=clip==FvsMotion.Clip.HIT?FvsMotion.hit(t):0;
            float bob=(float)Math.sin(time*12)*2.1f*movement+shock*2;
            float pitch=(float)Math.sin(time*12-.85f)*1.6f*movement-shock*3;
            float roll=attack?gaitPhase*360:0;
            chassis(c,attack,false,roll,lostParts,time,movement,bob,pitch);
            if(!attack){
                boolean action=clip==FvsMotion.Clip.ACTION;
                float pull=action?(t<.24f?smooth(t/.24f):1-smooth((t-.24f)/.18f)):0;
                float push=action?(t<.42f?smooth((t-.24f)/.18f):1-smooth((t-.42f)/.48f)):0;
                float lean=-7*pull+8*push;
                float breathing=(float)Math.sin(time*3.4f)*(1-pull)*(1-push);
                float torsoX=4+lean+breathing*.7f,torsoY=-102+4*pull+breathing*1.1f;
                float wheelX=lerp(32,THROW_X,push)-15*pull;
                float wheelY=lerp(-92,THROW_Y,push)-13*pull;
                // Both feet remain planted on the cab roof, the torso shifts above them.
                rounded(c,-15,-85,2,-78,5,FUR);rounded(c,7,-85,23,-78,5,FUR);
                oval(c,torsoX-7,torsoY+4,18,19,FUR);oval(c,torsoX-3,torsoY+10,11,10,MUZZLE);
                int h=c.save();c.rotate(-5*pull+5*push+breathing*1.3f,torsoX,torsoY-17);
                head(c,torsoX,torsoY-17,.88f,(time%3.8f)>.0f&&(time%3.8f)<.11f);c.restoreToCount(h);
                line(c,torsoX+3,torsoY-5,wheelX-10,wheelY-8,8.5f,DARK);
                if(!action||t<.42f)wheel(c,wheelX,wheelY,17,40*pull-45*push);
                line(c,torsoX+9,torsoY+5,wheelX-7,wheelY+9,9,FUR);
                oval(c,wheelX-7,wheelY+9,5,5,FUR);
                if(previewEffects&&action&&t>=.42f){
                    float q=clamp((t-.42f)/.58f);
                    float xx=THROW_X+q*65,yy=-17+(THROW_Y+17)*(1-q)*(1-q);
                    float fade=1-smooth((q-.66f)/.34f);
                    if(fade>0){
                        int effect=c.saveLayerAlpha(xx-21,yy-21,xx+21,5,Math.round(255*fade));
                        oval(c,xx,1,14,3,0x50202a2e);
                        wheel(c,xx,yy,17,q*260);
                        c.restoreToCount(effect);
                    }
                }
            }
            if((lostParts&1)!=0)loosePart(c,0,detach0);
            if((lostParts&2)!=0)loosePart(c,1,detach1);
        }
        c.restoreToCount(layer);c.restoreToCount(n);return true;
    }
}
