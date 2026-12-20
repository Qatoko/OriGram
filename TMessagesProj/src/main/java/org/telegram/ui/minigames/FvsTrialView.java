package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Trial controls are outside the field so they cannot steal lane taps. */
final class FvsTrialView extends LinearLayout {
    final OriGramGameView game;
    private final FvsTrialScene scene;
    private final LinearLayout defense,attack;
    private final TextView status;
    private final Button flip,environment;
    private final CvsHudButton reset;
    private final CvsHudButton pause,erase;
    private final FvsModeGlow modeGlow;
    private final FvsPauseLayer pauseLayer;
    private final Runnable togglePause;
    private boolean paused;
    private LinearLayout headerBar,footerBar;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsTrialView(Context context,Runnable back,Runnable togglePause,CvsAudio audio,FvsModeGlow modeGlow){
        super(context);this.modeGlow=modeGlow;this.togglePause=togglePause;setOrientation(VERTICAL);setBackgroundColor(FvsUi.BG);setLayoutDirection(LAYOUT_DIRECTION_LTR);setPadding(dp(4),dp(3),dp(4),dp(3));
        LinearLayout header=new LinearLayout(context);headerBar=header;header.setGravity(Gravity.CENTER_VERTICAL);FvsUi.panel(header,FvsUi.FREEDOM);
        CvsHudButton exit=new CvsHudButton(context,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());header.addView(exit,new LayoutParams(dp(42),dp(40)));
        erase=new CvsHudButton(context,CvsHudButton.Icon.ERASE);erase.setContentDescription(text("cvs_remove"));header.addView(erase,new LayoutParams(dp(42),dp(40)));
        status=new TextView(context);status.setTextSize(13);status.setTextColor(FvsUi.TEXT);status.setGravity(Gravity.CENTER);status.setIncludeFontPadding(false);status.setMaxLines(2);FvsUi.heading(status);FvsUi.fit(status,9,13,2);header.addView(status,new LayoutParams(0,-1,1));
        reset=new CvsHudButton(context,CvsHudButton.Icon.REROLL);reset.setContentDescription(text("fvs_trial_reset"));header.addView(reset,new LayoutParams(dp(42),dp(40)));
        pause=new CvsHudButton(context,CvsHudButton.Icon.PAUSE);pause.setContentDescription(text("fvs_trial_pause"));header.addView(pause,new LayoutParams(dp(42),dp(40)));addView(header,new LayoutParams(-1,dp(44)));
        scene=new FvsTrialScene(this::refresh);scene.setAudio(audio);
        environment=button(text("fvs_trial_environment")+": "+text(scene.trial.environment.mode.key()));
        flip=button(text("fvs_trial_flip"));
        LinearLayout middle=new LinearLayout(context);middle.setBaselineAligned(false);LayoutParams mp=new LayoutParams(-1,0,1);mp.topMargin=dp(3);addView(middle,mp);
        defense=new LinearLayout(context);defense.setOrientation(VERTICAL);middle.addView(defense,new LayoutParams(dp(104),-1));
        game=new OriGramGameView(context,scene);
        erase.setOnClickListener(v->{if(!paused&&game.isRunning())scene.toggleRemove();});
        android.widget.FrameLayout field=new android.widget.FrameLayout(context);field.addView(game,new android.widget.FrameLayout.LayoutParams(-1,-1));LayoutParams fp=new LayoutParams(0,-1,1);fp.setMargins(dp(3),0,dp(3),0);middle.addView(field,fp);
        attack=new LinearLayout(context);attack.setOrientation(VERTICAL);middle.addView(attack,new LayoutParams(dp(104),-1));
        LinearLayout footer=new LinearLayout(context);footerBar=footer;footer.setGravity(Gravity.CENTER);
        LayoutParams ep=new LayoutParams(0,-1,1);ep.setMargins(dp(2),dp(2),dp(2),0);
        footer.addView(environment,ep);
        TextView hint=new TextView(context);hint.setGravity(Gravity.CENTER);hint.setTextSize(11);hint.setTextColor(FvsUi.MUTED);hint.setText(text("fvs_trial_hint"));
        footer.addView(hint,new LayoutParams(0,-1,2));
        LayoutParams flipLp=new LayoutParams(0,-1,1);flipLp.setMargins(dp(2),dp(2),dp(2),0);footer.addView(flip,flipLp);
        addView(footer,new LayoutParams(-1,dp(40)));
        environment.setOnClickListener(v->{if(!paused)chooseEnvironment();});
        flip.setOnClickListener(v->{if(!paused){scene.reset(true);rosters();game.invalidate();}});
        reset.setOnClickListener(v->{if(!paused){scene.reset(false);rosters();game.invalidate();}});
        pauseLayer=new FvsPauseLayer(context,FvsUi.FREEDOM,()->setPaused(false),()->{scene.reset(false);rosters();setPaused(false);},back);
        field.addView(pauseLayer,new android.widget.FrameLayout.LayoutParams(-1,-1));
        pause.setOnClickListener(v->setPaused(!paused));
        rosters();refresh();
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        if(headerBar!=null&&footerBar!=null){
            float d=getResources().getDisplayMetrics().density;
            float w=Math.max(0,MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight())/d;
            float h=Math.max(0,MeasureSpec.getSize(heightSpec)-getPaddingTop()-getPaddingBottom())/d;
            int side=dp(FvsLayoutMetrics.sideWidth(w,h)),head=FvsLayoutMetrics.header(h);
            defense.getLayoutParams().width=side;attack.getLayoutParams().width=side;
            headerBar.getLayoutParams().height=dp(head);
            footerBar.getLayoutParams().height=dp(FvsLayoutMetrics.footer(h));
            for(int i=0;i<headerBar.getChildCount();i++)if(headerBar.getChildAt(i)!=status)
                headerBar.getChildAt(i).getLayoutParams().height=dp(head-4);
            if(defense.getChildCount()>0)defense.getChildAt(0).getLayoutParams().height=dp(FvsLayoutMetrics.compact(h)?24:32);
            if(attack.getChildCount()>0)attack.getChildAt(0).getLayoutParams().height=dp(FvsLayoutMetrics.compact(h)?24:32);
        }
        super.onMeasure(widthSpec,heightSpec);
    }
    private void chooseEnvironment(){
        if(!(getContext() instanceof android.app.Activity))return;
        android.app.Activity activity=(android.app.Activity)getContext();
        LinearLayout options=new LinearLayout(getContext());options.setOrientation(VERTICAL);
        TextView note=new TextView(getContext());note.setText(text("fvs_trial_env_reset"));note.setTextSize(12);note.setTextColor(FvsUi.MUTED);note.setGravity(Gravity.CENTER);note.setPadding(dp(4),dp(4),dp(4),dp(8));options.addView(note,new LayoutParams(-1,-2));
        final android.app.Dialog[] dialog=new android.app.Dialog[1];
        LinearLayout row=null;int index=0;
        for(FvsEnvironment.Mode mode:FvsEnvironment.Mode.values()){
            if(index++%2==0){row=new LinearLayout(getContext());options.addView(row,new LayoutParams(-1,dp(44)));}
            Button b=button(text(mode.key()));b.setTextSize(14);b.setSelected(mode==scene.trial.environment.mode);row.addView(b,new LayoutParams(0,-1,1));
            b.setOnClickListener(v->{
                if(dialog[0]!=null)dialog[0].dismiss();
                if(scene.trial.environment.mode==mode)return;
                scene.trial.environment.mode=mode;scene.reset(false);environment.setText(text("fvs_trial_environment")+": "+text(mode.key()));game.invalidate();
            });
        }
        dialog[0]=CvsGameDialog.content(activity,text("fvs_trial_environment"),options);
    }
    boolean dismissPause(){if(!paused)return false;setPaused(false);return true;}
    private void setPaused(boolean value){
        if(paused==value)return;paused=value;togglePause.run();
        pause.setIcon(value?CvsHudButton.Icon.PLAY:CvsHudButton.Icon.PAUSE);
        pause.setContentDescription(text(value?"fvs_trial_resume":"fvs_trial_pause"));
        environment.setEnabled(!value);flip.setEnabled(!value);reset.setEnabled(!value);erase.setEnabled(!value);
        if(value)pauseLayer.show();else pauseLayer.hide();modeGlow.setTint(value?0:scene.modeTint());
    }
    private Button button(String value){Button b=new Button(getContext());FvsUi.action(b,FvsUi.FREEDOM);b.setText(value);b.setTextSize(11);b.setPadding(dp(2),0,dp(2),0);b.setMinimumHeight(0);b.setMinHeight(0);return b;}
    private void rosters(){
        populate(defense,scene.trial.defenders,FvsUnit.Role.DEFENSE);
        populate(attack,scene.trial.attackers(),FvsUnit.Role.ATTACK);
    }
    private void populate(LinearLayout panel,FvsUnit.Faction faction,FvsUnit.Role role){
        panel.removeAllViews();FvsUi.panel(panel,FvsUi.accent(faction));panel.setPadding(dp(3),dp(3),dp(3),dp(3));
        TextView heading=new TextView(getContext());heading.setTextColor(FvsUi.accent(faction));heading.setTextSize(12);heading.setIncludeFontPadding(false);heading.setGravity(Gravity.CENTER);
        FvsUi.fit(heading,9,12,2);heading.setText(text(faction==FvsUnit.Faction.FREEDOM?"fvs_freedom":"fvs_safety")+"\n"+text(role==FvsUnit.Role.DEFENSE?"fvs_defense":"fvs_attack"));panel.addView(heading,new LayoutParams(-1,dp(32)));
        FvsUnit[] roster=FvsTrial.roster(faction);
        for(int i=0;i<roster.length;i+=2){
            LinearLayout row=new LinearLayout(getContext());row.setBaselineAligned(false);
            panel.addView(row,new LayoutParams(-1,0,1));
            for(int j=i;j<Math.min(roster.length,i+2);j++){
                FvsUnit unit=roster[j];
                FvsModelCard card=new FvsModelCard(getContext(),unit,role,-1,false);
                LayoutParams lp=new LayoutParams(0,-1,1);lp.setMargins(dp(1),dp(1),dp(1),dp(1));row.addView(card,lp);
                card.setOnClickListener(v->{if(paused)return;scene.select(unit,role);game.invalidate();});
            }
        }
    }
    private void syncSelection(LinearLayout panel){
        for(int i=1;i<panel.getChildCount();i++){
            LinearLayout row=(LinearLayout)panel.getChildAt(i);
            for(int j=0;j<row.getChildCount();j++){FvsModelCard card=(FvsModelCard)row.getChildAt(j);card.setSelected(scene.isSelected(card.unit,card.role));}
        }
    }
    private void refresh(){modeGlow.setTint(paused?0:scene.modeTint());erase.setSelected(scene.isRemoving());syncSelection(defense);syncSelection(attack);String value=text(scene.trial.environment.blizzard>0?"fvs_env_blizzard":"fvs_trial_title")+"\n"+text("pvs_breach")+" "+scene.trial.breaches+" · "+text("fvs_trial_defeated")+" "+scene.trial.defeated;if(!value.contentEquals(status.getText()))status.setText(value);}
}
