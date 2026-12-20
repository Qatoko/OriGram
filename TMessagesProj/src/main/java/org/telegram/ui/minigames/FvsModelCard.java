package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import org.telegram.messenger.OriGramSettingsStrings;

/** The same model-based card is used in battle, the laboratory and the army browser. */
class FvsModelCard extends View {
    final FvsUnit unit;
    final FvsUnit.Role role;
    private final FvsUnitArt art=new FvsUnitArt();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path border=new Path();
    private final int tint;
    private final String price;
    private final String name;
    private final boolean showName;
    private boolean affordable=true,pressedBefore;
    private float recharge,remaining,clock,readyAt=-10;
    FvsModelCard(Context c,FvsUnit unit,FvsUnit.Role role,int cost,boolean showName){
        super(c);this.unit=unit;this.role=role;this.showName=showName;
        tint=FvsUi.accent(unit.faction);price=cost<0?null:Integer.toString(cost);
        name=OriGramSettingsStrings.ogText(unit.key("name"));
        setClickable(true);setFocusable(true);
        setContentDescription(name+(price==null?"":" · "+price+" "+(role==FvsUnit.Role.DEFENSE?"★":"Wi-Fi")));
        setOnLongClickListener(v->{android.widget.Toast.makeText(c,name,android.widget.Toast.LENGTH_SHORT).show();return true;});
    }
    void availability(boolean canBuy,float fraction,float seconds,float now){
        fraction=Math.max(0,Math.min(1,fraction));
        if(recharge>0&&fraction<=0)readyAt=now;
        boolean flash=clock-readyAt<.5f||now-readyAt<.5f;
        clock=now;
        if(affordable!=canBuy||recharge!=fraction||remaining!=seconds||flash){affordable=canBuy;recharge=fraction;remaining=seconds;invalidate();}
    }
    @Override protected void drawableStateChanged(){
        super.drawableStateChanged();
        boolean pressed=isPressed();
        if(pressed!=pressedBefore){pressedBefore=pressed;if(isAttachedToWindow())animate().scaleX(pressed?.94f:1).scaleY(pressed?.94f:1).setDuration(pressed?75:(unit.faction==FvsUnit.Faction.FREEDOM?155:95)).start();}
        invalidate();
    }
    private void drawLabel(Canvas c,String label,float w,float y,float size){
        p.setTextSize(size);float measured=p.measureText(label);
        if(measured>w-5*getResources().getDisplayMetrics().density)p.setTextSize(size*(w-5*getResources().getDisplayMetrics().density)/Math.max(1,measured));
        c.drawText(label,w*.5f,y-(p.ascent()+p.descent())*.5f,p);
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
        if(w<6*d||h<8*d)return;
        float inset=1.5f*d,cut=Math.min(5*d,Math.min(w,h)*.15f);
        FvsUi.factionOutline(border,inset,inset,w-inset,h-inset,cut,tint);
        p.setStyle(Paint.Style.FILL);p.setColor(FvsUi.mix(FvsUi.PANEL,tint,isSelected()?.26f:isPressed()?.19f:.06f));c.drawPath(border,p);
        int saved=c.save();c.clipPath(border);
        float footer=price!=null&&showName?Math.min(h*.40f,30*d):price!=null||showName?Math.min(h*.29f,17*d):3*d;
        float modelBottom=h-footer-2*d;
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.15f));c.drawOval(w*.12f,h*.17f,w*.88f,modelBottom+2*d,p);
        FvsUi.motif(c,p,0,0,w,modelBottom,tint);
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.31f));p.setStrokeWidth(d);
        c.drawLine(w*.13f,modelBottom,w*.87f,modelBottom,p);
        float scale=Math.min((w-5*d)/146f,(modelBottom-3*d)/142f);
        art.draw(c,unit,role,w*.5f,modelBottom,scale,0,FvsMotion.Clip.IDLE,0);
        if(!affordable){p.setColor(0x63101820);c.drawRect(0,0,w,h,p);}
        if(isSelected()){
            p.setColor(tint);float mark=Math.min(5*d,w*.12f);
            c.drawRoundRect(w*.5f-mark,2*d,w*.5f+mark,4*d,d,d,p);
        }
        if(recharge>0){
            p.setColor(0x88202c38);c.drawRect(0,0,w,modelBottom*recharge,p);
            p.setColor(0xd91c2a32);float radius=Math.min(w,modelBottom)*.22f;
            c.drawCircle(w*.5f,modelBottom*.43f,radius,p);
            p.setColor(FvsUi.TEXT);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);
            drawLabel(c,Integer.toString((int)Math.ceil(remaining)),w,modelBottom*.43f,Math.min(12*d,radius*1.1f));
        }
        if(price!=null||showName){
            p.setColor(0xff17232a);c.drawRect(0,h-footer,w,h,p);
            p.setColor(FvsUi.mix(FvsUi.PANEL,tint,.5f));c.drawRect(0,h-footer,w,h-footer+d,p);
            p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(Math.min(11*d,footer*.68f));p.setColor(affordable?tint:FvsUi.MUTED);
            if(price!=null&&showName){
                drawLabel(c,name,w,h-footer*.73f,Math.min(10*d,footer*.33f));
                p.setColor(tint);drawLabel(c,price,w,h-footer*.27f,Math.min(11*d,footer*.36f));
            }else drawLabel(c,price!=null?price:name,w,h-footer*.5f,Math.min(11*d,footer*.68f));
        }
        if(recharge>0){
            p.setColor(0xff42515a);c.drawRect(0,0,w,3*d,p);
            p.setColor(tint);c.drawRect(0,0,w*(1-recharge),3*d,p);
        }
        float flash=Math.max(0,1-(clock-readyAt)/.5f);
        if(flash>0){p.setColor(((int)(70*flash)<<24)|(tint&0xffffff));c.drawPath(border,p);}
        c.restoreToCount(saved);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth((isSelected()?1.8f:1)*d);
        p.setColor(FvsUi.mix(FvsUi.PANEL,tint,isSelected()||isFocused()?1:.40f));c.drawPath(border,p);p.setStyle(Paint.Style.FILL);
    }
}
