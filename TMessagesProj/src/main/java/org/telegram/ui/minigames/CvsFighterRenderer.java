package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Avatar-headed defenders facing right. Vector equipment is unique per role;
 * all portraits use the existing masked texture, including custom shapes. */
final class CvsFighterRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final CvsFighterAvatar avatar = new CvsFighterAvatar();
    private int alpha = 255;
    private static final int INK=0xff25343b, DARK=0xff374b50, PALE=0xffe1e9e3;

    private void color(int c) {
        paint.setColor(c); paint.setAlpha((c>>>24)*alpha/255); paint.setStyle(Paint.Style.FILL);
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
    private void fill(Canvas c,int tint) { path.close();color(tint);c.drawPath(path,paint); }

    void draw(Canvas c,CvsRoster.Fighter f,CvsBattleModel.Kind kind,CvsBattleModel.Defender d,
              float time,boolean defeated) {
        draw(c,f,kind,d,time,defeated,255);
    }

    void draw(Canvas c,CvsRoster.Fighter f,CvsBattleModel.Kind kind,CvsBattleModel.Defender d,
              float time,boolean defeated,int opacity) {
        float death=defeated?CvsFighterMotion.death(d.defeatAge):0;
        float entry=defeated?1:CvsFighterMotion.entrance(d.placeAge);
        float act=defeated?0:CvsFighterMotion.action(kind,d.shotAge);
        float hit=defeated?0:CvsFighterMotion.recoil(d.hitAge);
        alpha=defeated?(int)(opacity*CvsFighterMotion.opacity(d.defeatAge)):opacity;
        float bob=(float)Math.sin(time*2.5)*1.15f*(1-death);
        oval(c,0x66000000,-27,-5,27,6);
        int save=c.save();
        c.translate(-5*hit-12*death, -7*(1-entry)+bob+9*death);
        c.rotate(-55*death-4*hit,0,0);
        float scale=.82f+.18f*entry;
        c.scale(scale,scale,0,0);
        int tone=f.role.color;
        // Legs are planted, with a different stance for shield and heavy classes.
        float spread=kind==CvsBattleModel.Kind.ADMIN?14:10;
        line(c,DARK,-spread,-19,-spread-3,-5,9);
        line(c,DARK,spread,-19,spread+3,-5,9);
        rect(c,INK,-spread-7,-7,-spread+8,1,3);
        rect(c,INK,spread-5,-7,spread+10,1,3);
        float width=kind==CvsBattleModel.Kind.ADMIN?22:kind==CvsBattleModel.Kind.SILENT?19:16;
        rect(c,INK,-width-2,-38,width+2,-12,7);
        rect(c,tone,-width,-36,width,-15,6);
        rect(c,DARK,-width,-20,width,-14,3);
        // A preview is an unplaced defender, not a damaged one.
        int damage=d.slot<0 && !defeated?0:CvsDamageArt.stage(d.hp,kind.hp);
        if(damage>=1)line(c,INK,-9,-28,-2,-23,2);
        if(damage>=2) {
            line(c,INK,4,-31,10,-23,2);
            line(c,INK,10,-23,5,-18,2);
            rect(c,DARK,-width,-19,-width+6,-14,2);
        }
        if(damage>=3) {
            line(c,PALE,-4,-34,-10,-25,2);
            line(c,INK,-10,-25,-6,-19,2);
            rect(c,INK,5,-16,13,-13,1);
        }
        // Keep the class-defining weapon and front arm intact.
        line(c,DARK,-12,-30,-22,-19,8);
        float lift=kind==CvsBattleModel.Kind.BLOGGER?12*act:3*act;
        int head=c.save();
        c.translate(0,-lift*.4f);
        c.rotate(kind==CvsBattleModel.Kind.STICKER?-12*act:4*act-5*hit,0,-55);
        avatar.draw(c,f,0,-55,25,alpha);
        c.restoreToCount(head);
        equipment(c,kind,tone,act,hit,defeated?0:CvsFighterMotion.fuse(d.timer));
        if(kind==CvsBattleModel.Kind.ADMIN && damage>=1) {
            line(c,INK,31,-34,27,-25,2);
            if(damage>=2)line(c,INK,27,-25,34,-18,2);
            if(damage>=3)line(c,INK,27,-25,20,-16,2);
        }
        c.restoreToCount(save);
        alpha=255;
    }

    private void equipment(Canvas c,CvsBattleModel.Kind k,int tone,float act,float hit,float fuse) {
        float handX=22+8*act,handY=-28;
        switch(k) {
            case WRITER:
                line(c,DARK,11,-30,handX,handY,8);
                bubble(c,handX+3,handY-9,24,16,PALE);
                break;
            case BLOGGER:
                line(c,DARK,11,-28,20,-38-12*act,8);
                star(c,20,-41-12*act,10+3*act,0xffffd477);
                break;
            case FLOODER:
                line(c,DARK,10,-32,handX,-37,7);
                bubble(c,handX,-38,22,12,tone);
                bubble(c,handX+4,-28,20,11,PALE);
                if(act>.1f) bubble(c,handX+11,-48,15,9,tone);
                break;
            case ADMIN:
                // Shield covers the right side, not the avatar.
                int shield=c.save();
                c.translate(-3*hit,0);
                path.rewind();path.moveTo(11,-38);path.lineTo(39,-38);path.lineTo(38,-16);
                path.quadTo(33,-7,25,-4);path.quadTo(14,-9,12,-17);fill(c,INK);
                path.rewind();path.moveTo(15,-34);path.lineTo(35,-34);path.lineTo(34,-17);
                path.quadTo(31,-11,25,-9);path.quadTo(18,-12,16,-18);fill(c,tone);
                line(c,PALE,20,-23,24,-19,3);line(c,PALE,24,-19,31,-27,3);
                c.restoreToCount(shield);break;
            case VOICE:
                line(c,DARK,11,-30,23,-40,8);
                line(c,INK,20,-34,29,-48,7);
                oval(c,tone,24,-57,37,-43);
                line(c,PALE,27,-53,34,-53,2);
                break;
            case STICKER:
                int toss=c.save();
                c.rotate(-55*act,12,-26);
                line(c,DARK,12,-30,27,-38,8);
                rect(c,INK,17,-52,36,-32,4);
                rect(c,PALE,19,-54,38,-35,4);
                rect(c,tone,22,-51,35,-38,3);
                oval(c,INK,24,-47,27,-44);oval(c,INK,30,-47,33,-44);
                c.restoreToCount(toss);break;
            case MODERATOR:
                line(c,DARK,11,-30,24,-31,8);
                oval(c,INK,17,-43,37,-23);oval(c,tone,20,-40,34,-26);
                line(c,PALE,27,-38,27,-28,2);line(c,PALE,22,-33,32,-33,2);
                break;
            case REPOSTER:
                line(c,DARK,10,-28,handX,-31,8);
                arrow(c,handX,-33,tone); arrow(c,handX+3,-45,PALE);
                break;
            case SILENT:
                line(c,DARK,11,-29,22,-35,10);
                oval(c,INK,15,-52,42,-25);oval(c,tone,19,-48,38,-29);
                oval(c,PALE,25+3*act,-43,33+3*act,-35);
                break;
            case ARGUMENT:
                line(c,DARK,10,-28,24,-26,8);
                bubble(c,25,-31,25,21,0xffd88f87);
                line(c,INK,25,-38,25,-29,3);oval(c,INK,23,-26,27,-22);
                rect(c,INK,10,-13,36,-9,2);
                rect(c,0xffffd477,11,-12,11+24*fuse,-10,1);
                break;
            case EDITOR:
                line(c,DARK,10,-29,24,-22,8);
                rect(c,INK,15,-38,37,-13,4);
                rect(c,PALE,18,-35,34,-16,2);
                line(c,tone,21,-29,31,-29,2);line(c,tone,21,-23,29,-23,2);
                line(c,INK,32,-17,40,-30,3);
                break;
            case REACTOR:
                line(c,DARK,11,-29,handX,-35,8);
                float x=handX+3,y=-37;
                path.rewind();path.moveTo(x,y+9);path.cubicTo(x-25,y-7,x-8,y-18,x,y-6);
                path.cubicTo(x+8,y-18,x+25,y-7,x,y+9);fill(c,tone);
                break;
        }
    }

    private void arrow(Canvas c,float x,float y,int tint) {
        path.rewind();path.moveTo(x+12,y);path.lineTo(x+2,y-8);path.lineTo(x+2,y-3);
        path.lineTo(x-10,y-3);path.lineTo(x-10,y+3);path.lineTo(x+2,y+3);
        path.lineTo(x+2,y+8);fill(c,tint);
    }
    private void bubble(Canvas c,float x,float y,float w,float h,int tint) {
        rect(c,INK,x-w/2-1,y-h/2-1,x+w/2+1,y+h/2+1,4);
        rect(c,tint,x-w/2,y-h/2,x+w/2,y+h/2,3);
        path.rewind();path.moveTo(x-5,y+h/2-1);path.lineTo(x+1,y+h/2-1);
        path.lineTo(x-5,y+h/2+4);fill(c,tint);
        line(c,INK,x-w*.26f,y-2,x+w*.25f,y-2,1.5f);
        line(c,INK,x-w*.26f,y+2,x+w*.12f,y+2,1.5f);
    }
    private void star(Canvas c,float x,float y,float radius,int tint) {
        path.rewind();
        for(int i=0;i<10;i++) {
            double a=-Math.PI/2+i*Math.PI/5;
            float r=i%2==0?radius:radius*.43f;
            float px=x+(float)Math.cos(a)*r,py=y+(float)Math.sin(a)*r;
            if(i==0)path.moveTo(px,py);else path.lineTo(px,py);
        }
        fill(c,tint);
    }
}
