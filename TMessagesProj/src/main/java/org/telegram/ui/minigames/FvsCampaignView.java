package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Pilot campaign screen. Only the player's side has purchasable model cards. */
final class FvsCampaignView extends LinearLayout {
    final OriGramGameView game;
    private FvsCampaignBattle battle;
    private FvsTrialScene scene;
    private final TextView bankInfo;
    private final FvsBattleHud hud;
    private final FvsBattleHud.Bank vessel;
    private final android.widget.FrameLayout field;
    private final LinearLayout result;
    private final TextView resultTitle;
    private final Button deposit,bankAction;
    private final CvsHudButton pause,erase;
    private final FvsModeGlow modeGlow=new FvsModeGlow();
    private final FvsPauseLayer pauseLayer;
    private final CvsWifiReservoirView lever;
    private final FvsModelCard[] cards;
    private final Runnable togglePause;
    private boolean paused;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsCampaignView(Context c,CvsRoute route,Runnable back,Runnable restart,Runnable togglePause,CvsAudio audio,FvsUnit[] chosen){
        super(c);this.togglePause=togglePause;setOrientation(VERTICAL);setBackgroundColor(FvsUi.BG);setLayoutDirection(LAYOUT_DIRECTION_LTR);setForeground(modeGlow);
        battle=new FvsCampaignBattle(FvsUnit.faction(route),FvsUnit.role(route),chosen);
        LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);FvsUi.panel(header,FvsUi.accent(battle.faction));
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());header.addView(exit,new LayoutParams(dp(42),dp(40)));
        hud=new FvsBattleHud(c,battle);header.addView(hud,new LayoutParams(0,-1,1));
        CvsHudButton reset=new CvsHudButton(c,CvsHudButton.Icon.REROLL);reset.setContentDescription(text("fvs_trial_reset"));reset.setOnClickListener(v->restart.run());header.addView(reset,new LayoutParams(dp(42),dp(40)));
        erase=new CvsHudButton(c,CvsHudButton.Icon.ERASE);erase.setContentDescription(text("cvs_remove"));header.addView(erase,new LayoutParams(dp(42),dp(40)));
        pause=new CvsHudButton(c,CvsHudButton.Icon.PAUSE);pause.setContentDescription(text("fvs_trial_pause"));
        pause.setOnClickListener(v->{if(!battle.ended)setPaused(!paused);});
        header.addView(pause,new LayoutParams(dp(42),dp(38)));addView(header,new LayoutParams(-1,dp(42)));
        LinearLayout middle=new LinearLayout(c);middle.setBaselineAligned(false);addView(middle,new LayoutParams(-1,0,1));
        scene=new FvsTrialScene(battle,this::refresh);scene.setAudio(audio);game=new OriGramGameView(c,scene);
        erase.setOnClickListener(v->{if(!paused&&!battle.ended&&game.isRunning())scene.toggleRemove();});
        LinearLayout roster=new LinearLayout(c);roster.setOrientation(VERTICAL);FvsUi.panel(roster,FvsUi.accent(battle.faction));roster.setPadding(dp(3),dp(3),dp(3),dp(3));
        cards=new FvsModelCard[battle.deck.length];
        for(int i=0;i<cards.length;i+=2){
            LinearLayout row=new LinearLayout(c);roster.addView(row,new LayoutParams(-1,0,1));
            for(int j=i;j<Math.min(i+2,cards.length);j++){
                FvsModelCard card=new FvsModelCard(c,battle.deck[j],battle.role,FvsCampaignBattle.cost(battle.deck[j],battle.role),false);cards[j]=card;
                LayoutParams cp=new LayoutParams(0,-1,1);cp.setMargins(dp(1),dp(1),dp(1),dp(1));row.addView(card,cp);
                card.setOnClickListener(v->{if(battle.ended||paused)return;scene.select(card.unit,battle.role);game.invalidate();});
            }
        }
        LinearLayout economy=new LinearLayout(c);economy.setOrientation(VERTICAL);economy.setGravity(Gravity.CENTER);FvsUi.panel(economy,FvsUi.accent(battle.faction));economy.setPadding(dp(3),dp(3),dp(3),dp(3));
        if(battle.role==FvsUnit.Role.DEFENSE){
            bankInfo=label(c,11,0xffe4c67f);economy.addView(bankInfo,new LayoutParams(-1,-2));
            vessel=new FvsBattleHud.Bank(c,battle.bank);economy.addView(vessel,new LayoutParams(-1,0,1));
            deposit=button(c,"+25 ★");economy.addView(deposit,new LayoutParams(-1,dp(38)));
            bankAction=button(c,"×2");economy.addView(bankAction,new LayoutParams(-1,dp(48)));
            deposit.setOnClickListener(v->{if(game.isRunning()){boolean ok=battle.deposit();if(audio!=null)audio.play(ok?CvsSoundCue.PLACE:CvsSoundCue.REJECT);refresh();}});
            bankAction.setOnClickListener(v->{if(game.isRunning()){boolean ok=battle.bankAction();if(audio!=null)audio.play(ok?CvsSoundCue.SELECT:CvsSoundCue.REJECT);refresh();}});
            lever=null;
        }else{
            bankInfo=null;deposit=null;bankAction=null;vessel=null;
            lever=new CvsWifiReservoirView(c,()->battle.reserve,()->battle.wallet,battle::canDrain,()->game.isRunning(),()->{boolean ok=battle.drain();if(audio!=null)audio.play(ok?CvsSoundCue.WIFI_COLLECT:CvsSoundCue.REJECT);refresh();return ok;});
            lever.setReadySignal(()->{if(audio!=null)audio.play(CvsSoundCue.STAR_READY);});
            economy.addView(lever,new LayoutParams(-1,-1));
        }
        boolean defense=battle.role==FvsUnit.Role.DEFENSE;
        middle.addView(defense?roster:economy,new LayoutParams(dp(defense?100:75),-1));
        field=new android.widget.FrameLayout(c);field.addView(game,new android.widget.FrameLayout.LayoutParams(-1,-1));
        result=new LinearLayout(c);result.setOrientation(VERTICAL);result.setGravity(Gravity.CENTER);result.setPadding(dp(12),dp(10),dp(12),dp(10));FvsUi.panel(result,FvsUi.accent(battle.faction));
        resultTitle=label(c,22,FvsUi.TEXT);FvsUi.heading(resultTitle);result.addView(resultTitle,new LayoutParams(-1,-2));
        LinearLayout choices=new LinearLayout(c);
        Button retry=button(c,text("fvs_trial_reset"));retry.setOnClickListener(v->restart.run());choices.addView(retry,new LayoutParams(0,dp(44),1));
        Button leave=button(c,text("cvs_menu_back"));leave.setOnClickListener(v->back.run());choices.addView(leave,new LayoutParams(0,dp(44),1));
        result.addView(choices,new LayoutParams(-1,-2));result.setVisibility(GONE);result.setClickable(true);
        android.widget.FrameLayout.LayoutParams resultParams=new android.widget.FrameLayout.LayoutParams(dp(232),-2,Gravity.CENTER);field.addView(result,resultParams);
        pauseLayer=new FvsPauseLayer(c,FvsUi.accent(battle.faction),()->setPaused(false),restart,back);
        field.addView(pauseLayer,new android.widget.FrameLayout.LayoutParams(-1,-1));
        middle.addView(field,new LayoutParams(0,-1,1));
        middle.addView(defense?economy:roster,new LayoutParams(dp(defense?75:100),-1));
        refresh();
    }
    boolean dismissPause(){if(!paused)return false;setPaused(false);return true;}
    private void setPaused(boolean value){
        if(paused==value)return;paused=value;togglePause.run();
        pause.setIcon(value?CvsHudButton.Icon.PLAY:CvsHudButton.Icon.PAUSE);
        pause.setContentDescription(text(value?"fvs_trial_resume":"fvs_trial_pause"));
        if(value)pauseLayer.show();else pauseLayer.hide();modeGlow.setTint(value?0:scene.modeTint());
    }
    private Button button(Context c,String title){Button b=new Button(c);FvsUi.action(b,FvsUi.accent(battle.faction));b.setText(title);b.setTextSize(11);b.setPadding(dp(2),0,dp(2),0);b.setMinHeight(0);b.setMinimumHeight(0);return b;}
    private TextView label(Context c,int size,int tint){TextView v=new TextView(c);v.setTextSize(size);v.setTextColor(tint);v.setGravity(Gravity.CENTER);return v;}
    private void refresh(){
        modeGlow.setTint(paused||battle.ended?0:scene.modeTint());erase.setSelected(scene.isRemoving());
        hud.refresh();
        if(battle.ended&&result.getVisibility()!=VISIBLE){
            resultTitle.setText(text(battle.won?"fvs_pilot_win":"fvs_pilot_loss"));resultTitle.setTextColor(battle.won?FvsUi.accent(battle.faction):0xffe89b90);
            result.setVisibility(VISIBLE);game.setRunning(false);result.setAlpha(0);result.setScaleX(.94f);result.setScaleY(.94f);
            result.animate().alpha(1).scaleX(1).scaleY(1).setDuration(180).start();
        }
        for(FvsModelCard c:cards){c.setSelected(scene.isSelected(c.unit,c.role));c.availability(battle.canBuy(c.unit),battle.cooldown[c.unit.ordinal()]/(battle.isProducer(c.unit)?2f:3.5f),battle.cooldown[c.unit.ordinal()],battle.trial.clock);}
        if(bankInfo!=null){
            CvsStarBank b=battle.bank;vessel.invalidate();
            bankInfo.setText(text("fvs_star_bank")+"\n"+(b.ready()?b.payout()+" ★":b.principal()+"/1000")+"\n"+(b.processing()?(int)Math.ceil(b.remaining())+" s":"×2"));
            deposit.setEnabled(!battle.ended&&b.canDeposit(battle.wallet));
            bankInfo.setTextColor(b.burst()>0?0xffffedaa:b.processing()?0xffd0b77a:0xffe4c67f);
            bankAction.setText(text(b.ready()?"fvs_bank_scatter":b.processing()?"fvs_bank_wait":"fvs_bank_start"));
            bankAction.setEnabled(!battle.ended&&b.canStart());
        }
        if(lever!=null)lever.refresh();
    }
}
