package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Independent portrait art, logical column zero remains the near edge.
 * Unit sprites stay upright, projection is shared by placement and rendering. */
final class CvsPortraitArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final CvsFighterAvatar avatar=new CvsFighterAvatar();
    private final CvsRoleIcon icon=new CvsRoleIcon();
    private final CvsFieldArt sweeper=new CvsFieldArt();
    private final CvsBattleModel.Enemy[] enemies=new CvsBattleModel.Enemy[CvsBattleModel.ROWS*CvsBattleModel.ENEMIES_PER_LANE];
    private final int[] lanes=new int[enemies.length];
    private int alpha=255;
    private void color(int tint){p.setColor(tint);p.setAlpha((tint>>>24)*alpha/255);p.setStyle(Paint.Style.FILL);}
    private void rect(Canvas c,int tint,float x,float y,float r,float b,float radius){color(tint);c.drawRoundRect(x,y,r,b,radius,radius,p);}
    private void line(Canvas c,int tint,float x,float y,float x2,float y2,float stroke){color(tint);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);}
    private void circle(Canvas c,int tint,float x,float y,float radius){color(tint);c.drawCircle(x,y,radius,p);}
    private void oval(Canvas c,int tint,float x,float y,float r,float b){color(tint);c.drawOval(x,y,r,b,p);}
    private void tile(Canvas c,CvsBoardGeometry g,float a,float lane,float b,float end,int tint){
        path.rewind();path.moveTo(g.x(a,lane),g.y(a,lane));
        path.lineTo(g.x(b,lane),g.y(b,lane));path.lineTo(g.x(b,end),g.y(b,end));path.lineTo(g.x(a,end),g.y(a,end));
        path.close();color(tint);c.drawPath(path,p);
    }
    private float pos(CvsBattleModel.Enemy e,float a){return CvsSkeleton.lerp(e.previousX,e.x,a);}
    void draw(Canvas c,CvsBoardGeometry g,CvsBattleModel battle,CvsRoster.Fighter[] team,float a,float time,
              int selected,boolean accepted,float feedbackAge,int dragSlot,int dragCell){
        alpha=255;color(0xff192328);c.drawRect(0,0,g.designWidth(),g.designHeight(),p);
        tile(c,g,-.84f,-.08f,CvsBoardGeometry.COLS+.83f,CvsBoardGeometry.ROWS+.08f,0xff101b20);
        for(int col=CvsBoardGeometry.COLS-1;col>=0;col--)for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
            int cell=lane*CvsBoardGeometry.COLS+col;
            tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,((col+lane)&1)==0?0xff304b48:0xff2a423f);
            if(cell==selected && feedbackAge<.42f)tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,
                    accepted?0x8879d7b0:0x88e18379);
            if(dragSlot>=0 && cell==dragCell)tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,
                    battle.canPlaceAt(lane,col,dragSlot)?0x8879d7b0:0x88e18379);
        }
        for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
            float r=lane+.5f;
            rect(c,0xff293a3e,g.x(CvsBoardGeometry.COLS+.36f,r)-12,g.y(CvsBoardGeometry.COLS+.36f,r)-5,
                    g.x(CvsBoardGeometry.COLS+.36f,r)+12,g.y(CvsBoardGeometry.COLS+.36f,r)+5,3);
            CvsBattleModel.Sweep s=battle.sweeps[lane];
            if(!s.used || s.active){
                float col=s.active?CvsSkeleton.lerp(s.previousX,s.x,a):CvsBattleModel.SWEEP_HOME;
                sweeper.drawSweep(c,g.x(col,r),g.y(col,r),g.depthScale(col,r)*.8f,s.active,time);
            }
        }
        int count=0;
        for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++)for(CvsBattleModel.Enemy e:battle.enemies[lane])
            if(e.active && e.kind!=CvsBattleModel.EnemyKind.MAX){
                int i=count++;
                while(i>0 && pos(enemies[i-1],a)<pos(e,a)){enemies[i]=enemies[i-1];lanes[i]=lanes[i-1];i--;}
                enemies[i]=e;lanes[i]=lane;
            }
        int next=0;
        // Painter order across all five lanes, not five separate overlapping stacks.
        for(int col=CvsBoardGeometry.COLS-1;col>=0;col--){
            while(next<count && pos(enemies[next],a)>col+.5f){
                enemy(c,g,enemies[next],lanes[next]+.5f,a,time);next++;
            }
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
                CvsBattleModel.Defender d=battle.defenders[lane][col];
                int slot=d.slot>=0?d.slot:d.defeatedSlot;
                if(slot>=0 && slot<team.length)
                    defender(c,g,team[slot],d,col+.5f,lane+.5f,time,d.slot<0,false,255);
                if(d.blastAge<.48f){
                    float t=d.blastAge/.48f;
                    color(((int)(150*(1-t))<<24)|0x00ffd477);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
                    c.drawCircle(g.x(col+.5f,lane+.5f),g.y(col+.5f,lane+.5f),15+60*t,p);
                }
            }
        }
        while(next<count){enemy(c,g,enemies[next],lanes[next]+.5f,a,time);next++;}
        for(CvsBattleModel.Shot shot:battle.shots)if(shot.active){
            float col=CvsSkeleton.lerp(shot.previousX,shot.x,a),lane=shot.lane+.5f;
            float x=g.x(col,lane),y=g.y(col,lane)-22*g.depthScale(col,lane);
            int tone=team[shot.slot].role.color;
            float radius=6*g.depthScale(col,lane);
            if(battle.team[shot.slot]==CvsBattleModel.Kind.STICKER){
                float phase=CvsSkeleton.clamp01(shot.age/Math.max(.001f,shot.duration));
                y-=26*4*phase*(1-phase);
                rect(c,tone,x-radius*1.5f,y-radius*1.5f,x+radius*1.5f,y+radius*1.5f,3);
            }else{
                line(c,0x5577aac9,x,y+radius*3,x,y,radius);
                rect(c,tone,x-radius,y-radius*1.3f,x+radius,y+radius*1.3f,2);
            }
        }
        if(dragSlot>=0 && dragCell>=0){
            int lane=dragCell/CvsBoardGeometry.COLS,col=dragCell%CvsBoardGeometry.COLS;
            defender(c,g,team[dragSlot],null,col+.5f,lane+.5f,time,false,true,
                    battle.canPlaceAt(lane,col,dragSlot)?170:85);
        }
    }
    private void defender(Canvas c,CvsBoardGeometry g,CvsRoster.Fighter f,CvsBattleModel.Defender d,
                          float col,float lane,float time,boolean defeated,boolean preview,int opacity){
        int save=c.save();
        float s=g.depthScale(col,lane);
        c.translate(g.x(col,lane),g.y(col,lane));
        c.scale(s,s);
        float death=defeated?CvsSkeleton.clamp01(d.defeatAge/CvsFighterMotion.DEATH_DURATION):0;
        alpha=(int)(opacity*(1-death));
        c.rotate(45*death);
        float action=preview||defeated?0:Math.max(0,1-d.shotAge/.23f);
        float hit=preview||defeated?0:Math.max(0,1-d.hitAge/.2f);
        oval(c,0x66000000,-27,-4,27,6);
        line(c,0xff202c31,-10,-15,-13,0,9);line(c,0xff202c31,10,-15,13,0,9);
        rect(c,0xff1a252a,-21,-36,21,-10,7);
        rect(c,f.role.color,-18,-34,18,-13,6);
        // The avatar remains readable, with the class symbol and muzzle facing upfield.
        avatar.draw(c,f,0,-52+3*hit,23,alpha);
        int gear=c.save();c.translate(-12,-34-5*action);
        icon.draw(c,CvsBattleModel.Kind.valueOf(f.role.name()),24,24);
        c.restoreToCount(gear);
        if(!preview && !defeated){
            int damage=CvsDamageArt.stage(d.hp,CvsBattleModel.Kind.valueOf(f.role.name()).hp);
            if(damage>=1)line(c,0xff243137,-13,-23,-5,-17,2);
            if(damage>=2)line(c,0xff243137,12,-31,5,-20,2);
            if(damage>=3)rect(c,0xff27383d,7,-15,15,-11,2);
            if(d.jam>0 && Math.sin(time*8)>0)circle(c,0xffe6b278,19,-40,3);
            if(f.role.name().equals("VOICE") && action>0){
                color(0x7791d8ef);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
                c.drawArc(-25,-85-25*(1-action),25,-35,-150,120,false,p);
            }
        }
        c.restoreToCount(save);alpha=255;
    }
    private void enemy(Canvas c,CvsBoardGeometry g,CvsBattleModel.Enemy e,float lane,float a,float time){
        float col=pos(e,a);
        int save=c.save();
        float s=g.depthScale(col,lane)*e.kind.scale;
        c.translate(g.x(col,lane)+(e.visualSlot%3-1)*3,g.y(col,lane)+(e.visualSlot/3)*3);
        c.scale(s,s);
        float death=e.deathAge<0?0:CvsSkeleton.clamp01(e.deathAge/CvsBattleModel.DEATH_DURATION);
        alpha=(int)(255*(1-death)*(e.phased?.35f:1));
        CvsEnemyAppearance art=CvsEnemyAppearance.forKind(e.kind);
        float step=(float)Math.sin(CvsSkeleton.lerp(e.previousDistance,e.distance,a)*14)*7*CvsSkeleton.lerp(e.previousWalk,e.walk,a);
        float hit=Math.max(0,1-e.hitAge/.20f),attack=e.attackAge<0?0:Math.max(0,1-Math.abs(e.attackAge-e.kind.strikeTime())/.22f);
        c.rotate(75*death);
        c.translate(0,-2*hit+4*attack);
        oval(c,0x66000000,-28,-5,28,8);
        line(c,art.dark,-10,-18,-13,step,10);
        line(c,art.dark,10,-18,13,-step,10);
        int damage=CvsDamageArt.stage(e.hp,e.kind.hp);
        float width=18*art.torsoWidth;
        if(damage<2)line(c,art.body,-width+2,-30,-width-7,-11+step*.5f+8*attack,8);
        else if(e.armLossAge<.65f){
            float t=e.armLossAge/.65f;
            line(c,art.body,-width-7-15*t,-28+24*t,-width-10-19*t,-14+40*t,7);
        }
        line(c,art.body,width-2,-30,width+7,-11-step*.5f+8*attack,8);
        rect(c,art.dark,-width-2,-39,width+2,-12,7);
        rect(c,e.armor>0?art.light:art.body,-width,-36,width,-15,5);
        rect(c,art.dark,-24,-79,24,-36,10);
        rect(c,art.light,-21,-76,21,-39,8);
        rect(c,0xff20262d,-17,-67,17,-50,5);
        circle(c,art.accent,-8,-58,3.3f);circle(c,art.accent,8,-58,3.3f);
        if(e.kind==CvsBattleModel.EnemyKind.SCAM)rect(c,e.revealed?art.body:art.dark,-26,-79,26,-72,2);
        else if(e.kind==CvsBattleModel.EnemyKind.AD)rect(c,art.accent,-17,-35,17,-25,2);
        else if(e.kind==CvsBattleModel.EnemyKind.CHANNEL)oval(c,art.dark,-28,-65,28,-48);
        else if(e.kind==CvsBattleModel.EnemyKind.THIEF)line(c,art.accent,-width,-26,width,-26,5);
        else if(e.kind==CvsBattleModel.EnemyKind.PREMIUM && e.armor>0)rect(c,art.accent,-22,-76,22,-70,3);
        else if(e.kind==CvsBattleModel.EnemyKind.FLOOD){
            rect(c,art.body,-20,-85,9,-77,3);rect(c,art.body,4,-91,24,-81,3);
        }else if(e.kind==CvsBattleModel.EnemyKind.GHOST)oval(c,art.light,-24,-47,24,-30);
        else {line(c,art.dark,0,-78,0,-86,3);circle(c,art.accent,0,-87,3);}
        if(damage>=1)line(c,art.dark,5,-33,-3,-25,2);
        if(damage>=2)line(c,art.dark,-3,-25,5,-17,2);
        if(damage>=3){line(c,art.dark,11,-74,4,-65,2);line(c,art.dark,4,-65,12,-57,2);}
        if(e.slow>0)line(c,0xff91d8ef,-12,-15,12,-15,3);
        c.restoreToCount(save);alpha=255;
    }
}
