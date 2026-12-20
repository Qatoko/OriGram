package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Vsync rendering with bounded, fixed-step simulation. Scenes own only local game state. */
final class OriGramGameView extends View implements Choreographer.FrameCallback {
    interface Scene {
        void step(float seconds);
        void draw(Canvas canvas, int width, int height, float interpolation);
        void tap(float x, float y, int width, int height);
        default boolean collectAlong(float x0,float y0,float x1,float y1,int width,int height) { return false; }
        default boolean cancelDrag() { return false; }
        default boolean targeting(){return false;}
        default boolean supportsCollection(){return false;}
        default void aim(float x,float y,int width,int height){}
        default void releaseAim(float x,float y,int width,int height){}
        default void clearAim(){}
    }

    private static final double STEP = 1.0 / 60.0;
    private static final int MAX_STEPS = 5;
    private final Scene scene;
    private final FvsHaptics haptics=new FvsHaptics();
    void feedback(FvsHaptics.Kind kind){if(requested)haptics.play(this,kind);}
    private boolean requested;
    private boolean scheduled;
    private long previousFrame;
    private double accumulator;
    private final int touchSlop;
    private float downX, downY;
    private boolean tapCandidate, collecting, targetingTouch;
    private float fingerX,fingerY;
    private long downTime;
    private final Paint cursorPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean cursorDown;
    private float cursorX,cursorY;
    private long cursorStart,cursorRelease;
    private static final long CURSOR_HOLD=110,CURSOR_FADE=620;

    private void collectTo(float x,float y) {
        if(!collecting || !requested || getWidth()<=0 || getHeight()<=0)return;
        if(scene.collectAlong(fingerX,fingerY,x,y,getWidth(),getHeight())) {
            tapCandidate=false;
            invalidate();
        }
        fingerX=x;fingerY=y;
    }

    private void cancelTouch() {
        tapCandidate=false;
        collecting=false;
        if(targetingTouch)scene.clearAim();
        targetingTouch=false;
        releaseCursor();
    }

    OriGramGameView(Context context, Scene scene) {
        super(context);
        this.scene = scene;
        if(scene instanceof FvsTrialScene)((FvsTrialScene)scene).setHaptics(this::feedback);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClickable(true);
        setFocusable(true);
    }

    boolean isRunning() { return requested; }
    boolean cancelDrag() { return scene.cancelDrag(); }

    void setRunning(boolean running) {
        if(requested==running){if(running)scheduleFrame();return;}
        requested = running;
        if (!running) stopFrames();
        else scheduleFrame();
    }

    private void scheduleFrame() {
        if (requested && isAttachedToWindow() && !scheduled) {
            scheduled = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    private void stopFrames() {
        if (scheduled) Choreographer.getInstance().removeFrameCallback(this);
        scheduled = false;
        previousFrame = 0;
        accumulator = 0;
        cancelTouch();
        scene.cancelDrag();
        cursorDown=false;cursorRelease=0;
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        scheduleFrame();
    }

    @Override protected void onDetachedFromWindow() {
        stopFrames();
        super.onDetachedFromWindow();
    }

    @Override public void doFrame(long frameTimeNanos) {
        scheduled = false;
        if (!requested || !isAttachedToWindow()) return;
        if (previousFrame != 0) {
            double elapsed = Math.max(0, (frameTimeNanos - previousFrame) / 1e9);
            accumulator = Math.min(accumulator + elapsed, STEP * MAX_STEPS);
            int steps = 0;
            // A result callback may stop or replace the view inside a simulation step.
            while (requested && isAttachedToWindow() && accumulator >= STEP && steps < MAX_STEPS) {
                accumulator -= STEP;
                scene.step((float) STEP);
                steps++;
            }
        }
        if (!requested || !isAttachedToWindow()) {
            invalidate();
            return;
        }
        previousFrame = frameTimeNanos;
        // A falling star can reach a stationary held finger between touch events.
        if(collecting)collectTo(fingerX,fingerY);
        invalidate();
        scheduleFrame();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        scene.draw(canvas, getWidth(), getHeight(), requested?CvsSkeleton.clamp01((float)(accumulator / STEP)):1f);
        drawCursor(canvas);
    }

    private void releaseCursor(){
        if(!cursorDown)return;
        long now=SystemClock.uptimeMillis();
        cursorRelease=now-cursorStart>=CURSOR_HOLD?now:0;
        cursorDown=false;invalidate();
    }
    private void drawCursor(Canvas c){
        long now=SystemClock.uptimeMillis();
        float alpha;
        if(cursorDown){
            if(now-cursorStart<CURSOR_HOLD)return;
            alpha=Math.min(1,(now-cursorStart-CURSOR_HOLD)/80f);
        }else{
            if(cursorRelease==0)return;
            float age=(now-cursorRelease)/(float)CURSOR_FADE;
            if(age>=1){cursorRelease=0;return;}
            alpha=(1-age)*(1-age);
        }
        float d=getResources().getDisplayMetrics().density;
        float r=10*d;
        cursorPaint.setStyle(Paint.Style.STROKE);cursorPaint.setStrokeWidth(1.4f*d);
        cursorPaint.setColor(0xffefd178);cursorPaint.setAlpha((int)(135*alpha));
        c.drawCircle(cursorX,cursorY,r,cursorPaint);
        cursorPaint.setStyle(Paint.Style.FILL);cursorPaint.setAlpha((int)(90*alpha));
        c.drawCircle(cursorX,cursorY,2*d,cursorPaint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = fingerX = event.getX();
                downY = fingerY = event.getY();
                downTime=event.getEventTime();
                targetingTouch=requested&&scene.targeting();
                cursorDown=requested&&!targetingTouch&&scene.supportsCollection();cursorStart=SystemClock.uptimeMillis();cursorRelease=0;cursorX=fingerX;cursorY=fingerY;
                tapCandidate=requested&&!targetingTouch;
                collecting=tapCandidate&&scene.supportsCollection();
                if(targetingTouch){scene.aim(fingerX,fingerY,getWidth(),getHeight());invalidate();}
                else collectTo(fingerX,fingerY);
                return true;
            case MotionEvent.ACTION_MOVE:
                if(cursorDown&&event.getPointerCount()==1){cursorX=event.getX();cursorY=event.getY();}
                if(targetingTouch){
                    if(requested&&scene.targeting()&&event.getPointerCount()==1){
                        scene.aim(event.getX(),event.getY(),getWidth(),getHeight());invalidate();
                    }
                    return true;
                }
                if(event.getPointerCount()!=1)return true;
                for(int i=0;i<event.getHistorySize();i++) {
                    float x=event.getHistoricalX(i),y=event.getHistoricalY(i);
                    if(Math.abs(x-downX)>touchSlop || Math.abs(y-downY)>touchSlop)tapCandidate=false;
                    collectTo(x,y);
                }
                if (Math.abs(event.getX() - downX) > touchSlop
                        || Math.abs(event.getY() - downY) > touchSlop) tapCandidate = false;
                collectTo(event.getX(),event.getY());
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                cancelTouch();
                return true;
            case MotionEvent.ACTION_UP:
                if(cursorDown){cursorX=event.getX();cursorY=event.getY();}
                if(targetingTouch){
                    if(requested&&scene.targeting())scene.releaseAim(event.getX(),event.getY(),getWidth(),getHeight());
                    cancelTouch();invalidate();performClick();return true;
                }
                collectTo(event.getX(),event.getY());
                if (tapCandidate && requested && getWidth() > 0 && getHeight() > 0
                        && event.getEventTime()-downTime<ViewConfiguration.getLongPressTimeout()
                        && Math.abs(event.getX() - downX) <= touchSlop
                        && Math.abs(event.getY() - downY) <= touchSlop) {
                    scene.tap(event.getX(), event.getY(), getWidth(), getHeight());
                    invalidate();
                    performClick();
                }
                cancelTouch();
                return true;
            default:
                return true;
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}
