package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import org.telegram.messenger.OriGramSettingsStrings;

/** Native hit targets stay aligned with the authored object anchors and camera. */
final class FvsWorldPropLayer extends ViewGroup {
    private final FvsWorldProps.Placement[] placements;
    FvsWorldPropLayer(Context c,FvsWorldCamera.Zone zone,CvsAudio audio,FvsHaptics haptics){
        super(c);placements=FvsWorldProps.forZone(zone);
        setClipChildren(false);setClipToPadding(false);
        for(FvsWorldProps.Placement placement:placements)addView(new Prop(c,placement,audio,haptics),new LayoutParams(0,0));
    }
    /** Autonomous interactions use the same visual spring, never player feedback. */
    void touchFromResident(int index){
        if(index>=0&&index<getChildCount()&&isShown()&&hasWindowFocus()){
            ((Prop)getChildAt(index)).kick(false);
        }
    }
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        for(int i=0;i<placements.length;i++){
            FvsWorldProps.Placement p=placements[i];
            int cw=Math.max(1,Math.round(p.width*w/1000f)),ch=Math.max(1,Math.round(p.height*h/500f));
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(ch,MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int w=r-l,h=b-t;
        for(int i=0;i<placements.length;i++){
            FvsWorldProps.Placement p=placements[i];View child=getChildAt(i);
            int cw=child.getMeasuredWidth(),ch=child.getMeasuredHeight();
            int x=Math.round(p.x*w/1000f-cw*.5f),y=Math.round(p.y*h/500f-ch);
            child.layout(x,y,x+cw,y+ch);
        }
    }
    private static final class Prop extends View {
        private final FvsWorldProps.Placement placement;
        private final FvsWorldProps.Spring spring=new FvsWorldProps.Spring();
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        private long previous,lastManual=-10000;
        Prop(Context c,FvsWorldProps.Placement placement,CvsAudio audio,FvsHaptics haptics){
            super(c);this.placement=placement;
            setFocusable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setContentDescription(OriGramSettingsStrings.ogText("fvs_prop_"+placement.kind.name().toLowerCase(java.util.Locale.ROOT)));
            setOnClickListener(v->{
                kick(true);
                if(audio!=null)audio.playWorldObject(placement.kind,placement.x);
                haptics.play(this,FvsHaptics.Kind.SELECT);
                invalidate();
            });
        }
        void kick(boolean manual){
            long now=SystemClock.uptimeMillis();
            // The player's impulse takes precedence over nearby background activity.
            if(!manual&&now-lastManual<900)return;
            if(manual)lastManual=now;
            spring.kick(placement.kind==FvsWorldProps.Kind.DUCK?17:12);
            previous=now;invalidate();
        }
        private void box(Canvas c,float l,float t,float r,float b,float radius,int color){
            p.setColor(color);c.drawRoundRect(l,t,r,b,radius,radius,p);
        }
        private void oval(Canvas c,float l,float t,float r,float b,int color){
            p.setColor(color);c.drawOval(l,t,r,b,p);
        }
        private void line(Canvas c,float x,float y,float x2,float y2,float width,int color){
            p.setColor(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);
        }
        private void polygon(Canvas c,int color,float... xy){
            path.rewind();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
            path.close();p.setColor(color);c.drawPath(path,p);
        }
        private void reset(){spring.reset();previous=0;}
        @Override protected void onDetachedFromWindow(){reset();super.onDetachedFromWindow();}
        @Override protected void onVisibilityChanged(View changed,int visibility){
            super.onVisibilityChanged(changed,visibility);
            if(visibility!=VISIBLE&&spring!=null)reset();
        }
        @Override public void onWindowFocusChanged(boolean focus){
            super.onWindowFocusChanged(focus);if(!focus){reset();invalidate();}
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            if(!isShown()||!hasWindowFocus())reset();
            long now=SystemClock.uptimeMillis();
            boolean active=previous!=0&&spring.step((now-previous)/1000f);
            previous=active?now:0;
            int save=c.save();c.scale(getWidth()/100f,getHeight()/100f);
            int tint=placement.tint,ink=0xff4c5550;
            oval(c,9,83,91,97,0x30717a65);
            float motion=Math.max(-1.6f,Math.min(1.6f,spring.position));
            switch(placement.kind){
                case SIGN:
                    box(c,46,26,54,92,3,ink);
                    c.rotate(motion*15,50,21);
                    box(c,13,9,87,45,5,ink);box(c,17,13,83,41,3,tint);
                    line(c,28,27,69,27,4,0xffeee6d0);
                    polygon(c,0xffeee6d0,65,18,77,27,65,36);
                    break;
                case BENCH:
                    box(c,21,59,28,92,2,ink);box(c,72,59,79,92,2,ink);
                    c.rotate(motion*6,50,68);
                    box(c,12,25,88,45,4,tint);box(c,12,47,88,58,3,tint);
                    box(c,6,60,94,72,4,0xffb49b7d);break;
                case DUCK:
                    c.translate(0,-Math.max(0,motion)*19);c.rotate(motion*12,50,79);
                    oval(c,13,44,79,86,tint);oval(c,55,17,90,57,tint);
                    oval(c,25,55,61,75,0xffd5a657);oval(c,75,28,80,34,ink);
                    polygon(c,0xffc88253,85,38,99,44,85,49);break;
                case BIN:
                    box(c,22,32,78,91,8,tint);
                    for(int i=0;i<3;i++)line(c,35+i*15,49,35+i*15,79,2,0xff4a6964);
                    c.rotate(-Math.max(0,motion)*38,21,31);
                    box(c,15,23,85,34,4,ink);box(c,41,15,59,25,3,ink);break;
                case CRATE:
                    c.rotate(motion*10,50,87);
                    box(c,12,23,88,91,5,ink);box(c,16,27,84,87,2,tint);
                    line(c,23,35,77,79,7,0xff765f50);line(c,77,35,23,79,7,0xff765f50);
                    break;
                case CHIME:
                    line(c,50,9,50,90,5,ink);line(c,50,12,83,12,5,ink);
                    c.rotate(motion*22,80,12);
                    line(c,80,12,80,31,2,ink);box(c,59,30,95,36,3,tint);
                    for(int i=0;i<3;i++){float x=66+i*10;line(c,x,36,x,65+i*5,4,tint);}
                    oval(c,75,74,85,83,0xffd4ba85);break;
                case BOOK:
                    c.rotate(motion*9,50,86);
                    box(c,16,30,87,87,4,ink);box(c,19,32,84,82,3,0xffe4d8b8);
                    polygon(c,tint,16,27,49,34,84,27,84,72,49,80,16,72);
                    line(c,49,34,49,79,2,ink);break;
            }
            c.restoreToCount(save);
            if(active)postInvalidateOnAnimation();
        }
    }
}
