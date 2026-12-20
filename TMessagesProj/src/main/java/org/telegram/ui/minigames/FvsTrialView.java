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
        pause=button(text("fvs_trial_pause"));header.addView(pause,new LayoutParams(dp(78),dp(40)));addView(header,new LayoutParams(-1,dp(40)));
        scene=new FvsTrialScene(this::refresh);
        Button environment=button(text(scene.trial.environment.mode.key()));
        header.addView(environment,1,new LayoutParams(dp(82),dp(38)));
        LinearLayout middle=new LinearLayout(context);middle.setBaselineAligned(false);addView(middle,new LayoutParams(-1,0,1));
        defense=new LinearLayout(context);defense.setOrientation(VERTICAL);middle.addView(defense,new LayoutParams(dp(84),-1));
        game=new OriGramGameView(context,scene);middle.addView(game,new LayoutParams(0,-1,1));
        attack=new LinearLayout(context);attack.setOrientation(VERTICAL);middle.addView(attack,new LayoutParams(dp(84),-1));
        environment.setOnClickListener(v->{
            FvsEnvironment.Mode[] modes=FvsEnvironment.Mode.values();
            scene.trial.environment.mode=modes[(scene.trial.environment.mode.ordinal()+1)%modes.length];
            scene.reset(false);clearCards(defense);clearCards(attack);environment.setText(text(scene.trial.environment.mode.key()));game.invalidate();
        });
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
        heading.setText(text(faction==FvsUnit.Faction.FREEDOM?"fvs_freedom":"fvs_safety")+"\n"+text(role==FvsUnit.Role.DEFENSE?"fvs_defense":"fvs_attack"));panel.addView(heading,new LayoutParams(-1,dp(32)));
        FvsUnit[] roster=FvsTrial.roster(faction);
        for(int i=0;i<roster.length;i+=2){
            LinearLayout row=new LinearLayout(getContext());row.setBaselineAligned(false);
            panel.addView(row,new LayoutParams(-1,0,1));
            for(int j=i;j<Math.min(roster.length,i+2);j++){
                FvsUnit unit=roster[j];
                ModelCard card=new ModelCard(getContext(),unit,role);
                LayoutParams lp=new LayoutParams(0,-1,1);lp.setMargins(dp(1),dp(1),dp(1),dp(1));row.addView(card,lp);
                card.setOnClickListener(v->{clearCards(defense);clearCards(attack);card.setSelected(true);card.invalidate();scene.select(unit,role);game.invalidate();});
            }
        }
    }
    private void clearCards(LinearLayout panel){
        for(int i=1;i<panel.getChildCount();i++){
            LinearLayout row=(LinearLayout)panel.getChildAt(i);
            for(int j=0;j<row.getChildCount();j++){View card=row.getChildAt(j);card.setSelected(false);card.invalidate();}
        }
    }
    private final class ModelCard extends View {
        private final FvsUnit unit;
        private final FvsUnit.Role role;
        private final FvsUnitArt art=new FvsUnitArt();
        private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
        ModelCard(Context c,FvsUnit unit,FvsUnit.Role role){
            super(c);this.unit=unit;this.role=role;setClickable(true);setFocusable(true);
            setContentDescription(text(unit.key("name"))+" · "+text(role==FvsUnit.Role.DEFENSE?"fvs_defense":"fvs_attack"));
            setOnLongClickListener(v->{android.widget.Toast.makeText(c,text(unit.key("name")),android.widget.Toast.LENGTH_SHORT).show();return true;});
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            brush.setColor(isSelected()?0xff496a60:0xff222d32);c.drawRoundRect(0,0,w,h,dp(5),dp(5),brush);
            float scale=Math.min((w-dp(4))/146f,(h-dp(4))/142f);
            art.draw(c,unit,role,w*.5f,h-dp(2),scale,0,FvsMotion.Clip.IDLE,0);
            if(isSelected()){
                brush.setColor(0xffa4e0b7);brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(dp(1));
                c.drawRoundRect(dp(1),dp(1),w-dp(1),h-dp(1),dp(5),dp(5),brush);brush.setStyle(Paint.Style.FILL);
            }
        }
    }
    private void refresh(){status.setText(text(scene.trial.environment.blizzard>0?"fvs_env_blizzard":"fvs_trial_title")+" · "+text("pvs_breach")+" "+scene.trial.breaches+" · "+text("fvs_trial_defeated")+" "+scene.trial.defeated);}
}
