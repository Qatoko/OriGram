package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Contact-time trails and sparks, not simulated projectiles. Snapshot world positions
 * so effects never retain actors or alter targeting, timing or damage. */
final class FvsCombatFx implements FvsTrial.Feedback {
    private static final int CAP=64;
    private static final class Fx {
        FvsTrial.Event event;
        FvsUnit unit;
        float from,to,age,life,amount;
        int lane,tint;
        boolean left;
    }
    private final Fx[] effects=new Fx[CAP];
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    final CvsSoundEvents sounds=new CvsSoundEvents();
    private int cursor;
    FvsCombatFx(){for(int i=0;i<CAP;i++)effects[i]=new Fx();}
    void reset(){for(Fx fx:effects)fx.life=0;cursor=0;sounds.drain();}
    void step(float dt){for(Fx fx:effects)if(fx.age<fx.life)fx.age+=dt;}
    @Override public void emit(FvsTrial.Event event,FvsTrial.Actor source,FvsTrial.Actor target,float amount){
        Fx fx=effects[cursor];cursor=(cursor+1)%CAP;
        fx.event=event;fx.unit=source==null?target.unit:source.unit;fx.from=source==null?target.x:source.x;fx.to=target.x;
        fx.left=source!=null&&source.role==FvsUnit.Role.ATTACK;
        fx.lane=target.lane;fx.amount=amount;fx.age=0;fx.tint=FvsUi.accent(fx.unit.faction);
        float pan=CvsSoundEvents.fieldPan(target.x);
        switch(event){
            case STRIKE:fx.life=.24f;sounds.emit(attackCue(fx.unit),pan);break;
            case HIT:fx.life=.28f;sounds.impact(CvsSoundCue.IMPACT,pan,amount);break;
            // The profile rig animates the actual missing component. No generic debris overlay.
            case BREAK:fx.life=0;sounds.emit(CvsSoundCue.ARMOR_BREAK,pan);break;
            case DEATH:fx.life=.62f;sounds.emit(target.role==FvsUnit.Role.ATTACK?CvsSoundCue.BOT_DOWN:CvsSoundCue.FIGHTER_DOWN,pan);break;
            case FALL:fx.life=.45f;sounds.emit(CvsSoundCue.BOT_DOWN,pan);break;
            case HEAL:fx.life=.55f;sounds.emit(CvsSoundCue.HEAL,pan);break;
            case SUPPORT:fx.life=.42f;sounds.emit(CvsSoundCue.REDIRECT,pan);break;
        }
    }
    static CvsSoundCue attackCue(FvsUnit unit){
        switch(unit){
            case GLUTTON:return CvsSoundCue.GIANT_STRIKE;
            case TROLL:case PARASITE:return CvsSoundCue.SPAM_STRIKE;
            case CENSOR:return CvsSoundCue.SILENT_SHOT;
            case SHARD:return CvsSoundCue.PIERCE;
            case REGULATOR:case OBSERVER:case CAPTCHA:return CvsSoundCue.MODERATOR_SHOT;
            case PAPERWORK:return CvsSoundCue.STICKER_THROW;
            case MULTIACCOUNT:case MOTH:return CvsSoundCue.VOICE_WAVE;
            default:return CvsSoundCue.SHOT;
        }
    }
    private static int color(int rgb,float alpha){return ((int)(255*Math.max(0,Math.min(1,alpha)))<<24)|(rgb&0xffffff);}
    private void line(Canvas c,float x,float y,float a,float b,float width,int rgb,float opacity){
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(Math.max(.8f,width));p.setColor(color(rgb,opacity));c.drawLine(x,y,a,b,p);p.setStyle(Paint.Style.FILL);
    }
    private void diamond(Canvas c,float x,float y,float radius,int rgb,float opacity){
        q.rewind();q.moveTo(x,y-radius);q.lineTo(x+radius,y);q.lineTo(x,y+radius);q.lineTo(x-radius,y);q.close();
        p.setStyle(Paint.Style.FILL);p.setColor(color(rgb,opacity));c.drawPath(q,p);
    }
    void draw(Canvas c,int w,int h){
        float cell=w/(float)FvsTrial.COLS,lane=FvsTrialScene.laneHeight(h),u=Math.min(cell,lane);
        if(u<=0)return;
        for(Fx fx:effects){
            if(fx.life<=0||fx.age>=fx.life)continue;
            float t=fx.age/fx.life,fade=1-t,x=fx.to*cell,from=fx.from*cell,y=FvsTrialScene.laneY(fx.lane+.5f,h)-u*.12f;
            float direction=Math.signum(x-from),distance=Math.abs(x-from);
            switch(fx.event){
                case STRIKE:{
                    if(distance<u*.12f)break;
                    float a=from+direction*Math.min(distance*.30f,u*.36f),b=x-direction*Math.min(distance*.10f,u*.1f);
                    switch(fx.unit){
                        case GLUTTON:
                            // Heavy contact: a short crushing arc instead of a generic ranged trail.
                            p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(Math.max(1,u*.08f));p.setColor(color(fx.tint,fade*.9f));
                            c.drawArc(b-u*.30f,y-u*.34f,b+u*.30f,y+u*.34f,direction>0?-82:98,164,false,p);p.setStyle(Paint.Style.FILL);
                            break;
                        case TROLL:case PARASITE:case ISOLATOR:
                            for(int i=0;i<3;i++){float yy=y+(i-1)*u*.17f;line(c,b-direction*u*(.30f+.10f*t),yy-u*.13f,b+direction*u*.10f,yy+u*.08f,u*.035f,fx.tint,fade);}
                            break;
                        case MOTH:case MULTIACCOUNT:{
                            int count=fx.unit==FvsUnit.MOTH?2:3;
                            for(int i=0;i<count;i++){
                                float at=.50f+.48f*CvsSkeleton.ease(t);
                                float xx=a+(b-a)*at-direction*i*u*.10f;
                                float yy=y+(float)Math.sin(t*5+i*2)*u*.13f;
                                diamond(c,xx,yy,u*.072f,fx.tint,fade*.85f);
                            }
                            break;
                        }
                        case CENSOR:case OBSERVER:case CAPTCHA:case REGULATOR:
                            line(c,a,y,b,y,u*.10f,fx.tint,fade*.20f);line(c,a,y,b,y,u*.032f,fx.tint,fade*.95f);
                            diamond(c,b,y,u*.10f,0xffe6f4f3,fade);
                            if(fx.unit==FvsUnit.OBSERVER||fx.unit==FvsUnit.CAPTCHA){
                                float rad=u*(.15f+.15f*t);
                                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,u*.028f));p.setColor(color(fx.tint,fade*.85f));
                                if(fx.unit==FvsUnit.OBSERVER)c.drawCircle(b,y,rad,p);
                                else c.drawRoundRect(b-rad,y-rad,b+rad,y+rad,rad*.18f,rad*.18f,p);
                                p.setStyle(Paint.Style.FILL);
                            }
                            break;
                        case SPAMMER:{
                            float scale=Math.min(cell/108f,lane/130f),dir=fx.left?-1:1;
                            float mx=from+dir*56*scale;
                            float my=FvsTrialScene.laneY(fx.lane+.5f,h)+lane*.32f-30*scale;
                            float end=dir*(x-mx)>0?x:mx+dir*u*.08f;
                            line(c,mx,my,end,y,u*.045f,0xffc7e6a3,fade*.75f);
                            for(int i=0;i<2;i++){
                                float at=Math.max(0,Math.min(1,.18f+.82f*t-i*.16f));
                                float xx=mx+(end-mx)*at,yy=my+(y-my)*at;
                                p.setColor(color(0xffd5e9a1,fade));c.drawOval(xx-u*.075f,yy-u*.05f,xx+u*.075f,yy+u*.05f,p);
                            }
                            break;
                        }
                        case SHARD:case PAPERWORK:
                            for(int i=0;i<3;i++){float yy=y+(i-1)*u*.12f,xx=b-direction*(i*.13f+t*.05f)*u;
                                line(c,a,yy,xx,yy,u*.025f,fx.tint,fade*.65f);
                                if(fx.unit==FvsUnit.SHARD)diamond(c,xx,yy,u*.075f,fx.tint,fade);
                                else{p.setColor(color(fx.tint,fade));c.drawRoundRect(xx-u*.075f,yy-u*.045f,xx+u*.075f,yy+u*.045f,1,1,p);}
                            }break;
                        default:
                            line(c,a,y,b,y,u*.035f,fx.tint,fade*.7f);
                            p.setColor(color(fx.tint,fade));c.drawCircle(b,y,u*.075f,p);break;
                    }
                    break;
                }
                case HEAL:case SUPPORT:{
                    int tint=fx.event==FvsTrial.Event.HEAL?0xffa4dfaf:0xff9ad8e0;
                    if(distance>u*.15f)line(c,from,y,x,y,u*.035f,tint,fade*.7f);
                    float yy=y-u*.27f-u*.35f*t,r=u*.10f;
                    line(c,x-r,yy,x+r,yy,u*.037f,tint,fade);
                    if(fx.event==FvsTrial.Event.HEAL)line(c,x,yy-r,x,yy+r,u*.037f,tint,fade);
                    else line(c,x+r*.35f,yy-r*.55f,x+r,yy,u*.037f,tint,fade);
                    break;
                }
                case HIT:case BREAK:case DEATH:case FALL:{
                    boolean hit=fx.event==FvsTrial.Event.HIT,broken=fx.event==FvsTrial.Event.BREAK;
                    float strength=hit?Math.min(1,.32f+fx.amount/100f):1;
                    float rad=u*(.10f+(.28f+.24f*strength)*t);
                    int tint=hit?0xffffd6a5:broken?0xffb6cbd1:fx.event==FvsTrial.Event.FALL?0xffb9dbe5:fx.tint;
                    int count=hit?4:6;
                    for(int i=0;i<count;i++){
                        double a=i*Math.PI*2/count+.26;float dx=(float)Math.cos(a)*rad,dy=(float)Math.sin(a)*rad*.72f;
                        if(hit)line(c,x+dx*.6f,y+dy*.6f,x+dx,y+dy,u*.028f,tint,fade*strength);
                        else diamond(c,x+dx,y+dy+u*(t*t*.25f),u*.055f*fade,tint,fade);
                    }
                    if(hit&&t<.23f){p.setColor(color(0xffffecd3,(1-t/.23f)*.65f));c.drawCircle(x,y,u*.09f*strength,p);}
                    break;
                }
            }
        }
        p.setStyle(Paint.Style.FILL);
    }
}
