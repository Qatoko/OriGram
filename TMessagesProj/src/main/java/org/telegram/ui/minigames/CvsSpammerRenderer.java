package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Original layered vector character art; existing rig drives each joint.
 * Reuses all drawing objects, with no bitmaps or frame-sized allocations. */
final class CvsSpammerRenderer {
    private final CvsSpammerRig rig = new CvsSpammerRig();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int alpha = 255;
    private float flash;
    private CvsEnemyAppearance art = CvsEnemyAppearance.SPAM;
    private static final int INK = 0xff29343a;

    private void color(int argb) {
        if (flash > 0f && (argb >>> 24) == 255) {
            float f = flash * .7f;
            int r = (int) CvsSkeleton.lerp((argb >> 16) & 255, 255, f);
            int g = (int) CvsSkeleton.lerp((argb >> 8) & 255, 208, f);
            int b = (int) CvsSkeleton.lerp(argb & 255, 176, f);
            paint.setColor(0xff000000 | r << 16 | g << 8 | b);
        } else paint.setColor(argb);
        paint.setAlpha((argb >>> 24) * alpha / 255);
        paint.setStyle(Paint.Style.FILL);
    }

    private void rect(Canvas c, int color, float l, float t, float r, float b, float radius) {
        color(color); c.drawRoundRect(l, t, r, b, radius, radius, paint);
    }
    private void oval(Canvas c, int color, float l, float t, float r, float b) {
        color(color); c.drawOval(l, t, r, b, paint);
    }
    private void dot(Canvas c, int color, float x, float y, float radius) {
        color(color); c.drawCircle(x, y, radius, paint);
    }
    private void line(Canvas c, int color, float x, float y, float x2, float y2, float w) {
        color(color); paint.setStrokeWidth(w); paint.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x, y, x2, y2, paint);
    }
    private void fill(Canvas c, int color) { path.close(); color(color); c.drawPath(path, paint); }

    private int bone(Canvas canvas, int index) {
        int save = canvas.save();
        canvas.translate(rig.skeleton.worldX[index], rig.skeleton.worldY[index]);
        canvas.rotate(rig.skeleton.worldAngle[index]);
        return save;
    }

    void draw(Canvas canvas, float distance, float speed, float time, float opacity) {
        drawPose(canvas, distance, speed, time, opacity * CvsActionTimeline.deathOpacity(time),
                CvsActionTimeline.attack(time), CvsActionTimeline.hit(time),
                CvsActionTimeline.fall(time), CvsActionTimeline.flash(time));
    }
    void drawPose(Canvas canvas, float distance, float speed, float time, float opacity,
                  float attack, float hit, float fall, float hitFlash) {
        drawPose(canvas, distance, speed, time, opacity, attack, hit, fall, hitFlash,
                CvsBattleModel.EnemyKind.SPAM, false, true);
    }

    void drawPose(Canvas canvas, float distance, float speed, float time, float opacity,
                  float attack, float hit, float fall, float hitFlash,
                  CvsBattleModel.EnemyKind kind, boolean armor, boolean revealed) {
        drawPose(canvas,distance,speed,time,opacity,attack,hit,fall,hitFlash,kind,armor,revealed,0,99,false);
    }

    void drawPose(Canvas canvas,float distance,float speed,float time,float opacity,
                  float attack,float hit,float fall,float hitFlash,CvsBattleModel.EnemyKind kind,
                  boolean armor,boolean revealed,int damage,float armLossAge,boolean slowed) {
        alpha = (int) (255f * CvsSkeleton.clamp01(opacity));
        if (alpha == 0) return;
        flash = hitFlash;
        art = CvsEnemyAppearance.forKind(kind);
        CvsEnemyMotion motion = CvsEnemyMotion.forKind(kind);
        rig.sample(distance, speed, time, attack, hit, fall, motion);
        float width = 25 * art.torsoWidth;
        oval(canvas, 0x66000000, -width, -5, width + 60 * fall, 8);
        int bodySave = canvas.save();
        canvas.translate(0, -3f * fall - motion.bodyLift(time, fall));
        canvas.rotate(motion.fallAngle * fall);
        if (kind == CvsBattleModel.EnemyKind.GHOST) {
            canvas.scale(1f - .22f * fall, 1f + .14f * fall);
        } else if (kind == CvsBattleModel.EnemyKind.FLOOD || kind == CvsBattleModel.EnemyKind.THIEF) {
            float squash = Math.max(0, hit) * .09f;
            canvas.scale(1f + squash, 1f - squash);
        }
        leg(canvas, CvsSpammerRig.FAR_THIGH, CvsSpammerRig.FAR_SHIN, CvsSpammerRig.FAR_FOOT, true);
        if(damage<2)arm(canvas, CvsSpammerRig.FAR_ARM, CvsSpammerRig.FAR_FOREARM, true);
        else if(armLossAge<.65f) {
            // Detached mechanical arm tumbles and fades, without blood or gore.
            int savedAlpha=alpha;
            float t=CvsSkeleton.clamp01(armLossAge/.65f);
            int detached=canvas.save();
            canvas.translate(8+24*t,-28+46*t*t);
            canvas.rotate(18+190*t);
            alpha=(int)(savedAlpha*(1-t*t));
            float w=5*art.limbWidth;
            rect(canvas,art.dark,-w,-12,w,9,3);
            rect(canvas,art.body,-w*.8f,9,w*.8f,24,3);
            oval(canvas,art.light,-w,20,w,29);
            alpha=savedAlpha;
            canvas.restoreToCount(detached);
        }
        leg(canvas, CvsSpammerRig.NEAR_THIGH, CvsSpammerRig.NEAR_SHIN, CvsSpammerRig.NEAR_FOOT, false);
        int save = bone(canvas, CvsSpammerRig.BODY);
        torso(canvas, kind, armor, revealed);
        if(damage>=1) {
            float x=8*art.torsoWidth;
            line(canvas,art.dark,x,-27,x-5,-19,2);
            line(canvas,art.dark,x-5,-19,x+1,-14,2);
        }
        if(damage>=2) {
            float x=13*art.torsoWidth;
            line(canvas,INK,-x,-11,-x+6,-5,2);
            line(canvas,INK,-x+6,-5,-x+2,1,2);
        }
        if(slowed) {
            line(canvas,0xff91d8ef,-12,-6,-5,-1,2);
            line(canvas,0xff91d8ef,6,-3,14,1,2);
        }
        canvas.restoreToCount(save);
        save = bone(canvas, CvsSpammerRig.HEAD);
        head(canvas, kind, armor, revealed);
        if(damage>=3) {
            line(canvas,INK,7,-29,1,-22,2);
            line(canvas,INK,1,-22,8,-17,2);
            line(canvas,INK,8,-17,3,-9,2);
            rect(canvas,art.dark,-10,-5,4,-2,1);
        }
        canvas.restoreToCount(save);
        arm(canvas, CvsSpammerRig.NEAR_ARM, CvsSpammerRig.NEAR_FOREARM, false);
        canvas.restoreToCount(bodySave);
    }

    private void torso(Canvas c, CvsBattleModel.EnemyKind kind, boolean armor, boolean revealed) {
        float w = 17 * art.torsoWidth;
        switch (kind) {
            case GIANT:
                rect(c,art.dark,-30,-34,30,9,7);
                for(int i=0;i<2;i++) for(int j=0;j<2;j++)
                    rect(c,art.body,-27+i*27,-31+j*19,-3+i*27,-15+j*19,4);
                bubble(c,-13,-23,18,11,art.light);
                bubble(c,13,-4,18,11,art.accent);
                break;
            case AD:
                // Heavy sandwich-board creature, with a folded banner silhouette.
                rect(c, art.dark, -w, -32, w, 10, 7);
                rect(c, art.light, -w + 3, -29, w - 3, 5, 4);
                rect(c, 0xff9f754c, -w + 7, -25, w - 7, -13, 3);
                color(0xffffe7a5); paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(10);
                c.drawText("AD", 0, -16, paint);
                rect(c, art.dark, -w + 8, -8, w - 10, -5, 1);
                rect(c, art.dark, -w + 8, -2, 5, 1, 1);
                break;
            case SCAM:
                path.rewind(); path.moveTo(-14,-29); path.lineTo(13,-31); path.lineTo(18,7);
                path.lineTo(-18,7); fill(c, art.dark);
                path.rewind(); path.moveTo(-10,-29); path.lineTo(9,-29); path.lineTo(0,-6);
                fill(c, 0xffe6e1d5);
                rect(c, revealed ? 0xffbc5959 : art.body, -3,-28,3,-10,2);
                rect(c, art.light, 7,-16,13,-13,1);
                break;
            case FLOOD:
                oval(c, art.dark, -15,-29,15,7);
                oval(c, art.body, -13,-27,11,2);
                bubble(c, -2,-14,18,11,art.light);
                break;
            case PREMIUM:
                if (armor) {
                    path.rewind(); path.moveTo(-24,-32); path.lineTo(19,-35); path.lineTo(26,-22);
                    path.lineTo(19,5); path.lineTo(-19,8); path.lineTo(-25,-9); fill(c,art.light);
                    rect(c,art.dark,-16,-26,16,2,6);
                    rect(c,art.body,-12,-23,12,-2,4);
                    star(c,0,-13,10,art.accent);
                    break;
                }
                // exposed undersuit
                rect(c,art.dark,-w,-30,w,6,8);
                rect(c,art.body,-w+3,-27,w-3,1,6);
                rect(c,art.light,-8,-24,8,-20,2);
                break;
            case THIEF:
                // Wrapped gift body with a cross ribbon.
                rect(c,art.dark,-19,-31,19,6,4);
                rect(c,art.body,-17,-28,17,3,3);
                rect(c,art.accent,-4,-28,4,3,1);
                rect(c,art.accent,-17,-18,17,-12,1);
                rect(c,art.light,-20,-32,20,-24,3);
                break;
            case CHANNEL:
                rect(c,art.dark,-19,-31,21,6,9);
                rect(c,art.body,-16,-28,18,2,7);
                for (int i=0;i<3;i++) rect(c,art.light,-10,-23+i*7,10-i*3,-20+i*7,2);
                break;
            case GHOST:
                path.rewind(); path.moveTo(-14,-31); path.quadTo(-24,-8,-15,8);
                path.quadTo(-7,1,0,9); path.quadTo(8,1,15,8); path.quadTo(22,-12,13,-31);
                fill(c,art.body);
                rect(c,art.light,-10,-21,9,-18,2);
                rect(c,art.dark,-8,-13,7,-10,2);
                break;
            default:
                rect(c,art.dark,-17,-31,18,5,8);
                rect(c,art.body,-14,-28,14,1,6);
                bubble(c,0,-16,21,14,art.light);
                break;
        }
    }

    private void head(Canvas c, CvsBattleModel.EnemyKind kind, boolean armor, boolean revealed) {
        switch (kind) {
            case GIANT:
                rect(c,art.dark,-26,-40,24,5,7);
                rect(c,art.body,-23,-37,21,2,5);
                rect(c,INK,-24,-27,13,-11,4);
                dot(c,art.accent,-15,-19,4); dot(c,art.accent,1,-19,4);
                rect(c,art.light,-19,-6,9,-2,2);
                color(art.light); paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(8);
                c.drawText("ВИ",0,-29,paint);
                break;
            case SCAM:
                oval(c,art.dark,-23,-39,18,4);
                oval(c,revealed ? 0xffc17b78 : art.light,-21,-36,15,1);
                if (revealed) {
                    line(c,INK,-17,-24,-8,-20,3); line(c,INK,-3,-20,5,-25,3);
                    rect(c,INK,-16,-12,7,-6,3);
                    rect(c,0xffeee0c9,-14,-12,5,-9,1);
                } else {
                    dot(c,INK,-13,-22,2.7f); dot(c,INK,0,-22,2.7f);
                    line(c,INK,-12,-10,1,-10,2);
                }
                path.rewind(); path.moveTo(-25,-29); path.lineTo(-17,-44);
                path.lineTo(8,-44); path.lineTo(19,-29); fill(c,art.dark);
                rect(c,art.body,-26,-33,22,-28,2);
                break;
            case FLOOD:
                oval(c,art.dark,-18,-32,15,1); oval(c,art.light,-16,-30,12,-2);
                dot(c,INK,-10,-20,3); dot(c,INK,0,-20,2);
                oval(c,INK,-12,-12,3,-5);
                bubble(c,-17,-40,24,12,art.body);
                bubble(c,11,-46,20,11,art.light);
                break;
            case AD:
                // Small head above an oversized torso, advertising flag behind it.
                rect(c,art.dark,9,-52,12,-8,1);
                path.rewind(); path.moveTo(11,-52); path.lineTo(32,-46); path.lineTo(11,-37); fill(c,art.accent);
                rect(c,art.dark,-20,-33,17,2,7);
                rect(c,art.light,-17,-30,13,-2,5);
                rect(c,INK,-19,-23,7,-12,4);
                dot(c,art.accent,-12,-18,3); dot(c,art.accent,-2,-18,2);
                break;
            case PREMIUM:
                if (armor) {
                    path.rewind(); path.moveTo(-26,-32); path.lineTo(-18,-45); path.lineTo(13,-45);
                    path.lineTo(25,-31); path.lineTo(20,1); path.lineTo(-20,1); fill(c,art.light);
                    rect(c,art.dark,-23,-29,10,-10,5);
                    rect(c,art.body,11,-27,20,-7,4);
                    dot(c,art.accent,-14,-20,3); dot(c,art.accent,-3,-20,3);
                    star(c,0,-38,5,art.accent);
                    break;
                }
                robotHead(c);
                break;
            case THIEF:
                oval(c,art.dark,-21,-34,19,4);
                oval(c,art.body,-19,-31,16,1);
                rect(c,INK,-21,-24,10,-11,6);
                dot(c,art.accent,-13,-18,3); dot(c,art.accent,-3,-18,2.5f);
                oval(c,art.accent,-18,-46,0,-34); oval(c,art.accent,0,-46,18,-34);
                oval(c,art.dark,-13,-43,-3,-36); oval(c,art.dark,3,-43,13,-36);
                break;
            case CHANNEL:
                // Megaphone replaces the head entirely, facing the defenders.
                path.rewind(); path.moveTo(-34,-40); path.lineTo(16,-26);
                path.lineTo(16,-10); path.lineTo(-34,3); fill(c,art.dark);
                path.rewind(); path.moveTo(-30,-36); path.lineTo(13,-23);
                path.lineTo(13,-13); path.lineTo(-30,-1); fill(c,art.light);
                oval(c,art.dark,-39,-40,-23,3);
                oval(c,INK,-36,-35,-26,-2);
                oval(c,art.accent,-33,-29,-29,-8);
                rect(c,art.body,14,-27,22,-9,3);
                break;
            case GHOST:
                path.rewind(); path.moveTo(-23,-15); path.cubicTo(-27,-49,19,-49,21,-15);
                path.lineTo(17,4); path.quadTo(9,-3,1,5); path.quadTo(-8,-2,-18,4);
                fill(c,art.light);
                oval(c,art.dark,-17,-25,-8,-13); oval(c,art.dark,-4,-25,4,-13);
                oval(c,art.dark,-12,-10,0,-3);
                break;
            default: robotHead(c); break;
        }
    }

    private void robotHead(Canvas c) {
        rect(c,art.dark,-23,-36,20,3,10);
        rect(c,art.light,-21,-33,15,0,9);
        rect(c,INK,-22,-25,7,-10,5);
        dot(c,art.accent,-14,-17,3.2f); dot(c,art.accent,-4,-17,2.7f);
        rect(c,art.dark,13,-24,21,-11,3);
        line(c,art.dark,7,-34,7,-43,4);
        dot(c,art.accent,7,-43,3.5f);
    }

    private void bubble(Canvas c,float x,float y,float w,float h,int tone) {
        rect(c,INK,x-w/2-1,y-h/2-1,x+w/2+1,y+h/2+1,4);
        rect(c,tone,x-w/2,y-h/2,x+w/2,y+h/2,3);
        path.rewind(); path.moveTo(x+2,y+h/2-1); path.lineTo(x+7,y+h/2-1);
        path.lineTo(x+7,y+h/2+4); fill(c,tone);
        line(c,INK,x-w*.28f,y-1,x+w*.24f,y-1,1.4f);
        line(c,INK,x-w*.28f,y+2,x+w*.05f,y+2,1.4f);
    }

    private void star(Canvas c,float x,float y,float radius,int tone) {
        path.rewind();
        for(int i=0;i<10;i++) {
            double a=-Math.PI/2+i*Math.PI/5;
            float r=i%2==0?radius:radius*.43f;
            float px=x+(float)Math.cos(a)*r,py=y+(float)Math.sin(a)*r;
            if(i==0) path.moveTo(px,py); else path.lineTo(px,py);
        }
        fill(c,tone);
    }

    private void leg(Canvas c,int thigh,int shin,int foot,boolean far) {
        float w=6*art.limbWidth;
        int s=bone(c,thigh);
        rect(c,far?art.dark:art.body,-w,-3,w,24,4);
        c.restoreToCount(s);
        s=bone(c,shin);
        rect(c,far?art.dark:art.body,-w*.82f,-3,w*.82f,24,4);
        if(!far) rect(c,art.light,-w*.5f,4,w*.5f,9,2);
        c.restoreToCount(s);
        s=bone(c,foot);
        rect(c,art.dark,-13*art.limbWidth,-4,7*art.limbWidth,4,3);
        if(!far) rect(c,art.body,-10*art.limbWidth,-3,4*art.limbWidth,0,1);
        c.restoreToCount(s);
    }

    private void arm(Canvas c,int upper,int lower,boolean far) {
        float w=5*art.limbWidth;
        int s=bone(c,upper);
        rect(c,far?art.dark:art.body,-w,-3,w,21,4);
        c.restoreToCount(s);
        s=bone(c,lower);
        rect(c,far?art.dark:art.body,-w*.8f,-3,w*.8f,16,4);
        oval(c,far?art.body:art.light,-w,11,w,21);
        c.restoreToCount(s);
    }
}
