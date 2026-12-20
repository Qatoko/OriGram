package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

/** Bounded, presentation-only effects in field coordinates; advance on simulation time. */
final class FvsBattleFeedback {
    private static final int PLACED=0,REJECTED=1,STAR=2,THAW=3,REMOVED=4,PRODUCE_STAR=5,PRODUCE_WIFI=6,KEY=7,EYE=8;
    private static final int CAP=24;
    private static final class Particle {
        int kind,tint,amount;
        float x,lane,age,life;
    }
    private final Particle[] items=new Particle[CAP];
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    private int cursor;
    FvsBattleFeedback(){for(int i=0;i<CAP;i++)items[i]=new Particle();}
    void reset(){for(Particle e:items)e.life=0;cursor=0;}
    void step(float dt){for(Particle e:items)if(e.age<e.life)e.age+=dt;}
    private void emit(int kind,float x,float lane,int tint,int amount,float life){
        Particle e=items[cursor++%CAP];if(cursor==CAP)cursor=0;
        e.kind=kind;e.x=x;e.lane=lane;e.tint=tint;e.amount=amount;e.age=0;e.life=life;
    }
    void placement(float x,int lane,int tint,boolean success){emit(success?PLACED:REJECTED,x,lane+.5f,success?tint:0xffe99490,0,success?.48f:.40f);}
    void star(float x,float lane,int amount){emit(STAR,x,lane,0xffefd178,amount,.66f);}
    void production(float x,int lane,int amount,boolean wifi){emit(wifi?PRODUCE_WIFI:PRODUCE_STAR,x,lane+.5f,wifi?0xff89d6d1:0xffefd178,amount,.72f);}
    void loot(float x,int lane,int amount,FvsCurrency currency){emit(currency==FvsCurrency.KEYS?KEY:EYE,x,lane+.5f,currency.tint,amount,1.10f);}
    void removed(float x,int lane){emit(REMOVED,x,lane+.5f,0xffe98f91,0,.30f);}
    void thaw(float x,int lane){emit(THAW,x,lane+.5f,0xffc7edf6,0,.38f);}
    private static int color(int rgb,float alpha){return ((int)(255*Math.max(0,Math.min(1,alpha)))<<24)|(rgb&0xffffff);}
    void draw(Canvas c,int w,int h){
        float cell=w/(float)FvsTrial.COLS,lane=FvsTrialScene.laneHeight(h);
        float u=Math.min(cell,lane);if(u<=0)return;
        for(Particle e:items){
            if(e.age>=e.life||e.life<=0)continue;
            float t=e.age/e.life,fade=1-t,x=e.x*w,y=FvsTrialScene.laneY(e.lane,h);
            if(e.kind==STAR){
                float lift=u*(.10f+t*.68f);
                FvsStarArt.spinningStar(c,p,q,x,y-lift,u*(.15f+.05f*t),fade,e.age);
                p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(u*.40f);
                p.setColor(color(0xff17232a,fade*.9f));c.drawText("+"+e.amount,x,y-lift-u*.36f+1,p);
                p.setColor(color(e.tint,fade));c.drawText("+"+e.amount,x,y-lift-u*.36f,p);
            }else if(e.kind==KEY||e.kind==EYE){
                float yy=y-u*(.12f+.64f*CvsSkeleton.ease(t)),r=u*.19f;
                FvsCurrency currency=e.kind==KEY?FvsCurrency.KEYS:FvsCurrency.EYES;
                FvsCurrencyArt.draw(c,p,q,currency,x,yy,r,fade);
                p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(u*.32f);
                p.setColor(color(0xff17232a,fade*.9f));c.drawText("+"+e.amount,x,yy-r*1.6f+1,p);
                p.setColor(color(e.tint,fade));c.drawText("+"+e.amount,x,yy-r*1.6f,p);
            }else if(e.kind==PRODUCE_STAR||e.kind==PRODUCE_WIFI){
                boolean wifi=e.kind==PRODUCE_WIFI;
                float yy=y-u*(.40f+.53f*CvsSkeleton.ease(t)),r=u*.15f;
                if(wifi){
                    CvsWifiArt.signal(c,p,x,yy,r*2.7f,t,fade);
                    p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(u*.32f);
                    p.setColor(color(0xff17232a,fade*.9f));c.drawText("+"+e.amount,x,yy-r*1.7f+1,p);
                    p.setColor(color(e.tint,fade));c.drawText("+"+e.amount,x,yy-r*1.7f,p);
                }else{
                    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,u*.025f));p.setColor(color(e.tint,fade*.7f));
                    float rr=u*(.12f+.25f*t);c.drawCircle(x,y,rr,p);
                }
            }else if(e.kind==REMOVED){
                float r=u*(.32f-.23f*CvsSkeleton.ease(t));
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,u*.04f));p.setColor(color(e.tint,fade));
                c.drawOval(x-r,y-r*.60f,x+r,y+r*.60f,p);
                p.setStyle(Paint.Style.FILL);
            }else if(e.kind==REJECTED){
                p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(Math.max(1.4f,u*.045f));p.setColor(color(e.tint,fade));
                float a=u*.18f*(1+.18f*t);c.drawLine(x-a,y-a,x+a,y+a,p);c.drawLine(x+a,y-a,x-a,y+a,p);
            }else{
                float ground=y+lane*.32f,rad=u*(.13f+.45f*CvsSkeleton.ease(t));
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,u*.04f*fade));p.setColor(color(e.tint,fade*.92f));
                c.drawOval(x-rad,ground-rad*.33f,x+rad,ground+rad*.33f,p);
                p.setStyle(Paint.Style.FILL);
                for(int i=0;i<4;i++){
                    double a=i*Math.PI/2;float dx=(float)Math.cos(a)*rad,dy=(float)Math.sin(a)*rad*.52f-u*.25f*t;
                    p.setColor(color(e.tint,fade*.85f));float size=u*.042f*fade;
                    if(e.kind==THAW)c.drawRect(x+dx-size,ground+dy-size,x+dx+size,ground+dy+size,p);
                    else c.drawCircle(x+dx,ground+dy,size,p);
                }
            }
        }
        p.setStyle(Paint.Style.FILL);
    }
}
