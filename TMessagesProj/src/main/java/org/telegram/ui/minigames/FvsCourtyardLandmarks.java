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
    private static final float[][] ANCHORS={{500,190,250,134},{150,320,220,112},{850,320,220,112},{500,430,430,260},{0,0,80,77},{0,0,80,77},{500,496,270,64}};
    FvsCourtyardLandmarks(Context c,int wins,int losses,int keys,int eyes,
            Runnable freedom,Runnable safety,Runnable almanac,Runnable exit,Runnable settings,Runnable roots){
        super(c);setClipChildren(false);setClipToPadding(false);
        addView(new Sign(c,0,text("fvs_world_almanac"),0xff718b91,almanac),new LayoutParams(0,0));
        addView(new Sign(c,-1,text("fvs_freedom"),0xff497a65,freedom),new LayoutParams(0,0));
        addView(new Sign(c,1,text("fvs_safety"),0xff9a735b,safety),new LayoutParams(0,0));
        addView(new Board(c,wins,losses,keys,eyes),new LayoutParams(0,0));
        addView(new HangingTag(c,false,text("minigames_exit"),exit),new LayoutParams(0,0));
        addView(new HangingTag(c,true,text("fvs_world_settings"),settings),new LayoutParams(0,0));
        addView(new Hatch(c,roots),new LayoutParams(0,0));
    }
    void updateBalances(int keys,int eyes){((Board)getChildAt(3)).updateBalances(keys,eyes);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        for(int i=0;i<ANCHORS.length;i++){
            float[] a=ANCHORS[i];
            int width=Math.max(1,Math.round(a[2]*w/1000f)),height=Math.max(1,Math.round(a[3]*h/500f));
            if(i==4||i==5){
                View board=getChildAt(3);
                float scale=Math.min(board.getMeasuredWidth()/340f,board.getMeasuredHeight()/220f);
                width=Math.max(1,Math.round(68*scale));height=Math.max(1,Math.round(65.45f*scale));
            }
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        for(int i=0;i<ANCHORS.length;i++){
            float[] a=ANCHORS[i];View child=getChildAt(i);
            int w=child.getMeasuredWidth(),h=child.getMeasuredHeight();
            int x=Math.round(a[0]*(r-l)/1000f-w*.5f),y=Math.round(a[1]*(b-t)/500f-h);
            if(i==4||i==5){
                View board=getChildAt(3);
                float scale=Math.min(board.getWidth()/340f,board.getHeight()/220f);
                float middle=board.getLeft()+board.getWidth()*.5f;
                float top=board.getBottom()-220*scale;
                x=Math.round(middle+(i==4?-173:173)*scale-w*.5f);
                y=Math.round(top+12*scale);
            }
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
                oval(c,12,124,208,139,0x35646a5a);
                rect(c,14,52,36,132,3,0xffa4967e);rect(c,184,52,206,132,3,0xffa4967e);
                rect(c,11,45,39,58,3,0xffded0b2);rect(c,181,45,209,58,3,0xffded0b2);
                path.rewind();path.moveTo(12,65);path.quadTo(110,-12,208,65);
                path.lineTo(208,79);path.quadTo(110,13,12,79);path.close();p.setColor(0xffb3a082);c.drawPath(path,p);
                rect(c,46,25,174,55,6,0xffe6d6b7);
                label(c,name,110,45,17,118,0xff4c4a3e,Paint.Align.CENTER,true);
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
    private static final class HangingTag extends ArtView {
        final boolean gear;
        HangingTag(Context c,boolean gear,String name,Runnable action){
            super(c);this.gear=gear;setFocusable(true);setContentDescription(name);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setOnClickListener(v->action.run());
        }
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(Canvas c){
            int s=begin(c,80,77);
            int ink=0xfff0dfb8;
            p.setColor(0xff67503d);p.setStrokeWidth(3);
            c.drawLine(18,3,18,22,p);c.drawLine(62,3,62,22,p);
            rect(c,7,18,73,71,8,0xff72533e);
            rect(c,11,22,69,67,6,isPressed()?0xff947653:0xff816348);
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
            super.onDraw(c);int s=begin(c,340,220);
            oval(c,8,194,332,219,0x45616958);oval(c,18,191,322,211,0xff8b9874);
            rect(c,21,30,39,209,4,0xff73523d);rect(c,301,30,319,209,4,0xff73523d);
            rect(c,25,34,32,201,2,0xffa47c57);rect(c,305,34,312,201,2,0xffa47c57);
            oval(c,18,17,42,41,0xffa88155);oval(c,298,17,322,41,0xffa88155);
            rect(c,33,22,307,196,14,0xff75553e);rect(c,40,28,300,189,10,0xffa88059);
            rect(c,46,34,294,183,8,0xffe8d5af);
            rect(c,42,8,298,35,8,0xff75553e);
            label(c,text("fvs_title"),170,25,13,242,0xfff0dfb8,Paint.Align.CENTER,true);
            label(c,text("fvs_world_stats"),170,62,20,225,0xff514031,Paint.Align.CENTER,true);
            int[] colors={0xffad9257,0xffa76d66,0xff8c815a,0xff64868b};
            for(int i=0;i<4;i++){
                float y=83+i*25;
                oval(c,58,y-11,70,y+1,colors[i]);
                label(c,names[i],81,y,16,136,0xff5d4b37,Paint.Align.LEFT,false);
                label(c,values[i],279,y,17,56,0xff514031,Paint.Align.RIGHT,true);
                if(i!=3)rect(c,58,y+7,280,y+8,0,0xffc7ad86);
            }
            for(int i=0;i<3;i++){
                oval(c,13+i*11,181-i*4,33+i*11,199-i*4,0xff738b68);
                oval(c,297-i*11,181-i*4,317-i*11,199-i*4,0xff738b68);
            }
            c.restoreToCount(s);
        }
    }
}
