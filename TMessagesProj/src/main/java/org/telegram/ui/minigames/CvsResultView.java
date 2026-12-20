package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Fullscreen outcome scene. The clock stops while the window has no focus. */
final class CvsResultView extends FrameLayout {
    private final boolean won;
    private final int tint;
    private final CvsGuideView guide;
    private final CvsBattleModel.EnemyKind breach;
    private final Runnable sound;
    private final CvsAudio audio;
    private final CvsCampaign mentor;
    private boolean voiceAttempted;
    private float voiceUntil;
    private final LinearLayout panel;
    private final ScrollView resultScroll;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final CvsCharacterRig rig=new CvsCharacterRig();
    private float age;
    private long previous;
    private boolean sounded,revealed;
    private int dp(float n){return CvsGameUi.dp(getContext(),n);}
    CvsResultView(Context c,boolean won,CvsCampaign side,CvsBattleModel.EnemyKind breach,String message,
                  String primary,Runnable first,String secondary,Runnable second,Runnable sound,CvsAudio audio){
        super(c);this.won=won;this.breach=won?null:breach;this.sound=sound;this.audio=audio;this.mentor=side;
        tint=won?(side==null?FvsUi.FREEDOM:FvsUi.accent(side)):0xffd88f87;
        setWillNotDraw(false);setClickable(true);
        guide=this.breach==null&&side!=null?new CvsGuideView(c,side):null;
        if(guide!=null)guide.setPose(won?CvsGuideView.Pose.HAPPY:CvsGuideView.Pose.SERIOUS);
        panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(18),dp(14),dp(18),dp(16));
        FvsUi.panel(panel,tint);
        TextView title=label(OriGramSettingsStrings.ogText(won?"cvs_win":"cvs_loss"),28,tint);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);panel.addView(title,new LinearLayout.LayoutParams(-1,-2));
        if(message!=null&&!message.isEmpty()){
            ScrollView scroll=new ScrollView(c);
            TextView detail=label(message,15,0xffeee6e3);detail.setPadding(0,dp(8),0,dp(8));
            scroll.addView(detail,new ScrollView.LayoutParams(-1,-2));panel.addView(scroll,new LinearLayout.LayoutParams(-1,dp(96)));
        }
        action(c,primary,first);action(c,secondary,second);
        resultScroll=new ScrollView(c);resultScroll.setFillViewport(false);
        resultScroll.addView(panel,new ScrollView.LayoutParams(-1,-2));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(320),-1,Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        lp.setMargins(dp(6),dp(6),dp(6),dp(6));addView(resultScroll,lp);
        resultScroll.setVerticalScrollBarEnabled(false);
        resultScroll.setVisibility(INVISIBLE);
        panel.setVisibility(INVISIBLE);
        setContentDescription(OriGramSettingsStrings.ogText(won?"cvs_win":"cvs_loss"));
    }
    private TextView label(String value,int sp,int tint){
        TextView t=new TextView(getContext());t.setGravity(Gravity.CENTER);t.setTextColor(tint);t.setTextSize(sp);t.setText(value);return t;
    }
    private void action(Context c,String title,Runnable run){
        Button b=new Button(c);FvsUi.action(b,tint);b.setText(title);b.setOnClickListener(v->{if(revealed&&isAttachedToWindow())run.run();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.topMargin=dp(6);panel.addView(b,lp);
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
        super.onSizeChanged(w,h,oldw,oldh);
        if(w<=0)return;
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)resultScroll.getLayoutParams();
        int width=Math.min(dp(320),Math.max(1,Math.round(w*.46f)));
        if(lp.width!=width){lp.width=width;resultScroll.setLayoutParams(lp);}
    }
    @Override protected void onDetachedFromWindow(){if(audio!=null)audio.stopGuide(this);super.onDetachedFromWindow();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);previous=0;if(!focused){if(audio!=null)audio.stopGuide(this);voiceUntil=0;}if(focused)invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        long now=android.os.SystemClock.uptimeMillis();
        if(hasWindowFocus()&&isShown()){
            if(previous!=0)age+=Math.min(.05f,(now-previous)/1000f);
            previous=now;
        }else previous=0;
        float w=getWidth(),h=getHeight(),u=Math.min(w/420f,h/720f);
        float artWidth=Math.max(w*.36f,w-resultScroll.getMeasuredWidth()-dp(12)),cx=artWidth*.5f;
        float dim=CvsSkeleton.ease(age/.42f);
        int backdrop=FvsUi.mix(FvsUi.BG,tint,won?.14f:.10f);
        p.setColor(((int)(255*dim)<<24)|(backdrop&0xffffff));c.drawRect(0,0,w,h,p);
        if(breach!=null){
            float approach=CvsSkeleton.ease(age/.82f);
            float settle=CvsSkeleton.ease((age-.84f)/.58f);
            float zoom=CvsSkeleton.lerp(u*1.7f,Math.min(artWidth/67f,h/58f),approach)*(1-.08f*settle);
            float bump=(float)Math.sin(CvsSkeleton.clamp01((age-.58f)/.27f)*Math.PI);
            float y=CvsSkeleton.lerp(h+120*u,h*.45f,approach)-h*.10f*settle;
            int save=c.save();c.translate(cx+bump*7*u,y);c.scale(zoom,zoom);
            c.rotate(bump*3);
            rig.defeatHead(c,breach,age,bump);
            c.restoreToCount(save);
            if(age>.57f&&age<.8f){p.setColor(((int)(65*bump)<<24)|0x00f9b09b);c.drawRect(0,0,w,h,p);}
        }else if(guide!=null){
            float available=h-dp(20);
            float entrance=CvsSkeleton.ease(age/.65f);
            float jump=won&&age<.85f?(float)Math.sin(Math.PI*CvsSkeleton.clamp01((age-.12f)/.73f)):0;
            float size=Math.min(artWidth/126f,available/125f);
            int save=c.save();c.translate(cx,available*.50f+(1-entrance)*h*.65f-jump*size*9);
            c.scale(size*entrance,size*entrance);
            if(!voiceAttempted&&age>=.70f&&hasWindowFocus()){
                voiceAttempted=true;
                if(audio!=null&&audio.reactGuide(this,mentor,won?CvsGuideView.Pose.HAPPY:CvsGuideView.Pose.SERIOUS,OriGramSettingsStrings.ogText(won?"cvs_win":"cvs_loss")+(won?"!":"..."),1400))voiceUntil=age+1.4f;
            }
            guide.setSpeaking(age<voiceUntil);
            guide.drawModel(c,age,won);c.restoreToCount(save);
            // Short celebration accents, outside the silhouette.
            for(int i=0;won&&i<8;i++){
                float a=i*(float)Math.PI/4+age*.12f;
                float t=CvsSkeleton.ease(age/.8f),fade=1-CvsSkeleton.ease((age-1.0f)/1.1f);
                float x=cx+(float)Math.cos(a)*artWidth*.36f*t;
                float yy=available*.45f+(float)Math.sin(a)*available*.36f*t;
                p.setColor(((int)(180*fade)<<24)|((i%2==0?0xffe6a3:0x9fe5ca)&0xffffff));
                c.drawCircle(x,yy,dp(2+i%3),p);
            }
        }else{
            float scale=CvsSkeleton.ease(age/.55f)*u;
            int save=c.save();c.translate(cx,h*.5f);c.scale(scale,scale);
            p.setColor(won?0xff80cbb2:0xffd88f87);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);
            c.drawCircle(0,0,48,p);p.setStrokeCap(Paint.Cap.ROUND);
            if(won){c.drawLine(-23,0,-6,16,p);c.drawLine(-6,16,24,-19,p);}
            else{c.drawLine(-16,-16,16,16,p);c.drawLine(16,-16,-16,16,p);}
            p.setStyle(Paint.Style.FILL);c.restoreToCount(save);
        }
        if(!sounded&&age>=(breach==null?.23f:.58f)){sounded=true;if(sound!=null)sound.run();}
        float revealAt=breach!=null?1.35f:guide!=null?.85f:.55f;
        if(!revealed&&age>=revealAt){
            revealed=true;resultScroll.setVisibility(VISIBLE);panel.setVisibility(VISIBLE);panel.setAlpha(0);panel.setTranslationX(dp(18));
            panel.animate().translationX(0).alpha(1).setDuration(230).start();
        }
        if(hasWindowFocus()&&isShown()){
            if(age<revealAt+.3f)postInvalidateOnAnimation();
            else if(guide!=null)postInvalidateDelayed(33);
        }
    }
}
