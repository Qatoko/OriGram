package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Original fictional command mech. Each lane port follows the actual projected
 * boss target; visual state never modifies the combat model. */
final class CvsMinRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final CvsEffectRenderer effects = new CvsEffectRenderer();
    private static final String[] PHASES = {"I", "II", "III"};
    private final float[] px = new float[CvsBoardGeometry.ROWS];
    private final float[] py = new float[CvsBoardGeometry.ROWS];
    private int alpha = 255;

    private void color(int c) {
        paint.setColor(c);
        paint.setAlpha((c >>> 24) * alpha / 255);
        paint.setStyle(Paint.Style.FILL);
    }
    private void rect(Canvas c,int tint,float l,float t,float r,float b,float radius) {
        color(tint); c.drawRoundRect(l,t,r,b,radius,radius,paint);
    }
    private void oval(Canvas c,int tint,float l,float t,float r,float b) {
        color(tint); c.drawOval(l,t,r,b,paint);
    }
    private void line(Canvas c,int tint,float x,float y,float x2,float y2,float w) {
        color(tint); paint.setStrokeWidth(w); paint.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x,y,x2,y2,paint);
    }
    private void poly(Canvas c,int tint) {
        path.close(); color(tint); c.drawPath(path,paint);
    }

    void draw(Canvas c, CvsBoardGeometry board, CvsBossState b, float time) {
        if (!b.active && (!b.defeated || b.deathAge >= CvsBossState.DEATH_DURATION)) return;
        float death = b.defeated ? CvsBossMotion.death(b.deathAge) : 0;
        float entry = b.defeated ? 1 : CvsBossMotion.entrance(b.entranceAge);
        alpha = b.defeated ? (int)(255 * CvsBossMotion.opacity(b.deathAge)) : 255;
        float recoil = CvsBossMotion.recoil(b.hitAge);
        int phase = Math.max(1, Math.min(3,b.phase));
        int metal = phase == 1 ? 0xff7779ad : phase == 2 ? 0xff886fae : 0xffb16d83;
        int light = phase == 1 ? 0xffc7c9f0 : phase == 2 ? 0xffdbc1f4 : 0xffffb1a3;
        float shift = (1-entry)*25 + 13*death + recoil*3;
        for(int r=0;r<CvsBoardGeometry.ROWS;r++) {
            float depth = r+.72f;
            px[r]=board.x(CvsBossState.X,depth);
            py[r]=board.y(depth)-36*board.actorScale(depth);
        }
        // The tall support column unfolds; the actual hit ports remain at lane targets.
        float spineX=970+shift, top=py[0]-34, bottom=py[4]+31;
        float center=(top+bottom)*.5f;
        oval(c,0x65000000,spineX-43,bottom-1,spineX+35,bottom+16);
        int save=c.save();
        c.translate(spineX,center+22*death);
        c.rotate(7*death);
        float h=(bottom-top)*.5f;
        float extension=.72f+.28f*entry;
        c.scale(1,extension*(1-.16f*death));
        path.rewind(); path.moveTo(-26,-h); path.lineTo(22,-h);
        path.lineTo(36,-h+27); path.lineTo(33,h-16); path.lineTo(18,h);
        path.lineTo(-26,h); path.lineTo(-37,h-21); path.lineTo(-37,-h+20);
        poly(c,0xff292b42);
        rect(c,metal,-30,-h+5,28,h-7,17);
        rect(c,0xff363953,-22,-h+15,19,h-17,12);
        // Cooling fins, central control face and a crest that changes as it weakens.
        for(int i=0;i<5;i++) rect(c,0xff242737,-13,-h+26+i*7,12,-h+29+i*7,1);
        rect(c,light,-29,-42,25,24,12);
        rect(c,0xff202738,-25,-38,21,19,9);
        float blink = (float)Math.sin(time*1.6*Math.PI);
        float eye = b.defeated ? 0 : blink > .98f ? 2 : 8;
        rect(c,light,-19,-25,-9,-25+eye,2);
        rect(c,light,0,-25,10,-25+eye,2);
        if (phase==3) {
            line(c,0xfff0a2a3,-18,-29,-8,-22,2);
            line(c,0xfff0a2a3,-1,-22,10,-29,2);
        }
        rect(c,metal,-16,-8,13,-4,2);
        color(0xfff5efff); paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(15);
        c.drawText(CvsBossState.DISPLAY_NAME,-2,12,paint);
        color(light); paint.setTextSize(12); c.drawText(PHASES[phase-1],-2,39,paint);
        for(int i=0;i<phase;i++) {
            float x=-14+i*12;
            rect(c,light,x,48,x+8,54,2);
        }
        if(phase>=2) {
            line(c,light,-29,67,-9,80,2);
            line(c,0xff242737,-9,80,-21,94,2);
        }
        if(phase==3) {
            path.rewind(); path.moveTo(20,-h+29); path.lineTo(7,-h+40);
            path.lineTo(19,-h+50); path.lineTo(4,-h+64); path.lineTo(13,-h+44);
            poly(c,0xff382c43);
        }
        c.restoreToCount(save);
        for(int r=0;r<CvsBoardGeometry.ROWS;r++) {
            float x=px[r]+shift*.22f+12*death, y=py[r]+15*death;
            float open=CvsBossMotion.portOpen(b,r)*entry;
            float hinge=spineX-17;
            line(c,0xff23283c,x+11,y,hinge,y+4,15);
            line(c,metal,x+11,y,hinge,y+4,8);
            float extensionPort=9*open;
            rect(c,0xff282b42,x-16-extensionPort,y-15,x+19,y+15,8);
            rect(c,metal,x-12-extensionPort,y-12,x+16,y+12,6);
            rect(c,0xff222a38,x-16-extensionPort,y-8,x-4,y+8,4);
            rect(c,light,x-17-extensionPort,y-5,x-12-extensionPort,y+5,2);
            if(open>.01f) {
                oval(c,0x66ffffff,x-20-extensionPort-6*open,y-12,x-8-extensionPort+6*open,y+12);
                rect(c,light,x-22-extensionPort,y-3,x-16-extensionPort,y+3,2);
            }
            if(b.summonLane==r && b.summonAge<.65f)
                effects.sparks(c,b.summonAge/.65f,x-20,y,7,37,light);
            if(b.defeated && b.deathAge<1.6f)
                effects.sparks(c,CvsSkeleton.clamp01(b.deathAge/1.6f),x,y,6,78,light);
        }
        if(b.phaseAge<.8f && b.active)
            effects.sparks(c,b.phaseAge/.8f,spineX,center,14,100,light);
        if(b.hitAge<.18f && b.active) {
            float a=CvsBossMotion.recoil(b.hitAge);
            color(((int)(100*a)<<24)|0x00ffffff);
            c.drawRoundRect(spineX-27,center-40,spineX+23,center+24,12,12,paint);
        }
        alpha=255;
        if(b.active) drawHealth(c,b,light,phase);
    }

    private void drawHealth(Canvas c,CvsBossState b,int light,int phase) {
        rect(c,0xff222b36,310,15,690,36,8);
        float fraction=CvsSkeleton.clamp01(b.hp/CvsBossState.MAX_HP);
        if(fraction>0) rect(c,light,313,18,313+374*fraction,33,6);
        for(float boundary : HEALTH_MARKS) {
            float x=313+374*boundary;
            line(c,0xff343748,x,18,x,33,2);
        }
        color(0xff151c27); paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(12);
        // CharSequence overload avoids repeated concatenation/substring allocations.
        c.drawText(CvsBossState.DISPLAY_NAME,500,29,paint);
        color(light); paint.setTextSize(11);
        c.drawText(PHASES[phase-1],500,49,paint);
    }
    private static final float[] HEALTH_MARKS={.30f,.65f};
}
