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
    private final java.util.function.Consumer<Boolean> outcome;
    private boolean resultShown;
    private final Button deposit,bankAction;
    private final CvsHudButton pause,erase;
    private final FvsModeGlow modeGlow;
    private final FvsPauseLayer pauseLayer;
    private final CvsWifiReservoirView lever;
    private final FvsModelCard[] cards;
    private final Runnable togglePause;
    private boolean paused;
    private LinearLayout headerBar,toolsRow;
    private FvsBattleRack rack;
    private LinearLayout economyPanel;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsCampaignView(Context c,CvsRoute route,Runnable back,Runnable restart,Runnable togglePause,CvsAudio audio,FvsUnit[] chosen,java.util.function.Consumer<Boolean> outcome,FvsModeGlow modeGlow){
        this(c,route,back,restart,togglePause,audio,chosen,outcome,modeGlow,null);
    }
    FvsCampaignView(Context c,CvsRoute route,Runnable back,Runnable restart,Runnable togglePause,CvsAudio audio,FvsUnit[] chosen,java.util.function.Consumer<Boolean> outcome,FvsModeGlow modeGlow,FvsWalletStore store){
        super(c);this.modeGlow=modeGlow;this.togglePause=togglePause;this.outcome=outcome;setOrientation(VERTICAL);setBackgroundColor(FvsUi.BG);setLayoutDirection(LAYOUT_DIRECTION_LTR);setPadding(0,0,0,0);
        battle=new FvsCampaignBattle(FvsUnit.faction(route),FvsUnit.role(route),chosen);
        if(store!=null){FvsCurrency currency=FvsCurrency.of(battle.faction);
            battle.applyRoomUpgrades(store.upgradeLevel(currency,battle.role,FvsRoomUpgrade.Kind.SUPPLY),store.upgradeLevel(currency,battle.role,FvsRoomUpgrade.Kind.RELOAD));
        }
        LinearLayout header=new LinearLayout(c);headerBar=header;header.setGravity(Gravity.CENTER_VERTICAL);header.setBackgroundColor(FvsUi.mix(FvsUi.BG,FvsUi.accent(battle.faction),.12f));
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());header.addView(exit,new LayoutParams(dp(42),dp(40)));
        hud=new FvsBattleHud(c,battle);
        CvsHudButton reset=new CvsHudButton(c,CvsHudButton.Icon.REROLL);reset.setContentDescription(text("fvs_trial_reset"));reset.setOnClickListener(v->restart.run());
        erase=new CvsHudButton(c,CvsHudButton.Icon.ERASE);erase.setContentDescription(text("cvs_remove"));header.addView(erase,new LayoutParams(dp(42),dp(40)));header.addView(hud,new LayoutParams(0,-1,1));header.addView(reset,new LayoutParams(dp(42),dp(40)));
        pause=new CvsHudButton(c,CvsHudButton.Icon.PAUSE);pause.setContentDescription(text("fvs_trial_pause"));
        pause.setOnClickListener(v->{if(!battle.ended)setPaused(!paused);});
        header.addView(pause,new LayoutParams(dp(42),dp(38)));addView(header,new LayoutParams(-1,dp(44)));
        scene=new FvsTrialScene(battle,this::refresh);scene.setAudio(audio);game=new OriGramGameView(c,scene);
        erase.setOnClickListener(v->{if(!paused&&!battle.ended&&game.isRunning())scene.toggleRemove();});
        field=new android.widget.FrameLayout(c);
        field.addView(game,new android.widget.FrameLayout.LayoutParams(-1,-1));
        pauseLayer=new FvsPauseLayer(c,FvsUi.accent(battle.faction),()->setPaused(false),restart,back);
        field.addView(pauseLayer,new android.widget.FrameLayout.LayoutParams(-1,-1));
        addView(field,new LayoutParams(-1,0,1));
        toolsRow=new LinearLayout(c);toolsRow.setOrientation(HORIZONTAL);toolsRow.setGravity(Gravity.CENTER_VERTICAL);
        toolsRow.setBackgroundColor(FvsUi.mix(FvsUi.BG,FvsUi.accent(battle.faction),.10f));
        toolsRow.setPadding(dp(2),dp(2),dp(2),dp(2));
        rack=new FvsBattleRack(c);
        cards=new FvsModelCard[battle.deck.length];
        for(int i=0;i<cards.length;i++){
            FvsModelCard card=new FvsModelCard(c,battle.deck[i],battle.role,FvsCampaignBattle.cost(battle.deck[i],battle.role),false);
            cards[i]=card;rack.addCard(card);
            card.setOnClickListener(v->{if(battle.ended||paused||!game.isRunning())return;scene.select(card.unit,battle.role);game.invalidate();});
        }
        LinearLayout economy=new LinearLayout(c);economyPanel=economy;
        economy.setOrientation(HORIZONTAL);economy.setGravity(Gravity.CENTER_VERTICAL);
        economy.setPadding(dp(2),0,dp(2),0);
        if(battle.role==FvsUnit.Role.DEFENSE){
            vessel=new FvsBattleHud.Bank(c,battle.bank);economy.addView(vessel,new LayoutParams(dp(42),-1));
            LinearLayout bankControls=new LinearLayout(c);bankControls.setOrientation(VERTICAL);bankControls.setGravity(Gravity.CENTER);
            economy.addView(bankControls,new LayoutParams(0,-1,1));
            bankInfo=label(c,10,0xffe4c67f);bankInfo.setIncludeFontPadding(false);bankInfo.setMaxLines(2);
            FvsUi.fit(bankInfo,8,10,2);bankControls.addView(bankInfo,new LayoutParams(-1,0,1));
            LinearLayout buttons=new LinearLayout(c);buttons.setOrientation(HORIZONTAL);
            bankControls.addView(buttons,new LayoutParams(-1,dp(34)));
            deposit=button(c,"+25 ★");deposit.setContentDescription(text("fvs_bank_deposit"));buttons.addView(deposit,new LayoutParams(0,-1,1));
            bankAction=button(c,"×2");FvsUi.primary(bankAction,FvsUi.accent(battle.faction));buttons.addView(bankAction,new LayoutParams(0,-1,1));
            deposit.setOnClickListener(v->{if(game.isRunning()){boolean ok=battle.deposit();if(audio!=null)audio.play(ok?CvsSoundCue.PLACE:CvsSoundCue.REJECT,1);game.feedback(ok?FvsHaptics.Kind.ACCEPT:FvsHaptics.Kind.REJECT);refresh();}});
            bankAction.setOnClickListener(v->{if(game.isRunning()){boolean ok=battle.bankAction();if(audio!=null)audio.play(ok?CvsSoundCue.SELECT:CvsSoundCue.REJECT,1);game.feedback(ok?FvsHaptics.Kind.ACCEPT:FvsHaptics.Kind.REJECT);refresh();}});
            lever=null;
        }else{
            bankInfo=null;deposit=null;bankAction=null;vessel=null;
            lever=new CvsWifiReservoirView(c,()->battle.reserve,()->battle.wallet,battle::canDrain,()->game.isRunning(),()->{boolean ok=battle.drain();if(audio!=null)audio.play(ok?CvsSoundCue.WIFI_COLLECT:CvsSoundCue.REJECT,-1);game.feedback(ok?FvsHaptics.Kind.ACCEPT:FvsHaptics.Kind.REJECT);refresh();return ok;});
            lever.setReadySignal(()->{if(audio!=null)audio.play(CvsSoundCue.STAR_READY);});
            economy.addView(lever,new LayoutParams(-1,-1));
        }
        boolean defense=battle.role==FvsUnit.Role.DEFENSE;
        if(defense){
            toolsRow.addView(rack,new LayoutParams(0,-1,1));toolsRow.addView(economy,new LayoutParams(dp(190),-1));
        }else{
            toolsRow.addView(economy,new LayoutParams(dp(224),-1));toolsRow.addView(rack,new LayoutParams(0,-1,1));
        }
        addView(toolsRow,new LayoutParams(-1,dp(76)));
        refresh();
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        if(headerBar!=null&&toolsRow!=null){
            float d=getResources().getDisplayMetrics().density;
            float w=MeasureSpec.getSize(widthSpec)/d,h=MeasureSpec.getSize(heightSpec)/d;
            int head=FvsLayoutMetrics.battleHeader(h),height=FvsLayoutMetrics.battleRackHeight(h);
            headerBar.getLayoutParams().height=dp(head);
            for(int i=0;i<headerBar.getChildCount();i++)if(headerBar.getChildAt(i)!=hud)
                headerBar.getChildAt(i).getLayoutParams().height=dp(head-2);
            toolsRow.getLayoutParams().height=dp(height);
            economyPanel.getLayoutParams().width=dp(FvsLayoutMetrics.battleEconomyWidth(w,battle.role==FvsUnit.Role.ATTACK));
            rack.cardWidth(dp(FvsLayoutMetrics.battleCardWidth(height)));
        }
        super.onMeasure(widthSpec,heightSpec);
    }
    FvsCampaignBattle battleState(){return battle;}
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
        if(battle.ended){
            if(!resultShown){resultShown=true;outcome.accept(battle.won);}
            return;
        }
        for(FvsModelCard c:cards){c.setSelected(scene.isSelected(c.unit,c.role));c.availability(battle.canBuy(c.unit),battle.cooldown[c.unit.ordinal()]/(battle.isProducer(c.unit)?2f:3.5f),battle.cooldown[c.unit.ordinal()],battle.trial.clock);}
        if(bankInfo!=null){
            CvsStarBank b=battle.bank;vessel.invalidate();
            String info=(b.ready()?b.payout()+" ★":b.principal()+" / "+CvsStarBank.CAPACITY)+"\n"+(b.processing()?(int)Math.ceil(b.remaining())+" "+text("fvs_seconds_short"):b.ready()?text("fvs_bank_auto"):"×2");if(!info.contentEquals(bankInfo.getText()))bankInfo.setText(info);
            deposit.setEnabled(!battle.ended&&b.canDeposit(battle.wallet));
            bankInfo.setTextColor(b.burst()>0?0xffffedaa:b.processing()?0xffd0b77a:0xffe4c67f);
            String action=text(b.ready()?"fvs_bank_auto":b.processing()?"fvs_bank_wait":"fvs_bank_start");if(!action.contentEquals(bankAction.getText()))bankAction.setText(action);
            bankAction.setEnabled(!battle.ended&&b.canStart());
        }
        if(lever!=null)lever.refresh();
    }
}
