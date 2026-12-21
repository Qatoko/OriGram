package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import org.telegram.messenger.OriGramSettingsStrings;

/** One clock per visible resident layer. No off-screen catch-up or per-frame allocations. */
final class FvsResidentLayer extends ViewGroup {
    private final FvsWorldResidents model;
    private final ResidentView[] residents;
    private boolean queued;
    private long previous;
    private final Runnable frame=this::tick;
    FvsResidentLayer(Context c,FvsWorldCamera.Zone zone,CvsAudio audio,FvsHaptics haptics,FvsWorldPropLayer props){
        super(c);model=new FvsWorldResidents(zone);model.setPropEvent(props::touchFromResident);
        setClipChildren(false);setClipToPadding(false);
        residents=new ResidentView[model.people.length];
        for(int i=0;i<residents.length;i++){
            final int index=i;
            ResidentView view=new ResidentView(c,model.people[i]);
            residents[i]=view;
            view.setFocusable(true);view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            view.setContentDescription(OriGramSettingsStrings.ogText(model.people[i].cleaner?"fvs_world_cleaner":"fvs_world_resident")+" "+(i+1));
            view.setOnClickListener(v->{
                model.react(index);
                if(audio!=null)audio.play(CvsSoundCue.SELECT);
                haptics.play(view,FvsHaptics.Kind.SELECT);
                view.invalidate();schedule();
            });
            addView(view,new LayoutParams(0,0));
        }
    }
    private boolean active(){return isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus();}
    private void schedule(){if(!queued&&active()){queued=true;postOnAnimation(frame);}}
    private void stop(){if(frame!=null)removeCallbacks(frame);queued=false;previous=0;}
    private void wake(){stop();schedule();}
    private void tick(){
        queued=false;
        if(!active()){previous=0;return;}
        long now=SystemClock.uptimeMillis();
        if(previous!=0)model.step((now-previous)/1000f);
        previous=now;
        place();
        for(ResidentView view:residents)view.invalidate();
        schedule();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();wake();}
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    @Override protected void onVisibilityChanged(View changed,int visibility){
        super.onVisibilityChanged(changed,visibility);
        if(residents!=null){if(active())wake();else stop();}
    }
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(residents!=null){if(visibility==VISIBLE)wake();else stop();}
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)wake();else stop();}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        // Keep the proportions of the little figure instead of stretching it with the screen.
        int height=Math.max(1,Math.round(h*.145f));
        int width=Math.max(1,Math.round(height*.80f));
        for(int i=0;i<residents.length;i++){
            float depth=Math.max(.82f,Math.min(1,.82f+(model.people[i].y-430)*.003f));
            residents[i].measure(MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(width*depth)),MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(height*depth)),MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        for(ResidentView v:residents)v.layout(0,0,v.getMeasuredWidth(),v.getMeasuredHeight());
        place();
    }
    private void place(){
        for(int i=0;i<residents.length;i++){
            ResidentView v=residents[i];FvsWorldResidents.Resident r=model.people[i];
            v.setTranslationX(r.x*getWidth()/1000f-v.getWidth()*.5f);
            v.setTranslationY(r.y*getHeight()/500f-v.getHeight());
        }
    }

    /** Stand-in avatar art. This renderer is the only layer to replace with real avatar images. */
    private static final class ResidentView extends View {
        private final FvsWorldResidents.Resident resident;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        ResidentView(Context c,FvsWorldResidents.Resident r){super(c);resident=r;}
        private void oval(Canvas c,float l,float t,float r,float b,int tint){p.setColor(tint);c.drawOval(l,t,r,b,p);}
        private void line(Canvas c,float x,float y,float a,float b,float width,int tint){
            p.setColor(tint);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,a,b,p);
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);int save=c.save();c.scale(getWidth()/80f,getHeight()/100f);
            FvsWorldResidents.State state=resident.state;
            boolean walk=state==FvsWorldResidents.State.WALK;
            float stride=walk?(float)Math.sin(resident.phase*2*Math.PI):0;
            float lift=state==FvsWorldResidents.State.REACT?4*(float)Math.sin(Math.PI*Math.max(0,Math.min(1,resident.timer/1.15f))):Math.abs(stride)*2;
            boolean inspecting=state==FvsWorldResidents.State.INSPECT;
            boolean interacting=state==FvsWorldResidents.State.INTERACT;
            boolean startled=interacting&&resident.activity==FvsWorldProps.Kind.DUCK;
            if(startled){float t=Math.max(0,Math.min(1,1-resident.timer/1.2f));lift=10*(float)Math.sin(Math.PI*t);}
            if(interacting&&resident.activity==FvsWorldProps.Kind.BENCH)lift=-5;
            int ink=0xff4a5354,tint=resident.tint;
            oval(c,17,88,63,97,0x36616c62);
            c.translate(0,-lift);
            line(c,34,73,30+stride*9,88,6,ink);line(c,46,73,50-stride*9,88,6,ink);
            p.setColor(tint);c.drawRoundRect(26,52,54,76,9,9,p);
            if(startled){line(c,28,58,15,40,5,tint);line(c,52,57,65,40,5,tint);}
            else if(interacting&&resident.activity!=FvsWorldProps.Kind.BENCH){
                if(resident.direction>0){line(c,28,58,18,65,5,tint);line(c,52,58,73,53,5,tint);}
                else{line(c,28,58,7,53,5,tint);line(c,52,58,62,65,5,tint);}
            }else{
                line(c,28,58,18,65+stride*5,5,tint);
                if(state==FvsWorldResidents.State.REACT)line(c,52,57,65,41,5,tint);
                else line(c,52,58,61,65-stride*5,5,tint);
            }
            if(resident.cleaner){
                // Small broom follows the worker's hand; sweeping is an autonomous pose.
                float dir=resident.direction;
                float swing=state==FvsWorldResidents.State.CLEAN?7*(float)Math.sin(resident.timer*11):stride*2;
                float handle=40+dir*24,end=handle+dir*5+swing;
                line(c,handle,54,end,86,3,0xff9f815c);
                line(c,end-6,86,end+6,86,8,0xffd0b17a);
                line(c,40+dir*12,60,handle,59,5,tint);
                if(state==FvsWorldResidents.State.CLEAN){
                    float f=(resident.timer*.9f)%1f;
                    oval(c,end+dir*(9+8*f)-2,87-6*f,end+dir*(9+8*f)+2,91-6*f,0x55e6d3ad);
                }
            }
            // Round illustrated avatar, intentionally unrelated to real users.
            oval(c,13,16,67,70,0xffeee8d8);oval(c,16,19,64,67,tint);
            oval(c,23,26,57,59,0xffecd4b8);
            oval(c,22,22,58,36,ink);
            float eye=resident.direction*3;
            float blink=(resident.elapsed+resident.id*.67f)%4f;
            if(blink>3.86f){
                line(c,29+eye,42,33+eye,42,1.8f,ink);
                line(c,44+eye,42,48+eye,42,1.8f,ink);
            }else{
                oval(c,29+eye,39,33+eye,44,ink);
                oval(c,44+eye,39,48+eye,44,ink);
            }
            // One of a pair speaks at a time; the other actually listens.
            boolean speaking=state==FvsWorldResidents.State.CHAT&&
                    (((int)(resident.timer*2)&1)==(resident.id&1));
            if(speaking)oval(c,36+eye,49,43+eye,52+1.5f*(float)Math.sin(resident.elapsed*18),ink);
            else line(c,36+eye,50,43+eye,50,2,ink);
            if(state==FvsWorldResidents.State.CHAT||state==FvsWorldResidents.State.REACT||inspecting||startled){
                p.setColor(0xfff5e9d1);c.drawRoundRect(25,1,55,18,7,7,p);
                if(state==FvsWorldResidents.State.CHAT||inspecting){
                    for(int i=0;i<3;i++)oval(c,30+i*7,8,34+i*7,12,ink);
                }else{line(c,40,5,40,10,2,ink);oval(c,39,12,41,14,ink);}
            }
            c.restoreToCount(save);
        }
    }
}
