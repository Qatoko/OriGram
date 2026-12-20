package org.telegram.ui.minigames;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.BooleanSupplier;
import org.telegram.messenger.OriGramSettingsStrings;

/** The reserve is not spendable until the player pulls the lever down.
 * Its gesture is owned by this view, never forwarded to the launch lanes. */
final class CvsWifiReservoirView extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final java.util.function.IntSupplier reserve,wallet;
    private final BooleanSupplier canDrain;
    private final BooleanSupplier running,drain;
    private int shown=-1;
    private float fromFill;
    private long fillChanged;
    private static final long FILL_MS=220;
    private boolean walletFull;
    private boolean ready,dragging;
    private String amount="",hint="",label="";
    private float downY,travel;
    private int pointer=-1;
    private ValueAnimator returnAnimation;
    private Runnable readySignal;
    void setReadySignal(Runnable value){readySignal=value;}
    CvsWifiReservoirView(Context context,java.util.function.IntSupplier reserve,java.util.function.IntSupplier wallet,BooleanSupplier canDrain,BooleanSupplier running,BooleanSupplier drain){
        super(context);
        this.reserve=reserve;this.wallet=wallet;this.canDrain=canDrain;this.running=running;this.drain=drain;
        label=text("pvs_wifi_reserve");
        setFocusable(true);setClickable(true);
        refresh();
    }
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    void refresh(){
        boolean next=canDrain.getAsBoolean();
        boolean full=wallet.getAsInt()>=FvsCampaignBattle.CAP;
        if(shown==reserve.getAsInt()&&ready==next&&walletFull==full)return;
        boolean becameReady=shown>=0&&!ready&&next;
        int value=reserve.getAsInt();
        if(value!=shown){long now=android.os.SystemClock.uptimeMillis();fromFill=shown<0?value:visualAmount(now);fillChanged=now;}
        shown=value;ready=next;walletFull=full;
        if(becameReady&&readySignal!=null&&running.getAsBoolean())readySignal.run();
        amount=shown+" / "+FvsCampaignBattle.RESERVE;
        hint=wallet.getAsInt()>=FvsCampaignBattle.CAP?text("fvs_wallet_full"):ready?text("pvs_wifi_pull"):text("pvs_wifi_minimum")+" "+FvsCampaignBattle.MIN_DRAIN;
        setContentDescription(label+" "+amount+" · "+hint);
        invalidate();
    }
    private float visualAmount(long now){return CvsSkeleton.lerp(fromFill,Math.max(0,shown),CvsSkeleton.ease((now-fillChanged)/(float)FILL_MS));}
    private boolean tall(){return getHeight()>getWidth();}
    private float unit(){return tall()?Math.min(getWidth()/100f,getHeight()/220f):Math.min(getWidth()/320f,getHeight()/60f);}
    private float pullDistance(){return (tall()?78f:19f)*unit();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float s=unit();
        if(s<=0)return;
        long now=android.os.SystemClock.uptimeMillis();
        boolean active=isShown()&&hasWindowFocus()&&running.getAsBoolean();
        boolean animateReady=ready&&active,animateFill=active&&now-fillChanged<FILL_MS;
        float displayAmount=active?visualAmount(now):Math.max(0,shown);
        float pulse=animateReady?.5f+.5f*(float)Math.sin(android.os.SystemClock.uptimeMillis()*.009):0;
        int readyColor=FvsUi.mix(0xff86dcd2,0xffd6ffe0,pulse);
        int save=c.save();
        c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(s,s);
        if(tall()){
            p.setStyle(Paint.Style.FILL);p.setColor(0xff19272e);c.drawRoundRect(-49,-108,49,108,10,10,p);
            p.setTextAlign(Paint.Align.CENTER);p.setTextSize(10);p.setColor(0xffaeb9c4);c.drawText(label,0,-89,p);
            p.setTextSize(13);p.setColor(0xffdce9e9);c.drawText(amount,0,-67,p);
            p.setColor(0xff344850);c.drawRoundRect(-37,-53,7,70,7,7,p);
            p.setColor(0xff13232a);c.drawRoundRect(-34,-50,4,67,5,5,p);
            int jar=c.save();float fill=Math.min(1,displayAmount/FvsCampaignBattle.RESERVE);c.clipRect(-34,67-117*fill,4,67);p.setColor(ready?readyColor:0xff4a8888);c.drawRoundRect(-34,-50,4,67,5,5,p);c.restoreToCount(jar);
            p.setColor(0xff82a9aa);p.setStrokeWidth(1.2f);float threshold=67-117f*FvsCampaignBattle.MIN_DRAIN/FvsCampaignBattle.RESERVE;c.drawLine(-34,threshold,4,threshold,p);
            p.setColor(0xff334850);c.drawRoundRect(14,-48,42,70,8,8,p);p.setColor(0xff142127);c.drawRoundRect(25,-40,31,55,3,3,p);
            float y=-34+travel*78;p.setColor(ready?readyColor:0xff64787e);c.drawRoundRect(13,y-7,43,y+7,5,5,p);
            p.setTextSize(9);p.setColor(ready?readyColor:0xffaeb9c4);float labelWidth=p.measureText(hint);if(labelWidth>84)p.setTextSize(9*84/labelWidth);c.drawText(hint,0,88,p);
            if(ready){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setColor(readyColor);c.drawRoundRect(12,-49,44,71,8,8,p);p.setStyle(Paint.Style.FILL);float arrowY=80+5*pulse;c.drawLine(23,arrowY,28,arrowY+5,p);c.drawLine(28,arrowY+5,33,arrowY,p);}
            c.restoreToCount(save);if(animateReady||animateFill)postInvalidateDelayed(33);return;
        }
        p.setStyle(Paint.Style.FILL);p.setColor(0xff19272e);
        c.drawRoundRect(-156,-28,156,28,12,12,p);
        // Glass vessel shows its real capacity, with the drain threshold marked.
        p.setColor(0xff344850);c.drawRoundRect(-144,-18,-89,20,7,7,p);
        p.setColor(0xff13232a);c.drawRoundRect(-141,-15,-92,17,5,5,p);
        float fill=Math.min(1,displayAmount/FvsCampaignBattle.RESERVE);
        int jar=c.save();
        c.clipRect(-141,17-32*fill,-92,17);
        p.setColor(ready?readyColor:0xff4a8888);c.drawRoundRect(-141,-15,-92,17,5,5,p);
        c.restoreToCount(jar);
        p.setColor(0xff82a9aa);c.drawRoundRect(-136,-22,-97,-16,3,3,p);
        p.setStrokeWidth(1.2f);c.drawLine(-140,17-32f*FvsCampaignBattle.MIN_DRAIN/FvsCampaignBattle.RESERVE,-93,17-32f*FvsCampaignBattle.MIN_DRAIN/FvsCampaignBattle.RESERVE,p);
        p.setTextAlign(Paint.Align.LEFT);p.setTextSize(10);p.setColor(0xffaeb9c4);
        c.drawText(label,-80,-11,p);
        p.setTextSize(18);p.setColor(0xffdce9e9);c.drawText(amount,-80,8,p);
        p.setTextSize(10);p.setColor(ready?readyColor:0xffaeb9c4);c.drawText(hint,-80,21,p);
        // Mechanical handle travels down a fixed track. It springs back after release.
        p.setColor(0xff334850);c.drawRoundRect(111,-20,142,21,10,10,p);
        p.setColor(0xff142127);c.drawRoundRect(123,-17,130,17,3,3,p);
        float y=-10+travel*19;
        p.setColor(ready?readyColor:0xff64787e);c.drawRoundRect(110,y-6,143,y+6,5,5,p);
        p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(ready?0xffd6f3eb:0xffa2b1b3);
        c.drawLine(99,-4,99,7,p);c.drawLine(95,3,99,7,p);c.drawLine(103,3,99,7,p);
        if(ready){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setColor(readyColor);c.drawRoundRect(109,-22,145,23,10,10,p);p.setStyle(Paint.Style.FILL);}
        c.restoreToCount(save);if(animateReady||animateFill)postInvalidateDelayed(33);
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(!ready||!running.getAsBoolean()||event.getX()<getWidth()*(tall()?.58f:.72f))return false;
                if(returnAnimation!=null)returnAnimation.cancel();
                dragging=true;pointer=event.getPointerId(0);downY=event.getY();travel=0;
                if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();return true;
            case MotionEvent.ACTION_MOVE:
                if(!dragging)return false;
                int index=event.findPointerIndex(pointer);
                if(index<0||!running.getAsBoolean()){finishDrag(false);return true;}
                travel=CvsSkeleton.clamp01((event.getY(index)-downY)/Math.max(1,pullDistance()));
                invalidate();return true;
            case MotionEvent.ACTION_UP:
                if(!dragging)return false;
                travel=CvsSkeleton.clamp01((event.getY()-downY)/Math.max(1,pullDistance()));
                finishDrag(travel>=.85f&&running.getAsBoolean());return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                if(dragging){finishDrag(false);return true;}
                return false;
            default:return dragging;
        }
    }
    private void finishDrag(boolean commit){
        dragging=false;pointer=-1;
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
        if(commit)performClick();
        if(returnAnimation!=null)returnAnimation.cancel();
        if(travel<=0){invalidate();return;}
        returnAnimation=ValueAnimator.ofFloat(travel,0);
        returnAnimation.setDuration(160);
        returnAnimation.addUpdateListener(a->{travel=(float)a.getAnimatedValue();invalidate();});
        returnAnimation.start();
    }
    // Accessible activation follows the same minimum and foreground checks.
    @Override public boolean performClick(){
        if(!running.getAsBoolean()||!canDrain.getAsBoolean())return false;
        super.performClick();
        boolean ok=drain.getAsBoolean();refresh();return ok;
    }
    @Override protected void onDetachedFromWindow(){
        if(returnAnimation!=null){returnAnimation.cancel();returnAnimation=null;}
        dragging=false;pointer=-1;travel=0;
        super.onDetachedFromWindow();
    }
}
