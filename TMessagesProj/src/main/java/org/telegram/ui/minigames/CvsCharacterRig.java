package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import org.telegram.ui.minigames.CvsBattleModel.Kind;
import org.telegram.ui.minigames.CvsBattleModel.EnemyKind;

/** Shared foot origin. Articulation is in local coordinates, depth and lane projection belong to the scene. */
final class CvsCharacterRig {
    enum View { FRONT, BACK }
    private static final int INK=0xff1a252d,EDGE=0xff425560,LIGHT=0xffe6efef,GOLD=0xffffd477;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final CvsFighterAvatar avatar=new CvsFighterAvatar();
    private int alpha;
    CvsCharacterRig(){p.setStrokeCap(Paint.Cap.ROUND);}
    private void color(int tint){p.setColor(tint);p.setAlpha((tint>>>24)*alpha/255);}
    private void rect(Canvas c,int tint,float x,float y,float r,float b,float radius){
        color(tint);c.drawRoundRect(x,y,r,b,radius,radius,p);
    }
    private void line(Canvas c,int tint,float x,float y,float x2,float y2,float stroke){
        color(tint);p.setStrokeWidth(stroke);c.drawLine(x,y,x2,y2,p);
    }
    private void circle(Canvas c,int tint,float x,float y,float radius){color(tint);c.drawCircle(x,y,radius,p);}
    private void oval(Canvas c,int tint,float x,float y,float r,float b){color(tint);c.drawOval(x,y,r,b,p);}
    private void panel(Canvas c,View view,float y,int tint,float blink){
        if(view==View.FRONT){
            rect(c,INK,-14,y-7,14,y+7,6);
            for(int i=-1;i<=1;i+=2)line(c,tint,i*6,y-blink,i*6,y+blink,3.8f);
        }else{
            rect(c,INK,-11,y-9,11,y+9,3);
            for(int i=-1;i<=1;i++)line(c,EDGE,-7,y+4*i,4,y+4*i,2);
            circle(c,tint,7,y-4,1.8f);
        }
    }
    private void barrel(Canvas c,float x,float y,int tone,View view,float kick){
        y+=kick*7;
        rect(c,INK,x-7,y,x+7,-22,4);
        rect(c,tone,x-5,y+2,x+5,y+14,3);
        oval(c,INK,x-4,y+2,x+4,y+6);
        if(view==View.FRONT)circle(c,INK,x,-22,6);
        if(kick>.5f)circle(c,GOLD,x,view==View.FRONT?-16:y-2,5*kick);
    }
    void fighter(Canvas c,Kind k,View view,CvsRoster.Fighter fighter,int tone,float t,float fire,
                 float hit,float death,float timer,int opacity){
        fighter(c,k,view,fighter,tone,t,fire,hit,death,timer,opacity,1);
    }
    void fighter(Canvas c,Kind k,View view,CvsRoster.Fighter fighter,int tone,float t,float fire,
                 float hit,float death,float timer,int opacity,int hitSide){
        fighter(c,k,view,fighter,tone,t,fire,hit,death,timer,opacity,hitSide,1f);
    }
    void fighter(Canvas c,Kind k,View view,CvsRoster.Fighter fighter,int tone,float t,float fire,
                 float hit,float death,float timer,int opacity,int hitSide,float health){
        alpha=opacity;
        int save=c.save();
        float sway=(float)Math.sin(t*(1.9f+k.interval*.24f));
        float dir=view==View.FRONT?1:-1;
        float core=-30;
        float fall=CvsDamageArt.fall(death);
        c.translate(hitSide*(hit*4+fall*14),dir*hit*3+fall*5);
        c.rotate(hitSide*(hit*(3+200f/k.hp)+fall*(34+750f/k.hp)));
        c.scale(1+.06f*hit,1-.06f*hit-.27f*fall);
        c.translate(0,-dir*fire*3);
        switch(k){
            case WRITER: // Split pen nib, two short boots and a pivoting stylus.
                for(int i=-1;i<=1;i+=2){
                    rect(c,INK,10*i-8,-22,10*i+8,1,5);
                    line(c,tone,0,-66,14*i,-42,7);
                }
                line(c,INK,17,-15,27+3*sway,-60+12*fire,8);
                line(c,LIGHT,19,-22,26+3*sway,-55+12*fire,4);
                rect(c,tone,-18,-49,18,-10,10);core=-31+sway;break;
            case BLOGGER: // Content creator at a publishing terminal.
                rect(c,INK,-19,-12,19,1,6);rect(c,EDGE,-13,-33,13,-8,6);
                core=-45+1.5f*sway;
                circle(c,INK,0,core,21);circle(c,tone,0,core,18);
                rect(c,EDGE,-23,core-9,-17,core+9,3);rect(c,EDGE,17,core-9,23,core+9,3);
                line(c,EDGE,20,core+5,27,core+15,3);circle(c,LIGHT,27,core+15,2.4f);
                for(int i=-1;i<=1;i+=2)line(c,tone,i*9,-24,i*21,-16-4*fire,5);
                rect(c,INK,-24,-23,24,-4,5);rect(c,0xff3d5650,-21,-20,21,-8,3);
                for(int i=0;i<3;i++)line(c,i==0?GOLD:LIGHT,-15+i*11,-14,-9+i*11,-14,2);
                if(fire>.15f){float y=-72-12*fire;rect(c,INK,-12,y-8,12,y+8,4);line(c,GOLD,-7,y-2,7,y-2,2);line(c,LIGHT,-7,y+3,3,y+3,2);}
                break;
            case FLOODER:
                rect(c,INK,-29,-23,29,1,9);
                for(int i=-1;i<=1;i+=2)barrel(c,i*21,-60+i*4*sway,tone,view,fire);
                rect(c,tone,-17,-42,17,-12,6);core=-27;break;
            case ADMIN:
                c.scale(1,1+.018f*sway);
                rect(c,INK,-35,-48,35,0,6);rect(c,tone,-32,-44,32,-5,4);
                for(int i=-1;i<=1;i+=2){
                    rect(c,EDGE,i*25-8,-56,i*25+8,1,5);
                    rect(c,INK,i*25-3,-48,i*25+3,-26,2);
                    float fill=CvsSkeleton.clamp01(health);
                    if(fill>0)rect(c,fill>.25f?LIGHT:0xffe99490,i*25-2,-27-20*fill,i*25+2,-27,1);
                }
                if(view==View.FRONT)line(c,INK,-15,-9,15,-9,5);
                core=-28;break;
            case VOICE:
                oval(c,INK,-20,-12,20,1);rect(c,EDGE,-8,-57,8,-5,4);
                for(int i=-1;i<=1;i+=2){
                    float x=i*(19+5*fire);
                    oval(c,tone,x-14,-65+sway,x+14,-26);
                    circle(c,INK,x,-45,10+fire*3);circle(c,LIGHT,x,-45,4);
                }
                core=-23;break;
            case STICKER:
                rect(c,INK,-27,-15,27,0,4);
                for(int i=-1;i<=1;i++){
                    int sheet=c.save();c.rotate(i*(17+fire*12)+sway*3,0,-11);
                    rect(c,INK,-17,-61,17,-9,5);rect(c,i==0?tone:LIGHT,-14,-58,14,-12,4);
                    rect(c,EDGE,4,-58,14,-48,2);c.restoreToCount(sheet);
                }
                core=-33;break;
            case MODERATOR:
                oval(c,INK,-19,-10,19,1);line(c,EDGE,0,-6,0,-66,11);
                core=-39+2*sway;
                for(int i=0;i<6;i++){
                    c.rotate(60,0,core);
                    line(c,tone,0,core-12,0,core-30-4*fire,5);
                    for(int j=-1;j<=1;j+=2)line(c,LIGHT,0,core-20,7*j,core-26,3);
                }
                circle(c,tone,0,core,17);break;
            case REPOSTER:
                for(int i=-1;i<=1;i++){
                    float y=i==0?-77:-52+i*sway*4;
                    barrel(c,i*25,y,tone,view,fire);
                    line(c,EDGE,0,-8,i*25,-24,8);
                }
                rect(c,tone,-18,-38,18,0,7);core=-22;break;
            case SILENT:
                core=-39+sway;c.rotate(sway*1.6f);
                for(int i=-1;i<=1;i+=2)line(c,INK,0,-61,i*22,-4,16);
                oval(c,tone,-19,-59,19,-15);
                barrel(c,19,-85,tone,view,fire);line(c,LIGHT,13,-68,25,-68,3);break;
            case ARGUMENT:
                c.rotate(5*sway,0,-25);line(c,EDGE,0,-43,10,-61,7);
                circle(c,GOLD,11,-63,4+6*CvsFighterMotion.fuse(timer));
                circle(c,INK,0,-25,27);circle(c,tone,0,-25,23);
                core=-25;break;
            case EDITOR:
                rect(c,EDGE,-24,-10,24,1,6);
                for(int i=-1;i<=1;i+=2){
                    line(c,tone,-i*14,-7,i*21,-62+i*6*sway,10);
                    circle(c,LIGHT,i*22,-65+i*6*sway,7);
                }
                core=-32;break;
            case REACTOR:
                core=-36+4*sway;c.rotate(8*sway+fire*45,0,core);
                for(int i=0;i<3;i++){
                    c.rotate(120,0,core);
                    oval(c,tone,-9,core-34-4*fire,9,core-8);
                    circle(c,LIGHT,0,core-26-4*fire,4);
                }
                circle(c,EDGE,0,core,19);break;
            case MINE:
                oval(c,INK,-31,-18,31,2);oval(c,tone,-29,-26,29,-5);
                for(int i=-1;i<=1;i+=2)line(c,EDGE,i*21,-18,i*26,-29-(timer<=0?6:0),6);
                core=-16;circle(c,timer<=0?0xffff826c:LIGHT,0,-32,3+sway);break;
            case PIERCER:
                c.rotate(2*sway,0,-12);line(c,INK,-18,-4,0,-31,10);line(c,INK,18,-4,0,-31,10);
                for(int i=-1;i<=1;i+=2)line(c,tone,i*7,-26,i*5,-79+fire*10,6);
                line(c,LIGHT,-9,-64+fire*10,9,-64+fire*10,4);
                core=-23;break;
            case MEDIC:
                core=-28+3*sway;
                for(int i=-1;i<=1;i+=2){
                    line(c,EDGE,i*12,core,i*27,core-6,9);
                    line(c,tone,i*27,core-6,i*32,core-18-9*fire,8);
                }
                rect(c,tone,-19,core-18,19,core+17,10);
                rect(c,LIGHT,-4,core-43,4,core-19,2);rect(c,LIGHT,-12,core-35,12,core-27,2);break;
            case ROUTER:
                rect(c,INK,-30,-24,30,1,7);rect(c,tone,-28,-29,28,-8,5);
                for(int i=-1;i<=1;i+=2){
                    float x=i*(24+8*fire);
                    line(c,EDGE,i*20,-23,x,-63,5);circle(c,LIGHT,x,-63,4+sway);
                    line(c,tone,i*15,-42,i*29,-42,4);
                    line(c,tone,i*29,-42,i*24,-48,4);
                }
                core=-18;break;
        }
        if(view==View.FRONT){
            circle(c,EDGE,0,core,14);
            if(fighter!=null)avatar.draw(c,fighter,0,core,11,opacity);
            else panel(c,view,core,LIGHT,sway>.98f?0:2);
        }else{
            circle(c,INK,0,core,14);
            if(fighter!=null)avatar.draw(c,fighter,0,core,11,opacity);
            else panel(c,view,core,tone,0);
            line(c,EDGE,-6,core+12,6,core+12,2);
            if(k!=Kind.MINE){
                for(int side=-1;side<=1;side+=2)
                    line(c,EDGE,side*13,core+5,side*16,core+10,3);
            }
        }
        c.restoreToCount(save);
    }
    private void heart(Canvas c,float x,float y,float s,int tint){
        circle(c,tint,x-s*.37f,y-s*.22f,s*.51f);circle(c,tint,x+s*.37f,y-s*.22f,s*.51f);
        int save=c.save();c.translate(x,y+s*.12f);c.rotate(45);
        rect(c,tint,-s*.55f,-s*.55f,s*.55f,s*.55f,s*.08f);c.restoreToCount(save);
    }
    /** Close-up face only. Preserve the identifying hardware of each enemy class. */
    void defeatHead(Canvas c,EnemyKind k,float time,float impact){
        alpha=255;
        CvsEnemyAppearance art=CvsEnemyAppearance.forKind(k);
        float blink=(float)Math.sin(time*5)>.96f?0:4.5f+impact*1.5f;
        switch(k){
            case DIGGER:
                rect(c,art.dark,-30,-24,30,24,8);rect(c,art.body,-27,-21,27,21,6);
                for(int i=-1;i<=1;i+=2){line(c,art.light,i*22,-18,i*31,-29,6);circle(c,art.accent,i*24,16,5);}
                line(c,art.dark,-14,17,14,17,4);break;
            case BAIT:
                rect(c,art.dark,-30,-26,30,26,12);rect(c,art.body,-27,-23,27,23,9);
                circle(c,art.light,-24,-23,7);circle(c,art.light,24,-23,7);
                heart(c,0,15,7,art.accent);break;
            case FLOOD:
                oval(c,art.dark,-30,-24,30,24);oval(c,art.body,-26,-20,26,19);
                for(int i=-1;i<=1;i+=2){
                    line(c,art.dark,i*20,-8,i*29,-24,5);
                    line(c,art.light,i*29-7,-24,i*29+7,-24,4);
                }break;
            case AD:
                rect(c,art.dark,-34,-25,34,25,7);rect(c,art.body,-30,-21,30,21,5);
                for(int i=-1;i<=1;i+=2)line(c,art.light,i*24,-16,i*24,16,4);
                line(c,art.accent,-15,17,15,17,3);break;
            case THIEF:
                oval(c,art.dark,-25,-22,25,22);oval(c,art.body,-21,-18,21,18);
                line(c,art.dark,9,-18,15,-32,4);circle(c,GOLD,15,-32,5);break;
            case CHANNEL:
                line(c,art.dark,0,-12,0,-33,6);circle(c,art.accent,0,-33,5);
                rect(c,art.dark,-27,-20,27,24,10);rect(c,art.body,-23,-16,23,20,7);
                line(c,art.light,-18,15,18,15,3);break;
            case GHOST:
                oval(c,art.light,-28,-28,28,28);oval(c,art.body,-25,-24,25,25);break;
            default:
                float hw=k==EnemyKind.GIANT?30:k==EnemyKind.SCAM?22:26;
                rect(c,art.dark,-hw,-24,hw,24,10);rect(c,art.body,-hw+3,-21,hw-3,21,8);
                if(k==EnemyKind.SCAM){
                    rect(c,art.dark,-15,-35,15,-23,5);line(c,art.accent,-28,-23,28,-23,6);
                }else if(k==EnemyKind.PREMIUM){
                    for(int i=-1;i<=1;i+=2)line(c,art.light,i*16,-19,i*28,-34,7);
                    rect(c,art.accent,-20,-22,20,-18,3);
                }else if(k==EnemyKind.GIANT){
                    for(int i=-1;i<=1;i+=2){rect(c,art.dark,i*26-6,-16,i*26+6,15,4);rect(c,art.light,i*15-5,-30,i*15+5,-22,2);}
                }else{
                    line(c,art.dark,0,-22,3,-33,4);circle(c,art.accent,3,-34,4);
                }
        }
        rect(c,INK,-19,-10,19,10,7);
        for(int i=-1;i<=1;i+=2){
            line(c,art.accent,i*8,-blink,i*8,blink,5.5f);
            if(impact>.1f)circle(c,0x33ffffff,i*8,0,8+impact*2);
        }
        if(k==EnemyKind.GIANT)for(int i=-1;i<=1;i++)line(c,art.accent,i*7,15,i*7,18,2);
        else line(c,art.dark,-7,15,7,15,2);
    }
    private void crawl(Canvas c,View view,CvsEnemyAppearance art,CvsLimbState limbs,CvsRoster.Fighter ally,float phase,float weight,float attack,float idle,boolean armored){
        float dir=view==View.FRONT?1:-1;
        float pull=(float)Math.sin(phase*2*Math.PI)*weight;
        float headY=-19+dir*(8+3*pull),bodyY=headY-dir*22,width=18*art.torsoWidth;
        oval(c,0x66000000,-width-8,Math.min(bodyY,headY)-9,width+8,Math.max(bodyY,headY)+13);
        rect(c,art.dark,-width,bodyY-15,width,bodyY+15,8);
        rect(c,armored?art.light:art.body,-width+3,bodyY-12,width-3,bodyY+12,6);
        for(int i=0;i<2;i++)if(!limbs.missing(i)){
            float side=i==0?-1:1,reach=(float)Math.sin(phase*2*Math.PI+i*Math.PI)*weight;
            if(limbs.lostArms()==1)reach=pull;
            float sx=side*(width-3),ex=side*(width+6),ey=bodyY+dir*(13+5*reach);
            float hx=side*(width+4),hy=headY+dir*(17+9*reach+5*attack);
            line(c,art.dark,sx,bodyY,ex,ey,9*art.limbWidth);
            line(c,art.body,ex,ey,hx,hy,7*art.limbWidth);
            circle(c,art.light,hx,hy,4.5f*art.limbWidth);
        }
        if(!limbs.missing(CvsLimbState.HEAD)){
            float y=headY+(limbs.lostArms()==2?dir*(8*attack+4*pull):0);
            rect(c,art.dark,-21,y-17,21,y+17,8);rect(c,art.body,-18,y-14,18,y+14,6);
            if(ally!=null)avatar.draw(c,ally,0,y,11,alpha);else panel(c,view,y,art.accent,idle>.98f?0:2.4f);
        }
    }
    private void leg(Canvas c,CvsEnemyAppearance art,float hip,float phase,CvsEnemyMotion motion,float weight,float dir){
        float travel=CvsPortraitMotion.travel(phase,motion.stance)*weight;
        float lift=CvsPortraitMotion.lift(phase,motion.stance)*motion.lift*weight;
        float footX=hip*1.14f+travel*2,footY=dir*5*travel-lift;
        float kneeX=hip+travel*3,kneeY=-9-lift*.35f;
        line(c,art.dark,hip,-20,kneeX,kneeY,8*art.limbWidth);
        line(c,art.body,kneeX,kneeY,footX,footY,7*art.limbWidth);
        rect(c,art.dark,footX-6*art.limbWidth,footY-3,footX+6*art.limbWidth,footY+4,3);
    }
    private void arm(Canvas c,CvsEnemyAppearance art,float shoulder,float swing,float attack){
        float side=Math.signum(shoulder);
        float elbowX=shoulder+side*(6+4*Math.max(0,attack));
        float elbowY=-23+4*swing-6*attack;
        float handX=elbowX+side*(2-4*attack);
        float handY=elbowY+12+5*swing+9*attack;
        line(c,art.dark,shoulder,-33,elbowX,elbowY,9*art.limbWidth);
        line(c,art.body,elbowX,elbowY,handX,handY,7*art.limbWidth);
        circle(c,art.light,handX,handY,4.5f*art.limbWidth);
    }
    void bot(Canvas c,EnemyKind k,View view,float time,float phase,float weight,float attack,float hit,
             float death,int damage,float lossAge,boolean armored,boolean revealed,int opacity){
        bot(c,k,view,time,phase,weight,attack,hit,death,damage,lossAge,armored,revealed,opacity,1,1);
    }
    void bot(Canvas c,EnemyKind k,View view,float time,float phase,float weight,float attack,float hit,
             float death,int damage,float lossAge,boolean armored,boolean revealed,int opacity,int hitSide,int fallSide){
        bot(c,k,view,time,phase,weight,attack,hit,death,damage,lossAge,armored,revealed,opacity,hitSide,fallSide,null);
    }
    void bot(Canvas c,EnemyKind k,View view,float time,float phase,float weight,float attack,float hit,
             float death,int damage,float lossAge,boolean armored,boolean revealed,int opacity,int hitSide,int fallSide,CvsRoster.Fighter ally){
        bot(c,k,view,time,phase,weight,attack,hit,death,damage,lossAge,armored,revealed,opacity,hitSide,fallSide,ally,null);
    }
    void bot(Canvas c,EnemyKind k,View view,float time,float phase,float weight,float attack,float hit,
             float death,int damage,float lossAge,boolean armored,boolean revealed,int opacity,int hitSide,int fallSide,CvsRoster.Fighter ally,CvsLimbState limbs){
        alpha=opacity;
        CvsEnemyAppearance art=CvsEnemyAppearance.forKind(k);
        CvsEnemyMotion motion=CvsEnemyMotion.forKind(k);
        float left=CvsPortraitMotion.shoulder(phase,motion.stance)*weight;
        float right=CvsPortraitMotion.shoulder(phase+.5f,motion.stance)*weight;
        float dir=view==View.FRONT?1:-1;
        float idle=(float)Math.sin(time*(2+motion.bob*.4));
        int save=c.save();
        oval(c,0x66000000,-27,-5,27,6);
        float fall=CvsDamageArt.fall(death);
        c.translate(hitSide*hit*motion.recoil*.20f+fallSide*fall*17,dir*hit*motion.recoil*.13f+fall*6);
        c.rotate(fallSide*motion.fallAngle*fall+hitSide*hit*motion.recoil*.36f);
        c.scale(1,1-.18f*fall);
        c.translate(0,-motion.bodyLift(time,fall));
        weight*=1-fall;attack*=1-fall;left*=1-fall;right*=1-fall;
        boolean walker=CvsLimbState.walker(k);
        if(walker&&limbs!=null&&limbs.crawling()){
            crawl(c,view,art,limbs,ally,phase,weight,attack,idle,armored);
        }else{
        if(walker){
            if(limbs==null||!limbs.missing(CvsLimbState.LEFT_LEG))leg(c,art,-10,phase,motion,weight,dir);
            if(limbs==null||!limbs.missing(CvsLimbState.RIGHT_LEG))leg(c,art,10,phase+.5f,motion,weight,dir);
            if(limbs!=null){
                if(limbs.lostLegs()==1){c.translate(0,6);c.rotate((limbs.missing(CvsLimbState.LEFT_LEG)?-1:1)*(7+3*idle*weight));}
            }
        }
        c.translate(0,-2*hit+dir*5*attack+motion.bob*weight*(float)Math.cos(phase*4*Math.PI));
        float face=-56;
        switch(k){
            case DIGGER:
                face=-37+idle;
                for(int i=-1;i<=1;i+=2){
                    rect(c,art.dark,i*21-9,-27,i*21+9,1,6);
                    for(int j=0;j<3;j++)line(c,art.light,i*21-5,-23+j*8+left*2,i*21+5,-23+j*8+left*2,2);
                    line(c,art.dark,i*18,-39,i*33,-16+attack*7,8);
                    for(int j=0;j<3;j++)line(c,art.light,i*(26+j*4),-18+attack*7,i*(29+j*4),-6+attack*7,4);
                }
                rect(c,art.dark,-29,-64,29,-14,9);rect(c,art.body,-25,-60,25,-17,7);
                rect(c,art.light,-22,-57,22,-50,3);line(c,art.accent,-16,-23,16,-23,3);break;
            case BAIT:
                face=-49+idle*3;
                // Floating chat-shaped head and a narrow wheeled base.
                oval(c,art.dark,-19,-10,19,2);rect(c,art.dark,-9,-34,9,-4,5);
                rect(c,art.dark,-28,face-24,28,face+24,10);
                rect(c,art.body,-25,face-21,25,face+21,8);
                for(int i=-1;i<=1;i+=2){
                    line(c,art.dark,i*20,face+9,i*31,face+21+idle*4,5);
                    circle(c,art.light,i*22,face-21,5);
                }
                heart(c,0,face+15,6,art.accent);
                break;
            case FLOOD:
                face=-40+idle*4;
                for(int i=-1;i<=1;i+=2){
                    float x=26*i;
                    line(c,art.dark,0,face,x,face-14,6);
                    float blade=4+10*Math.abs((float)Math.sin(time*16));
                    line(c,art.light,x-blade,face-14,x+blade,face-14,4);
                    line(c,art.accent,i*10,face+11,i*10,face+20+6*attack,4);
                }
                oval(c,art.dark,-23,face-17,23,face+15);
                oval(c,art.body,-20,face-15,20,face+11);break;
            case AD:
                for(int i=-1;i<=1;i+=2){
                    rect(c,INK,18*i-10,-24,18*i+10,1,7);
                    for(int j=0;j<3;j++)line(c,art.light,18*i-6,-20+j*7+left*2,18*i+6,-20+j*7+left*2,2);
                }
                face=-42;
                rect(c,art.dark,-35,-66,35,-14,6);rect(c,art.body,-32,-63,32,-17,4);
                for(int i=-1;i<=1;i+=2)line(c,art.light,i*25,-57,i*25,-24,4);
                if(view==View.FRONT)line(c,art.accent,-16,-24,16,-24,3+attack*3);
                else for(int i=-1;i<=1;i+=2)line(c,art.dark,i*25,-20,-i*25,-60,5);
                break;
            case THIEF:
                face=-25;
                for(int i=-1;i<=1;i+=2)for(int j=0;j<3;j++){
                    float stride=(j%2==0?left:right)*i;
                    float knee=i*(31-j*5);
                    float bend=-39+j*11+stride*3;
                    line(c,art.dark,0,-18,knee,bend,5);
                    line(c,art.body,knee,bend,knee+i*(8-j*2),-19+j*9+stride*4,4);
                }
                line(c,art.dark,0,-35,12+idle*5,-52,5);circle(c,GOLD,12+idle*5,-52,6);
                oval(c,art.body,-21,-43,21,-8);
                for(int i=-1;i<=1;i+=2)line(c,art.light,i*11,-15,i*6,-9+attack*9,4);
                break;
            case CHANNEL:
                for(int i=-1;i<=1;i+=2){
                    line(c,art.dark,0,-61,i*20,-8,8);
                    rect(c,art.body,i*20-7,-11,i*20+7,2,4);
                }
                line(c,art.light,0,-51,0,-80,5);circle(c,art.accent,0,-81,5+2*idle);
                oval(c,art.dark,-31,-73,31,-43);oval(c,art.body,-26,-68,26,-46);
                if(view==View.FRONT)circle(c,art.accent,7*idle,-58,5);
                else for(int i=-1;i<=1;i++)line(c,art.dark,0,-47,16*i,-64,3);
                rect(c,art.body,-17,-43,17,-16,3);face=-30;break;
            case GHOST:
                face=-45+idle*3;
                for(int i=-2;i<=2;i++){
                    float x=i*9;
                    line(c,art.body,x,face+11,x+6*(float)Math.sin(time*4+i),-10+4*idle*i,9);
                }
                oval(c,art.light,-24,face-24,24,face+24);
                oval(c,art.body,-21,face-19,21,face+24);break;
            default:
                float width=18*art.torsoWidth;
                if(limbs==null?damage<2:!limbs.missing(CvsLimbState.LEFT_ARM))arm(c,art,-width+2,left,dir*attack);
                if(limbs==null||!limbs.missing(CvsLimbState.RIGHT_ARM))arm(c,art,width-2,right,dir*attack);
                rect(c,art.dark,-width-2,-39,width+2,-12,7);
                rect(c,armored?art.light:art.body,-width,-36,width,-15,5);
                line(c,art.dark,-width+5,-20,width-5,-20,3);
                c.translate(left*motion.headSwing*.23f,idle+(limbs!=null&&limbs.lostArms()==2?dir*attack*13:0));
                float hw=k==EnemyKind.GIANT?28:k==EnemyKind.SCAM?17:22;
                if(limbs==null||!limbs.missing(CvsLimbState.HEAD)){
                rect(c,art.dark,-hw,-76,hw,-36,10);
                rect(c,art.body,-hw+3,-73,hw-3,-39,8);
                if(k==EnemyKind.SCAM){
                    rect(c,art.dark,-14,-89,14,-72,5);
                    line(c,revealed?art.accent:INK,-28,-72,28,-72,7);
                    if(view==View.FRONT)line(c,art.light,-9,-44,8,-44,3);
                }else if(k==EnemyKind.PREMIUM){
                    for(int i=-1;i<=1;i+=2){
                        line(c,art.light,i*16,-66,i*30,-85,8);
                        if(armored)rect(c,art.light,i*24-9,-48,i*24+9,-21,6);
                    }
                    if(armored)rect(c,art.accent,-21,-75,21,-69,3);
                }else if(k==EnemyKind.GIANT){
                    for(int i=-1;i<=1;i+=2){
                        rect(c,art.dark,i*28-9,-51,i*28+9,-21,4);
                        rect(c,art.body,i*28-7,-48,i*28+7,-27,4);
                        rect(c,art.light,i*17-6,-83,i*17+6,-73,2);
                    }
                    rect(c,INK,-16,-43,16,-36,3);
                    if(view==View.FRONT)for(int i=-1;i<=1;i++)line(c,art.accent,i*9,-41,i*9,-38,3);
                }else{
                    line(c,art.dark,0,-73,idle*4,-86,4);
                    circle(c,art.accent,idle*4,-87,4);
                }
                }
        }
        if(view==View.BACK&&walker){
            rect(c,art.dark,-14,-42,14,-16,5);
            for(int i=-1;i<=1;i+=2){
                rect(c,INK,i*8-4,-38,i*8+4,-19,3);
                line(c,art.accent,i*8,-23,i*8,-20+3*attack,3);
            }
        }
        if(limbs!=null&&limbs.missing(CvsLimbState.HEAD)){
            rect(c,art.dark,-9,-41,9,-35,2);
        }else if(ally!=null){
            // A portrait plate on the rear casing keeps the silhouette and direction.
            circle(c,art.dark,0,face,13);
            avatar.draw(c,ally,0,face,11,opacity);
        }else panel(c,view,face,art.accent,idle>.98f||hit>.75f?0:k==EnemyKind.GIANT?1:2.4f);
        if(armored&&k!=EnemyKind.PREMIUM)line(c,LIGHT,-14,face-10,14,face-10,3);
        if(damage>=1)line(c,art.dark,-10,face+9,-4,face+14,2);
        if(damage>=2)line(c,art.dark,-4,face+14,0,face+10,2);
        if(damage>=3)line(c,art.dark,12,face-12,7,face-6,2);
        }
        c.restoreToCount(save);
        if(walker&&limbs!=null){
            for(int part=0;part<5;part++)if(limbs.age[part]<CvsDamageArt.ARM_FLIGHT){
                float t=limbs.age[part]/CvsDamageArt.ARM_FLIGHT,side=part%2==0?-1:1;
                int savePart=c.save();alpha=(int)(255*CvsDamageArt.partOpacity(t));
                float y=part==CvsLimbState.HEAD?-55:part<2?-28:-8;
                c.translate(side*(18+25*t),y+CvsDamageArt.partY(t));c.rotate(side*170*CvsSkeleton.ease(t));
                if(part==CvsLimbState.HEAD){rect(c,art.dark,-19,-18,19,18,6);rect(c,art.body,-16,-15,16,15,4);panel(c,view,0,art.accent,0);}
                else{line(c,art.dark,0,-8,-5,2,9*art.limbWidth);line(c,art.body,-5,2,1,13,7*art.limbWidth);circle(c,art.light,1,13,4.5f*art.limbWidth);}
                c.restoreToCount(savePart);alpha=opacity;
            }
        }else if(walker&&damage>=2&&lossAge>=0&&lossAge<CvsDamageArt.ARM_FLIGHT){
            float t=lossAge/CvsDamageArt.ARM_FLIGHT;
            int part=c.save();alpha=(int)(opacity*CvsDamageArt.partOpacity(t));
            c.translate(-18*art.torsoWidth-6-25*t,-28+CvsDamageArt.partY(t));
            c.rotate(-170*CvsSkeleton.ease(t));
            line(c,art.dark,0,-8,-5,2,9*art.limbWidth);
            line(c,art.body,-5,2,1,13,7*art.limbWidth);
            circle(c,art.light,1,13,4.5f*art.limbWidth);
            c.restoreToCount(part);alpha=opacity;
        }
    }
}
