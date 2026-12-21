package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared transforms, battle effects and direction for the 16 profile rigs.
 * No dependency on the old contact/bot character rig. */
final class FvsUnitArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final FvsProfileRig profiles=new FvsProfileRig();
    private final FvsCharacterBackend backend;
    private final FvsPlukhBattleArt battlePlukh=new FvsPlukhBattleArt();
    FvsUnitArt(){this(defaultBackend());}
    private static FvsCharacterBackend defaultBackend(){
        FvsPlukhBattleArt plukh=new FvsPlukhBattleArt();FvsBearArt bear=new FvsBearArt();
        return (c,u,r,x,y,s,t,clip,p,g,gp,l,d0,d1,fx)->
                plukh.draw(c,u,r,x,y,s,t,clip,p,g,gp,l,d0,d1,fx)||bear.draw(c,u,r,x,y,s,t,clip,p,g,gp,l,d0,d1,fx);
    }
    FvsUnitArt(FvsCharacterBackend backend){this.backend=backend;}
    private void color(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void oval(Canvas c,int tint,float x,float y,float rx,float ry){
        color(tint);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);
    }
    private void disc(Canvas c,int tint,float x,float y,float r){oval(c,tint,x,y,r,r);}
    private void box(Canvas c,int tint,float x,float y,float r,float b,float rad){
        color(tint);c.drawRoundRect(x,y,r,b,rad,rad,p);
    }
    private void line(Canvas c,int tint,float x,float y,float r,float b,float width){
        color(tint);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,r,b,p);
    }
    private void polygon(Canvas c,int tint,float... xy){
        path.rewind();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        path.close();color(tint);c.drawPath(path,p);
    }
    private void heart(Canvas c,int tint,float x,float y,float s){
        int save=c.save();c.translate(x,y);c.scale(s,s);
        color(tint);path.rewind();path.moveTo(0,6);path.cubicTo(-17,-6,-8,-16,0,-8);path.cubicTo(8,-16,17,-6,0,6);path.close();c.drawPath(path,p);c.restoreToCount(save);
    }
    /** Ground origin (x,y), nominal art extent 140 by 145. Defense faces right,
     * attack faces left. Time is simulation time or the local preview clock. */
    void draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,float time){
        draw(c,unit,role,x,y,scale,time,role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE,0);
    }
    void draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,float time,FvsMotion.Clip clip,float progress){
        draw(c,unit,role,x,y,scale,time,clip,progress,null);
    }
    void draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,float time,FvsMotion.Clip clip,float progress,FvsDamage damage){
        drawInternal(c,unit,role,x,y,scale,time,clip,progress,damage,true,clip==FvsMotion.Clip.MOVE?1:0,clip==FvsMotion.Clip.MOVE?progress:0);
    }
    void drawMotion(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,float time,FvsMotion motion,FvsDamage damage,boolean previewEffects){
        drawInternal(c,unit,role,x,y,scale,time,motion.clip(),motion.progress(),damage,previewEffects,motion.gaitWeight(),motion.gaitPhase());
    }
    void drawActor(Canvas c,FvsTrial.Actor actor,float x,float y,float scale){
        if(actor.unit!=FvsUnit.SPAMMER){
            drawMotion(c,actor.unit,actor.role,x,y,scale,actor.animationTime,actor.motion,actor.damage,false);return;
        }
        FvsDamage damage=actor.damage;FvsMotion motion=actor.motion;
        int lost=(damage.lost(0)?1:0)|(damage.lost(1)?2:0);
        battlePlukh.drawFacing(c,actor.role,actor.visualRole()==FvsUnit.Role.ATTACK,x,y,scale,actor.animationTime,
                motion.clip(),motion.progress(),motion.gaitWeight(),motion.gaitPhase(),lost,damage.detachProgress(0),damage.detachProgress(1),false);
    }
    private void drawInternal(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,float time,FvsMotion.Clip clip,float progress,FvsDamage damage,boolean previewEffects,float gait,float gaitPhase){
        if(scale<=0||!Float.isFinite(scale))return;
        if(backend!=null){
            int lost=damage==null?0:(damage.lost(0)?1:0)|(damage.lost(1)?2:0);
            int saved=c.save();boolean drawn;
            try{
                drawn=backend.draw(c,unit,role,x,y,scale,time,clip,progress,gait,gaitPhase,lost,
                        damage==null?0:damage.detachProgress(0),damage==null?0:damage.detachProgress(1),previewEffects);
            }finally{c.restoreToCount(saved);}
            if(drawn)return;
        }
        float mobility=damage==null?1:damage.movement(),power=damage==null?1:damage.action();
        boolean attack=role==FvsUnit.Role.ATTACK;
        if(!attack||clip==FvsMotion.Clip.DEATH)gait=0;
        boolean moving=gait>0;
        float wave=(float)Math.sin(time*6.4f*mobility);
        float act=clip==FvsMotion.Clip.ACTION?FvsMotion.action(progress)*power:0;
        float hit=clip==FvsMotion.Clip.HIT?FvsMotion.hit(progress):0;
        float death=clip==FvsMotion.Clip.DEATH?Math.max(0,Math.min(1,progress)):0;
        FvsMotion.Death deathType=FvsMotion.death(unit);
        int save=c.save();c.translate(x,y);c.scale(scale,scale);
        int shadowAlpha=Math.round(85*(1-FvsDamageMotion.smooth((death-.72f)/.28f)));
        oval(c,(shadowAlpha<<24)|0x00202a2e,0,1,48,5);
        if(attack)c.scale(-1,1);
        // A missing component may affect gait, never the intact body's proportions.
        if(mobility<1&&moving)c.rotate(wave*3*gait,0,0);
        if(clip==FvsMotion.Clip.ACTION){c.translate(act*FvsMotion.actionTravel(unit),0);c.rotate(act*FvsMotion.actionTilt(unit),-8,-12);}
        if(clip==FvsMotion.Clip.HIT){c.translate(-hit*FvsMotion.recoilTravel(unit),0);c.rotate(-hit*FvsMotion.recoilTilt(unit),0,0);}
        int pose=c.save();
        if(clip==FvsMotion.Clip.DEATH){
            switch(deathType){
                case COLLAPSE:{
                    float t=FvsDamageMotion.collapse(death);
                    // A falling body pivots around the feet instead of being flattened.
                    c.translate(-9*t,0);c.rotate(-72*t,0,0);break;
                }
                case FALL:{
                    float t=FvsDamageMotion.landing(death);
                    c.translate(-8*t,10*t);c.rotate(-24*t,0,0);break;
                }
                case SHUTDOWN:{
                    float t=FvsDamageMotion.shutdown(death);
                    c.translate(0,5*t);c.rotate(-8*t,0,0);break;
                }
                case SHATTER:break;
            }
        }
        float opacity=FvsDamageMotion.bodyOpacity(deathType,death);
        if(opacity>0){
            int body=opacity<.999f?c.saveLayerAlpha(-120,-160,120,100,Math.round(255*opacity)):c.save();
            profiles.draw(c,unit,attack,gait,time,gaitPhase,act,mobility,damage);
            c.restoreToCount(body);
        }
        c.restoreToCount(pose);
        if(previewEffects&&clip==FvsMotion.Clip.ACTION)actionEffect(c,unit,progress);
        if(previewEffects&&clip==FvsMotion.Clip.HIT){
            for(int i=0;i<3;i++){float xx=-12-i*9-hit*13,yy=-58+i*12;line(c,0xffe6c6a5,xx,yy,xx-5*hit,yy-5*hit,2);}
        }
        if(clip==FvsMotion.Clip.DEATH)deathEffect(c,unit,death);
        c.restoreToCount(save);
    }
    private void actionEffect(Canvas c,FvsUnit unit,float progress){
        if(progress<.38f||progress>.88f)return;
        float t=(progress-.38f)/.5f;
        int opacity=Math.round(230*(1-t));
        int gold=(opacity<<24)|0x00e5c783,cyan=(opacity<<24)|0x008ad2ce;
        switch(unit){
            case MOTH:heart(c,(opacity<<24)|0x00edb1c9,42+t*25,-59-t*12,.9f);break;
            case SPAMMER:case PAPERWORK:
                for(int i=0;i<3;i++){float xx=35+t*32+i*5,yy=-42-i*10;box(c,gold,xx,yy,xx+9,yy+7,1);}break;
            case TROLL:case GLUTTON:case PARASITE:
                for(int i=0;i<3;i++)line(c,gold,38+t*15,-49+i*9,49+t*15,-54+i*9,3);break;
            case MULTIACCOUNT:for(int i=0;i<2;i++)oval(c,cyan,24+i*24+t*9,-18,9,13);break;
            case CONDUCTOR:case RELAY:
                disc(c,gold,12+t*12,-95-t*9,5);line(c,gold,5,-95,19,-95,2);break;
            case SHARD:for(int i=0;i<4;i++){float xx=36+t*24+i*4,yy=-53+i*12;polygon(c,cyan,xx,yy-4,xx+8,yy,xx,yy+4);}break;
            case CENSOR:box(c,cyan,39,-58,64,-51,2);break;
            case CAPTCHA:case OBSERVER:line(c,cyan,26,-43,67,-43+(t-.5f)*20,3);break;
            case ISOLATOR:case REGULATOR:
                color(cyan);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawOval(19-t*8,-22-t*9,68+t*5,3,p);p.setStyle(Paint.Style.FILL);break;
            case REPAIR:line(c,cyan,49,-48,65,-40,2);line(c,gold,56,-48,56,-35,2);break;
        }
    }
    private void deathEffect(Canvas c,FvsUnit unit,float death){
        if(death<=0||death>=1)return;
        int tint=(Math.round(220*(1-death))<<24)|(unit.faction==FvsUnit.Faction.SAFETY?0x00a8c9ca:0x00c3a2c2);
        FvsMotion.Death type=FvsMotion.death(unit);
        if(type==FvsMotion.Death.SHATTER){
            for(int i=0;i<7;i++){
                float xx=(i-3)*13*(.5f+death),yy=-45+(i%3)*10+death*death*42-death*12;
                int n=c.save();c.rotate((i-3)*48*death,xx,yy);
                if(unit==FvsUnit.MULTIACCOUNT)box(c,tint,xx-5,yy-7,xx+5,yy+7,2);
                else if(unit==FvsUnit.CAPTCHA)box(c,tint,xx-6,yy-4,xx+6,yy+4,1);
                else polygon(c,tint,xx,yy-7,xx+6,yy+4,xx-4,yy+6);
                c.restoreToCount(n);
            }
        }else if(type==FvsMotion.Death.SHUTDOWN){
            for(int i=0;i<3;i++){float xx=(i-1)*15,yy=-26-death*25-i*4;line(c,tint,xx,yy,xx+4,yy-5,2);}
        }else if(type==FvsMotion.Death.FALL&&death>.35f){
            float f=1-FvsDamageMotion.smooth((death-.35f)/.65f);
            color((Math.round(110*f)<<24)|0x00b8d4d7);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);
            float r=10+40*death;c.drawOval(-r,-r*.17f,r,r*.17f,p);p.setStyle(Paint.Style.FILL);
        }
    }
}
