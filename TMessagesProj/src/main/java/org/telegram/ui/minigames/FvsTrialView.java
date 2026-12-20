package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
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
    private final Button flip,pause;
    private final Runnable togglePause;
    private boolean paused;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsTrialView(Context context,Runnable back,Runnable togglePause){
        super(context);this.togglePause=togglePause;setOrientation(VERTICAL);setBackgroundColor(0xff14191e);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);
        CvsHudButton exit=new CvsHudButton(context,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());header.addView(exit,new LayoutParams(dp(42),dp(40)));
        status=new TextView(context);status.setTextSize(13);status.setTextColor(0xffe6edf0);status.setGravity(Gravity.CENTER);header.addView(status,new LayoutParams(0,-2,1));
        flip=button(text("fvs_trial_flip"));header.addView(flip,new LayoutParams(dp(98),dp(40)));
        Button reset=button(text("fvs_trial_reset"));header.addView(reset,new LayoutParams(dp(78),dp(40)));
        pause=button(text("fvs_trial_pause"));header.addView(pause,new LayoutParams(dp(78),dp(40)));addView(header,new LayoutParams(-1,dp(44)));
        scene=new FvsTrialScene(this::refresh);
        LinearLayout middle=new LinearLayout(context);middle.setBaselineAligned(false);addView(middle,new LayoutParams(-1,0,1));
        defense=new LinearLayout(context);defense.setOrientation(VERTICAL);middle.addView(defense,new LayoutParams(dp(100),-1));
        game=new OriGramGameView(context,scene);middle.addView(game,new LayoutParams(0,-1,1));
        attack=new LinearLayout(context);attack.setOrientation(VERTICAL);middle.addView(attack,new LayoutParams(dp(100),-1));
        flip.setOnClickListener(v->{scene.reset(true);rosters();game.invalidate();});
        reset.setOnClickListener(v->{scene.reset(false);rosters();game.invalidate();});
        pause.setOnClickListener(v->{paused=!paused;pause.setText(text(paused?"fvs_trial_resume":"fvs_trial_pause"));togglePause.run();});
        rosters();refresh();
    }
    private Button button(String value){Button b=new Button(getContext());CvsHudButton.styleText(b);b.setText(value);b.setTextSize(11);b.setPadding(dp(2),0,dp(2),0);b.setMinimumHeight(0);b.setMinHeight(0);return b;}
    private void rosters(){
        populate(defense,scene.trial.defenders,FvsUnit.Role.DEFENSE);
        populate(attack,scene.trial.attackers(),FvsUnit.Role.ATTACK);
    }
    private void populate(LinearLayout panel,FvsUnit.Faction faction,FvsUnit.Role role){
        panel.removeAllViews();
        TextView heading=new TextView(getContext());heading.setTextColor(0xffb3c9c7);heading.setTextSize(12);heading.setGravity(Gravity.CENTER);
        heading.setText(text(faction==FvsUnit.Faction.FREEDOM?"fvs_freedom":"fvs_safety")+"\n"+text(role==FvsUnit.Role.DEFENSE?"fvs_defense":"fvs_attack"));panel.addView(heading,new LayoutParams(-1,dp(40)));
        for(FvsUnit unit:FvsTrial.roster(faction)){
            Button b=button(text(unit.key("name")));panel.addView(b,new LayoutParams(-1,0,1));
            b.setOnClickListener(v->{for(int i=1;i<defense.getChildCount();i++)defense.getChildAt(i).setSelected(false);for(int i=1;i<attack.getChildCount();i++)attack.getChildAt(i).setSelected(false);
                b.setSelected(true);scene.select(unit,role);game.invalidate();});
        }
    }
    private void refresh(){status.setText(text("fvs_trial_title")+" · "+text("pvs_breach")+" "+scene.trial.breaches+" · "+text("fvs_trial_defeated")+" "+scene.trial.defeated);}
}
