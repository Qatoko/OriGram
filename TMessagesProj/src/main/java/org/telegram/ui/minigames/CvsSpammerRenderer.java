package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Temporary vector skin. The same bone transforms can later drive bitmap parts. */
final class CvsSpammerRenderer {
    private final CvsSpammerRig rig = new CvsSpammerRig();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int alpha = 255;
    private float flash;

    private void color(int argb) {
        // A brief warm tint on hit, applied to all opaque body parts.
        if (flash > 0f && (argb >>> 24) == 255) {
            float f = flash * .70f;
            int r = (int) CvsSkeleton.lerp((argb >> 16) & 255, 255, f);
            int g = (int) CvsSkeleton.lerp((argb >> 8) & 255, 208, f);
            int b = (int) CvsSkeleton.lerp(argb & 255, 176, f);
            paint.setColor(0xff000000 | (r << 16) | (g << 8) | b);
        } else {
            paint.setColor(argb);
        }
        paint.setAlpha((argb >>> 24) * alpha / 255);
    }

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
        alpha = (int) (255f * CvsSkeleton.clamp01(opacity));
        if (alpha == 0) return;
        flash = hitFlash;
        rig.sample(distance, speed, time, attack, hit, fall);
        color(0x66000000);
        canvas.drawOval(-27, -5, 27 + 66 * fall, 8, paint);
        int bodySave = canvas.save();
        // Fall backwards onto the lane, pivoting at the feet.
        canvas.translate(0, -3f * fall);
        canvas.rotate(84f * fall);

        leg(canvas, CvsSpammerRig.FAR_THIGH, CvsSpammerRig.FAR_SHIN, CvsSpammerRig.FAR_FOOT, true);
        arm(canvas, CvsSpammerRig.FAR_ARM, CvsSpammerRig.FAR_FOREARM, true);
        leg(canvas, CvsSpammerRig.NEAR_THIGH, CvsSpammerRig.NEAR_SHIN, CvsSpammerRig.NEAR_FOOT, false);

        int save = bone(canvas, CvsSpammerRig.BODY);
        color(0xff754c53);
        canvas.drawRoundRect(-17, -31, 18, 5, 8, 8, paint);
        color(0xffba7476);
        canvas.drawRoundRect(-15, -29, 13, -4, 6, 6, paint);
        color(0xff573c44);
        canvas.drawRoundRect(-10, -24, 9, -11, 3, 3, paint);
        color(0xffdfb8a4);
        canvas.drawRoundRect(-7, -21, 6, -18, 1, 1, paint);
        canvas.drawRoundRect(-7, -16, 2, -13, 1, 1, paint);
        canvas.restoreToCount(save);

        save = bone(canvas, CvsSpammerRig.HEAD);
        color(0xff744b52);
        canvas.drawRoundRect(-22, -36, 19, 3, 10, 10, paint);
        color(0xffc48f8e);
        canvas.drawRoundRect(-21, -33, 14, -2, 9, 9, paint);
        color(0xff29343a);
        canvas.drawRoundRect(-22, -24, 6, -10, 5, 5, paint);
        color(0xffffd477);
        canvas.drawCircle(-14, -17, 3, paint);
        canvas.drawCircle(-4, -17, 2.6f, paint);
        color(0xff744b52);
        canvas.drawRoundRect(12, -24, 21, -11, 3, 3, paint);
        canvas.drawRoundRect(5, -43, 9, -34, 2, 2, paint);
        color(0xffffd477);
        canvas.drawCircle(7, -43, 3.5f, paint);
        canvas.restoreToCount(save);
        arm(canvas, CvsSpammerRig.NEAR_ARM, CvsSpammerRig.NEAR_FOREARM, false);
        canvas.restoreToCount(bodySave);
    }

    private void leg(Canvas canvas, int thigh, int shin, int foot, boolean far) {
        int save = bone(canvas, thigh);
        color(far ? 0xff543e49 : 0xff80545b);
        canvas.drawRoundRect(-6, -3, 6, 24, 5, 5, paint);
        canvas.restoreToCount(save);
        save = bone(canvas, shin);
        color(far ? 0xff60414a : 0xffa66b70);
        canvas.drawRoundRect(-5, -3, 5, 24, 4, 4, paint);
        canvas.restoreToCount(save);
        save = bone(canvas, foot);
        color(far ? 0xff493943 : 0xff674650);
        canvas.drawRoundRect(-13, -3, 7, 4, 3, 3, paint);
        canvas.restoreToCount(save);
    }

    private void arm(Canvas canvas, int upper, int lower, boolean far) {
        int save = bone(canvas, upper);
        color(far ? 0xff64434d : 0xffaa696f);
        canvas.drawRoundRect(-5, -3, 5, 21, 4, 4, paint);
        canvas.restoreToCount(save);
        save = bone(canvas, lower);
        color(far ? 0xff765057 : 0xffc08683);
        canvas.drawRoundRect(-4, -3, 4, 16, 4, 4, paint);
        color(far ? 0xff825a5c : 0xffd5a39a);
        canvas.drawRoundRect(-5, 12, 5, 21, 4, 4, paint);
        canvas.restoreToCount(save);
    }
}
