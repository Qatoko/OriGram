package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import org.telegram.messenger.OriGramSettingsStrings;

/** The intro owns a foreground-only clock, separate from the battle simulation. */
final class CvsCountdownView extends View implements Choreographer.FrameCallback {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String[] words;
    private final int accent;
    private final java.util.function.Consumer<Boolean> cue;
    private final Runnable done;
    private boolean running,scheduled,finished;
    private long previous;
    private double age;
    private int stage=-1;

    CvsCountdownView(Context c,CvsCampaign side,java.util.function.Consumer<Boolean> cue,Runnable done){
        super(c);this.cue=cue;this.done=done;
        accent=side==CvsCampaign.BOTS?0xffffcf86:0xff9be3c6;
        words=new String[]{"3","2","1",OriGramSettingsStrings.ogText(side==CvsCampaign.BOTS?"pvs_start_attack":"pvs_start_defend")};
        setClickable(true);setFocusable(true);
        p.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);
    }
    void setRunning(boolean value){
        if(finished)return;
        if(running==value){if(value)schedule();return;}
        running=value;previous=0;
        if(value)schedule();else cancelFrame();
    }
    private void schedule(){
        if(running&&!scheduled&&isAttachedToWindow()){
            scheduled=true;Choreographer.getInstance().postFrameCallback(this);
        }
    }
    private void cancelFrame(){
        if(scheduled)Choreographer.getInstance().removeFrameCallback(this);
        scheduled=false;previous=0;
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();schedule();}
    @Override protected void onDetachedFromWindow(){running=false;cancelFrame();super.onDetachedFromWindow();}
    @Override public void doFrame(long frame){
        scheduled=false;
        if(!running||finished||!isAttachedToWindow())return;
        if(previous!=0)age+=Math.min(.10,Math.max(0,(frame-previous)/1e9));
        previous=frame;
        int next=Math.min(3,(int)age);
        if(next!=stage){
            stage=next;
            setContentDescription(words[stage]);
            cue.accept(stage==3);
        }
        if(age>=3.55){
            finished=true;running=false;done.run();return;
        }
        invalidate();schedule();
    }
    @Override public boolean onTouchEvent(MotionEvent event){return true;}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        int index=Math.min(3,Math.max(0,(int)age));
        float t=(float)(age-index)/(index==3?.55f:1f);
        t=CvsSkeleton.clamp01(t);
        float enter=CvsSkeleton.ease(t/.19f),exit=1-CvsSkeleton.ease((t-.72f)/.28f);
        float pulse=(1-enter);
        float dim=(index==3?.30f:.52f)*exit;
        p.setStyle(Paint.Style.FILL);p.setColor(((int)(255*dim)<<24)|0x101b23);
        c.drawRect(0,0,w,h,p);
        float cx=w*.5f,cy=h*.47f,u=Math.min(w,h)/420f;
        int save=c.save();c.translate(cx,cy);c.scale(1+pulse*.40f,1+pulse*.40f);
        if(index<3){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f*u);
            p.setColor((accent&0xffffff)|((int)(135*exit)<<24));
            c.drawCircle(0,0,(71+17*pulse)*u,p);
            p.setStrokeWidth(5*u);p.setStrokeCap(Paint.Cap.ROUND);
            c.drawArc(-78*u,-78*u,78*u,78*u,-90,360*(1-t),false,p);
        }else{
            p.setStyle(Paint.Style.FILL);p.setColor((accent&0xffffff)|((int)(50*exit)<<24));
            for(int i=0;i<6;i++){
                float angle=i*(float)Math.PI/3,dist=(65+65*t)*u;
                c.drawCircle((float)Math.cos(angle)*dist,(float)Math.sin(angle)*dist,4*u,p);
            }
        }
        p.setTextSize((index==3?50:98)*u);
        String word=words[index];float measured=p.measureText(word);
        if(measured>w*.78f)p.setTextSize(p.getTextSize()*w*.78f/measured);
        float baseline=-(p.ascent()+p.descent())*.5f;
        p.setStrokeWidth(7*u);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
        p.setColor(((int)(230*exit)<<24)|0x142027);c.drawText(word,0,baseline,p);
        p.setStyle(Paint.Style.FILL);p.setColor((accent&0xffffff)|((int)(255*exit)<<24));
        c.drawText(word,0,baseline,p);c.restoreToCount(save);
    }
}
