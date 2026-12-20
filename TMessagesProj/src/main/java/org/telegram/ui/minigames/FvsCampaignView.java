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
    private final TextView status,bankInfo;
    private final Button deposit,bankAction,pause;
    private final CvsWifiReservoirView lever;
    private final Card[] cards;
    private final Runnable togglePause;
    private boolean paused;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsCampaignView(Context c,CvsRoute route,Runnable back,Runnable restart,Runnable togglePause){
        super(c);this.togglePause=togglePause;setOrientation(VERTICAL);setBackgroundColor(0xff14191e);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        battle=new FvsCampaignBattle(FvsUnit.faction(route),FvsUnit.role(route));
        LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());header.addView(exit,new LayoutParams(dp(42),dp(40)));
        status=label(c,14,0xffe6edf0);header.addView(status,new LayoutParams(0,-2,1));
        Button reset=button(c,text("fvs_trial_reset"));reset.setOnClickListener(v->restart.run());header.addView(reset,new LayoutParams(dp(74),dp(38)));
        pause=button(c,text("fvs_trial_pause"));pause.setOnClickListener(v->{paused=!paused;pause.setText(text(paused?"fvs_trial_resume":"fvs_trial_pause"));togglePause.run();});header.addView(pause,new LayoutParams(dp(74),dp(38)));addView(header,new LayoutParams(-1,dp(40)));
        LinearLayout middle=new LinearLayout(c);middle.setBaselineAligned(false);addView(middle,new LayoutParams(-1,0,1));
        scene=new FvsTrialScene(battle,this::refresh);game=new OriGramGameView(c,scene);
        LinearLayout roster=new LinearLayout(c);roster.setOrientation(VERTICAL);
        cards=new Card[battle.deck.length];
        for(int i=0;i<cards.length;i+=2){
            LinearLayout row=new LinearLayout(c);roster.addView(row,new LayoutParams(-1,0,1));
            for(int j=i;j<Math.min(i+2,cards.length);j++){
                Card card=new Card(c,battle.deck[j]);cards[j]=card;
                LayoutParams cp=new LayoutParams(0,-1,1);cp.setMargins(dp(1),dp(1),dp(1),dp(1));row.addView(card,cp);
                card.setOnClickListener(v->{if(battle.ended)return;for(Card other:cards){other.setSelected(other==card);other.invalidate();}scene.select(card.unit,battle.role);game.invalidate();});
            }
        }
        LinearLayout economy=new LinearLayout(c);economy.setOrientation(VERTICAL);economy.setGravity(Gravity.CENTER);economy.setBackgroundColor(0xff192328);
        if(battle.role==FvsUnit.Role.DEFENSE){
            bankInfo=label(c,12,0xffe4c67f);economy.addView(bankInfo,new LayoutParams(-1,0,1));
            deposit=button(c,"+25 ★");economy.addView(deposit,new LayoutParams(-1,dp(38)));
            bankAction=button(c,"×2");economy.addView(bankAction,new LayoutParams(-1,dp(48)));
            deposit.setOnClickListener(v->{if(game.isRunning()){battle.deposit();refresh();}});
            bankAction.setOnClickListener(v->{if(game.isRunning()){battle.bankAction();refresh();}});
            lever=null;
        }else{
            bankInfo=null;deposit=null;bankAction=null;
            lever=new CvsWifiReservoirView(c,()->battle.reserve,()->battle.wallet,battle::canDrain,()->game.isRunning(),()->{boolean ok=battle.drain();refresh();return ok;});
            economy.addView(lever,new LayoutParams(-1,-1));
        }
        boolean defense=battle.role==FvsUnit.Role.DEFENSE;
        middle.addView(defense?roster:economy,new LayoutParams(dp(defense?100:75),-1));
        middle.addView(game,new LayoutParams(0,-1,1));
        middle.addView(defense?economy:roster,new LayoutParams(dp(defense?75:100),-1));
        refresh();
    }
    private Button button(Context c,String title){Button b=new Button(c);CvsHudButton.styleText(b);b.setText(title);b.setTextSize(11);b.setPadding(dp(2),0,dp(2),0);b.setMinHeight(0);b.setMinimumHeight(0);return b;}
    private TextView label(Context c,int size,int tint){TextView v=new TextView(c);v.setTextSize(size);v.setTextColor(tint);v.setGravity(Gravity.CENTER);return v;}
    private void refresh(){
        String title=text(battle.role==FvsUnit.Role.DEFENSE?"fvs_defense":"fvs_attack");
        String balance=battle.wallet+" "+(battle.role==FvsUnit.Role.DEFENSE?"★":"Wi-Fi");
        String result=battle.ended?text(battle.won?"fvs_pilot_win":"fvs_pilot_loss"):text("fvs_pilot_wave")+" "+battle.wave+"/"+FvsCampaignBattle.WAVES;
        status.setText(title+" · "+balance+" · "+result+" · "+trialScore());
        for(Card c:cards)c.invalidate();
        if(bankInfo!=null){
            CvsStarBank b=battle.bank;
            bankInfo.setText(text("fvs_star_bank")+"\n"+(b.ready()?b.payout()+" ★":b.principal()+"/1000")+"\n"+(b.processing()?(int)Math.ceil(b.remaining())+" s":"×2"));
            deposit.setEnabled(!battle.ended&&b.canDeposit(battle.wallet));
            bankAction.setText(text(b.ready()?"fvs_bank_claim":b.processing()?"fvs_bank_wait":"fvs_bank_start"));
            bankAction.setEnabled(!battle.ended&&(b.canStart()||b.canClaim(battle.wallet)));
        }
        if(lever!=null)lever.refresh();
    }
    private String trialScore(){return battle.role==FvsUnit.Role.ATTACK?battle.trial.breaches+"/3":text("fvs_trial_defeated")+" "+battle.trial.defeated;}
    private final class Card extends View {
        final FvsUnit unit;final FvsUnitArt art=new FvsUnitArt();final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Card(Context c,FvsUnit u){super(c);unit=u;setFocusable(true);setClickable(true);setContentDescription(text(u.key("name"))+" · "+FvsCampaignBattle.cost(u,battle.role));}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            p.setColor(isSelected()?0xff496a60:0xff222d32);c.drawRoundRect(0,0,w,h,dp(5),dp(5),p);
            float scale=Math.min((w-dp(4))/146f,(h-dp(16))/142f);
            art.draw(c,unit,battle.role,w*.5f,h-dp(14),scale,0,FvsMotion.Clip.IDLE,0);
            if(!battle.canBuy(unit)){p.setColor(0x75121b20);c.drawRoundRect(0,0,w,h,dp(5),dp(5),p);}
            p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(11));p.setColor(0xfff0d28b);
            c.drawText(Integer.toString(FvsCampaignBattle.cost(unit,battle.role)),w*.5f,h-dp(3),p);
        }
    }
}
