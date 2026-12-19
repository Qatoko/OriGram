package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Noninteractive bounded overlay, above both the board and counter.
 * Collection is credited immediately; flights are purely presentation. */
final class CvsStarFlightView extends View {
    private static final float DURATION=.43f;
    private static final int CAPACITY=24;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final float[] sx=new float[CAPACITY],sy=new float[CAPACITY],radius=new float[CAPACITY],age=new float[CAPACITY];
    private final int[] loc=new int[2],origin=new int[2],target=new int[2];
    private final View source;
    private final CvsHudValue counter;
    private int cursor;
    CvsStarFlightView(Context context,View source,CvsHudValue counter) {
        super(context);
        this.source=source;this.counter=counter;
        java.util.Arrays.fill(age,DURATION);
        setClickable(false);setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void launch(float x,float y,float scale) {
        if(!isAttachedToWindow() || !source.isAttachedToWindow())return;
        getLocationInWindow(origin);source.getLocationInWindow(loc);
        int i=cursor;cursor=(cursor+1)%CAPACITY;
        sx[i]=loc[0]-origin[0]+x;sy[i]=loc[1]-origin[1]+y;
        radius[i]=23*scale;age[i]=0;invalidate();
    }
    void step(float dt) {
        boolean redraw=false;
        for(int i=0;i<CAPACITY;i++) if(age[i]<DURATION) {
            age[i]=Math.min(DURATION,age[i]+dt);redraw=true;
        }
        if(redraw)invalidate();
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if(!counter.isAttachedToWindow())return;
        getLocationInWindow(origin);counter.getLocationInWindow(target);
        float tx=target[0]-origin[0]+counter.iconCenterX();
        float ty=target[1]-origin[1]+counter.getHeight()*.5f;
        for(int i=0;i<CAPACITY;i++) if(age[i]<DURATION) {
            float t=CvsSkeleton.clamp01(age[i]/DURATION);
            float e=t*t*(3-2*t);
            float x=CvsSkeleton.lerp(sx[i],tx,e);
            float y=CvsSkeleton.lerp(sy[i],ty,e)-radius[i]*1.4f*(float)Math.sin(Math.PI*t);
            float r=radius[i]*CvsSkeleton.lerp(1,.26f,e);
            CvsResourceArt.glowStar(c,paint,path,x,y,r*(16.5f/23f),1f);
        }
    }
}
