package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import org.telegram.messenger.OriGramSettingsStrings;

/** A modal overlay over the real, paused field. No independent simulation or timer. */
final class FvsPauseLayer extends FrameLayout {
    private final LinearLayout panel;
    private final View veil;
    private final Runnable resume;
    private final int tint;
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    FvsPauseLayer(Context c,int tint,Runnable resume,Runnable reset,Runnable leave){
        super(c);this.resume=resume;this.tint=tint;
        setClickable(true);setFocusable(true);
        veil=new View(c);veil.setBackgroundColor(0xb5101920);addView(veil,new LayoutParams(-1,-1));veil.setOnClickListener(v->resume.run());
        panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);panel.setGravity(Gravity.CENTER);
        FvsUi.panel(panel,tint);panel.setPadding(dp(12),dp(8),dp(12),dp(10));panel.setClickable(true);
        TextView title=new TextView(c);title.setText(text("fvs_trial_pause"));title.setTextSize(24);title.setGravity(Gravity.CENTER);FvsUi.heading(title);
        panel.addView(title,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER);panel.addView(row,new LinearLayout.LayoutParams(-1,dp(54)));
        icon(row,CvsHudButton.Icon.PLAY,text("fvs_trial_resume"),resume);
        icon(row,CvsHudButton.Icon.REROLL,text("fvs_trial_reset"),reset);
        icon(row,CvsHudButton.Icon.BACK,text("cvs_menu_back"),leave);
        Button play=new Button(c);FvsUi.action(play,tint);play.setText(text("fvs_trial_resume"));play.setTextSize(14);play.setOnClickListener(v->resume.run());
        panel.addView(play,new LinearLayout.LayoutParams(-1,dp(38)));
        addView(panel,new LayoutParams(dp(232),-2,Gravity.CENTER));setVisibility(GONE);
    }
    private void icon(LinearLayout row,CvsHudButton.Icon symbol,String label,Runnable run){
        LinearLayout item=new LinearLayout(getContext());item.setOrientation(LinearLayout.VERTICAL);item.setGravity(Gravity.CENTER);
        CvsHudButton b=new CvsHudButton(getContext(),symbol);b.setContentDescription(label);b.setOnClickListener(v->run.run());
        item.addView(b,new LinearLayout.LayoutParams(dp(40),dp(34)));
        TextView caption=new TextView(getContext());caption.setText(label);caption.setTextColor(FvsUi.MUTED);caption.setTextSize(9);caption.setGravity(Gravity.CENTER);caption.setMaxLines(1);
        item.addView(caption,new LinearLayout.LayoutParams(-1,-2));row.addView(item,new LinearLayout.LayoutParams(0,-1,1));
    }
    void show(){
        panel.animate().cancel();veil.animate().cancel();setVisibility(VISIBLE);
        veil.setAlpha(0);panel.setAlpha(0);panel.setTranslationY(dp(8));panel.setScaleX(.96f);panel.setScaleY(.96f);
        veil.animate().alpha(1).setDuration(150).start();
        panel.animate().alpha(1).translationY(0).scaleX(1).scaleY(1).setDuration(190).start();
    }
    void hide(){
        panel.animate().cancel();veil.animate().cancel();setVisibility(GONE);
    }
}
