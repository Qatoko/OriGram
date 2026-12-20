package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Projected, lightweight portrait-only effects. All ages are simulation time. */
final class CvsPortraitEffects {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final CvsEffectRenderer particles=new CvsEffectRenderer();
    private void color(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void rect(Canvas c,int tint,float x,float y,float r,float b,float radius){color(tint);c.drawRoundRect(x,y,r,b,radius,radius,p);}
    private void circle(Canvas c,int tint,float x,float y,float radius){color(tint);c.drawCircle(x,y,radius,p);}
    private void line(Canvas c,int tint,float x,float y,float x2,float y2,float stroke){
        color(tint);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);
    }
    private void arc(Canvas c,int tint,float x,float y,float rx,float ry,float start,float sweep,float stroke){
        color(tint);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(x-rx,y-ry,x+rx,y+ry,start,sweep,false,p);p.setStyle(Paint.Style.FILL);
    }
    private int fade(int tint,float opacity){return ((int)((tint>>>24)*CvsSkeleton.clamp01(opacity))<<24)|(tint&0xffffff);}
    void shot(Canvas c,CvsBoardGeometry g,CvsBattleModel.Shot shot,CvsBattleModel.Kind kind,int tone,float a){
        float col=CvsSkeleton.lerp(shot.previousX,shot.x,a),lane=shot.lane+.5f;
        float scale=g.depthScale(col,lane);
        float x=g.x(col,lane),y=g.y(col,lane)-(CvsAttackHeight.high(kind)?60:25)*scale;
        int save=c.save();c.translate(x,y);c.scale(scale,scale);
        if(kind!=CvsBattleModel.Kind.STICKER){if(g.horizontal())c.rotate(90);if(shot.direction<0)c.rotate(180);}
        switch(kind){
            case STICKER: {
                float t=CvsSkeleton.clamp01(shot.age/Math.max(.001f,shot.duration));
                // Shadow stays on the trajectory; the card itself follows a short lob.
                rect(c,0x5520272b,-9,16,9,21,3);
                c.translate(0,-(58+Math.min(45,Math.abs(shot.endX-shot.startX)*5))*4*t*(1-t));c.rotate(t*300*shot.direction);
                rect(c,0xff243137,-13,-13,13,13,5);
                rect(c,tone,-11,-11,11,11,4);
                circle(c,0xff243137,-4,-3,2);circle(c,0xff243137,4,-3,2);
                arc(c,0xff243137,0,1,6,5,0,180,1.8f);break;
            }
            case PIERCER:
                line(c,0x77d6e5ec,0,0,0,30,4);
                line(c,tone,-4,4,0,-15,4);line(c,tone,4,4,0,-15,4);
                line(c,0xfffcfbef,0,-12,0,8,2);break;
            case FLOODER:
                rect(c,0x6677aac9,-3,-5,3,24,2);
                rect(c,tone,-5,-10,5,9,3);
                rect(c,0xffd5efff,-2,-8,2,-3,2);break;
            case SILENT:
                color(0x667d71a4);c.drawOval(-8,-9,8,24,p);
                circle(c,0xff322f49,0,0,12);circle(c,tone,0,0,9);
                circle(c,0xffe6dfff,-2,-3,4);break;
            case MODERATOR:
                circle(c,tone,0,0,9);
                line(c,0xffe6faff,-5,0,5,0,2);line(c,0xffe6faff,0,-5,0,5,2);
                line(c,0xffe6faff,-3,-3,3,3,1);line(c,0xffe6faff,3,-3,-3,3,1);break;
            case REACTOR:
                color(tone);path.rewind();path.moveTo(0,-11);
                path.cubicTo(-17,2,-7,14,0,5);path.cubicTo(7,14,17,2,0,-11);
                path.close();c.drawPath(path,p);break;
            case REPOSTER:
                color(tone);path.rewind();path.moveTo(0,-13);path.lineTo(-9,-2);
                path.lineTo(-4,-2);path.lineTo(-4,11);path.lineTo(4,11);
                path.lineTo(4,-2);path.lineTo(9,-2);path.close();c.drawPath(path,p);break;
            default:
                rect(c,0xff243137,-12,-9,12,9,4);
                rect(c,tone,-10,-7,10,7,3);
                color(tone);path.rewind();path.moveTo(-6,6);path.lineTo(0,6);path.lineTo(-6,12);path.close();c.drawPath(path,p);
                line(c,0xff243137,-6,-2,6,-2,1.8f);
                line(c,0xff243137,-6,2,3,2,1.8f);
        }
        c.restoreToCount(save);
    }
    void voice(Canvas c,CvsBoardGeometry g,float col,float lane,float age){
        if(age<0 || age>=.35f)return;
        float t=age/.35f,front=col+CvsBattleModel.VOICE_RANGE*t;
        float x=g.x(front,lane),y=g.y(front,lane)-24*g.depthScale(front,lane);
        float s=g.depthScale(front,lane);
        arc(c,fade(0xffb6a5ea,1-t),x,y,30*s,16*s,195,150,2.4f);
        arc(c,fade(0xffb6a5ea,.75f*(1-t)),x,y+11*s,40*s,23*s,195,150,2.2f);
    }
    void blast(Canvas c,CvsBoardGeometry g,float col,float lane,float age){
        if(age<0||age>=.48f)return;
        float t=age/.48f,extent=1.8f*CvsSkeleton.ease(t);
        float near=g.y(col-extent,lane),far=g.y(col+extent,lane);
        float left=g.x(col,Math.max(0,lane-1.5f)*1f),right=g.x(col,Math.min(CvsBoardGeometry.ROWS,lane+1.5f));
        float x=g.x(col,lane),y=g.y(col,lane);
        float rx=g.horizontal()?Math.max(8,Math.abs(g.x(col+extent,lane)-g.x(col-extent,lane))*.5f):Math.max(8,(right-left)*.5f*CvsSkeleton.ease(t));
        float ry=g.horizontal()?Math.max(5,Math.abs(g.y(col,lane+1)-g.y(col,lane-1))*.5f*CvsSkeleton.ease(t)):Math.max(5,(near-far)*.5f);
        arc(c,fade(0xffe49c87,1-t),x,y,rx,ry,0,360,3);
        particles.sparks(c,t,x,y-9,12,66,0xffffb293);
    }
    void sweepTrail(Canvas c,CvsBoardGeometry g,float col,float lane){
        float rear=col-.6f;
        float x=g.x(col,lane),y=g.y(col,lane);
        float s=g.depthScale(col,lane);
        for(int i=0;i<3;i++){
            float side=(i-1)*13*s;
            line(c,0x99a8ddd0,x+(g.horizontal()?0:side),y+7*s+(g.horizontal()?side:0),g.x(rear,lane)+(g.horizontal()?0:side),g.y(rear,lane)+(g.horizontal()?side:0),2.5f);
        }
        float left=g.x(col,lane-.43f),right=g.x(col,lane+.43f);
        if(g.horizontal())line(c,0xffa8ddd0,x,y-10*s,x,y+10*s,3);else line(c,0xffa8ddd0,left,y-7*s,right,y-7*s,3);
    }
    void events(Canvas c,CvsBoardGeometry g,CvsBattleVisualEvents visuals){
        for(CvsBattleVisualEvents.Event e:visuals.events)if(e.active()){
            float t=e.age/CvsBattleVisualEvents.DURATION,lane=e.lane+.5f;
            float x=g.x(e.from,lane),y=g.y(e.from,lane)-20*g.depthScale(e.from,lane);
            if(e.type==CvsBattleVisualEvents.Type.STICKER_LAND){
                float extent=CvsBattleModel.STICKER_RADIUS*CvsSkeleton.ease(t);
                float ry=Math.max(5,(g.y(e.from-extent,lane)-g.y(e.from+extent,lane))*.5f);
                float rx=(g.x(e.from,lane+.43f)-g.x(e.from,lane-.43f))*.5f*CvsSkeleton.ease(t);
                if(g.horizontal()){rx=Math.abs(g.x(e.from+extent,lane)-g.x(e.from-extent,lane))*.5f;ry=Math.max(5,Math.abs(g.y(e.from,lane+.43f)-g.y(e.from,lane-.43f))*.5f*CvsSkeleton.ease(t));}
                arc(c,fade(0xffd5a5bc,1-t),x,y,Math.max(5,rx),ry,0,360,2.5f);
                particles.sparks(c,t,x,y,8,34,0xffd5a5bc);
            }else{
                float tx=g.x(e.to,lane),ty=g.y(e.to,lane)-20*g.depthScale(e.to,lane);
                float px=x,py=y;
                for(int i=1;i<=5;i++){
                    float q=i/5f;
                    float nx=CvsSkeleton.lerp(x,tx,q)+(i==5?0:((i%2==0?1:-1)*5*(1-t)));
                    float ny=CvsSkeleton.lerp(y,ty,q);
                    line(c,fade(0xffbca9f0,1-t),px,py,nx,ny,3);
                    line(c,fade(0xfff0e7ff,1-t),px,py,nx,ny,1);
                    px=nx;py=ny;
                }
            }
        }
    }
    void enemy(Canvas c,CvsBattleModel.Enemy e,CvsEnemyAppearance art){
        if(e.hitAge<.32f)particles.sparks(c,e.hitAge/.32f,0,-52,5,28,art.accent);
        if(e.armorBreakAge<.55f)particles.sparks(c,e.armorBreakAge/.55f,0,-59,9,45,0xffddd0ff);
        if(e.deathAge>=.55f && e.deathAge<1.4f)
            particles.sparks(c,(e.deathAge-.55f)/.85f,0,-28,10,55,art.light);
        if(e.hp<=0)return;
        if(e.freeze>0){
            arc(c,0xffa6e2fc,0,-12,24,10,-90,360*Math.min(1,e.freeze/8f),2.6f);
        }
        if(e.slow>0){
            // A restrained cyan ring marks movement debuffs, including the active ability.
            arc(c,0x997ec9dd,0,1,25,9,0,360,2.4f);
        }
        if(e.abilityAge<.48f){
            float t=e.abilityAge/.48f;
            particles.sparks(c,t,0,-38,6,34,e.kind==CvsBattleModel.EnemyKind.THIEF?0xffffd477:0xffa8c8ed);
        }
        float t=(e.attackAge-e.kind.strikeTime())/.28f;
        if(t<0 || t>=1)return;
        int tint=fade(art.accent,1-t);
        float y=-14+23*t;
        switch(e.kind){
            case AD:case PREMIUM:case GIANT:
                arc(c,tint,0,y,32,14,10,160,4);break;
            case FLOOD:
                for(int i=0;i<3;i++)rect(c,tint,-14+10*i,y+4*i,-7+10*i,y+7+4*i,2);break;
            case CHANNEL:
                arc(c,tint,0,y,20+10*t,10+7*t,0,180,2.5f);break;
            case GHOST:
                circle(c,tint,0,y,8+4*t);break;
            default:
                rect(c,tint,-10,y-5,10,y+5,3);
        }
    }
    void defender(Canvas c,CvsBattleModel.Defender d,int tone,boolean defeated){
        if(defeated){
            if(d.defeatAge<CvsFighterMotion.DEATH_DURATION)
                particles.sparks(c,d.defeatAge/CvsFighterMotion.DEATH_DURATION,0,-25,7,32,tone);
        }else if(d.hitAge<.25f)particles.sparks(c,d.hitAge/.25f,0,-35,5,23,0xffffe0a1);
    }
}
