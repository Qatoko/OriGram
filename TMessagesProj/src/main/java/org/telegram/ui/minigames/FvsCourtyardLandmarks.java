package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import org.telegram.messenger.OriGramSettingsStrings;

/** The central hub's signs and statistics are world-anchored, not floating menu panels. */
final class FvsCourtyardLandmarks extends ViewGroup {
    // x, ground y, width, height in scene coordinates, back to front.
    private static final float[][] ANCHORS=FvsAccountHomeLayout.ANCHORS;
    FvsCourtyardLandmarks(Context c,int wins,int losses,int keys,int eyes,
            Runnable freedom,Runnable safety,Runnable almanac,Runnable exit,Runnable settings,Runnable roots){
        super(c);setClipChildren(false);setClipToPadding(false);
        addView(new LibraryEntrance(c,almanac),new LayoutParams(0,0));
        addView(new SideDoor(c,false,freedom),new LayoutParams(0,0));
        addView(new SideDoor(c,true,safety),new LayoutParams(0,0));
        addView(new Board(c,wins,losses),new LayoutParams(0,0));
        addView(new WallTag(c,false,text("minigames_exit"),exit),new LayoutParams(0,0));
        addView(new Hatch(c,roots),new LayoutParams(0,0));
    }
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        for(int i=0;i<ANCHORS.length;i++){
            float[] a=ANCHORS[i];
            int width=Math.max(1,Math.round(a[2]*w/1000f)),height=Math.max(1,Math.round(a[3]*h/500f));
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        for(int i=0;i<ANCHORS.length;i++){
            float[] a=ANCHORS[i];View child=getChildAt(i);
            int w=child.getMeasuredWidth(),h=child.getMeasuredHeight();
            int x=Math.round(a[0]*(r-l)/1000f-w*.5f),y=Math.round(a[1]*(b-t)/500f-h);
            child.layout(x,y,x+w,y+h);
        }
    }
    private abstract static class ArtView extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path=new Path();
        ArtView(Context c){super(c);}
        void rect(Canvas c,float l,float t,float r,float b,float rad,int color){
            p.setColor(color);c.drawRoundRect(l,t,r,b,rad,rad,p);
        }
        void oval(Canvas c,float l,float t,float r,float b,int color){p.setColor(color);c.drawOval(l,t,r,b,p);}
        void poly(Canvas c,int color,float... xy){
            path.rewind();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
            path.close();p.setColor(color);c.drawPath(path,p);
        }
        void label(Canvas c,String text,float x,float y,float size,float maxWidth,int color,Paint.Align align,boolean bold){
            p.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);p.setTextAlign(align);p.setTextSize(size);p.setColor(color);
            float width=p.measureText(text);if(width>maxWidth)p.setTextSize(size*maxWidth/width);
            c.drawText(text,x,y,p);
        }
        int begin(Canvas c,float w,float h){
            int save=c.save();float scale=Math.min(getWidth()/w,getHeight()/h);
            c.translate((getWidth()-w*scale)*.5f,getHeight()-h*scale);c.scale(scale,scale);return save;
        }
    }
    private static final class SideDoor extends View {
        SideDoor(Context c,boolean right,Runnable action){
            super(c);setFocusable(true);
            setContentDescription(text(right?"fvs_world_right_door":"fvs_world_left_door"));
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setOnClickListener(v->action.run());
        }
    }
    private static final class LibraryEntrance extends ArtView {
        LibraryEntrance(Context c,Runnable action){
            super(c);setFocusable(true);setContentDescription(text("fvs_world_almanac"));
            setOnClickListener(v->action.run());
        }
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(Canvas c){
            int s=c.save();c.scale(getWidth()/134f,getHeight()/204f);
            // The arch is already visible in the wall; the upper tab names it.
            if(isPressed())rect(c,7,9,127,200,8,0x22ffffff);
            c.restoreToCount(s);
        }
    }
    private static final class Hatch extends ArtView {
        final String name=text("fvs_growth_title");
        Hatch(Context c,Runnable action){
            super(c);setFocusable(true);setContentDescription(name);setOnClickListener(v->action.run());
        }
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(Canvas c){
            // A recessed opening in the floor, with stairs descending away
            // from the viewer. No upright plaque casting a fake ground shadow.
            int s=c.save();c.scale(getWidth()/180f,getHeight()/68f);
            poly(c,0xff8d7b60,23,3,157,3,179,65,1,65);
            poly(c,0xff4b4235,29,8,151,8,168,60,12,60);
            for(int i=0;i<4;i++){
                float y=12+i*9.5f,inset=27-i*3;
                poly(c,0xff9b8867,inset,y,180-inset,y,180-inset+3,y+6,inset-3,y+6);
                poly(c,0xff625540,inset-3,y+6,180-inset+3,y+6,180-inset+4,y+9,inset-4,y+9);
            }
            poly(c,isPressed()?0xffd6c39b:0xffb49b77,1,65,179,65,179,68,1,68);
            poly(c,0xff917c5d,13,51,167,51,179,65,1,65);
            label(c,name,90,61,10,150,0xfff0dfb8,Paint.Align.CENTER,true);
            c.restoreToCount(s);
        }
    }
    private static final class WallTag extends ArtView {
        final boolean gear;
        WallTag(Context c,boolean gear,String name,Runnable action){
            super(c);this.gear=gear;setFocusable(true);setContentDescription(name);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setOnClickListener(v->action.run());
        }
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(Canvas c){
            int s=begin(c,80,77);
            int ink=0xfff0dfb8;
            p.setColor(0xff67503d);p.setStrokeWidth(3);
            rect(c,7,13,73,76,8,0xffad9878);
            rect(c,7,8,73,71,8,0xff72533e);
            rect(c,11,12,69,67,6,isPressed()?0xff947653:0xff816348);
            oval(c,14,15,19,20,0xffd1b68c);oval(c,61,15,66,20,0xffd1b68c);
            if(gear){
                for(int i=0;i<8;i++){
                    float a=(float)(i*Math.PI/4);
                    p.setColor(ink);p.setStrokeWidth(3.2f);p.setStrokeCap(Paint.Cap.ROUND);
                    c.drawLine(40+12*(float)Math.cos(a),44+12*(float)Math.sin(a),
                            40+16*(float)Math.cos(a),44+16*(float)Math.sin(a),p);
                }
                oval(c,27,31,53,57,ink);oval(c,34,38,46,50,0xff816348);
            }else{
                p.setColor(ink);p.setStrokeWidth(4);p.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(25,44,55,44,p);c.drawLine(25,44,36,33,p);c.drawLine(25,44,36,55,p);
            }
            c.restoreToCount(s);
        }
    }
    private static final class Board extends ArtView {
        final String[] names={text("fvs_world_wins"),text("fvs_world_losses")};
        final String[] values;
        Board(Context c,int wins,int losses){
            super(c);values=new String[]{Integer.toString(wins),Integer.toString(losses)};
            updateDescription();setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);setFocusable(true);
        }
        private void updateDescription(){
            StringBuilder description=new StringBuilder(text("fvs_world_stats"));
            for(int i=0;i<names.length;i++)description.append(", ").append(names[i]).append(": ").append(values[i]);
            setContentDescription(description.toString());
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);int s=begin(c,202,140);
            // Flat information panel fastened to the facade, not a second
            // free-standing obstacle in front of the account entrance.
            rect(c,1,4,201,140,7,0xffad9b7d);
            rect(c,1,1,201,136,7,0xff73563e);
            rect(c,6,6,196,131,5,0xffe8d5af);
            rect(c,6,6,196,31,5,0xff75553e);
            label(c,text("fvs_world_stats"),101,23,15,166,0xfff0dfb8,Paint.Align.CENTER,true);
            oval(c,10,14,14,18,0xffc7ad86);oval(c,188,14,192,18,0xffc7ad86);
            int[] colors={0xffad9257,0xffa76d66};
            for(int i=0;i<names.length;i++){
                float y=61+i*45;
                oval(c,14,y-8,23,y+1,colors[i]);
                label(c,names[i],30,y,13,114,0xff5d4b37,Paint.Align.LEFT,false);
                label(c,values[i],187,y,14,41,0xff514031,Paint.Align.RIGHT,true);
                if(i+1<names.length)rect(c,13,y+14,188,y+15,0,0xffc7ad86);
            }
            c.restoreToCount(s);
        }
    }
}
