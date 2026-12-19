package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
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
        default void aim(float x,float y,int width,int height){}
        default void releaseAim(float x,float y,int width,int height){}
        default void clearAim(){}
    }

    private static final double STEP = 1.0 / 60.0;
    private static final int MAX_STEPS = 5;
    private final Scene scene;
    private boolean requested;
    private boolean scheduled;
    private long previousFrame;
    private double accumulator;
    private final int touchSlop;
    private float downX, downY;
    private boolean tapCandidate, collecting, targetingTouch;
    private float fingerX,fingerY;
    private long downTime;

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
    }

    OriGramGameView(Context context, Scene scene) {
        super(context);
        this.scene = scene;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClickable(true);
        setFocusable(true);
    }

    boolean isRunning() { return requested; }
    boolean cancelDrag() { return scene.cancelDrag(); }

    void setRunning(boolean running) {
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
        cancelTouch();
        scene.cancelDrag();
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
                scene.step((float) STEP);
                accumulator -= STEP;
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
        scene.draw(canvas, getWidth(), getHeight(), (float) (accumulator / STEP));
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = fingerX = event.getX();
                downY = fingerY = event.getY();
                downTime=event.getEventTime();
                targetingTouch=requested&&scene.targeting();
                tapCandidate = collecting = requested&&!targetingTouch;
                if(targetingTouch){scene.aim(fingerX,fingerY,getWidth(),getHeight());invalidate();}
                else collectTo(fingerX,fingerY);
                return true;
            case MotionEvent.ACTION_MOVE:
                if(targetingTouch){
                    if(requested&&scene.targeting()&&event.getPointerCount()==1){
                        scene.aim(event.getX(),event.getY(),getWidth(),getHeight());invalidate();
                    }
                    return true;
                }
                if(!collecting || event.getPointerCount()!=1)return true;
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
