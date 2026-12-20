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
    private final Button flip;
    private final CvsHudButton pause,erase;
    private final FvsModeGlow modeGlow;
    private final FvsPauseLayer pauseLayer;
    private final Runnable togglePause;
    private boolean paused;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsTrialView(Context context,Runnable back,Runnable togglePause,CvsAudio audio,FvsModeGlow modeGlow){
        super(context);this.modeGlow=modeGlow;this.togglePause=togglePause;setOrientation(VERTICAL);setBackgroundColor(FvsUi.BG);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);FvsUi.panel(header,FvsUi.FREEDOM);
        CvsHudButton exit=new CvsHudButton(context,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());header.addView(exit,new LayoutParams(dp(42),dp(40)));
        status=new TextView(context);status.setTextSize(13);status.setTextColor(0xffe6edf0);status.setGravity(Gravity.CENTER);FvsUi.heading(status);header.addView(status,new LayoutParams(0,-2,1));
        flip=button(text("fvs_trial_flip"));header.addView(flip,new LayoutParams(dp(98),dp(40)));
        Button reset=button(text("fvs_trial_reset"));header.addView(reset,new LayoutParams(dp(78),dp(40)));
        erase=new CvsHudButton(context,CvsHudButton.Icon.ERASE);erase.setContentDescription(text("cvs_remove"));header.addView(erase,new LayoutParams(dp(42),dp(40)));
        pause=new CvsHudButton(context,CvsHudButton.Icon.PAUSE);pause.setContentDescription(text("fvs_trial_pause"));header.addView(pause,new LayoutParams(dp(42),dp(40)));addView(header,new LayoutParams(-1,dp(40)));
        scene=new FvsTrialScene(this::refresh);scene.setAudio(audio);
        Button environment=button(text(scene.trial.environment.mode.key()));
        header.addView(environment,1,new LayoutParams(dp(82),dp(38)));
        LinearLayout middle=new LinearLayout(context);middle.setBaselineAligned(false);addView(middle,new LayoutParams(-1,0,1));
        defense=new LinearLayout(context);defense.setOrientation(VERTICAL);middle.addView(defense,new LayoutParams(dp(84),-1));
        game=new OriGramGameView(context,scene);
        erase.setOnClickListener(v->{if(!paused&&game.isRunning())scene.toggleRemove();});
        android.widget.FrameLayout field=new android.widget.FrameLayout(context);field.addView(game,new android.widget.FrameLayout.LayoutParams(-1,-1));middle.addView(field,new LayoutParams(0,-1,1));
        attack=new LinearLayout(context);attack.setOrientation(VERTICAL);middle.addView(attack,new LayoutParams(dp(84),-1));
        environment.setOnClickListener(v->{
            FvsEnvironment.Mode[] modes=FvsEnvironment.Mode.values();
            scene.trial.environment.mode=modes[(scene.trial.environment.mode.ordinal()+1)%modes.length];
            scene.reset(false);clearCards(defense);clearCards(attack);environment.setText(text(scene.trial.environment.mode.key()));game.invalidate();
        });
        flip.setOnClickListener(v->{scene.reset(true);rosters();game.invalidate();});
        reset.setOnClickListener(v->{scene.reset(false);rosters();game.invalidate();});
        pauseLayer=new FvsPauseLayer(context,FvsUi.FREEDOM,()->setPaused(false),()->{scene.reset(false);rosters();setPaused(false);},back);
        field.addView(pauseLayer,new android.widget.FrameLayout.LayoutParams(-1,-1));
        pause.setOnClickListener(v->setPaused(!paused));
        rosters();refresh();
    }
    boolean dismissPause(){if(!paused)return false;setPaused(false);return true;}
    private void setPaused(boolean value){
        if(paused==value)return;paused=value;togglePause.run();
        pause.setIcon(value?CvsHudButton.Icon.PLAY:CvsHudButton.Icon.PAUSE);
        pause.setContentDescription(text(value?"fvs_trial_resume":"fvs_trial_pause"));
        if(value)pauseLayer.show();else pauseLayer.hide();modeGlow.setTint(value?0:scene.modeTint());
    }
    private Button button(String value){Button b=new Button(getContext());FvsUi.action(b,FvsUi.FREEDOM);b.setText(value);b.setTextSize(11);b.setPadding(dp(2),0,dp(2),0);b.setMinimumHeight(0);b.setMinHeight(0);return b;}
    private void rosters(){
        populate(defense,scene.trial.defenders,FvsUnit.Role.DEFENSE);
        populate(attack,scene.trial.attackers(),FvsUnit.Role.ATTACK);
    }
    private void populate(LinearLayout panel,FvsUnit.Faction faction,FvsUnit.Role role){
        panel.removeAllViews();FvsUi.panel(panel,FvsUi.accent(faction));panel.setPadding(dp(3),dp(3),dp(3),dp(3));
        TextView heading=new TextView(getContext());heading.setTextColor(FvsUi.accent(faction));heading.setTextSize(12);heading.setGravity(Gravity.CENTER);
        heading.setText(text(faction==FvsUnit.Faction.FREEDOM?"fvs_freedom":"fvs_safety")+"\n"+text(role==FvsUnit.Role.DEFENSE?"fvs_defense":"fvs_attack"));panel.addView(heading,new LayoutParams(-1,dp(32)));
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
    private void clearCards(LinearLayout panel){
        for(int i=1;i<panel.getChildCount();i++){
            LinearLayout row=(LinearLayout)panel.getChildAt(i);
            for(int j=0;j<row.getChildCount();j++){View card=row.getChildAt(j);card.setSelected(false);card.invalidate();}
        }
    }
    private void syncSelection(LinearLayout panel){
        for(int i=1;i<panel.getChildCount();i++){
            LinearLayout row=(LinearLayout)panel.getChildAt(i);
            for(int j=0;j<row.getChildCount();j++){FvsModelCard card=(FvsModelCard)row.getChildAt(j);card.setSelected(scene.isSelected(card.unit,card.role));}
        }
    }
    private void refresh(){modeGlow.setTint(paused?0:scene.modeTint());erase.setSelected(scene.isRemoving());syncSelection(defense);syncSelection(attack);status.setText(text(scene.trial.environment.blizzard>0?"fvs_env_blizzard":"fvs_trial_title")+" · "+text("pvs_breach")+" "+scene.trial.breaches+" · "+text("fvs_trial_defeated")+" "+scene.trial.defeated);}
}
