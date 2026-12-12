package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.Surface;
import android.view.MotionEvent;
import android.view.View;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;

import java.util.Random;

/** One window-space rain and water simulation; no touchable views, bitmaps or per-drop objects. */
public final class OriGramFloodEngine implements SensorEventListener {
    private static final OriGramFloodEngine INSTANCE = new OriGramFloodEngine();
    private static final String[] KEYS = {"enabled", "shake_drain", "flip_drain", "refraction", "accumulate", "media_viewer", "glass_drops", "rubber_duck"};
    private static final boolean[] options = {false, true, true, true, false, false, true, true};
    // Both gestures: 0 = nothing, 1 = drain, 2 = toggle rain.
    private static int shakeAction = 1, flipAction = 1, maxPercent = 100;
    private static boolean tiltEnabled = true;
    private float physicalY = 1f;
    private static final java.util.ArrayList<Runnable> stateListeners = new java.util.ArrayList<>();
    private static boolean loaded;
    private static final int BASE_DROP_COUNT = 76;
    private static final int DROP_COUNT = BASE_DROP_COUNT * 2;
    private static int rainIntensity = 100;
    private int activeDropCount;
    // Small fixed pool shared by all weather hosts; no per-frame objects.
    static final int GLASS_COUNT = 24;
    private final float[] glassX = new float[GLASS_COUNT], glassY = new float[GLASS_COUNT];
    private final float[] glassR = new float[GLASS_COUNT], glassV = new float[GLASS_COUNT], glassAge = new float[GLASS_COUNT];
    private final float[] glassLenses = new float[GLASS_COUNT * 4];
    private int glassCount;
    private float glassCredit, glassGravity = 1f;
    private java.lang.ref.WeakReference<View> waterHost;
    private final android.graphics.Point waterScreen = new android.graphics.Point();
    private final int[] hostOrigin = new int[2];
    private long waterFrameSerial = Long.MIN_VALUE;
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path water = new Path(), rim = new Path();
    // Geometry is in shared screen coordinates, not in the host's local space.
    private boolean planeCached, surfacePathCached;
    private float cachedPlaneW, cachedPlaneH, cachedPlaneNX, cachedPlaneNY, cachedPlaneLevel, cachedPlane;
    private float pathNX, pathNY, pathPlane, pathSpan, pathWave, pathTime;
    private long rippleRevision, pathRippleRevision;
    private final float[] dropX = new float[DROP_COUNT], dropY = new float[DROP_COUNT];
    private final float[] dropSpeed = new float[DROP_COUNT], dropLength = new float[DROP_COUNT];
    private final float[] cornersX = new float[4], cornersY = new float[4];
    private final float[] cutX = new float[8], cutY = new float[8];
    private final float[] rippleX = new float[32], rippleAge = new float[32], ripplePower = new float[32];
    private static final int SPLASH_COUNT = 48;
    private final float[] splashX = new float[SPLASH_COUNT], splashY = new float[SPLASH_COUNT];
    private final float[] splashVX = new float[SPLASH_COUNT], splashVY = new float[SPLASH_COUNT];
    private final float[] splashAge = new float[SPLASH_COUNT], splashRadius = new float[SPLASH_COUNT];
    private int rippleIndex, splashIndex, pendingSplash;
    private static final int TOUCH_RING_COUNT = 16;
    private final float[] ringX = new float[TOUCH_RING_COUNT], ringY = new float[TOUCH_RING_COUNT];
    private final float[] ringAge = new float[TOUCH_RING_COUNT], ringPower = new float[TOUCH_RING_COUNT];
    private int ringIndex;
    // One procedural rubber duck. All positions are in the same liquid space.
    private float duckX, duckY, duckVelocity, duckJump, duckJumpV, duckAlpha, duckFacing = 1f, duckAngle;
    private boolean duckPlaced;
    private float duckPress, duckPressVelocity, duckDrawUnit;
    private final Paint duckPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path duckBody = new Path(), duckWing = new Path(), duckBill = new Path();
    private boolean duckPathsReady;

    private void initDuckPaths() {
        if (duckPathsReady) return;
        duckPathsReady = true;
        duckBody.moveTo(-20, -7);
        duckBody.cubicTo(-27, -8, -27, -18, -25, -20);
        duckBody.cubicTo(-18, -16, -11, -11, -4, -12);
        duckBody.cubicTo(2, -13, 1, -24, 6, -29);
        duckBody.cubicTo(12, -38, 27, -34, 29, -23);
        duckBody.cubicTo(31, -15, 25, -9, 21, -6);
        duckBody.cubicTo(28, 4, 17, 11, 0, 11);
        duckBody.cubicTo(-13, 11, -24, 5, -20, -7);
        duckBody.close();
        duckWing.moveTo(6, -5);
        duckWing.cubicTo(-2, -11, -15, -7, -15, -2);
        duckWing.cubicTo(-14, 5, 0, 6, 6, -5);
        duckWing.close();
        duckBill.moveTo(26, -23);
        duckBill.cubicTo(32, -25, 38, -22, 38, -18);
        duckBill.cubicTo(35, -14, 28, -15, 25, -17);
        duckBill.close();
    }

    private boolean tapDuck(float x, float y) {
        if (!options[7] || !duckPlaced || duckAlpha < .25f || duckDrawUnit <= 0f) return false;
        // Invert the exact translation, rotation and squash used for the last draw.
        float dx = x - (duckX-nx*duckJump), dy = y - (duckY-ny*duckJump);
        double angle = Math.toRadians(duckAngle);
        float c=(float)Math.cos(angle), s=(float)Math.sin(angle);
        float localX=(dx*c+dy*s)/(duckDrawUnit*duckFacing*(1f+.24f*duckPress));
        float localY=(-dx*s+dy*c)/(duckDrawUnit*(1f-.30f*duckPress));
        float bodyX=(localX+1f)/28f, bodyY=(localY+3f)/18f;
        float headX=(localX-18f)/16f, headY=(localY+24f)/15f;
        boolean bill=localX>=24f&&localX<=39f&&localY>=-26f&&localY<=-12f;
        if(bodyX*bodyX+bodyY*bodyY>1f && headX*headX+headY*headY>1f && !bill) return false;
        duckPress=.85f; duckPressVelocity=-1.8f;
        duckJumpV=Math.max(duckJumpV,AndroidUtilities.dpf2(105f));
        addRipple(duckX*ny-duckY*nx,AndroidUtilities.dpf2(3.2f));
        OriGramWeatherAudio.duckSqueak(x/Math.max(1f,lastW));
        return true;
    }

    private void kickDuck(float x, float y, float strength) {
        if (!options[7] || !duckPlaced || duckAlpha < .05f) return;
        float dx = duckX - x, dy = duckY - y;
        float distance = (float)Math.hypot(dx, dy);
        float reach = AndroidUtilities.dpf2(135f);
        if (distance > reach) return;
        float force = Math.max(0f, 1f - distance / reach) * strength;
        float tangent = dx * ny - dy * nx;
        duckVelocity = Math.max(-AndroidUtilities.dpf2(220f), Math.min(AndroidUtilities.dpf2(220f),
                duckVelocity + (tangent >= 0f ? 1f : -1f) * AndroidUtilities.dpf2(135f) * force));
        duckJumpV = Math.max(duckJumpV, AndroidUtilities.dpf2(155f) * force);
    }

    private void drawDuck(Canvas canvas, float dt, float plane, float wave, float w, float h, boolean full) {
        float unit = Math.min(AndroidUtilities.dpf2(.82f), Math.min(w,h)/90f);
        duckDrawUnit=unit;
        float margin = 30f*unit;
        boolean eligible = options[7] && level >= (duckPlaced ? .055f : .10f) && !full && level < .94f;
        float tx = ny, ty = -nx;
        // Intersect the actual liquid line with the viewport, not a fixed bottom edge.
        float lo = -Float.MAX_VALUE, hi = Float.MAX_VALUE;
        if (eligible && Math.abs(tx) > .0001f) {
            float a = -nx*plane/tx, b = (w-nx*plane)/tx;
            lo = Math.max(lo, Math.min(a,b)); hi = Math.min(hi, Math.max(a,b));
        } else if (eligible && (nx*plane<0f || nx*plane>w)) eligible=false;
        if (eligible && Math.abs(ty) > .0001f) {
            float a = -ny*plane/ty, b = (h-ny*plane)/ty;
            lo = Math.max(lo, Math.min(a,b)); hi = Math.min(hi, Math.max(a,b));
        } else if (eligible && (ny*plane<0f || ny*plane>h)) eligible=false;
        if (hi-lo < margin*2f) eligible=false;
        if (eligible) {
            lo += margin; hi -= margin;
            float along = duckPlaced ? duckX*tx+duckY*ty : (lo+hi)*.5f;
            float flow = angleVelocity*AndroidUtilities.dpf2(35f)
                    + (targetX*tx+targetY*ty)*AndroidUtilities.dpf2(85f);
            duckVelocity += (flow-duckVelocity)*Math.min(1f,dt*1.6f);
            along += duckVelocity*dt;
            if (along<lo || along>hi) {
                along=Math.max(lo,Math.min(hi,along));
                duckVelocity *= -.35f;
                duckFacing = along<=lo ? 1f : -1f;
            } else if (Math.abs(duckVelocity)>AndroidUtilities.dpf2(9f)) duckFacing=duckVelocity>0f?1f:-1f;
            float surface = plane+waveOffset(along,wave);
            float x=nx*surface+tx*along, y=ny*surface+ty*along;
            if (frozenAtScreen(x+iceLocation[0], y+lastTop+iceLocation[1])) eligible=false;
            else {
                if (!duckPlaced) { duckX=x; duckY=y; duckJump=duckJumpV=0f; duckPlaced=true; }
                float smooth=Math.min(1f,dt*12f);
                duckX+=(x-duckX)*smooth; duckY+=(y-duckY)*smooth;
                float sample=AndroidUtilities.dpf2(9f);
                float slope=(waveOffset(along+sample,wave)-waveOffset(along-sample,wave))/(2f*sample);
                float desired=(float)Math.toDegrees(Math.atan2(ty,tx))+(float)Math.toDegrees(Math.atan(slope))*.65f;
                float delta=(desired-duckAngle)%360f;
                if(delta>180f)delta-=360f; if(delta<-180f)delta+=360f;
                duckAngle+=delta*Math.min(1f,dt*7f);
            }
        }
        duckAlpha += ((eligible?1f:0f)-duckAlpha)*Math.min(1f,dt*(eligible?3.5f:5f));
        if (duckAlpha < .008f) { if(!eligible){duckPlaced=false;duckVelocity=0f;duckAlpha=0f;} return; }
        if(!duckPlaced)return;
        duckPressVelocity+=(-duckPress*125f-duckPressVelocity*13f)*dt;
        duckPress=Math.max(-.25f,Math.min(1f,duckPress+duckPressVelocity*dt));
        if(Math.abs(duckPress)<.001f&&Math.abs(duckPressVelocity)<.01f){duckPress=0f;duckPressVelocity=0f;}
        duckJumpV-=AndroidUtilities.dpf2(480f)*dt;
        duckJump+=duckJumpV*dt;
        if(duckJump<0f){duckJump=0f;duckJumpV=0f;}
        initDuckPaths();
        float light=OriGramStormEngine.lightAt(duckX+iceLocation[0],duckY+lastTop+iceLocation[1]);
        int save=canvas.save();
        canvas.translate(duckX-nx*duckJump,duckY-ny*duckJump);
        canvas.rotate(duckAngle); canvas.scale(unit*duckFacing*(1f+.24f*duckPress),unit*(1f-.30f*duckPress));
        int alpha=Math.round(255f*duckAlpha);
        duckPaint.setStyle(Paint.Style.FILL);
        duckPaint.setColor(0xff174f68); duckPaint.setAlpha(Math.round(54f*duckAlpha));
        canvas.drawOval(-25,-1,29,8,duckPaint);
        duckPaint.setColor(OriGramStormEngine.litColor(0xffffb72d,light*.65f));duckPaint.setAlpha(alpha);
        canvas.drawPath(duckBody,duckPaint);
        duckPaint.setStyle(Paint.Style.STROKE);duckPaint.setStrokeWidth(1.2f);
        duckPaint.setColor(0xffc78216);duckPaint.setAlpha(alpha);canvas.drawPath(duckBody,duckPaint);
        duckPaint.setStyle(Paint.Style.FILL);
        duckPaint.setColor(OriGramStormEngine.litColor(0xffffd859,light*.6f));duckPaint.setAlpha(alpha);
        canvas.drawPath(duckWing,duckPaint);
        duckPaint.setColor(0xffff852b);duckPaint.setAlpha(alpha);canvas.drawPath(duckBill,duckPaint);
        duckPaint.setColor(0xff30251b);duckPaint.setAlpha(alpha);canvas.drawCircle(20,-25,2.1f,duckPaint);
        duckPaint.setColor(0xfffff9d5);duckPaint.setAlpha(Math.round(185f*duckAlpha));canvas.drawCircle(20.6f,-25.6f,.7f,duckPaint);
        canvas.drawOval(5,-30,16,-26,duckPaint);
        canvas.restoreToCount(save);
    }

    private void addTouchRing(float x, float y, float power) {
        ringX[ringIndex] = x; ringY[ringIndex] = y;
        ringAge[ringIndex] = 0f; ringPower[ringIndex] = power;
        ringIndex = (ringIndex + 1) % TOUCH_RING_COUNT;
    }

    private void drawTouchRings(Canvas canvas, float dt, boolean full) {
        if (level <= .001f) {
            java.util.Arrays.fill(ringAge, 10f);
            return;
        }
        final int save = canvas.save();
        if (!full) canvas.clipPath(water);
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < TOUCH_RING_COUNT; i++) {
            if (ringAge[i] >= .85f) continue;
            ringAge[i] += dt;
            final float progress = Math.min(1f, ringAge[i] / .85f);
            final float fade = 1f - progress;
            paint.setColor(0xffd0f4ff);
            paint.setAlpha(Math.round(115f * fade * fade * ringPower[i]));
            paint.setStrokeWidth(AndroidUtilities.dpf2(1.25f) * (.5f + .5f * fade));
            final float radius = AndroidUtilities.dpf2(3f + 52f * progress);
            canvas.drawCircle(ringX[i], ringY[i], radius, paint);
            if (progress > .18f) {
                paint.setAlpha(Math.round(65f * fade * fade * ringPower[i]));
                canvas.drawCircle(ringX[i], ringY[i], radius * .62f, paint);
            }
        }
        canvas.restoreToCount(save);
    }
    private float angleVelocity, lastPlane, lastTop, touchX, touchY;
    private float lastWave, lastLeafLevel;
    private boolean leafDraining;
    private long lastTouch, lastTouchSound, lastDragRipple;
    private float touchSoundTravel, dragRippleTravel;
    private boolean touchActive, surfaceReady;
    private SensorManager manager;
    private boolean listening, sensorReady, upsideDown, shakeLatched, rainWasVisible;
    private int reportedPercent = -1;
    private float ax, ay, az;
    private float nx = 0f, ny = 1f, targetX = 0f, targetY = 1f;
    private float level, time, agitation, lastW, lastH;
    // Frozen volume is fixed to the screen, independent of the liquid's gravity.
    private static final int ICE_COLS = 24, ICE_ROWS = 40, ICE_CELLS = ICE_COLS * ICE_ROWS;
    private static final float ICE_UNIT = 1f / ICE_CELLS;
    private final boolean[] frozen = new boolean[ICE_CELLS];
    private final int[] frozenIndices = new int[ICE_CELLS], iceLocation = new int[2];
    private final Path frozenMask = new Path(), frozenDetail = new Path(), shardPath = new Path();
    private int frozenCount, freezeCursor;
    private float freezeCredit, freezeTick;
    private boolean frozenDirty = true;
    private static final int SHARD_COUNT = 24;
    private final float[] shardX = new float[SHARD_COUNT], shardY = new float[SHARD_COUNT],
            shardSize = new float[SHARD_COUNT], shardLife = new float[SHARD_COUNT], shardAngle = new float[SHARD_COUNT];
    private int shardIndex;

    private float frozenVolume() { return frozenCount * ICE_UNIT; }
    private float totalVolume() { return Math.min(1f, level + frozenVolume()); }
    private void addLiquid(float amount) {
        level += Math.max(0f, Math.min(amount, maxPercent / 100f - totalVolume()));
    }
    private void clearFrozen(boolean thaw) {
        if (thaw) level = Math.min(1f, level + frozenVolume());
        java.util.Arrays.fill(frozen, false);
        java.util.Arrays.fill(shardLife, 0f);
        frozenCount = freezeCursor = 0;
        freezeCredit = freezeTick = 0f;
        frozenMask.rewind(); frozenDetail.rewind();
        frozenDirty = true;
        planeCached = false;
    }
    static void thawFrozenWater() { INSTANCE.clearFrozen(true); }
    static boolean frozenAtScreen(float screenX, float screenY) {
        OriGramFloodEngine e = INSTANCE;
        if (e.frozenCount == 0 || !e.surfaceReady || e.lastW <= 0 || e.lastH <= 0) return false;
        float x = (screenX - e.iceLocation[0]) / e.lastW;
        float y = (screenY - e.iceLocation[1] - e.lastTop) / e.lastH;
        if (x < 0f || x >= 1f || y < 0f || y >= 1f) return false;
        return e.frozen[(int)(y * ICE_ROWS) * ICE_COLS + (int)(x * ICE_COLS)];
    }

    static boolean shatterFrozenWater() {
        OriGramFloodEngine e = INSTANCE;
        if (e.frozenCount == 0) return false;
        if (e.lastW <= 0 || e.lastH <= 0) {
            e.clearFrozen(true);
        } else {
            breakFrozenWater(e.iceLocation[0] + e.lastW * .5f,
                    e.iceLocation[1] + e.lastTop + e.lastH * .5f,
                    (float)Math.hypot(e.lastW, e.lastH));
            e.agitation = Math.max(e.agitation, .8f);
        }
        e.freezeCredit = e.freezeTick = 0f;
        return true;
    }

    static void breakFrozenWater(float screenX, float screenY, float radius) {
        OriGramFloodEngine e = INSTANCE;
        if (e.frozenCount == 0 || e.lastW <= 0 || e.lastH <= 0) return;
        float x = screenX - e.iceLocation[0], y = screenY - e.iceLocation[1] - e.lastTop;
        float cw = e.lastW / ICE_COLS, ch = e.lastH / ICE_ROWS;
        int removed = 0;
        for (int k = e.frozenCount - 1; k >= 0; k--) {
            int i = e.frozenIndices[k];
            float cx = (i % ICE_COLS + .5f) * cw, cy = (i / ICE_COLS + .5f) * ch;
            float dx = Math.max(0f, Math.abs(cx - x) - cw * .5f);
            float dy = Math.max(0f, Math.abs(cy - y) - ch * .5f);
            if (dx * dx + dy * dy > radius * radius) continue;
            e.frozen[i] = false;
            e.frozenIndices[k] = e.frozenIndices[--e.frozenCount];
            removed++;
            if (removed <= SHARD_COUNT) {
                int s = e.shardIndex++ % SHARD_COUNT;
                e.shardX[s] = cx / e.lastW; e.shardY[s] = cy / e.lastH;
                e.shardSize[s] = Math.min(cw, ch) * (.22f + e.random.nextFloat() * .23f);
                e.shardLife[s] = 4f + e.random.nextFloat() * 2f;
                e.shardAngle[s] = e.random.nextFloat() * 360f;
            }
        }
        if (removed > 0) {
            e.level = Math.min(1f - e.frozenVolume(), e.level + removed * ICE_UNIT);
            e.frozenDirty = true;
            e.planeCached = false;
            e.agitation = Math.max(e.agitation, .22f);
        }
    }

    private void freezeWater(float dt, float w, float h, float top, float plane) {
        if (!OriGramFrostEngine.enabled()) { if (frozenCount > 0) clearFrozen(true); return; }
        if (level < ICE_UNIT) { freezeCredit = freezeTick = 0f; return; }
        freezeTick += dt;
        if (freezeTick < .12f) return;
        float tick = freezeTick; freezeTick = 0f;
        freezeCredit = Math.min(5f, freezeCredit + tick * ICE_CELLS / Math.max(15f, OriGramFrostEngine.getDuration()) * .8f);
        int start = freezeCursor;
        for (int n = 0; n < ICE_CELLS && freezeCredit >= 1f && level >= ICE_UNIT; n++) {
            int i = (start + n) % ICE_CELLS;
            freezeCursor = (i + 1) % ICE_CELLS;
            if (frozen[i]) continue;
            float x = (i % ICE_COLS + .5f) * w / ICE_COLS;
            float y = (i / ICE_COLS + .5f) * h / ICE_ROWS;
            if (projection(x, y) < plane || OriGramFrostEngine.frostAtScreen(x + iceLocation[0], y + top + iceLocation[1]) < .58f) continue;
            frozen[i] = true; frozenIndices[frozenCount++] = i;
            level = Math.max(0f, level - ICE_UNIT);
            freezeCredit -= 1f;
            frozenDirty = true;
            planeCached = false;
        }
    }

    private void rebuildFrozen(float w, float h) {
        if (!frozenDirty) return;
        frozenDirty = false;
        frozenMask.rewind(); frozenDetail.rewind();
        float cw = w / ICE_COLS, ch = h / ICE_ROWS;
        for (int k = 0; k < frozenCount; k++) {
            int i = frozenIndices[k], col = i % ICE_COLS, row = i / ICE_COLS;
            float x = col * cw, y = row * ch;
            frozenMask.addRect(x, y, x + cw, y + ch, Path.Direction.CW);
            if ((i * 13 + 7) % 5 == 0) {
                frozenDetail.moveTo(x + cw * .12f, y + ch * .25f);
                frozenDetail.lineTo(x + cw * .56f, y + ch * .66f);
                frozenDetail.lineTo(x + cw * .88f, y + ch * .42f);
            }
        }
    }

    private void drawFrozen(Canvas canvas) {
        if (frozenCount == 0) return;
        paint.setStyle(Paint.Style.FILL); paint.setColor(OriGramStormEngine.litColor(0xa6a3d8ef, OriGramStormEngine.flash()*.65f));
        canvas.drawPath(frozenMask, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(AndroidUtilities.dpf2(.65f)); paint.setColor(OriGramStormEngine.litColor(0x9de8f8ff, OriGramStormEngine.flash()*.85f));
        canvas.drawPath(frozenDetail, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawIceShards(Canvas canvas, float dt, float plane, float w, float h) {
        for (int i = 0; i < SHARD_COUNT; i++) {
            if (shardLife[i] <= 0f) continue;
            shardLife[i] = Math.max(0f, shardLife[i] - dt);
            if (level <= .001f) continue;
            float x = shardX[i] * w, y = shardY[i] * h, r = shardSize[i];
            float depth = projection(x, y) - plane;
            float correction = Math.max(-AndroidUtilities.dpf2(90f) * dt, Math.min(AndroidUtilities.dpf2(90f) * dt, depth - r));
            x -= nx * correction; y -= ny * correction;
            float drift = angleVelocity * AndroidUtilities.dpf2(15f) * dt;
            x += ny * drift; y -= nx * drift;
            x = Math.max(0f, Math.min(w, x)); y = Math.max(0f, Math.min(h, y));
            shardX[i] = x / w; shardY[i] = y / h; shardAngle[i] += angleVelocity * 30f * dt;
            int save = canvas.save(); canvas.translate(x, y); canvas.rotate(shardAngle[i]);
            shardPath.rewind(); shardPath.moveTo(-r, -r * .35f); shardPath.lineTo(r * .18f, -r);
            shardPath.lineTo(r, r * .24f); shardPath.lineTo(-r * .35f, r * .85f); shardPath.close();
            paint.setStyle(Paint.Style.FILL); paint.setColor(0xffc7edfa);
            paint.setAlpha(Math.round(180f * Math.min(1f, shardLife[i])));
            canvas.drawPath(shardPath, paint); canvas.restoreToCount(save);
        }
    }
    private long lastFrame, lastShake, lastSensorTime;
    private int rotation = Surface.ROTATION_0;

    private OriGramFloodEngine() {
        java.util.Arrays.fill(rippleAge, 10f);
        java.util.Arrays.fill(ringAge, 10f);
        java.util.Arrays.fill(splashAge, 10f);
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_flood", Context.MODE_PRIVATE);
    }

    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i = 0; i < KEYS.length; i++) options[i] = p.getBoolean(KEYS[i], i != 0 && i != 4 && i != 5);
        options[6] = true;
        tiltEnabled = p.getBoolean("tilt_enabled", true);
        shakeAction = Math.max(0, Math.min(2, p.getInt("shake_action", options[1] ? 1 : 0)));
        flipAction = Math.max(0, Math.min(2, p.getInt("flip_action", options[2] ? 1 : 0)));
        maxPercent = Math.max(0, Math.min(100, p.getInt("max_percent", 100)));
        rainIntensity = Math.max(10, Math.min(200, p.getInt("rain_intensity", 100)));
        loaded = true;
    }

    public static boolean getOption(int i) { load(); return options[i]; }
    // A configured gesture can restart rain even when the screen is completely dry.
    public static boolean enabled() {
        load();
        return options[0] || INSTANCE.totalVolume() > .001f || shakeAction == 2 || flipAction == 2;
    }
    public static boolean getTiltEnabled() { load(); return tiltEnabled; }
    public static void setTiltEnabled(boolean enabled) {
        load(); tiltEnabled = enabled;
        prefs().edit().putBoolean("tilt_enabled", enabled).apply();
        if (!enabled) { INSTANCE.targetX = 0f; INSTANCE.targetY = 1f; INSTANCE.glassGravity = 1f; }
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getShakeAction() { load(); return shakeAction; }
    public static int getFlipAction() { load(); return flipAction; }
    public static int getMaxPercent() { load(); return maxPercent; }
    public static int getRainIntensity() { load(); return rainIntensity; }
    public static void setRainIntensity(int percent) {
        load();
        percent = Math.max(10, Math.min(200, percent));
        if (rainIntensity == percent) return;
        rainIntensity = percent;
        prefs().edit().putInt("rain_intensity", rainIntensity).apply();
        OriGramSnowEngine.invalidateWeatherHosts();
        notifyState();
    }

    static float activeRainStrength() {
        load();
        return rainVisible() ? rainIntensity / 100f : 0f;
    }

    // Snow and water share window coordinates, but different sheets may render
    // in the same frame. Only collide against a fresh plane from the same host.
    static boolean snowInWater(View host, float x, float y) {
        OriGramFloodEngine e = INSTANCE;
        if (!e.stormWaterReady(host)) return false;
        OriGramSnowEngine.weatherLocation(host, e.hostOrigin);
        x+=e.hostOrigin[0]; y+=e.hostOrigin[1];
        if(x<0f||x>e.lastW||y<0f||y>e.lastH||frozenAtScreen(x,y))return false;
        return e.projection(x,y)>=e.lastPlane+e.waveOffset(x*e.ny-y*e.nx,e.lastWave);
    }

    // Query the same wavy surface that is drawn, in the current host's
    // coordinates. Output: signed depth, normal x/y, tangent current, full flag.
    static boolean leafSurface(View host, float x, float y, float[] out) {
        OriGramFloodEngine e = INSTANCE;
        if (!e.stormWaterReady(host)) return false;
        OriGramSnowEngine.weatherLocation(host, e.hostOrigin);
        x+=e.hostOrigin[0];
        float localY = y + e.hostOrigin[1];
        float along = x * e.ny - localY * e.nx;
        float wave = e.waveOffset(along, e.lastWave);
        out[0] = e.projection(x, localY) - e.lastPlane - wave;
        out[1] = e.nx;
        out[2] = e.ny;
        float step = AndroidUtilities.dpf2(6f);
        float slope = (e.waveOffset(along + step, e.lastWave) - e.waveOffset(along - step, e.lastWave)) / (2f * step);
        float flow = slope * AndroidUtilities.dpf2(42f) + e.angleVelocity * AndroidUtilities.dpf2(18f)
                + (e.targetX * e.ny - e.targetY * e.nx) * AndroidUtilities.dpf2(55f);
        for (int i = 0; i < e.ringAge.length; i++) {
            if (e.ringAge[i] >= .85f) continue;
            float dx = x - e.ringX[i], dy = localY - e.ringY[i];
            float distance = (float)Math.hypot(dx, dy);
            float front = e.ringAge[i] * AndroidUtilities.dpf2(95f);
            float strength = Math.max(0f, 1f - Math.abs(distance - front) / AndroidUtilities.dpf2(32f));
            flow += (dx * e.ny - dy * e.nx) / Math.max(AndroidUtilities.dpf2(4f), distance)
                    * strength * e.ringPower[i] * (1f - e.ringAge[i] / .85f) * AndroidUtilities.dpf2(85f);
        }
        out[3] = Math.max(-AndroidUtilities.dpf2(160f), Math.min(AndroidUtilities.dpf2(160f), flow));
        out[4] = e.level >= .999f ? 1f : 0f;
        out[5] = e.leafDraining ? 1f : 0f;
        return true;
    }

    private float waveOffset(float along, float wave) {
        float offset = wave * ((float)Math.sin(along / AndroidUtilities.dp(43) + time * 3f) * .65f
                + (float)Math.sin(along / AndroidUtilities.dp(21) - time * 4f) * .35f);
        final float rippleSpeed = AndroidUtilities.dp(135), rippleWidth = AndroidUtilities.dp(16);
        for (int j = 0; j < rippleAge.length; j++) {
            if (rippleAge[j] >= 1.05f) continue;
            float distance = Math.abs(along - rippleX[j]);
            float front = rippleAge[j] * rippleSpeed;
            float relative = (distance - front) / rippleWidth;
            float envelope = Math.max(0f, 1f - Math.abs(relative) / 1.7f);
            if (envelope <= 0f) continue;
            offset -= ripplePower[j] * envelope * (float)Math.cos(relative * 2.6f)
                    * (1f - rippleAge[j] / 1.05f);
        }
        return offset;
    }

    private boolean stormWaterReady(View host) {
        return host != null && surfaceReady && level > .001f && SystemClock.uptimeMillis() - lastFrame <= 200L;
    }

    static float stormIntersection(View host, float x0, float y0, float x1, float y1) {
        OriGramFloodEngine e = INSTANCE;
        if (!e.stormWaterReady(host) || e.level >= .999f) return -1f;
        OriGramSnowEngine.weatherLocation(host, e.hostOrigin);
        x0+=e.hostOrigin[0];x1+=e.hostOrigin[0];y0+=e.hostOrigin[1];y1+=e.hostOrigin[1];
        float previous = e.stormDepth(x0,y0);
        for(int i=1;i<=12;i++){
            float t=i/12f, x=x0+(x1-x0)*t, y=y0+(y1-y0)*t;
            float depth=e.stormDepth(x,y);
            if(previous<0f && depth>=0f){
                float lo=(i-1)/12f, hi=t;
                for(int j=0;j<7;j++){
                    float mid=(lo+hi)*.5f;
                    if(e.stormDepth(x0+(x1-x0)*mid,y0+(y1-y0)*mid)<0f)lo=mid;else hi=mid;
                }
                x=x0+(x1-x0)*hi;y=y0+(y1-y0)*hi;
                if(x>=0f&&x<=e.lastW&&y>=e.lastTop&&y<=e.lastTop+e.lastH
                        &&!frozenAtScreen(x+e.iceLocation[0],y+e.iceLocation[1]))return hi;
            }
            previous=depth;
        }
        return -1f;
    }

    private float stormDepth(float x,float y) {
        float localY=y-lastTop;
        return projection(x,localY)-lastPlane-waveOffset(x*ny-localY*nx,lastWave);
    }

    static void stormImpact(View host, float x, float y, float strength) {
        OriGramFloodEngine e = INSTANCE;
        if (!e.stormWaterReady(host) || e.level >= .999f || strength <= 0f) return;
        OriGramSnowEngine.weatherLocation(host, e.hostOrigin);
        x+=e.hostOrigin[0];
        float localY = y + e.hostOrigin[1];
        float along = x * e.ny - localY * e.nx;
        strength = Math.min(1f, Math.max(.18f,strength) * (.8f + .2f*Math.min(1f,e.level*4f)));
        e.addRipple(along, AndroidUtilities.dpf2(16f + 30f * strength));
        e.addTouchRing(x, localY, Math.min(1f, .55f + strength));
        e.kickDuck(x,localY,Math.min(1.6f,.8f+strength));
        for(int j=-1;j<=1;j+=2){
            float secondary=along+j*AndroidUtilities.dpf2(22f+28f*strength);
            e.addRipple(secondary,AndroidUtilities.dpf2(5f+10f*strength));
        }
        e.agitation = Math.min(1f, e.agitation + .55f * strength);
        OriGramWeatherAudio.splash(Math.min(1f, .35f + .65f * strength), x / Math.max(1f, e.lastW));
        float tx = e.ny, ty = -e.nx;
        int count = 12 + Math.round(19f * strength);
        for (int i = 0; i < count; i++) {
            int k = e.splashIndex;
            e.splashIndex = (e.splashIndex + 1) % SPLASH_COUNT;
            float offset = AndroidUtilities.dpf2((e.random.nextFloat() - .5f) * (i<8?16f:72f));
            float normalSpeed = AndroidUtilities.dpf2((160f + e.random.nextFloat() * 350f)*(.6f+.65f*strength));
            float tangentSpeed = AndroidUtilities.dpf2((e.random.nextFloat() - .5f) * 440f);
            e.splashX[k] = x + tx * offset - e.nx * AndroidUtilities.dpf2(3f);
            e.splashY[k] = localY + ty * offset - e.ny * AndroidUtilities.dpf2(3f);
            e.splashVX[k] = -e.nx * normalSpeed + tx * tangentSpeed;
            e.splashVY[k] = -e.ny * normalSpeed + ty * tangentSpeed;
            e.splashRadius[k] = AndroidUtilities.dpf2(1f + e.random.nextFloat() * 1.6f);
            e.splashAge[k] = 0f;
        }
    }

    static void drawStormReflection(Canvas canvas, View host, Paint lightPaint) {
        OriGramFloodEngine e = INSTANCE;
        if (!e.stormWaterReady(host)) return;
        int save = canvas.save();
        OriGramSnowEngine.weatherLocation(host, e.hostOrigin);
        canvas.translate(-e.hostOrigin[0],-e.hostOrigin[1]);
        if (e.level < 1f) canvas.clipPath(e.water);
        if (e.frozenCount > 0) canvas.clipPath(e.frozenMask, android.graphics.Region.Op.DIFFERENCE);
        canvas.translate(e.hostOrigin[0],e.hostOrigin[1]);
        canvas.drawRect(0f,0f,host.getWidth(),host.getHeight(),lightPaint);
        canvas.restoreToCount(save);
    }

    static void meltSnow(View host, float x, float y) {
        if (!snowInWater(host, x, y)) return;
        OriGramFloodEngine e = INSTANCE;
        if (e.level < .999f) {
            OriGramSnowEngine.weatherLocation(host, e.hostOrigin);
            e.addRipple((x+e.hostOrigin[0])*e.ny-(y+e.hostOrigin[1])*e.nx,AndroidUtilities.dpf2(.7f));
        }
        // Snow adds only a tiny amount and obeys the user's accumulation
        // switch and fill limit, even if rain itself is disabled.
        if (options[4]) e.addLiquid(.000035f);
    }
    public static int getWaterPercent() { return Math.round(INSTANCE.totalVolume() * 100f); }
    static boolean hasLiquidWater() { return INSTANCE.level > .001f; }
    static float acousticCoverage() { return enabled() ? INSTANCE.level : 0f; }

    public static void addStateListener(Runnable listener) { stateListeners.add(listener); }
    public static void removeStateListener(Runnable listener) { stateListeners.remove(listener); }
    private static void notifyState() {
        for (int i = stateListeners.size() - 1; i >= 0; i--) stateListeners.get(i).run();
    }

    public static void setShakeAction(int action) {
        load();
        shakeAction = Math.max(0, Math.min(2, action));
        prefs().edit().putInt("shake_action", shakeAction).apply();
        OriGramSnowEngine.invalidateWeatherHosts();
        notifyState();
    }
    public static void setFlipAction(int action) {
        load();
        flipAction = Math.max(0, Math.min(2, action));
        INSTANCE.upsideDown = false;
        prefs().edit().putInt("flip_action", flipAction).apply();
        OriGramSnowEngine.invalidateWeatherHosts();
        notifyState();
    }
    public static void setMaxPercent(int percent) {
        load();
        maxPercent = Math.max(0, Math.min(100, percent));
        prefs().edit().putInt("max_percent", maxPercent).apply();
        // This is a rain cutoff, not a drain: never remove existing water.
        OriGramSnowEngine.invalidateWeatherHosts();
        notifyState();
    }
    public static void setWaterPercent(int percent) {
        load();
        INSTANCE.clearFrozen(false);
        INSTANCE.level = Math.max(0, Math.min(100, percent)) / 100f;
        INSTANCE.reportedPercent = getWaterPercent();
        OriGramSnowEngine.invalidateWeatherHosts();
        notifyState();
    }
    private static boolean rainVisible() {
        return options[0] && (!options[4] || INSTANCE.totalVolume() + .00001f < maxPercent / 100f);
    }
    public static boolean refractionSupported() { return OriGramFloodRefraction.supported(); }

    static void drawRefractionBehind(View host) {
        if (OriGramSnowEngine.allowsWeatherHost(host) && OriGramSnowEngine.allowRainRefraction() && getOption(3) && INSTANCE.level > .015f) OriGramFloodRefraction.applyBehind(host);
        else OriGramFloodRefraction.clearForHost(host);
    }
    public static void setOption(int i, boolean value) {
        load();
        if (i == 6) return;
        options[i] = value;
        prefs().edit().putBoolean(KEYS[i], value).apply();
        if (i == 6 && !value) INSTANCE.clearGlass();
        if (i == 7 && !value) { INSTANCE.duckPlaced=false; INSTANCE.duckAlpha=0f; INSTANCE.duckPress=INSTANCE.duckPressVelocity=0f; }
        if (i == 3) {
            if (value) OriGramFloodRefraction.resetFailure();
            else OriGramFloodRefraction.clear();
        }
        // Switching rain or accumulation off leaves the water volume untouched.
        if (!enabled() && !(OriGramSnowEngine.shakeCapsEnabled() || OriGramSnowEngine.needsTiltSensor()) && !OriGramLeafEngine.enabled() && !OriGramFogEngine.enabled() && !OriGramFrostEngine.enabled()) INSTANCE.stop();
        OriGramSnowEngine.invalidateWeatherHosts();
        notifyState();
    }

    public static void pause() { INSTANCE.stop(); }

    public static void onOverlayTouch(View host, MotionEvent event) {
        if (!OriGramSnowEngine.allowsWeatherHost(host)) return;
        OriGramLeafEngine.touch(host, event);
        OriGramFogEngine.touch(host, event);
        if (INSTANCE.surfaceReady) INSTANCE.observeTouch(event);
    }

    static void ensureLeafSensor(View host) { INSTANCE.start(host); }

    private void start(View host) {
        if (host.getDisplay() != null) rotation = host.getDisplay().getRotation();
        if (listening) return;
        if (manager == null) manager = (SensorManager) ApplicationLoader.applicationContext.getSystemService(Context.SENSOR_SERVICE);
        if (manager == null) return;
        Sensor sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (sensor != null) {
            try {
                listening = manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
            } catch (Exception ignored) {
                listening = false;
            }
        }
    }

    private void stop() {
        OriGramWeatherAudio.waterMotion(0f);
        OriGramWeatherAudio.rain(0f);
        OriGramFloodRefraction.clear();
        if (listening && manager != null) manager.unregisterListener(this);
        listening = sensorReady = false;
        surfaceReady = touchActive = false;
        waterHost = null;
        activeDropCount = 0;
        clearGlass();
        glassGravity = 1f;
        java.util.Arrays.fill(ringAge, 10f);
        upsideDown = shakeLatched = rainWasVisible = false;
        pendingSplash = 0;
        angleVelocity = 0f;
        lastFrame = lastSensorTime = 0L;
        waterFrameSerial=Long.MIN_VALUE;
        planeCached = surfacePathCached = false;
        targetX = 0f;
        targetY = physicalY = 1f;
        OriGramSnowEngine.resetTilt();
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override public void onSensorChanged(SensorEvent event) {
        if (!listening || event.values.length < 3) return;
        final float x = event.values[0], y = event.values[1], z = event.values[2];
        final long now = SystemClock.uptimeMillis();
        if (!sensorReady) {
            ax = x; ay = y; az = z; sensorReady = true;
        } else {
            final float dx = x - ax, dy = y - ay, dz = z - az;
            final float force = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (force < 4f) shakeLatched = false;
            if (force > 8.5f && !shakeLatched && now - lastShake > 650) {
                shakeLatched = true;
                OriGramSnowEngine.onDeviceShake(force);
                agitation = Math.min(1f, agitation + .8f);
                if (shakeAction == 1 && level > .001f) {
                    OriGramWeatherAudio.drainSplash(Math.min(1f, level * 2f), .5f, Math.round(420f + Math.min(24f, force) * 15f));
                    pendingSplash = Math.min(SPLASH_COUNT, pendingSplash + Math.round(14 + Math.min(24f, force)));
                    level = Math.max(0f, level - Math.min(.15f, .035f + force * .004f));
                } else if (shakeAction == 2) {
                    setOption(0, !getOption(0));
                }
                lastShake = now;
            }
            ax += dx * .12f; ay += dy * .12f; az += dz * .12f;
        }
        float gx = -ax, gy = ay;
        switch (rotation) {
            case Surface.ROTATION_90: gx = -ay; gy = -ax; break;
            case Surface.ROTATION_180: gx = ax; gy = -ay; break;
            case Surface.ROTATION_270: gx = ay; gy = ax; break;
        }
        final float magnitude = (float) Math.sqrt(gx * gx + gy * gy);
        glassGravity = tiltEnabled ? Math.max(0f, Math.min(1f, (magnitude - .8f) / 8f)) : 1f;
        // Flat on a table: retain the previous direction rather than amplify sensor noise.
        if (magnitude > 2.2f) {
            final float sensorX = gx / magnitude, sensorY = gy / magnitude;
            physicalY = sensorY;
            targetX = tiltEnabled ? sensorX : 0f;
            targetY = tiltEnabled ? sensorY : 1f;
            OriGramSnowEngine.tilt(sensorX, sensorY);
            OriGramLeafEngine.tilt(sensorX, sensorY);
            OriGramFogEngine.tilt(sensorX, sensorY);
            if (physicalY > -.45f) upsideDown = false;
            if (!upsideDown && physicalY < -.82f) {
                upsideDown = true;
                if (flipAction == 1 && level > .001f) OriGramWeatherAudio.drainSplash(Math.min(1f, level * 2f), .5f, Math.max(250L, Math.round(level / .65f * 1000f)));
                if (flipAction == 2) setOption(0, !getOption(0));
            }
        }
        lastSensorTime = now;
    }

    public static void onTouch(MotionEvent event) {
        if (!enabled() || OriGramSnowEngine.settingsPreviewActive()) return;
        INSTANCE.observeTouch(event);
    }

    private void addRipple(float along, float power) {
        ++rippleRevision;
        rippleX[rippleIndex] = along;
        rippleAge[rippleIndex] = 0f;
        ripplePower[rippleIndex] = power;
        rippleIndex = (rippleIndex + 1) % rippleAge.length;
    }

    private void observeTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_POINTER_DOWN) {
            touchActive = false;
            return;
        }
        if (!surfaceReady || level <= .001f || event.getPointerCount() != 1
                || SystemClock.uptimeMillis() - lastFrame > 200L) return;
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return;
        View touchHost = waterHost == null ? null : waterHost.get();
        float x = OriGramSnowEngine.weatherTouchX(touchHost, event), y = OriGramSnowEngine.weatherTouchY(touchHost, event);
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) {
            if(tapDuck(x,y)){touchActive=false;return;}
            kickDuck(x,y,.75f);
            touchActive = true;
            touchX = x; touchY = y; lastTouch = now;
            lastTouchSound = 0L;
            touchSoundTravel = dragRippleTravel = 0f;
            lastDragRipple = now;
            float depth = projection(x, y) - lastPlane;
            if (depth >= 0f) {
                addTouchRing(x, y, 1f);
                OriGramWeatherAudio.tap(x / Math.max(1f, lastW), .65f);
                lastTouchSound = now;
            }
            if (Math.abs(depth) < AndroidUtilities.dp(28) || depth > 0f && depth < AndroidUtilities.dp(100)) {
                addRipple(x * ny - y * nx, AndroidUtilities.dp(7f) * Math.max(.25f, 1f - Math.abs(depth) / AndroidUtilities.dp(130)));
            }
        } else if (touchActive && now - lastTouch >= 28) {
            float dx = x - touchX, dy = y - touchY;
            float distance = (float) Math.hypot(dx, dy);
            if (distance < AndroidUtilities.dp(3)) return;
            kickDuck(x,y,Math.min(.5f,distance/Math.max(1f,AndroidUtilities.dpf2(75f))));
            float depth = projection(x, y) - lastPlane;
            float previousDepth = projection(touchX, touchY) - lastPlane;
            if (depth >= -AndroidUtilities.dp(25) || previousDepth >= -AndroidUtilities.dp(25)) {
                float impactX = x, impactY = y;
                if (depth * previousDepth < 0f) {
                    float t = previousDepth / (previousDepth - depth);
                    impactX = touchX + dx * t; impactY = touchY + dy * t;
                }
                float speed = distance / Math.max(1f, now - lastTouch);
                if (depth >= 0f) {
                    touchSoundTravel += distance;
                    boolean entered = previousDepth < 0f;
                    if ((lastTouchSound == 0L || now - lastTouchSound >= 320L)
                            && (entered || touchSoundTravel >= AndroidUtilities.dp(64))) {
                        OriGramWeatherAudio.drag(x / Math.max(1f, lastW), Math.min(1f, speed / 3f));
                        touchSoundTravel = 0f;
                        lastTouchSound = now;
                    }
                } else {
                    touchSoundTravel = 0f;
                }
                // A drag leaves a sparse wake, not a new concentric circle on every MOVE.
                // Taps remain immediate; a surface crossing can make one fresh ring.
                boolean crossedSurface = (depth >= 0f) != (previousDepth >= 0f);
                dragRippleTravel += distance;
                float attenuation = Math.max(.18f, 1f - Math.max(0f, depth) / AndroidUtilities.dp(180));
                if (crossedSurface || (now - lastDragRipple >= 140L && dragRippleTravel >= AndroidUtilities.dp(40))) {
                    if (depth >= 0f && crossedSurface) addTouchRing(impactX, impactY, .55f);
                    addRipple(impactX * ny - impactY * nx,
                            Math.min(AndroidUtilities.dp(10), AndroidUtilities.dp(2) + speed * 4f) * attenuation);
                    lastDragRipple = now;
                    dragRippleTravel = 0f;
                }
                agitation = Math.min(1f, agitation + Math.min(.10f, speed * .025f) * attenuation);
            }
            touchX = x; touchY = y; lastTouch = now;
        }
    }

    private void emitSplashes(float plane, float tx, float ty, float w, float h) {
        if (pendingSplash <= 0) return;
        float min = Math.min(0f, tx * w) + Math.min(0f, ty * h);
        float max = Math.max(0f, tx * w) + Math.max(0f, ty * h);
        // Intersect the actual water line with the viewport before sampling.
        float lo = min, hi = max;
        if (Math.abs(tx) > .0001f) {
            float a = -nx * plane / tx, b = (w - nx * plane) / tx;
            lo = Math.max(lo, Math.min(a, b)); hi = Math.min(hi, Math.max(a, b));
        } else if (nx * plane < 0f || nx * plane > w) {
            pendingSplash = 0; return;
        }
        if (Math.abs(ty) > .0001f) {
            float a = -ny * plane / ty, b = (h - ny * plane) / ty;
            lo = Math.max(lo, Math.min(a, b)); hi = Math.min(hi, Math.max(a, b));
        } else if (ny * plane < 0f || ny * plane > h) {
            pendingSplash = 0; return;
        }
        if (hi <= lo) { pendingSplash = 0; return; }
        for (int i = 0; i < pendingSplash; i++) {
            float along = lo + (hi - lo) * random.nextFloat();
            float normalSpeed = AndroidUtilities.dp(180 + random.nextInt(420));
            float tangentSpeed = AndroidUtilities.dp(random.nextInt(541) - 270);
            int k = splashIndex;
            splashIndex = (splashIndex + 1) % SPLASH_COUNT;
            splashX[k] = nx * plane + tx * along - nx * AndroidUtilities.dp(3);
            splashY[k] = ny * plane + ty * along - ny * AndroidUtilities.dp(3);
            splashVX[k] = -nx * normalSpeed + tx * tangentSpeed;
            splashVY[k] = -ny * normalSpeed + ty * tangentSpeed;
            splashRadius[k] = AndroidUtilities.dp(1f + random.nextFloat() * 1.8f);
            splashAge[k] = 0f;
        }
        pendingSplash = 0;
    }

    private void drawSplashes(Canvas canvas, float dt, float plane, float tx, float ty, float w, float h) {
        paint.setStyle(Paint.Style.FILL);
        final float gravity = AndroidUtilities.dp(820);
        final float margin = AndroidUtilities.dp(12);
        for (int i = 0; i < SPLASH_COUNT; i++) {
            if (splashAge[i] >= 1.4f) continue;
            splashAge[i] += dt;
            splashVX[i] += nx * gravity * dt;
            splashVY[i] += ny * gravity * dt;
            splashX[i] += splashVX[i] * dt;
            splashY[i] += splashVY[i] * dt;
            float x = splashX[i], y = splashY[i];
            if (x < -margin || x > w + margin || y < -margin || y > h + margin) {
                splashAge[i] = 10f;
                continue;
            }
            if (dt>0f && level > .001f && splashAge[i] > .09f && projection(x, y) >= plane) {
                addRipple(x * tx + y * ty, AndroidUtilities.dp(4));
                splashAge[i] = 10f;
                continue;
            }
            float lit=OriGramStormEngine.lightAt(x+iceLocation[0],y+lastTop+iceLocation[1]);
            paint.setColor(OriGramStormEngine.litColor(0xffa4e5ff,lit));
            paint.setAlpha(Math.round(Math.min(255f,190f+65f*lit) * Math.max(0f, 1f - splashAge[i] / 1.4f)));
            canvas.drawCircle(x, y, splashRadius[i], paint);
        }
    }

    private void clearGlass() {
        glassCount = 0;
        glassCredit = 0f;
        java.util.Arrays.fill(glassR, 0f);
        java.util.Arrays.fill(glassLenses, 0f);
    }

    // Subtle submerged air bubbles, using the existing saved option.
    private void updateGlass(float dt, float w, float h, float plane, float wave, boolean draining) {
        glassCount = 0;
        if (!options[6] || level <= .015f) { clearGlass(); return; }
        float density = Math.max(1f, AndroidUtilities.density);
        float activity = Math.min(1f, (rainVisible() ? .35f : .07f) + agitation * .65f
                + Math.abs(angleVelocity) * .10f);
        glassCredit = Math.min(3f, glassCredit + dt * (3f + activity * 8f));
        for (int i = 0; i < GLASS_COUNT && glassCredit >= 1f; i++) {
            if (glassR[i] > 0f) continue;
            for (int attempt = 0; attempt < 8; attempt++) {
                float x = random.nextFloat() * w, y = random.nextFloat() * h;
                float r = density * (.65f + random.nextFloat() * 1.15f);
                if (level < 1f && projection(x, y) - plane < wave + r * 2f) continue;
                if (x < r || x > w-r || y < r || y > h-r) continue;
                glassX[i] = x; glassY[i] = y; glassR[i] = r;
                glassV[i] = density * (9f + random.nextFloat() * 14f);
                glassAge[i] = 0f; glassCredit -= 1f;
                break;
            }
        }
        for (int i = 0; i < GLASS_COUNT; i++) {
            float r = glassR[i];
            if (r <= 0f) continue;
            glassAge[i] += dt;
            float drift = (float)Math.sin(time * 2f + i) * density * 3f;
            glassX[i] += (-nx * glassV[i] + ny * drift) * dt;
            glassY[i] += (-ny * glassV[i] - nx * drift) * dt;
            float x = glassX[i], y = glassY[i], along = x * ny - y * nx;
            if (glassAge[i] >= 5f || x < r || x > w-r || y < r || y > h-r
                    || (level < 1f && projection(x, y) < plane + waveOffset(along, wave) + r)) glassR[i] = 0f;
        }
    }

    private void drawGlass(Canvas canvas) {
        if (!options[6] || level <= .015f) return;
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < GLASS_COUNT; i++) {
            float r = glassR[i];
            if (r <= 0f) continue;
            float fade = Math.max(0f, Math.min(1f, Math.min(glassAge[i] * 3f, (5f-glassAge[i]) * 2f)));
            paint.setColor(0xffd5efff);
            paint.setAlpha(Math.round(31f * fade));
            paint.setStrokeWidth(Math.max(.5f, r * .24f));
            canvas.drawCircle(glassX[i], glassY[i], r, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void resetDrop(int i, float w, float h, boolean scattered) {
        dropX[i] = random.nextFloat() * w;
        dropY[i] = scattered ? random.nextFloat() * h : -random.nextFloat() * h * .22f;
        dropSpeed[i] = AndroidUtilities.dp(570 + random.nextInt(400));
        dropLength[i] = AndroidUtilities.dp(8 + random.nextInt(12));
    }

    private float projection(float x, float y) { return x * nx + y * ny; }

    /** Exact area of the rectangle on the wet side of a gravity-aligned plane. */
    private float areaAt(float plane) {
        int count = 0;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            float a = projection(cornersX[i], cornersY[i]) - plane;
            float b = projection(cornersX[j], cornersY[j]) - plane;
            if (a >= 0f) {
                cutX[count] = cornersX[i]; cutY[count++] = cornersY[i];
            }
            if ((a < 0f && b > 0f) || (a > 0f && b < 0f)) {
                float t = a / (a - b);
                cutX[count] = cornersX[i] + (cornersX[j] - cornersX[i]) * t;
                cutY[count++] = cornersY[i] + (cornersY[j] - cornersY[i]) * t;
            }
        }
        float area = 0f;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            area += cutX[i] * cutY[j] - cutY[i] * cutX[j];
        }
        float available = Math.abs(area) * .5f;
        // Approximate each frozen cell's projected coverage by a continuous ramp.
        // This keeps the liquid plane responsive and avoids a second fluid simulation.
        if (frozenCount > 0) {
            float cw = lastW / ICE_COLS, ch = lastH / ICE_ROWS;
            float half = Math.max(.001f, (Math.abs(nx) * cw + Math.abs(ny) * ch) * .5f);
            for (int k = 0; k < frozenCount; k++) {
                int i = frozenIndices[k];
                float d = projection((i % ICE_COLS + .5f) * cw, (i / ICE_COLS + .5f) * ch) - plane;
                available -= cw * ch * Math.max(0f, Math.min(1f, .5f + d / (2f * half)));
            }
        }
        return Math.max(0f, available);
    }

    private float waterPlane(float w, float h) {
        // Exact keys: do not quantize angles or water level.
        if (planeCached && cachedPlaneW == w && cachedPlaneH == h
                && cachedPlaneNX == nx && cachedPlaneNY == ny && cachedPlaneLevel == level) return cachedPlane;
        cornersX[0] = cornersX[3] = 0f;
        cornersX[1] = cornersX[2] = w;
        cornersY[0] = cornersY[1] = 0f;
        cornersY[2] = cornersY[3] = h;
        float low = Math.min(0f, nx * w) + Math.min(0f, ny * h);
        float high = Math.max(0f, nx * w) + Math.max(0f, ny * h);
        float desired = level * w * h;
        for (int i = 0; i < 15; i++) {
            float mid = (low + high) * .5f;
            if (areaAt(mid) > desired) low = mid; else high = mid;
        }
        cachedPlaneW = w; cachedPlaneH = h;
        cachedPlaneNX = nx; cachedPlaneNY = ny; cachedPlaneLevel = level;
        cachedPlane = (low + high) * .5f;
        planeCached = true;
        return cachedPlane;
    }

    private void prepareSurfacePath(float plane, float span, float wave) {
        if (surfacePathCached && pathNX == nx && pathNY == ny && pathPlane == plane
                && pathSpan == span && pathWave == wave && pathTime == time
                && pathRippleRevision == rippleRevision) return;
        final float tx = ny, ty = -nx;
        water.rewind(); rim.rewind();
        for (int i = 0; i <= 80; i++) {
            final float along = -span + span * 2f * i / 80f;
            float offset = waveOffset(along, wave);
            final float x = nx * (plane + offset) + tx * along;
            final float y = ny * (plane + offset) + ty * along;
            if (i == 0) { water.moveTo(x, y); rim.moveTo(x, y); }
            else { water.lineTo(x, y); rim.lineTo(x, y); }
        }
        water.lineTo(nx * (plane + span * 3f) + tx * span, ny * (plane + span * 3f) + ty * span);
        water.lineTo(nx * (plane + span * 3f) - tx * span, ny * (plane + span * 3f) - ty * span);
        water.close();
        pathNX = nx; pathNY = ny; pathPlane = plane;
        pathSpan = span; pathWave = wave; pathTime = time;
        pathRippleRevision = rippleRevision;
        surfacePathCached = true;
    }

    public static void draw(Canvas canvas, View host, float top, float bottom) {
        if (!OriGramSnowEngine.allowsWeatherHost(host)) return;
        if (!enabled()) {
            OriGramWeatherAudio.setWaterDepth(0f);
            OriGramWeatherAudio.waterMotion(0f);
            OriGramWeatherAudio.rain(0f);
            if ((OriGramSnowEngine.shakeCapsEnabled() || OriGramSnowEngine.needsTiltSensor()) || OriGramLeafEngine.enabled() || OriGramFogEngine.enabled() || OriGramFrostEngine.enabled()) INSTANCE.start(host);
            else if (INSTANCE.listening) INSTANCE.stop();
            return;
        }
        INSTANCE.render(canvas, host, top, bottom);
    }

    private void render(Canvas canvas, View host, float top, float bottom) {
        OriGramSnowEngine.weatherScreenSize(host,waterScreen);
        final float w = waterScreen.x, h = waterScreen.y;
        if (w <= 0f || h <= 0f || bottom<=top) return;
        start(host);
        final long now = SystemClock.uptimeMillis();
        long serial=OriGramSnowEngine.weatherFrameSerial();
        boolean advance=waterFrameSerial!=serial || lastFrame==0L;
        float dt = !advance || lastFrame==0L ? 0f : Math.min(.05f,Math.max(0L,now-lastFrame)/1000f);
        if(advance){lastFrame=now;waterFrameSerial=serial;}
        if (lastSensorTime != 0 && now - lastSensorTime > 1000) {
            targetX = 0f; targetY = 1f; glassGravity = 1f;
        }
        if (w != lastW || h != lastH) {
            frozenDirty = true;
            planeCached = surfacePathCached = false;
            if (lastW > 0f && lastH > 0f) {
                // Preserve particle positions and waves as the weather moves between windows.
                float sx = w / lastW, sy = h / lastH;
                duckX*=sx; duckY*=sy;
                for (int i = 0; i < DROP_COUNT; i++) {
                    dropX[i] *= sx;
                    dropY[i] *= sy;
                }
                for (int i = 0; i < GLASS_COUNT; i++) { glassX[i] *= sx; glassY[i] *= sy; }
                for (int i = 0; i < ringX.length; i++) {
                    ringX[i] *= sx;
                    ringY[i] *= sy;
                }
                for (int i = 0; i < splashX.length; i++) {
                    splashX[i] *= sx;
                    splashY[i] *= sy;
                }
                float tangentScale = (float) Math.hypot(ny * sx, nx * sy);
                for (int i = 0; i < rippleX.length; i++) rippleX[i] *= tangentScale;
            } else {
                for (int i = 0; i < DROP_COUNT; i++) resetDrop(i, w, h, true);
            }
            lastW = w; lastH = h;
            touchActive = false;
        }
        // Window handoffs do not reset the shared gesture or particle state.
        // Damped angular spring: liquid overshoots, then settles instead of snapping.
        if (dt > 0f) {
        float angle = (float) Math.atan2(ny, nx);
        float target = (float) Math.atan2(targetY, targetX);
        int steps = Math.max(1, (int) Math.ceil(dt / .0125f));
        float step = dt / steps;
        for (int i = 0; i < steps; i++) {
            float delta = (float) Math.atan2(Math.sin(target - angle), Math.cos(target - angle));
            angleVelocity += (delta * 42f - angleVelocity * 6.2f) * step;
            angleVelocity = Math.max(-8f, Math.min(8f, angleVelocity));
            angle += angleVelocity * step;
        }
        nx = (float) Math.cos(angle); ny = (float) Math.sin(angle);
        }
        agitation = Math.max(0f, agitation - dt * .52f);
        boolean draining = flipAction == 1 && physicalY < -.72f && sensorReady && now - lastSensorTime < 500;
        if (draining) {
            level = Math.max(0f, level - dt * .65f);
        } else if (options[4] && rainVisible()) {
            addLiquid(dt * .024f * (rainIntensity / 100f));
        }
        leafDraining = draining || level < lastLeafLevel - .00001f;
        lastLeafLevel = level;
        OriGramWeatherAudio.setWaterDepth(level);
        // Follow the damped liquid spring and actual agitation, not raw accelerometer readings.
        float motion = Math.max(0f, Math.abs(angleVelocity) / 3.8f - .035f) + agitation * .55f;
        if (draining && level > 0f) motion = Math.max(motion, .65f);
        OriGramWeatherAudio.rain(rainVisible() ? rainIntensity / 100f : 0f);
        OriGramWeatherAudio.waterMotion((float)Math.pow(Math.min(1f,motion),.78f) * Math.min(1f,level*4f));
        int percent = getWaterPercent();
        if (reportedPercent != percent) {
            reportedPercent = percent;
            notifyState();
        }
        time += dt;
        iceLocation[0]=iceLocation[1]=0;
        float preliminaryPlane = waterPlane(w, h);
        int oldFrozen = frozenCount;
        if(advance)freezeWater(dt,w,h,0f,preliminaryPlane);
        final boolean full = level >= 1f;
        final float plane = full ? Math.min(0f, nx * w) + Math.min(0f, ny * h) - AndroidUtilities.dp(80)
                : oldFrozen == frozenCount ? preliminaryPlane : waterPlane(w, h);
        lastPlane = plane;
        lastTop = 0f;
        if (waterHost == null || waterHost.get() != host) waterHost = new java.lang.ref.WeakReference<>(host);
        surfaceReady = true;
        final float tx = ny, ty = -nx;
        if(advance)emitSplashes(plane,tx,ty,w,h);
        final float span = (float) Math.hypot(w, h) + AndroidUtilities.dp(20);
        if (dt > 0f) {
            for (int i = 0; i < rippleAge.length; i++) rippleAge[i] += dt;
            ++rippleRevision;
        }
        final int save = canvas.save();
        canvas.clipRect(0f,top,host.getWidth(),bottom);
        OriGramSnowEngine.weatherLocation(host, hostOrigin);
        canvas.translate(-hostOrigin[0],-hostOrigin[1]);
        canvas.clipRect(0f,0f,w,h);

        final float wave = AndroidUtilities.dp(1.7f + agitation * 9f + Math.min(8f, Math.abs(angleVelocity) * 2.4f));
        lastWave = wave;
        if(advance)updateGlass(dt,w,h,plane,wave,draining);
        if (OriGramSnowEngine.allowRainRefraction() && getOption(3) && level > .015f && canvas.isHardwareAccelerated()) {
            float opticalPlane = level > .015f ? plane : Math.max(0f, nx * w) + Math.max(0f, ny * h) + AndroidUtilities.dp(100);
            OriGramFloodRefraction.apply(host,nx,ny,opticalPlane,0f,time,wave,agitation,glassLenses,glassCount);
        } else if (!OriGramSnowEngine.allowRainRefraction() || !getOption(3) || level<=.015f) {
            OriGramFloodRefraction.clear();
        }

        rebuildFrozen(w, h);
        int liquidSave = canvas.save();
        if (frozenCount > 0) canvas.clipPath(frozenMask, android.graphics.Region.Op.DIFFERENCE);
        if (full) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x5638a9df);
            canvas.drawRect(0f, 0f, w, h, paint);
        } else if (level > .001f) {
            prepareSurfacePath(plane, span, wave);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x5638a9df);
            canvas.drawPath(water, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(AndroidUtilities.dp(1.5f));
            paint.setColor(0xbb9fe8ff);
            canvas.drawPath(rim, paint);
        }
        if (level > .015f) {
            int bubbleSave = canvas.save();
            if (!full) canvas.clipPath(water);
            drawGlass(canvas);
            canvas.restoreToCount(bubbleSave);
        }
        paint.setStyle(Paint.Style.STROKE);
        drawTouchRings(canvas, dt, full);
        drawIceShards(canvas, dt, plane, w, h);
        canvas.restoreToCount(liquidSave);
        drawFrozen(canvas);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(AndroidUtilities.dp(1f));
        paint.setColor(0x889edaff);
        final float wind = nx * AndroidUtilities.dp(130);
        final boolean rain = rainVisible();
        final int targetDropCount = rain ? Math.max(1, Math.round(BASE_DROP_COUNT * rainIntensity / 100f)) : 0;
        if (rain && !rainWasVisible) activeDropCount = 0;
        for (int i = activeDropCount; i < targetDropCount; i++) resetDrop(i, w, h, false);
        activeDropCount = targetDropCount;
        rainWasVisible = rain;
        for (int i = 0; i < activeDropCount; i++) {
            float oldX = dropX[i], oldY = dropY[i];
            dropX[i] += wind * dt;
            dropY[i] += dropSpeed[i] * dt;
            final float x = dropX[i], y = dropY[i];
            boolean inside = x >= 0f && x <= w && y >= 0f && y <= h;
            if (dt>0f && level > .001f && inside && projection(x, y) >= plane) {
                if (projection(oldX, oldY) < plane) {
                    addRipple(x * tx + y * ty, AndroidUtilities.dp(2.2f));
                }
                resetDrop(i, w, h, false);
            } else if (dt>0f && (y > h + dropLength[i] || x < -AndroidUtilities.dp(30) || x > w + AndroidUtilities.dp(30))) {
                resetDrop(i, w, h, false);
            } else {
                float lit = OriGramStormEngine.lightAt(x,y);
                paint.setColor(OriGramStormEngine.litColor(0x889edaff, lit));
                paint.setAlpha(Math.min(255, Math.round(136f + 110f*lit)));
                canvas.drawLine(x, y, x - wind * dropLength[i] / dropSpeed[i], y - dropLength[i], paint);
            }
        }
        drawDuck(canvas, dt, plane, wave, w, h, full);
        drawSplashes(canvas, dt, plane, tx, ty, w, h);
        paint.setStyle(Paint.Style.FILL);
        canvas.restoreToCount(save);
    }
}
