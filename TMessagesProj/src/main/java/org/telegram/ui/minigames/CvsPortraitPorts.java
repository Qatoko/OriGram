package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Five network sockets, with a short scan-in anchored to the actual spawn. */
final class CvsPortraitPorts {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
    private void rect(Canvas c,int tint,float x,float y,float r,float b,float rad){
        color(tint);c.drawRoundRect(x,y,r,b,rad,rad,p);
    }
    private void line(Canvas c,int tint,float x,float y,float a,float b,float width){
        color(tint);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,a,b,p);
    }
    private int fade(int tint,float a){return ((int)((tint>>>24)*CvsSkeleton.clamp01(a))<<24)|(tint&0xffffff);}
    void draw(Canvas c,CvsBoardGeometry g,CvsBattleModel battle){
        for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
            if(!battle.activeLane(lane))continue;
            float r=lane+.5f;
            float x=g.x(CvsBattleModel.SPAWN_X,r),y=g.y(CvsBattleModel.SPAWN_X,r);
            float width=(g.x(CvsBattleModel.SPAWN_X,r+.38f)-g.x(CvsBattleModel.SPAWN_X,r-.38f))*.5f;
            if(g.horizontal())width=14*g.depthScale(CvsBattleModel.SPAWN_X,r)+7;
            float glow=0;int tone=0xff86d7c6;
            for(CvsBattleModel.Enemy e:battle.enemies[lane])
                if(e.active&&e.kind!=CvsBattleModel.EnemyKind.MAX&&e.spawnAge<.65f&&e.spawnX>=CvsBoardGeometry.COLS){
                    float amount=CvsSpawnMotion.glow(e.spawnAge);
                    if(amount>glow){glow=amount;tone=CvsEnemyAppearance.forKind(e.kind).accent;}
                }
            if(!battle.boss.active&&!battle.boss.defeated){
                rect(c,0xff293a3e,x-width,y-9,x+width,y+8,5);
                rect(c,0xff10191f,x-width+3,y-6,x+width-3,y+5,3);
                line(c,0xff3d5656,x-width+5,y+5,x+width-5,y+5,1.3f);
                for(int i=-1;i<=1;i++)rect(c,fade(tone,.30f+.65f*glow),x+i*6-1.5f,y-2,x+i*6+1.5f,y+2,1);
            }
            if(glow>0){
                color(fade(tone,.12f*glow));
                path.rewind();path.moveTo(x-width,y);path.lineTo(x-width*.65f,y-47);
                path.lineTo(x+width*.65f,y-47);path.lineTo(x+width,y);path.close();c.drawPath(path,p);
                line(c,fade(tone,.65f*glow),x-width,y,x+width,y,2.4f);
            }
        }
    }
    void summoned(Canvas c,CvsBoardGeometry g,CvsBattleModel.Enemy e,float lane){
        if(e.spawnX>=CvsBoardGeometry.COLS||e.spawnAge>=.65f)return;
        float t=CvsSpawnMotion.glow(e.spawnAge);
        float x=g.x(e.spawnX,lane),y=g.y(e.spawnX,lane);
        float s=g.depthScale(e.spawnX,lane);
        color(fade(CvsEnemyAppearance.forKind(e.kind).accent,t*.75f));
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);
        float radius=(12+30*(1-t))*s;
        c.drawOval(x-radius,y-radius*.4f,x+radius,y+radius*.4f,p);
        p.setStyle(Paint.Style.FILL);
    }
}
