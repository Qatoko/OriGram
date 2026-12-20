package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.FrameLayout;
import org.telegram.messenger.OriGramSettingsStrings;

/** The rebuilt outcome screen has no dependency on legacy enemies or progress. */
final class FvsResultView extends FrameLayout {
    private final CvsAudio audio;
    private final CvsCampaign mentor;
    private final CvsGuideView guide;
    private final boolean won;
    private final int tint;
    private final LinearLayout content;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float age,voiceUntil;
    private long previous;
    private boolean revealed,voiced,frameQueued;
    private final Runnable frame=()->{frameQueued=false;if(canRunResultAnimation())invalidate();};
    private boolean canRunResultAnimation(){return isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus();}
    private void stopClock(){if(frame!=null)removeCallbacks(frame);frameQueued=false;previous=0;}
    private void wake(){stopClock();if(canRunResultAnimation())invalidate();}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsResultView(Context c,CvsRoute route,boolean won,int wave,int score,int reward,Runnable retry,Runnable back,CvsAudio audio){
        super(c);this.won=won;this.audio=audio;mentor=route.mentor;tint=won?FvsUi.accent(mentor):0xffd88f87;
        setWillNotDraw(false);setClickable(true);setBackgroundColor(FvsUi.BG);
        LinearLayout shell=new LinearLayout(c);shell.setGravity(Gravity.CENTER);shell.setPadding(dp(12),dp(10),dp(12),dp(10));
        addView(shell,new LayoutParams(-1,-1));
        guide=new CvsGuideView(c,mentor);guide.setAnimated(true);guide.setPose(won?CvsGuideView.Pose.HAPPY:CvsGuideView.Pose.SERIOUS);
        guide.setContentDescription(text(mentor.guide));
        shell.addView(guide,new LinearLayout.LayoutParams(0,-1,1));
        android.widget.ScrollView scroll=new android.widget.ScrollView(c);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        shell.addView(scroll,new LinearLayout.LayoutParams(0,-1,1));
        content=new LinearLayout(c);content.setOrientation(LinearLayout.VERTICAL);content.setGravity(Gravity.CENTER);
        content.setPadding(dp(12),dp(10),dp(12),dp(10));
        scroll.addView(content,new android.widget.ScrollView.LayoutParams(-1,-2));
        content.addView(label(text(route.ideology())+" · "+text(route.role()),12,FvsUi.MUTED),new LinearLayout.LayoutParams(-1,-2));
        TextView title=label(text(won?"cvs_win":"cvs_loss"),28,tint);title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        content.addView(title,new LinearLayout.LayoutParams(-1,dp(45)));
        LinearLayout stats=new LinearLayout(c);stats.setGravity(Gravity.CENTER);content.addView(stats,new LinearLayout.LayoutParams(-1,dp(58)));
        stat(stats,text("fvs_pilot_wave"),Math.min(wave,FvsCampaignBattle.WAVES)+" / "+FvsCampaignBattle.WAVES);
        stat(stats,text(route.mode==CvsCampaign.CHATS?"fvs_trial_defeated":"fvs_result_breaches"),Integer.toString(score));
        if(reward>=0){
            LinearLayout earned=new LinearLayout(c);earned.setGravity(Gravity.CENTER);
            FvsCurrency currency=FvsCurrency.of(FvsUnit.faction(route));
            earned.addView(label(text("fvs_loot_earned"),11,FvsUi.MUTED),new LinearLayout.LayoutParams(-2,-1));
            earned.addView(new FvsWalletView(c,currency,"+"+reward),new LinearLayout.LayoutParams(-2,-1));
            content.addView(earned,new LinearLayout.LayoutParams(-1,dp(29)));
        }else content.addView(label(text("fvs_loot_save_failed"),11,0xffe6a4a4),new LinearLayout.LayoutParams(-1,-2));
        action(c,text("cvs_retry"),retry,true);
        action(c,text("fvs_result_loadout"),back,false);
        content.setAlpha(0);content.setVisibility(INVISIBLE);
        guide.setAlpha(0);
    }
    private TextView label(String value,int sp,int color){
        TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);return t;
    }
    private void stat(LinearLayout row,String name,String value){
        LinearLayout block=new LinearLayout(getContext());block.setOrientation(LinearLayout.VERTICAL);block.setGravity(Gravity.CENTER);FvsUi.panel(block,tint);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(block,lp);
        TextView number=label(value,19,FvsUi.TEXT);number.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        block.addView(number,new LinearLayout.LayoutParams(-1,dp(28)));block.addView(label(name,11,FvsUi.MUTED),new LinearLayout.LayoutParams(-1,-2));
    }
    private void action(Context c,String title,Runnable run,boolean primary){
        Button b=new Button(c);b.setTextSize(15);b.setText(title);if(primary)FvsUi.primary(b,tint);else FvsUi.action(b,tint);
        b.setOnClickListener(v->{if(revealed&&isAttachedToWindow())run.run();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(44));lp.topMargin=dp(5);content.addView(b,lp);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        boolean running=canRunResultAnimation();long now=android.os.SystemClock.uptimeMillis();
        if(running){if(previous!=0)age+=Math.min(.05f,(now-previous)/1000f);previous=now;}else previous=0;
        float w=getWidth(),h=getHeight(),cx=w*.25f,cy=h*.50f,r=Math.min(w*.18f,h*.39f);
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.09f));c.drawCircle(cx,cy,r,p);
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.16f));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawCircle(cx,cy,r,p);p.setStyle(Paint.Style.FILL);
        if(won&&age<1.7f){
            float spread=CvsSkeleton.ease(age/.8f),fade=1-CvsSkeleton.ease((age-.75f)/.95f);
            for(int i=0;i<8;i++){
                double a=i*Math.PI/4+age*.12;
                p.setColor(((int)(150*fade)<<24)|(tint&0xffffff));c.drawCircle(cx+(float)Math.cos(a)*r*spread,cy+(float)Math.sin(a)*r*spread,dp(2+i%2),p);
            }
        }
        guide.setAlpha(CvsSkeleton.ease(age/.45f));
        if(!voiced&&age>=.55f&&running){
            voiced=true;
            if(audio!=null){
                audio.play(won?CvsSoundCue.WAVE_CLEAR:CvsSoundCue.DEFEAT);
                if(audio.reactGuide(this,mentor,won?CvsGuideView.Pose.HAPPY:CvsGuideView.Pose.SERIOUS,text(won?"cvs_win":"cvs_loss")+(won?"!":"..."),1400))voiceUntil=age+1.4f;
            }
        }
        guide.setSpeaking(age<voiceUntil);
        if(!revealed&&age>=.65f){
            revealed=true;content.setVisibility(VISIBLE);content.setTranslationY(dp(8));content.animate().alpha(1).translationY(0).setDuration(220).start();
        }
        if(running&&!frameQueued&&age<Math.max(1.8f,voiceUntil+.1f)){frameQueued=true;postOnAnimation(frame);}
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(!focused){if(audio!=null)audio.stopGuide(this);voiceUntil=0;if(guide!=null)guide.setSpeaking(false);}wake();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();wake();}
    @Override protected void onVisibilityChanged(View changed,int visibility){super.onVisibilityChanged(changed,visibility);if(frame!=null){if(!isShown()){if(audio!=null)audio.stopGuide(this);voiceUntil=0;if(guide!=null)guide.setSpeaking(false);}wake();}}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(frame!=null)wake();}
    @Override protected void onDetachedFromWindow(){stopClock();if(content!=null)content.animate().cancel();if(audio!=null)audio.stopGuide(this);super.onDetachedFromWindow();}
}
