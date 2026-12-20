package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;

/** Shared, quiet network-console surfaces for the rebuilt game.
 * All dimensions are local to the view; no bitmaps or system widget backgrounds. */
final class FvsUi {
    static final int BG=0xff13191e,PANEL=0xff202a30,TEXT=0xffe8eeed,MUTED=0xffa9b5b9;
    static final int FREEDOM=0xff86d0b1,SAFETY=0xffddbc8b;
    private FvsUi(){}
    static int accent(FvsUnit.Faction faction){return faction==FvsUnit.Faction.FREEDOM?FREEDOM:SAFETY;}
    static int accent(CvsCampaign mentor){return mentor==CvsCampaign.CHATS?FREEDOM:SAFETY;}
    static int mix(int a,int b,float f){
        int r=(int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f);
        int g=(int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f);
        int bl=(int)((a&255)*(1-f)+(b&255)*f);return 0xff000000|(r<<16)|(g<<8)|bl;
    }
    static void panel(View v,int tint){v.setBackground(new Surface(v.getContext(),tint,false));}
    static void action(TextView v,int tint){styleAction(v,tint,false);}
    static void primary(TextView v,int tint){styleAction(v,tint,true);}
    private static void styleAction(TextView v,int tint,boolean primary){
        v.setBackground(new Surface(v.getContext(),tint,true,primary));v.setTextColor(TEXT);
        v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setAllCaps(false);
        v.setStateListAnimator(null);v.setGravity(android.view.Gravity.CENTER);
        v.setMinHeight(0);v.setMinWidth(0);v.setMinimumHeight(0);v.setMinimumWidth(0);
        v.setIncludeFontPadding(false);v.setMaxLines(2);
        int inset=CvsGameUi.dp(v.getContext(),6);v.setPadding(inset,0,inset,0);
        if(android.os.Build.VERSION.SDK_INT>=26)v.post(()->{
            int max=Math.max(8,Math.round(v.getTextSize()/v.getResources().getDisplayMetrics().scaledDensity));
            v.setAutoSizeTextTypeUniformWithConfiguration(8,max,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        });
    }
    static void fit(TextView v,int min,int max,int lines){
        v.setMaxLines(lines);
        if(android.os.Build.VERSION.SDK_INT>=26)v.setAutoSizeTextTypeUniformWithConfiguration(min,max,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    }
    static void heading(TextView v){v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setTextColor(TEXT);}
    static void outline(Path q,float l,float t,float r,float b,float cut){
        q.rewind();q.moveTo(l+cut,t);q.lineTo(r-cut,t);q.lineTo(r,t+cut);q.lineTo(r,b-cut);
        q.lineTo(r-cut,b);q.lineTo(l+cut,b);q.lineTo(l,b-cut);q.lineTo(l,t+cut);q.close();
    }
    /** Freedom uses open arcs and rounded silhouettes; Safety uses rigid brackets and modules. */
    static void factionOutline(Path q,float l,float t,float r,float b,float cut,int tint){
        if(tint!=FREEDOM){outline(q,l,t,r,b,cut);return;}
        q.rewind();q.moveTo(l+cut,t);q.lineTo(r-cut,t);q.quadTo(r,t,r,t+cut);q.lineTo(r,b-cut);
        q.quadTo(r,b,r-cut,b);q.lineTo(l+cut,b);q.quadTo(l,b,l,b-cut);q.lineTo(l,t+cut);q.quadTo(l,t,l+cut,t);q.close();
    }
    static void motif(Canvas c,Paint p,float l,float t,float r,float b,int tint){
        float w=r-l,h=b-t;if(w<=0||h<=0)return;
        p.setColor(mix(BG,tint,.19f));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(.7f,Math.min(w,h)*.014f));
        if(tint==FREEDOM){
            float cx=(l+r)*.5f,cy=(t+b)*.56f;
            for(int i=1;i<=3;i++){
                float rx=w*(.16f+.095f*i),ry=h*(.12f+.09f*i);
                c.drawArc(cx-rx,cy-ry,cx+rx,cy+ry,196,145,false,p);
                c.drawArc(cx-rx,cy-ry,cx+rx,cy+ry,16,145,false,p);
            }
        }else{
            for(int i=1;i<5;i++){
                float x=l+w*i/5f;c.drawLine(x,t+h*.12f,x,b-h*.12f,p);
            }
            for(int i=1;i<4;i++){float y=t+h*i/4f;c.drawLine(l+w*.12f,y,r-w*.12f,y,p);}
        }
        p.setStyle(Paint.Style.FILL);
    }
    /** Small insignia, distinct from role-based resource icons. */
    static void insignia(Canvas c,Paint p,Path q,float x,float y,float radius,int tint){
        if(radius<=0)return;
        int n=c.save();c.translate(x,y);c.scale(radius/12,radius/12);
        p.setColor(tint);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
        q.rewind();
        if(tint==FREEDOM){
            c.drawArc(-10,-10,10,10,35,135,false,p);c.drawArc(-10,-10,10,10,215,135,false,p);
            q.moveTo(-5,0);q.lineTo(0,-5);q.lineTo(5,0);q.lineTo(0,5);q.close();c.drawPath(q,p);
        }else{
            q.moveTo(-8,-9);q.lineTo(8,-9);q.lineTo(10,2);q.lineTo(0,11);q.lineTo(-10,2);q.close();c.drawPath(q,p);
            c.drawLine(-4,0,4,0,p);c.drawLine(0,-4,0,4,p);
        }
        p.setStyle(Paint.Style.FILL);c.restoreToCount(n);
    }
    static final class Mark extends View {
        private final int tint;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path q=new Path();
        Mark(Context c,int tint){super(c);this.tint=tint;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){insignia(c,p,q,getWidth()*.5f,getHeight()*.5f,Math.min(getWidth(),getHeight())*.40f,tint);}
    }
    static final class Surface extends Drawable {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path q=new Path();
        private final float d;
        private final int tint;
        private final boolean action,primary;
        private boolean pressed,selected,enabled=true,focused;
        Surface(Context c,int tint,boolean action){this(c,tint,action,false);}
        Surface(Context c,int tint,boolean action,boolean primary){d=c.getResources().getDisplayMetrics().density;this.tint=tint;this.action=action;this.primary=primary;}
        @Override public boolean isStateful(){return action;}
        @Override protected boolean onStateChange(int[] states){
            boolean p=false,s=false,e=false,f=false;
            for(int state:states){if(state==android.R.attr.state_pressed)p=true;if(state==android.R.attr.state_selected)s=true;if(state==android.R.attr.state_enabled)e=true;if(state==android.R.attr.state_focused)f=true;}
            boolean change=p!=pressed||s!=selected||e!=enabled||f!=focused;
            pressed=p;selected=s;enabled=e;focused=f;if(change)invalidateSelf();return change;
        }
        @Override public void draw(Canvas c){
            Rect b=getBounds();float l=b.left+d,t=b.top+d,r=b.right-d,bot=b.bottom-d;
            if(r<=l||bot<=t)return;
            float cut=Math.min(9*d,Math.min(r-l,bot-t)*.20f);
            float fill=!action?.025f:!enabled?.035f:pressed?.38f:selected?.27f:primary?.22f:.075f;
            p.setStyle(Paint.Style.FILL);p.setColor(mix(PANEL,tint,fill));c.drawRoundRect(l,t,r,bot,cut,cut,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d);
            p.setColor(mix(PANEL,tint,selected||focused?.82f:!action?.12f:!enabled?.13f:pressed?.70f:primary?.45f:.24f));
            c.drawRoundRect(l,t,r,bot,cut,cut,p);p.setStyle(Paint.Style.FILL);
        }
        @Override public void setAlpha(int a){p.setAlpha(a);}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    /** Full-figure illustration for campaign tiles, no duplicate image assets. */
    static final class Formation extends View {
        private final FvsUnit.Faction faction;
        private final FvsUnit.Role role;
        private final FvsUnit[] roster;
        private long previous;
        private float time;
        private final FvsUnitArt art=new FvsUnitArt();
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Formation(Context c,FvsUnit.Faction faction,FvsUnit.Role role){
            super(c);this.faction=faction;this.role=role;roster=FvsTrial.roster(faction);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);setDuplicateParentStateEnabled(true);
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            int tint=accent(faction);p.setColor(mix(BG,tint,.17f));
            c.drawOval(w*.12f,h*.12f,w*.88f,h*.94f,p);
            motif(c,p,0,0,w,h,tint);
            long now=android.os.SystemClock.uptimeMillis();boolean running=isAttachedToWindow()&&isShown()&&hasWindowFocus();
            if(running){if(previous!=0)time=(time+Math.min(.1f,(now-previous)/1000f))%120;previous=now;}else previous=0;
            FvsMotion.Clip clip=isPressed()&&role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE;
            float scale=Math.min(w/200f,h/138f);
            art.draw(c,roster[role==FvsUnit.Role.DEFENSE?2:4],role,w*.27f,h*.86f,scale*.79f,time+.4f,clip,((time+.4f)%clip.duration)/clip.duration);
            art.draw(c,roster[role==FvsUnit.Role.DEFENSE?0:3],role,w*.72f,h*.94f,scale,time,clip,(time%clip.duration)/clip.duration);
            if(running)postInvalidateDelayed(isPressed()?33:66);
        }
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);previous=0;if(focused)invalidate();}
    }
}
