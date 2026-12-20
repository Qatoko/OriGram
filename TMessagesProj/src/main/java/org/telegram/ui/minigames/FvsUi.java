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

/** Flat, chamfered network-console surfaces shared by the new army screens.
 * All dimensions are local to the view; no bitmaps or system widget backgrounds. */
final class FvsUi {
    static final int BG=0xff121a20,PANEL=0xff202d35,TEXT=0xffe6eeed,MUTED=0xffa6b9bf;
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
    static void action(TextView v,int tint){
        v.setBackground(new Surface(v.getContext(),tint,true));v.setTextColor(TEXT);
        v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setAllCaps(false);
        v.setStateListAnimator(null);v.setGravity(android.view.Gravity.CENTER);
        v.setMinHeight(0);v.setMinWidth(0);v.setMinimumHeight(0);v.setMinimumWidth(0);
    }
    static void heading(TextView v){v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setTextColor(TEXT);}
    static void outline(Path q,float l,float t,float r,float b,float cut){
        q.rewind();q.moveTo(l+cut,t);q.lineTo(r-cut,t);q.lineTo(r,t+cut);q.lineTo(r,b-cut);
        q.lineTo(r-cut,b);q.lineTo(l+cut,b);q.lineTo(l,b-cut);q.lineTo(l,t+cut);q.close();
    }
    static final class Surface extends Drawable {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path q=new Path();
        private final float d;
        private final int tint;
        private final boolean action;
        private boolean pressed,selected,enabled=true,focused;
        Surface(Context c,int tint,boolean action){d=c.getResources().getDisplayMetrics().density;this.tint=tint;this.action=action;}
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
            float cut=Math.min(8*d,Math.min(r-l,bot-t)*.18f);
            outline(q,l,t+(pressed?2*d:0),r,bot,cut);
            p.setStyle(Paint.Style.FILL);p.setColor(0xff0e171c);c.drawPath(q,p);
            if(!pressed)outline(q,l,t,r,bot-2*d,cut);
            p.setColor(mix(PANEL,tint,selected?.24f:pressed?.17f:action?.09f:.035f));c.drawPath(q,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d);p.setColor(mix(PANEL,tint,selected||focused?.86f:action?.42f:.24f));c.drawPath(q,p);
            p.setStyle(Paint.Style.FILL);p.setColor(mix(PANEL,tint,enabled?.85f:.26f));
            float length=Math.min((r-l)*.28f,28*d);c.drawRect(l+cut,t+d,l+cut+length,t+2.6f*d,p);
            if(action){p.setColor(mix(PANEL,tint,.38f));c.drawRect(r-cut-length,bot-4*d,r-cut,bot-2.7f*d,p);}
        }
        @Override public void setAlpha(int a){p.setAlpha(a);}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    /** Full-figure illustration for campaign tiles, no duplicate image assets. */
    static final class Formation extends View {
        private final FvsUnit.Faction faction;
        private final FvsUnit.Role role;
        private final FvsUnitArt art=new FvsUnitArt();
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Formation(Context c,FvsUnit.Faction faction,FvsUnit.Role role){
            super(c);this.faction=faction;this.role=role;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            int tint=accent(faction);p.setColor(mix(BG,tint,.17f));
            c.drawOval(w*.12f,h*.12f,w*.88f,h*.94f,p);
            p.setColor(mix(BG,tint,.32f));p.setStrokeWidth(Math.max(1,w*.008f));
            for(int i=1;i<=3;i++)c.drawLine(w*.08f,h*i*.23f,w*.92f,h*i*.23f,p);
            FvsUnit[] u=FvsTrial.roster(faction);
            float scale=Math.min(w/200f,h/138f);
            art.draw(c,u[role==FvsUnit.Role.DEFENSE?2:4],role,w*.27f,h*.86f,scale*.79f,0,FvsMotion.Clip.IDLE,0);
            art.draw(c,u[role==FvsUnit.Role.DEFENSE?0:3],role,w*.72f,h*.94f,scale,0,FvsMotion.Clip.IDLE,0);
        }
    }
}
