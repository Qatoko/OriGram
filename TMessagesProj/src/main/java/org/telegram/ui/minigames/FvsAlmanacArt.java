package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Small material surfaces used only by the library, not the battle HUD. */
final class FvsAlmanacArt {
    static final int PAPER=0xffead9b5,INK=0xff45392f,MUTED_INK=0xff75604b;
    static final int WOOD=0xff79583e;
    private FvsAlmanacArt(){}
    static void shelf(View v){v.setBackground(new Surface(0,0));}
    static void book(View v){v.setBackground(new Surface(1,0));}
    static void exhibit(View v){v.setBackground(new Surface(2,0));}
    static void plaque(TextView v,int tint){
        v.setBackground(new Surface(3,tint));
        v.setTextColor(PAPER);v.setAllCaps(false);v.setGravity(android.view.Gravity.CENTER);
        v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setIncludeFontPadding(false);
        v.setStateListAnimator(null);v.setMinHeight(0);v.setMinimumHeight(0);
        v.setMinWidth(0);v.setMinimumWidth(0);v.setPadding(2,0,2,0);
        FvsUi.fit(v,8,12,2);
    }
    private static final class Surface extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int kind,tint;boolean selected,pressed;
        Surface(int kind,int tint){this.kind=kind;this.tint=tint;}
        private void box(Canvas c,float l,float t,float r,float b,float radius,int color){
            p.setColor(color);c.drawRoundRect(l,t,r,b,radius,radius,p);
        }
        @Override public boolean isStateful(){return kind==3;}
        @Override protected boolean onStateChange(int[] states){
            boolean s=false,a=false;
            for(int state:states){if(state==android.R.attr.state_selected)s=true;if(state==android.R.attr.state_pressed)a=true;}
            boolean changed=selected!=s||pressed!=a;selected=s;pressed=a;
            if(changed)invalidateSelf();return changed;
        }
        @Override public void draw(Canvas c){
            Rect b=getBounds();float w=b.width(),h=b.height();if(w<=0||h<=0)return;
            int n=c.save();c.translate(b.left,b.top);
            float u=Math.max(1,Math.min(w,h)*.07f);
            if(kind==0){
                box(c,0,0,w,h,u,0xff463a30);
                box(c,0,0,w,2*u,u,0xff94714e);
                box(c,0,h-u*1.35f,w,h,u*.3f,WOOD);
                box(c,0,h-u*1.35f,w,h-u*.9f,0,0xffb18a5d);
            }else if(kind==1){
                box(c,0,0,w,h,u*.45f,0xff71543f);
                box(c,u*.5f,u*.45f,w-u*.5f,h-u*.65f,u*.35f,0xffc7ac82);
                box(c,u*.55f,u*.32f,w-u*.55f,h-u*.85f,u*.35f,PAPER);
                box(c,w*.5f-u*.35f,u*.35f,w*.5f+u*.35f,h-u*.9f,0,0xffddc9a2);
                box(c,w*.5f-u*.065f,u*.35f,w*.5f+u*.065f,h-u*.9f,0,0xffbca681);
            }else if(kind==2){
                // Transparent wall, small wood plinth at the bottom, not a dark card.
                box(c,w*.12f,h-u*1.4f,w*.88f,h-u*.45f,u*.28f,0xff654b39);
                box(c,w*.09f,h-u*1.7f,w*.91f,h-u*1.25f,u*.28f,0xffb28a5e);
                box(c,w*.18f,h-u*.75f,w*.82f,h-u*.45f,u*.1f,0xff8c694d);
            }else{
                int color=FvsUi.mix(WOOD,tint,pressed?.56f:selected?.42f:.12f);
                box(c,u*.25f,u*.25f,w-u*.25f,h-u*.25f,u*.8f,0xff4e3b2e);
                box(c,u*.55f,u*.55f,w-u*.55f,h-u*.55f,u*.55f,color);
                box(c,u*.8f,u*.8f,w-u*.8f,u*1.25f,u*.1f,0xffb29469);
            }
            c.restoreToCount(n);
        }
        @Override public void setAlpha(int a){p.setAlpha(a);}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    static final class Volume extends View {
        final FvsUnit unit;
        private final String name;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        private final int tint,cover;
        Volume(Context c,FvsUnit unit){
            super(c);this.unit=unit;name=OriGramSettingsStrings.ogText(unit.key("name"));
            tint=FvsUi.accent(unit.faction);cover=FvsUi.mix(0xff4d4136,tint,.33f+(unit.ordinal()%3)*.06f);
            setContentDescription(name);setFocusable(true);setClickable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();if(w<1||h<1)return;
            float s=Math.min(w/80f,h/88f);int save=c.save();
            c.translate((w-80*s)*.5f,h-88*s);c.scale(s,s);
            float y=isSelected()?1:isPressed()?7:9;
            p.setColor(0x44332b25);c.drawRoundRect(7,y+6,76,85,4,4,p);
            p.setColor(0xffd5c19d);c.drawRoundRect(8,y+3,73,80,3,3,p);
            p.setColor(cover);c.drawRoundRect(5,y,70,78,4,4,p);
            p.setColor(FvsUi.mix(cover,0xff30291f,.38f));c.drawRoundRect(5,y,13,78,3,3,p);
            p.setColor(0xffcbb17c);c.drawRect(15,y+4,67,y+5,p);c.drawRect(15,73,67,74,p);
            FvsUi.insignia(c,p,path,42,y+19,10,tint);
            p.setColor(PAPER);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(10);
            // Wrap on spaces when possible, and shrink the remaining long word.
            int split=name.lastIndexOf(' ',Math.max(1,name.length()/2+3));
            if(split>0&&name.length()>9){
                drawLine(c,name.substring(0,split),42,y+38,52,10);
                drawLine(c,name.substring(split+1),42,y+50,52,10);
            }else drawLine(c,name,42,y+44,52,10);
            p.setColor(0xffd6bd88);p.setStrokeWidth(1);c.drawLine(23,61,61,61,p);
            if(isSelected()||isFocused()){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(tint);c.drawRoundRect(5,y,70,78,4,4,p);p.setStyle(Paint.Style.FILL);
                p.setColor(tint);c.drawRect(56,y,63,y+12,p);
            }
            c.restoreToCount(save);
        }
        private void drawLine(Canvas c,String value,float x,float y,float max,float size){
            p.setTextSize(size);float width=p.measureText(value);
            if(width>max)p.setTextSize(size*max/width);
            c.drawText(value,x,y,p);
        }
    }
}
