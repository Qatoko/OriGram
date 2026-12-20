package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** MIN command chassis. Its five visible ports use the exact
 * lane coordinates of the shared-health combat targets. No HP overlay. */
final class CvsPortraitMinRenderer {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final CvsEffectRenderer fx=new CvsEffectRenderer();
    private int alpha=255;
    private void color(int tint){
        p.setColor(tint);p.setAlpha((tint>>>24)*alpha/255);p.setStyle(Paint.Style.FILL);
    }
    private void rect(Canvas c,int tint,float l,float t,float r,float b,float radius){
        color(tint);c.drawRoundRect(l,t,r,b,radius,radius,p);
    }
    private void line(Canvas c,int tint,float x,float y,float a,float b,float w){
        color(tint);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,a,b,p);
    }
    private void circle(Canvas c,int tint,float x,float y,float radius){
        color(tint);c.drawCircle(x,y,radius,p);
    }
    private void tile(Canvas c,CvsBoardGeometry g,float a,float b,float lane,int tint){
        path.rewind();path.moveTo(g.x(a,lane),g.y(a,lane));
        path.lineTo(g.x(b,lane),g.y(b,lane));path.lineTo(g.x(b,lane+1),g.y(b,lane+1));
        path.lineTo(g.x(a,lane+1),g.y(a,lane+1));path.close();
        color(tint);c.drawPath(path,p);
    }
    void warning(Canvas c,CvsBoardGeometry g,CvsBossState b){
        if(!b.active||b.warningLane<0)return;
        float charge=CvsBossMotion.charge(b.warningTime),lane=b.warningLane;
        tile(c,g,0,CvsBoardGeometry.COLS,lane,((int)(38+65*charge)<<24)|0x00e39b87);
        for(int i=0;i<2;i++){
            float r=lane+(i==0?.045f:.955f);
            line(c,0xffe6aa93,g.x(0,r),g.y(0,r),g.x(CvsBoardGeometry.COLS,r),g.y(CvsBoardGeometry.COLS,r),1.6f);
        }
        // Ground chevrons point towards the player in the affected lane.
        for(int col=0;col<CvsBoardGeometry.COLS;col+=2){
            float d=col+.5f,x=g.x(d,lane+.5f),y=g.y(d,lane+.5f);
            float s=g.depthScale(d,lane+.5f);
            int tint=((int)(105+120*charge)<<24)|0x00f2b79b;
            if(g.horizontal()){line(c,tint,x+5*s,y-9*s,x-4*s,y,2);line(c,tint,x-4*s,y,x+5*s,y+9*s,2);}
            else {line(c,tint,x-9*s,y-5*s,x,y+4*s,2);line(c,tint,x,y+4*s,x+9*s,y-5*s,2);}
        }
    }
    void pulse(Canvas c,CvsBoardGeometry g,CvsBossState b){
        if(!b.active||b.pulseLane<0||b.pulseAge>=.55f)return;
        float t=CvsSkeleton.clamp01(b.pulseAge/.55f),lane=b.pulseLane;
        float front=CvsSkeleton.lerp(CvsBossState.X,-.2f,t);
        float lo=Math.max(-.2f,front-.65f),hi=Math.min(CvsBossState.X,front+.8f);
        tile(c,g,lo,hi,lane,((int)(150*CvsBossMotion.pulse(b.pulseAge))<<24)|0x00b8a6e9);
        float y=g.y(front,lane+.5f),x1=g.x(front,lane+.06f),x2=g.x(front,lane+.94f);
        line(c,((int)(220*(1-t))<<24)|0x00e4d7ff,x1,g.horizontal()?g.y(front,lane+.06f):y,x2,g.horizontal()?g.y(front,lane+.94f):y,3);
    }
    void draw(Canvas c,CvsBoardGeometry g,CvsBossState b,float time,CvsCharacterRig.View view){
        if(!b.active&&(!b.defeated||b.deathAge>=CvsBossState.DEATH_DURATION))return;
        float death=b.defeated?CvsBossMotion.death(b.deathAge):0;
        float entry=b.defeated?1:CvsBossMotion.entrance(b.entranceAge);
        alpha=b.defeated?(int)(255*CvsBossMotion.opacity(b.deathAge)):255;
        float recoil=CvsBossMotion.recoil(b.hitAge);
        int phase=Math.max(1,Math.min(3,b.phase));
        int metal=b.finalBoss?0xff963f4b:phase==1?0xff7779ad:phase==2?0xff886fae:0xffb16d83;
        int light=b.finalBoss?0xffffc37f:phase==1?0xffc7c9f0:phase==2?0xffdbc1f4:0xffffb1a3;
        if(g.horizontal()){
            float x=g.x(CvsBossState.X,2.5f),y1=g.y(CvsBossState.X,.5f),y2=g.y(CvsBossState.X,4.5f);
            float hw=18*entry;rect(c,0xff212839,x-hw-4,y1-15,x+hw+4,y2+15,8);
            rect(c,metal,x-hw,y1-12,x+hw,y2+12,6);
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
                float y=g.y(CvsBossState.X,lane+.5f),open=CvsBossMotion.portOpen(b,lane)*entry;
                rect(c,0xff202738,x-hw-6,y-9,x+hw-3,y+9,4);
                circle(c,b.warningLane==lane||open>.01f?light:0xffa6a8c9,x-hw,y,3+open*4);
                if(b.summonLane==lane&&b.summonAge<.65f)fx.sparks(c,b.summonAge/.65f,x,y,6,30,light);
                if(b.defeated&&b.deathAge<1.6f)fx.sparks(c,b.deathAge/1.6f,x,y,5,45,light);
            }
            alpha=255;return;
        }
        float left=g.x(CvsBossState.X,.5f),right=g.x(CvsBossState.X,4.5f);
        float cx=(left+right)*.5f;
        float portY=g.y(CvsBossState.X,2.5f)-25*g.depthScale(CvsBossState.X,2.5f);
        float top=Math.max(g.waveY()+14,portY-52),bottom=Math.max(top+24,portY-8);
        float center=(top+bottom)*.5f;
        int save=c.save();
        // Chassis unfolds in place above the ports; port anchors stay fixed.
        c.translate(0,-22*(1-entry)-3*recoil+6*death);
        c.scale(.62f+.38f*entry,.84f+.16f*entry,cx,center);
        c.rotate(3*death,cx,center);
        rect(c,0xff212839,left-27,top,right+27,bottom+4,10);
        rect(c,metal,left-24,top+3,right+24,bottom,8);
        rect(c,0xff363953,left-20,top+7,right+20,bottom-3,6);
        for(int side=-1;side<=1;side+=2)for(int i=0;i<4;i++){
            float x=cx+side*(45+i*13);
            line(c,0xff242737,x,top+10,x,bottom-6,4);
        }
        float half=b.finalBoss?48:31;
        float faceL=cx-half,faceR=cx+half;
        rect(c,light,faceL,top-2,faceR,bottom+2,8);
        rect(c,0xff202738,faceL+3,top+1,faceR-3,bottom-1,6);
        if(b.finalBoss){
            for(int side=-1;side<=1;side+=2){
                float x=cx+side*69;
                rect(c,metal,x-12,top-10,x+12,bottom+1,5);
                circle(c,0xff2b3140,x,center,9);
                line(c,light,x,center,x+6*(float)Math.cos(time*phase),center+6*(float)Math.sin(time*phase),3);
            }
        }
        if(view==CvsCharacterRig.View.BACK){
            for(int i=-2;i<=2;i++)line(c,metal,cx+9*i,top+7,cx+9*i,bottom-7,4);
            for(int side=-1;side<=1;side+=2)circle(c,light,cx+side*(half-6),center,2);
        }else{
            float eyeY=top+8,eyeH=b.defeated?1:Math.sin(time*5)>.985?2:6;
            rect(c,light,cx-17,eyeY,cx-7,eyeY+eyeH,2);
            rect(c,light,cx+7,eyeY,cx+17,eyeY+eyeH,2);
            color(0xfff5efff);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(11);
            c.drawText(b.finalBoss?"Роскомзапрет":CvsBossState.DISPLAY_NAME,cx,bottom-4,p);
        }
        for(int i=0;i<phase;i++)circle(c,light,cx+(i-(phase-1)*.5f)*8,top-6,2);
        if(phase>=2){
            line(c,0xff242737,left-12,top+5,left+7,center,2);
            line(c,0xff242737,left+7,center,left-3,bottom-3,2);
        }
        if(phase==3){
            line(c,0xff382c43,right+11,top+4,right-5,center,2.5f);
            line(c,0xff382c43,right-5,center,right+4,bottom-1,2.5f);
        }
        if(b.hitAge<.18f&&b.active)
            rect(c,((int)(85*recoil)<<24)|0x00ffffff,left-24,top+3,right+24,bottom,8);
        c.restoreToCount(save);
        for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
            float r=lane+.5f,x=g.x(CvsBossState.X,r);
            float power=b.defeated?1:CvsBossMotion.startupPort(b.entranceAge,lane);
            float open=CvsBossMotion.portOpen(b,lane)*entry;
            float ext=5*open;
            line(c,0xff23283c,x,bottom-1,x,portY,10);
            line(c,metal,x,bottom-1,x,portY,6);
            rect(c,0xff282b42,x-14,portY-9,x+14,portY+9+ext,6);
            rect(c,metal,x-11,portY-7,x+11,portY+6+ext,4);
            rect(c,0xff202738,x-8,portY+1,x+8,portY+7+ext,3);
            int idleLight=power>.95f?0xffa6a8c9:0xff41465b;
            rect(c,open>.01f?light:idleLight,x-6,portY+3,x+6,portY+5+ext,2);
            if(b.active&&power>0&&power<1){
                circle(c,((int)(210*(1-power))<<24)|(light&0xffffff),x,portY+4,2+power*7);
            }
            if(b.warningLane==lane&&b.active)circle(c,0xfff2b79b,x,portY-4,2+2*open);
            if(b.summonLane==lane&&b.summonAge<.65f)
                fx.sparks(c,b.summonAge/.65f,x,portY+8,6,30,light);
            if(b.defeated&&b.deathAge<1.6f)
                fx.sparks(c,b.deathAge/1.6f,x,portY,5,45,light);
        }
        if(b.active&&b.phaseAge<.8f)fx.sparks(c,b.phaseAge/.8f,cx,center,12,65,light);
        alpha=255;
    }
}
