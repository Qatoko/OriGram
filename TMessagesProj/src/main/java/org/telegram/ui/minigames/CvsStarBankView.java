package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.BooleanSupplier;
import org.telegram.messenger.OriGramSettingsStrings;

/** The defense-side bank is a separate touch target, never a board cell. */
final class CvsStarBankView extends LinearLayout {
    private final CvsBoardScene scene;
    private final BooleanSupplier running;
    private final TextView amount, detail;
    private final Button deposit, action;
    private final android.view.View vessel;
    private int lastPrincipal=-1,lastPayout=-1,lastSeconds=-1,lastBalance=-1;
    private boolean lastRunning;
    private final Runnable repeat=new Runnable(){
        @Override public void run(){
            if(!isAttachedToWindow()||!deposit.isPressed()||!running.getAsBoolean())return;
            if(scene.depositStars())deposit.postDelayed(this,115);
        }
    };
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float value){return CvsGameUi.dp(getContext(),value);}
    CvsStarBankView(Context context,CvsBoardScene scene,BooleanSupplier running){
        super(context);this.scene=scene;this.running=running;
        setOrientation(VERTICAL);setGravity(Gravity.CENTER_HORIZONTAL);setPadding(dp(3),dp(4),dp(3),dp(4));
        setBackgroundColor(0xff192328);
        TextView title=label(context,12,0xffd9c9a0);title.setText(text("fvs_star_bank"));addView(title,new LayoutParams(-1,-2));
        amount=label(context,16,0xffffd477);addView(amount,new LayoutParams(-1,-2));
        vessel=new android.view.View(context){
            private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c){
                float w=getWidth(),h=getHeight(),s=Math.min(w/82f,h/120f);
                if(s<=0)return;
                int save=c.save();c.translate(w*.5f,h*.5f);c.scale(s,s);
                CvsStarBank b=scene.battle.bank;
                float fill=b.ready()?b.payout()/(2f*CvsStarBank.CAPACITY):b.principal()/(float)CvsStarBank.CAPACITY;
                p.setStyle(Paint.Style.FILL);p.setColor(0xff344850);c.drawRoundRect(-32,-55,32,55,9,9,p);
                p.setColor(0xff131f25);c.drawRoundRect(-28,-51,28,51,6,6,p);
                int clip=c.save();c.clipRect(-28,51-102*fill,28,51);
                p.setColor(b.burst()>0?0xffffe6a1:b.ready()?0xffd6b66c:b.processing()?FvsUi.mix(0xff9d8349,0xffffe6a1,1-b.remaining()/CvsStarBank.DURATION):0xff9d8349);c.drawRoundRect(-28,-51,28,51,6,6,p);
                c.restoreToCount(clip);
                p.setColor(0xffd9ba73);p.setStrokeWidth(1.3f);
                for(int i=1;i<4;i++){float y=51-i*25.5f;c.drawLine(18,y,27,y,p);}
                p.setColor(0xffe6ce95);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(21);c.drawText(b.ready()?"✓":"★",0,8,p);
                c.restoreToCount(save);
            }
        };
        vessel.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(vessel,new LayoutParams(-1,0,1));
        detail=label(context,11,0xffc7d2d3);addView(detail,new LayoutParams(-1,-2));
        deposit=button(context);deposit.setText("+25 ★");deposit.setContentDescription(text("fvs_bank_deposit"));
        addView(deposit,new LayoutParams(-1,dp(36)));
        deposit.setOnClickListener(v->{if(running.getAsBoolean())scene.depositStars();});
        deposit.setOnLongClickListener(v->{repeat.run();return true;});
        action=button(context);addView(action,new LayoutParams(-1,dp(40)));
        action.setOnClickListener(v->{if(!running.getAsBoolean())return;scene.startBank();});
        refresh();
    }
    private TextView label(Context context,int size,int tint){
        TextView v=new TextView(context);v.setTextSize(size);v.setTextColor(tint);v.setGravity(Gravity.CENTER);return v;
    }
    private Button button(Context context){
        Button b=new Button(context);CvsHudButton.styleText(b);b.setTextSize(11);b.setPadding(dp(2),0,dp(2),0);
        b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);return b;
    }
    void refresh(){
        CvsStarBank b=scene.battle.bank;int seconds=(int)Math.ceil(b.remaining());
        int balance=scene.battle.balance;boolean active=running.getAsBoolean()&&scene.battle.running();
        vessel.invalidate();amount.setTextColor(b.burst()>0?0xfffff1b1:0xffffd477);
        if(lastPrincipal==b.principal()&&lastPayout==b.payout()&&lastSeconds==seconds&&lastBalance==balance&&lastRunning==active)return;
        lastPrincipal=b.principal();lastPayout=b.payout();lastSeconds=seconds;lastBalance=balance;lastRunning=active;
        amount.setText(b.ready()?b.payout()+" ★":b.principal()+"/"+CvsStarBank.CAPACITY);
        detail.setText(b.ready()?text("fvs_bank_scatter"):b.processing()?seconds+" "+text("pvs_seconds"):b.principal()*2+" ★  ×2");
        deposit.setEnabled(active&&b.canDeposit(balance));
        action.setText(text(b.ready()?"fvs_bank_scatter":b.processing()?"fvs_bank_wait":"fvs_bank_start"));
        action.setEnabled(active&&b.canStart());
        vessel.invalidate();
    }
    @Override protected void onDetachedFromWindow(){deposit.removeCallbacks(repeat);super.onDetachedFromWindow();}
}
