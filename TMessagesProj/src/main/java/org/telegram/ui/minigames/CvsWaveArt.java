package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Bottom-right deployment rail. Reads the scheduler, has no touch targets. */
final class CvsWaveArt {
    private static final int EMPTY=0xff667b7c, TRACK=0xff3a4b50,
            DEPLOYED=0xff9aaead, ACTIVE=0xfff0cc82, DONE=0xff82c9a7,
            TERMINAL=0xffd69a93;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();

    private void color(int color,Paint.Style style,float stroke) {
        p.setColor(color);p.setStyle(style);p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    }
    private void diamond(Canvas c,float x,float y,float size) {
        path.rewind();path.moveTo(x,y-size);path.lineTo(x+size,y);
        path.lineTo(x,y+size);path.lineTo(x-size,y);path.close();c.drawPath(path,p);
    }

    void draw(Canvas c,CvsBoardGeometry board,CvsBattleModel battle,float time) {
        CvsLevel level=battle.level;
        if(level==null)return;
        int waves=level.waveCount(),count=waves+(level.requiresBoss?1:0);
        if(count==0)return;
        float spacing=Math.min(28f,Math.min(260f,board.designWidth()*.30f)/count);
        float right=board.portrait()?(board.designWidth()+count*spacing)*.5f:board.designWidth()-18f;
        float left=right-count*spacing,y=board.waveY();
        color(0xcc141e24,Paint.Style.FILL,1);
        c.drawRoundRect(left-10,y-12,right+8,y+12,8,8,p);
        color(TRACK,Paint.Style.STROKE,2.4f);
        c.drawLine(left,y,right,y,p);
        float progress=Math.min(count,level.waveProgress());
        color(DEPLOYED,Paint.Style.STROKE,2.4f);
        if(progress>0)c.drawLine(right-progress*spacing,y,right,y,p);

        for(int i=1;i<=count;i++) {
            float x=right-i*spacing;
            boolean boss=i>waves;
            CvsLevel.WaveMark mark=boss
                    ?(battle.boss.defeated?CvsLevel.WaveMark.CLEARED:
                    level.bossStarted?CvsLevel.WaveMark.SPAWNING:CvsLevel.WaveMark.UPCOMING)
                    :level.waveMark(i);
            boolean finalWave=!boss && i==waves;
            float radius=Math.min(5.5f,spacing*.28f);
            int tint=mark==CvsLevel.WaveMark.CLEARED?DONE:
                    mark==CvsLevel.WaveMark.SPAWNING?(boss?TERMINAL:ACTIVE):
                    mark==CvsLevel.WaveMark.DEPLOYED?DEPLOYED:EMPTY;
            // Cut the track beneath hollow nodes for a distinct, readable silhouette.
            color(0xff192328,Paint.Style.FILL,1);
            c.drawCircle(x,y,radius+2,p);
            color(tint,Paint.Style.STROKE,1.5f);
            if(boss) c.drawRoundRect(x-radius,y-radius,x+radius,y+radius,2,2,p);
            else diamond(c,x,y,radius);
            if(finalWave)diamond(c,x,y,radius+2.7f);
            if(mark==CvsLevel.WaveMark.SPAWNING) {
                float pulse=.5f+.5f*(float)Math.sin(time*5);
                color(tint,Paint.Style.FILL,1);
                c.drawCircle(x,y,1.8f+pulse*1.1f,p);
            } else if(mark==CvsLevel.WaveMark.DEPLOYED) {
                color(tint,Paint.Style.FILL,1);
                c.drawCircle(x,y,1.6f,p);
            } else if(mark==CvsLevel.WaveMark.CLEARED) {
                color(tint,Paint.Style.STROKE,1.5f);
                c.drawLine(x-2.7f,y,x-.6f,y+2,p);
                c.drawLine(x-.6f,y+2,x+3f,y-2.4f,p);
            }
        }
        color(DEPLOYED,Paint.Style.FILL,1);
        c.drawCircle(right,y,2.2f,p);
    }
}
