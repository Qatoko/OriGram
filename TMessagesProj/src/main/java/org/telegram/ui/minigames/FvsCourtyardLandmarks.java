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
        addView(new Sign(c,0,text("fvs_world_almanac"),0xff718b91,almanac),new LayoutParams(0,0));
        addView(new Sign(c,-1,text("fvs_freedom"),0xff497a65,freedom),new LayoutParams(0,0));
        addView(new Sign(c,1,text("fvs_safety"),0xff9a735b,safety),new LayoutParams(0,0));
        addView(new Board(c,wins,losses,keys,eyes),new LayoutParams(0,0));
        addView(new WallTag(c,false,text("minigames_exit"),exit),new LayoutParams(0,0));
        addView(new WallTag(c,true,text("fvs_world_settings"),settings),new LayoutParams(0,0));
        addView(new Hatch(c,roots),new LayoutParams(0,0));
        addView(new HouseName(c),new LayoutParams(0,0));
    }
    void updateBalances(int keys,int eyes){((Board)getChildAt(3)).updateBalances(keys,eyes);}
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
    private static final class Sign extends ArtView {
        final int direction,tint;final String name;
        Sign(Context c,int direction,String name,int tint,Runnable action){
            super(c);this.direction=direction;this.tint=tint;this.name=name;
            setContentDescription(name);setFocusable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setOnClickListener(v->action.run());
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);int s=begin(c,220,140);
            if(direction==0){
                c.restoreToCount(s);
                // The hit target includes the actual doorway, not just its sign.
                s=c.save();c.scale(getWidth()/146f,getHeight()/165f);
                rect(c,2,4,144,39,5,0xffa99a7c);
                rect(c,2,1,144,36,5,0xff715d49);
                rect(c,6,5,140,32,3,isPressed()?0xffd4bd94:0xffe6d6b7);
                oval(c,9,16,13,20,0xff967f60);oval(c,133,16,137,20,0xff967f60);
                label(c,name,73,23,14,114,0xff4c4a3e,Paint.Align.CENTER,true);
                if(isPressed())rect(c,17,50,129,160,8,0x22ffffff);
            }else{
                oval(c,82,126,139,139,0x37616c59);
                rect(c,103,54,117,131,3,0xff78654c);rect(c,100,59,107,128,2,0xffa78c67);
                int save=c.save();if(direction<0){c.translate(220,0);c.scale(-1,1);}
                poly(c,0xff66523e,18,18,174,18,210,47,174,77,18,77);
                poly(c,tint,23,23,172,23,201,47,172,72,23,72);
                c.restoreToCount(save);
                label(c,name,110,54,18,146,0xfff4e9d1,Paint.Align.CENTER,true);
            }
            c.restoreToCount(s);
        }
    }
    private static final class HouseName extends ArtView {
        HouseName(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){
            int s=begin(c,232,19);
            label(c,text("fvs_world_account_home"),116,14,13,220,0xff4c594f,Paint.Align.CENTER,true);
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
            int s=begin(c,260,64);
            oval(c,4,36,256,63,0x44634c39);
            rect(c,12,4,248,53,8,0xff69503c);
            rect(c,18,8,242,46,5,isPressed()?0xff987a55:0xffb39265);
            for(int i=1;i<6;i++)rect(c,18+i*37,9,20+i*37,45,0,0xff8a694a);
            rect(c,38,12,222,39,4,0xff5d4939);
            label(c,name,130,30,15,168,0xffeddbad,Paint.Align.CENTER,true);
            poly(c,0xffeddbad,121,44,139,44,130,52);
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
        final String[] names={text("fvs_world_wins"),text("fvs_world_losses"),text("pvs_keys"),text("pvs_eyes")};
        final String[] values;
        Board(Context c,int wins,int losses,int keys,int eyes){
            super(c);values=new String[]{Integer.toString(wins),Integer.toString(losses),Integer.toString(keys),Integer.toString(eyes)};
            updateDescription();setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);setFocusable(true);
        }
        void updateBalances(int keys,int eyes){values[2]=Integer.toString(keys);values[3]=Integer.toString(eyes);updateDescription();invalidate();}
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
            int[] colors={0xffad9257,0xffa76d66,0xff8c815a,0xff64868b};
            for(int i=0;i<4;i++){
                float y=48+i*23;
                oval(c,14,y-8,23,y+1,colors[i]);
                label(c,names[i],30,y,13,114,0xff5d4b37,Paint.Align.LEFT,false);
                label(c,values[i],187,y,14,41,0xff514031,Paint.Align.RIGHT,true);
                if(i!=3)rect(c,13,y+6,188,y+7,0,0xffc7ad86);
            }
            c.restoreToCount(s);
        }
    }
}
