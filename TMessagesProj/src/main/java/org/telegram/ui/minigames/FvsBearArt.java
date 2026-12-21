package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared vector art for both bear forms, rolling wheel and abandoned vehicle. */
final class FvsBearArt implements FvsCharacterBackend {
    private static final int INK=0xff333939, RUBBER=0xff343b40, RIM=0xffa4aaa2,
            BODY=0xffcc9960, DARK=0xff8a6045, LIGHT=0xffe6bb86,
            FUR=0xff956b50, MUZZLE=0xffd5aa80, GLASS=0xff9ec8c2;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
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
    private void chassis(Canvas c,boolean driver,boolean wreck,float roll,int lost){
        // Low pickup, forward is +X. The bear in the cab is drawn before the sill.
        rounded(c,-64,-35,63,-12,6,wreck?DARK:BODY);
        rounded(c,-63,-51,-17,-32,4,wreck?DARK:BODY);
        line(c,-58,-47,-21,-47,2,LIGHT);
        q.rewind();q.moveTo(-14,-36);q.lineTo(-8,-65);q.quadTo(-6,-71,2,-71);
        q.lineTo(26,-71);q.lineTo(47,-43);q.lineTo(62,-39);q.lineTo(62,-29);q.lineTo(-14,-29);q.close();
        path(c,wreck?DARK:BODY);
        q.rewind();q.moveTo(-3,-62);q.lineTo(13,-62);q.lineTo(13,-43);q.lineTo(-8,-43);q.close();path(c,GLASS);
        q.rewind();q.moveTo(18,-62);q.lineTo(25,-62);q.lineTo(39,-43);q.lineTo(18,-43);q.close();path(c,GLASS);
        if(driver){
            oval(c,3,-44,12,13,FUR);head(c,4,-56,.57f,false);
            line(c,14,-45,22,-40,5,FUR);oval(c,23,-40,3,4,INK);
        }
        rounded(c,-13,-38,43,-17,3,wreck?DARK:BODY);
        line(c,-8,-32,37,-32,1.5f,LIGHT);line(c,21,-36,21,-20,1.6f,DARK);
        rounded(c,45,-34,61,-22,2,wreck?DARK:BODY);
        rounded(c,57,-33,64,-25,2,wreck?0xff7f796a:0xfff4dfa4);
        rounded(c,57,-19,69,-12,2,0xff858c86);
        rounded(c,-68,-20,-55,-13,2,0xff858c86);
        wheel(c,-43,-15,15,roll);wheel(c,43,-15,15,roll);
        if((lost&1)!=0){line(c,-57,-27,-46,-22,2,INK);}
        if((lost&2)==0&&!wreck){rounded(c,-61,-55,-43,-49,2,0xff738b80);}
    }
    void wreck(Canvas c,float x,float y,float scale,float rotation,float age){
        if(scale<=0)return;
        int n=c.save();c.translate(x,y);c.scale(-scale,scale);
        oval(c,0,2,62,5,0x50202a2e);
        c.rotate((float)Math.sin(age*15)*2,0,-15);
        chassis(c,false,true,-rotation,3);c.restoreToCount(n);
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
        int layer=fade<1?c.saveLayerAlpha(-115,-155,140,75,Math.round(255*fade)):c.save();
        oval(c,0,2,62,5,0x50202a2e);
        if(dead&&attack){
            // The wreck is an independent simulation object. Only the ejected bear remains here.
            c.translate(-25*t,-55-42*(float)Math.sin(Math.PI*t)+62*t*t);
            c.rotate(-110*t);oval(c,0,0,15,18,FUR);head(c,5,-18,.9f,true);
        }else{
            float bob=attack&&gaitWeight>0?(float)Math.sin(time*16)*1.3f*gaitWeight:0;
            if(clip==FvsMotion.Clip.HIT)c.rotate(-3*FvsMotion.hit(t),0,0);
            c.translate(0,bob);
            float roll=attack?gaitPhase*360:0;
            chassis(c,attack,false,roll,lostParts);
            if(!attack){
                float action=clip==FvsMotion.Clip.ACTION?FvsMotion.action(t):0;
                float arm=clip==FvsMotion.Clip.ACTION?Math.max(0,action):0;
                int a=c.save();c.translate(3,-70);c.rotate(action*8,0,12);
                oval(c,-6,-5,19,23,FUR);oval(c,-3,9,12,11,MUZZLE);
                rounded(c,-21,10,-4,16,5,FUR);rounded(c,0,10,17,16,5,FUR);
                head(c,1,-29,.93f,(time%3.8f)>.0f&&(time%3.8f)<.11f);
                line(c,9,-11,25+arm*9,-3-arm*7,10,FUR);
                oval(c,25+arm*9,-3-arm*7,5.5f,5.5f,FUR);
                c.restoreToCount(a);
                if(clip!=FvsMotion.Clip.ACTION||t<.42f)wheel(c,29+arm*14,-76-arm*7,17,arm*35);
                if(previewEffects&&clip==FvsMotion.Clip.ACTION&&t>=.42f){
                    float q=clamp((t-.42f)/.58f);
                    wheel(c,55+q*65,-17-44*(1-q)*(1-q),17,q*260);
                }
            }
            if((lostParts&1)!=0)loosePart(c,0,detach0);
            if((lostParts&2)!=0)loosePart(c,1,detach1);
        }
        c.restoreToCount(layer);c.restoreToCount(n);return true;
    }
}
