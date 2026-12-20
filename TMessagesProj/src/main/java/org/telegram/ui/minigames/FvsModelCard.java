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
    private final FvsVectorCache modelCache=new FvsVectorCache();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path border=new Path();
    private final int tint;
    private final String price;
    private final String name;
    private final boolean showName;
    private boolean affordable=true,pressedBefore,showMembership,inSquad;
    private float recharge,remaining,clock,readyAt=-10;
    FvsModelCard(Context c,FvsUnit unit,FvsUnit.Role role,int cost,boolean showName){
        super(c);this.unit=unit;this.role=role;this.showName=showName;
        tint=FvsUi.accent(unit.faction);price=cost<0?null:Integer.toString(cost);
        name=OriGramSettingsStrings.ogText(unit.key("name"));
        setClickable(true);setFocusable(true);
        setContentDescription(name+(price==null?"":" · "+price+" "+(role==FvsUnit.Role.DEFENSE?"★":"Wi-Fi")));
        setOnLongClickListener(v->{android.widget.Toast.makeText(c,name,android.widget.Toast.LENGTH_SHORT).show();return true;});
    }
    void membership(boolean included){
        if(showMembership&&inSquad==included)return;
        showMembership=true;inSquad=included;invalidate();
        setContentDescription(name+" · "+(price==null?"":price+" "+(role==FvsUnit.Role.DEFENSE?"★":"Wi-Fi")+" · ")+OriGramSettingsStrings.ogText(included?"fvs_loadout_included":"fvs_loadout_excluded"));
    }
    void availability(boolean canBuy,float fraction,float seconds,float now){
        fraction=Math.max(0,Math.min(1,fraction));
        if(recharge>0&&fraction<=0)readyAt=now;
        boolean flash=clock-readyAt<.5f||now-readyAt<.5f;
        clock=now;
        if(affordable!=canBuy||recharge!=fraction||remaining!=seconds||flash){affordable=canBuy;recharge=fraction;remaining=seconds;invalidate();}
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        super.onSizeChanged(w,h,oldw,oldh);modelCache.clear();
    }
    @Override protected void onDetachedFromWindow(){
        animate().cancel();setScaleX(1);setScaleY(1);pressedBefore=false;super.onDetachedFromWindow();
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
    private void drawPrice(Canvas c,float w,float y,float size,float d){
        p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);
        float mark=size*.46f,gap=2*d,span=p.measureText(price),total=span+2*mark+gap;
        if(total>w-4*d){float factor=Math.max(.4f,(w-4*d)/total);size*=factor;mark*=factor;gap*=factor;p.setTextSize(size);span=p.measureText(price);total=span+2*mark+gap;}
        float x=(w-total)*.5f+mark;
        if(role==FvsUnit.Role.DEFENSE)FvsStarArt.glowStar(c,p,borderForPrice,x,y,mark,affordable?1:.55f);
        else CvsWifiArt.signal(c,p,x,y,mark*1.65f,-1,affordable?1:.55f);
        p.setStyle(Paint.Style.FILL);p.setColor(affordable?(role==FvsUnit.Role.DEFENSE?0xffefd178:0xff89d6d1):FvsUi.MUTED);
        p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);c.drawText(price,x+mark+gap+span*.5f,y-(p.ascent()+p.descent())*.5f,p);
    }
    private final Path borderForPrice=new Path();
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
        if(w<6*d||h<8*d)return;
        float inset=1.5f*d,cut=Math.min(5*d,Math.min(w,h)*.15f);
        border.rewind();border.addRoundRect(inset,inset,w-inset,h-inset,cut,cut,Path.Direction.CW);
        p.setStyle(Paint.Style.FILL);p.setColor(FvsUi.mix(FvsUi.PANEL,tint,isSelected()?.26f:isPressed()?.19f:.06f));c.drawPath(border,p);
        int saved=c.save();c.clipPath(border);
        float footer=price!=null&&showName?Math.min(h*.43f,32*d):price!=null||showName?Math.min(h*.32f,18*d):3*d;
        float modelBottom=h-footer-2*d;
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.13f));
        if(unit.faction==FvsUnit.Faction.FREEDOM)c.drawOval(w*.13f,h*.13f,w*.87f,modelBottom+2*d,p);
        else c.drawRoundRect(w*.14f,h*.13f,w*.86f,modelBottom+2*d,3*d,3*d,p);

        p.setColor(FvsUi.mix(FvsUi.BG,tint,.31f));p.setStrokeWidth(d);
        c.drawLine(w*.13f,modelBottom,w*.87f,modelBottom,p);
        float scale=Math.min((w-5*d)/146f,(modelBottom-3*d)/142f);
        if(android.os.Build.VERSION.SDK_INT>=23||!c.isHardwareAccelerated()){
            int width=getWidth(),height=getHeight();
            if(!modelCache.matches(width,height,0))modelCache.record(width,height,0,
                    layer->art.draw(layer,unit,role,w*.5f,modelBottom,scale,0,FvsMotion.Clip.IDLE,0));
            modelCache.draw(c);
        }else art.draw(c,unit,role,w*.5f,modelBottom,scale,0,FvsMotion.Clip.IDLE,0);
        if(!affordable&&recharge<=0){p.setColor(0x4a101820);c.drawRect(0,0,w,modelBottom,p);}
        if(isSelected()){
            p.setColor(tint);float mark=Math.min(5*d,w*.12f);
            c.drawRoundRect(w*.5f-mark,2*d,w*.5f+mark,4*d,d,d,p);
        }
        if(recharge>0){
            p.setColor(0x66202c38);c.drawRect(0,0,w,modelBottom*recharge,p);
            p.setColor(0xd91c2a32);float radius=Math.min(w,modelBottom)*.22f;
            c.drawCircle(w*.5f,modelBottom*.43f,radius,p);
            p.setColor(FvsUi.TEXT);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);
            drawLabel(c,Integer.toString((int)Math.ceil(remaining)),w,modelBottom*.43f,Math.min(12*d,radius*1.1f));
        }
        if(price!=null||showName){
            p.setColor(FvsUi.BG);c.drawRect(0,h-footer,w,h,p);
            p.setColor(FvsUi.mix(FvsUi.PANEL,tint,.23f));c.drawRect(0,h-footer,w,h-footer+Math.max(1,d*.6f),p);
            p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(Math.min(11*d,footer*.68f));p.setColor(affordable?tint:FvsUi.MUTED);
            if(price!=null&&showName){
                drawLabel(c,name,w,h-footer*.73f,Math.min(10*d,footer*.33f));
                drawPrice(c,w,h-footer*.25f,Math.min(12*d,footer*.36f),d);
            }else if(price!=null)drawPrice(c,w,h-footer*.5f,Math.min(12*d,footer*.68f),d);
            else drawLabel(c,name,w,h-footer*.5f,Math.min(11*d,footer*.68f));
        }
        if(recharge>0){
            p.setColor(0xff42515a);c.drawRect(0,0,w,3*d,p);
            p.setColor(tint);c.drawRect(0,0,w*(1-recharge),3*d,p);
        }
        if(showMembership){
            float r=Math.min(6*d,Math.min(w,h)*.13f),x=w-r-3*d,y=r+3*d;
            p.setStyle(Paint.Style.FILL);p.setColor(inSquad?FvsUi.mix(FvsUi.BG,tint,.75f):FvsUi.BG);c.drawCircle(x,y,r,p);
            p.setColor(inSquad?FvsUi.BG:FvsUi.MUTED);p.setStrokeWidth(Math.max(1,d*1.35f));p.setStrokeCap(Paint.Cap.ROUND);
            if(inSquad){c.drawLine(x-r*.48f,y,x-r*.12f,y+r*.36f,p);c.drawLine(x-r*.12f,y+r*.36f,x+r*.50f,y-r*.36f,p);}
            else c.drawLine(x-r*.38f,y,x+r*.38f,y,p);
        }
        float flash=Math.max(0,1-(clock-readyAt)/.5f);
        if(flash>0){p.setColor(((int)(70*flash)<<24)|(tint&0xffffff));c.drawPath(border,p);}
        c.restoreToCount(saved);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth((isSelected()?1.8f:1)*d);
        p.setColor(FvsUi.mix(FvsUi.PANEL,tint,isSelected()||isFocused()?1:.40f));c.drawPath(border,p);p.setStyle(Paint.Style.FILL);
    }
}
