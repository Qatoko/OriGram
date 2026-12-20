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
    private LinearLayout headerBar,bodyRow;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsCampaignView(Context c,CvsRoute route,Runnable back,Runnable restart,Runnable togglePause,CvsAudio audio,FvsUnit[] chosen,java.util.function.Consumer<Boolean> outcome,FvsModeGlow modeGlow){
        super(c);this.modeGlow=modeGlow;this.togglePause=togglePause;this.outcome=outcome;setOrientation(VERTICAL);setBackgroundColor(FvsUi.BG);setLayoutDirection(LAYOUT_DIRECTION_LTR);setPadding(dp(4),dp(3),dp(4),dp(3));
        battle=new FvsCampaignBattle(FvsUnit.faction(route),FvsUnit.role(route),chosen);
        LinearLayout header=new LinearLayout(c);headerBar=header;header.setGravity(Gravity.CENTER_VERTICAL);FvsUi.panel(header,FvsUi.accent(battle.faction));
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());header.addView(exit,new LayoutParams(dp(42),dp(40)));
        hud=new FvsBattleHud(c,battle);
        CvsHudButton reset=new CvsHudButton(c,CvsHudButton.Icon.REROLL);reset.setContentDescription(text("fvs_trial_reset"));reset.setOnClickListener(v->restart.run());
        erase=new CvsHudButton(c,CvsHudButton.Icon.ERASE);erase.setContentDescription(text("cvs_remove"));header.addView(erase,new LayoutParams(dp(42),dp(40)));header.addView(hud,new LayoutParams(0,-1,1));header.addView(reset,new LayoutParams(dp(42),dp(40)));
        pause=new CvsHudButton(c,CvsHudButton.Icon.PAUSE);pause.setContentDescription(text("fvs_trial_pause"));
        pause.setOnClickListener(v->{if(!battle.ended)setPaused(!paused);});
        header.addView(pause,new LayoutParams(dp(42),dp(38)));addView(header,new LayoutParams(-1,dp(44)));
        LinearLayout middle=new LinearLayout(c);bodyRow=middle;middle.setBaselineAligned(false);LayoutParams mp=new LayoutParams(-1,0,1);mp.topMargin=dp(3);addView(middle,mp);
        scene=new FvsTrialScene(battle,this::refresh);scene.setAudio(audio);game=new OriGramGameView(c,scene);
        erase.setOnClickListener(v->{if(!paused&&!battle.ended&&game.isRunning())scene.toggleRemove();});
        LinearLayout roster=new LinearLayout(c);roster.setOrientation(VERTICAL);FvsUi.panel(roster,FvsUi.accent(battle.faction));roster.setPadding(dp(3),dp(3),dp(3),dp(3));
        cards=new FvsModelCard[battle.deck.length];
        for(int i=0;i<cards.length;i+=2){
            LinearLayout row=new LinearLayout(c);row.setBaselineAligned(false);roster.addView(row,new LayoutParams(-1,0,1));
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
            deposit=button(c,"+25 ★");deposit.setContentDescription(text("fvs_bank_deposit"));economy.addView(deposit,new LayoutParams(-1,dp(38)));
            bankAction=button(c,"×2");FvsUi.primary(bankAction,FvsUi.accent(battle.faction));economy.addView(bankAction,new LayoutParams(-1,dp(48)));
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
        middle.addView(defense?roster:economy,new LayoutParams(dp(104),-1));
        field=new android.widget.FrameLayout(c);field.addView(game,new android.widget.FrameLayout.LayoutParams(-1,-1));
        pauseLayer=new FvsPauseLayer(c,FvsUi.accent(battle.faction),()->setPaused(false),restart,back);
        field.addView(pauseLayer,new android.widget.FrameLayout.LayoutParams(-1,-1));
        LayoutParams fp=new LayoutParams(0,-1,1);fp.setMargins(dp(3),0,dp(3),0);middle.addView(field,fp);
        middle.addView(defense?economy:roster,new LayoutParams(dp(104),-1));
        refresh();
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        if(headerBar!=null&&bodyRow!=null&&bodyRow.getChildCount()==3){
            float d=getResources().getDisplayMetrics().density;
            float w=Math.max(0,MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight())/d;
            float h=Math.max(0,MeasureSpec.getSize(heightSpec)-getPaddingTop()-getPaddingBottom())/d;
            int side=dp(FvsLayoutMetrics.sideWidth(w,h));
            bodyRow.getChildAt(0).getLayoutParams().width=side;
            bodyRow.getChildAt(2).getLayoutParams().width=side;
            int head=FvsLayoutMetrics.header(h);
            headerBar.getLayoutParams().height=dp(head);
            for(int i=0;i<headerBar.getChildCount();i++)if(headerBar.getChildAt(i)!=hud)
                headerBar.getChildAt(i).getLayoutParams().height=dp(head-4);
            if(deposit!=null){
                deposit.getLayoutParams().height=dp(FvsLayoutMetrics.bankButton(h,false));
                bankAction.getLayoutParams().height=dp(FvsLayoutMetrics.bankButton(h,true));
            }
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
            String info=text("fvs_star_bank")+"\n"+(b.ready()?b.payout()+" ★":b.principal()+" / "+CvsStarBank.CAPACITY)+"\n"+(b.processing()?(int)Math.ceil(b.remaining())+" "+text("fvs_seconds_short"):b.ready()?text("fvs_bank_auto"):"×2");if(!info.contentEquals(bankInfo.getText()))bankInfo.setText(info);
            deposit.setEnabled(!battle.ended&&b.canDeposit(battle.wallet));
            bankInfo.setTextColor(b.burst()>0?0xffffedaa:b.processing()?0xffd0b77a:0xffe4c67f);
            String action=text(b.ready()?"fvs_bank_auto":b.processing()?"fvs_bank_wait":"fvs_bank_start");if(!action.contentEquals(bankAction.getText()))bankAction.setText(action);
            bankAction.setEnabled(!battle.ended&&b.canStart());
        }
        if(lever!=null)lever.refresh();
    }
}
