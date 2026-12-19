package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** The screen is a snapshot; confirmed purchases re-read account-local state. */
final class CvsShopView extends LinearLayout {
    interface Listener {void buy(CvsUpgrade upgrade,int expectedRank);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    CvsShopView(Context c,CvsCampaignProgress progress,Runnable back,Runnable audio,Listener listener){
        super(c);setOrientation(VERTICAL);setBackgroundColor(0xff14191e);
        LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);header.setPadding(dp(8),dp(6),dp(8),dp(6));
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);
        exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());
        header.addView(exit,new LayoutParams(dp(52),dp(44)));
        header.addView(label(text(progress.campaign==CvsCampaign.BOTS?"pvs_raid_shop":"pvs_shop_title"),19,0xffe6edf0),new LayoutParams(0,-2,1));
        CvsHudButton music=new CvsHudButton(c,CvsHudButton.Icon.MUSIC);
        music.setContentDescription(text("cvs_audio_settings"));music.setOnClickListener(v->audio.run());
        header.addView(music,new LayoutParams(dp(52),dp(44)));addView(header,new LayoutParams(-1,dp(60)));
        addView(CvsLootArt.wallet(c,progress),new LayoutParams(-1,dp(46)));
        ScrollView scroll=new ScrollView(c);scroll.setFillViewport(true);addView(scroll,new LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(c);body.setOrientation(VERTICAL);
        body.setPadding(dp(16),dp(8),dp(16),dp(20));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        body.addView(new CvsGuideView(c,progress.campaign),new LayoutParams(-1,dp(140)));
        body.addView(label(text(progress.campaign.guide),19,progress.campaign.accent),new LayoutParams(-1,-2));
        body.addView(label(text(progress.campaign==CvsCampaign.BOTS?"pvs_raid_intro":"pvs_shop_hint"),14,0xffaeb9c4),new LayoutParams(-1,-2));
        boolean activeSection=false;
        body.addView(label(text("pvs_shop_passive"),16,0xff80cbb2),new LayoutParams(-1,-2));
        for(CvsUpgrade upgrade:CvsUpgrade.values()){
            if(upgrade.campaign!=progress.campaign)continue;
            if(upgrade.active()&&!activeSection){
                activeSection=true;
                TextView heading=label(text("pvs_shop_active"),16,0xff80cbb2);
                LayoutParams hp=new LayoutParams(-1,-2);hp.topMargin=dp(18);body.addView(heading,hp);
            }
            int rank=progress.rank(upgrade);boolean max=rank==upgrade.maxRank();
            LinearLayout card=new LinearLayout(c);card.setOrientation(VERTICAL);
            card.setPadding(dp(12),dp(12),dp(12),dp(12));
            card.setBackground(CvsGameUi.shape(c,0xff222d32,0xff3c5156,16));
            LayoutParams cp=new LayoutParams(-1,-2);cp.topMargin=dp(12);body.addView(card,cp);
            card.addView(label(text(upgrade.title),18,0xffe6edf0),new LayoutParams(-1,-2));
            card.addView(label(text(upgrade.description),14,0xffaeb9c4),new LayoutParams(-1,-2));
            if(upgrade.active()){
                int preview=Math.min(upgrade.maxRank(),rank+1);
                card.addView(label(text("pvs_ability_duration")+" "+(int)CvsAbilityState.durationAt(preview)+" "+text("pvs_seconds")
                        +" · "+text("pvs_ability_cooldown")+" "+(int)CvsAbilityState.cooldownAt(preview)+" "+text("pvs_seconds"),
                        12,0xff80cbb2),new LayoutParams(-1,-2));
            }
            LinearLayout ranks=new LinearLayout(c);ranks.setGravity(Gravity.CENTER);
            for(int i=0;i<upgrade.maxRank();i++){
                View v=new View(c);int color=i<rank?0xff80cbb2:0xff405358;
                v.setBackground(CvsGameUi.shape(c,color,color,3));
                LayoutParams lp=new LayoutParams(dp(28),dp(6));lp.setMargins(dp(3),0,dp(3),0);ranks.addView(v,lp);
            }
            ranks.setContentDescription(text("pvs_shop_rank")+" "+rank+" / "+upgrade.maxRank());
            card.addView(ranks,new LayoutParams(-1,dp(24)));
            card.addView(label(text("pvs_shop_rank")+" "+rank+" / "+upgrade.maxRank(),12,0xffaeb9c4),new LayoutParams(-1,-2));
            Button buy=new Button(c);CvsHudButton.styleText(buy);buy.setTextSize(14);
            boolean unlocked=progress.completed>=upgrade.requiresLevel;
            buy.setText(max?text("pvs_shop_max"):!unlocked?text("pvs_shop_locked")+" "+upgrade.requiresLevel:
                    text("pvs_shop_buy")+" · "+upgrade.price(rank));
            buy.setEnabled(progress.canBuy(upgrade));buy.setAlpha(buy.isEnabled()?1f:.6f);
            buy.setOnClickListener(v->listener.buy(upgrade,rank));
            LayoutParams bp=new LayoutParams(-1,dp(48));bp.topMargin=dp(10);card.addView(buy,bp);
            if(unlocked&&!max&&progress.balance<upgrade.price(rank))
                card.addView(label(text("pvs_shop_need"),12,0xffd5b875),new LayoutParams(-1,-2));
        }
    }
    private TextView label(String value,int sp,int tint){
        TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp);
        t.setGravity(Gravity.CENTER);t.setTextColor(tint);t.setPadding(0,dp(3),0,dp(3));return t;
    }
}
