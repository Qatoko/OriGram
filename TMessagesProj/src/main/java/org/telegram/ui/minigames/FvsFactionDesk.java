package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** A provisional map and van inventory in the faction scene. Only the existing pilot is playable. */
final class FvsFactionDesk extends LinearLayout {
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    enum Kind { CAMPAIGN, DUAL, SHOP, HOME }
    private final int tint;
    private final boolean freedom;
    FvsFactionDesk(Context c,FvsWorldCamera.Zone zone,FvsWalletStore wallet,CvsRoute selected,
            Kind kind,Runnable close,java.util.function.Consumer<CvsRoute> launch){
        super(c);freedom=zone==FvsWorldCamera.Zone.FREEDOM;tint=freedom?FvsUi.FREEDOM:FvsUi.SAFETY;
        setOrientation(VERTICAL);setGravity(Gravity.CENTER);setBackgroundColor(0xe83e3d34);
        setPadding(dp(18),dp(8),dp(18),dp(8));setClickable(true);
        LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);addView(header,new LayoutParams(-1,dp(36)));
        Button back=button("‹");back.setContentDescription(text("cvs_menu_back"));back.setOnClickListener(v->close.run());
        header.addView(back,new LayoutParams(dp(42),-1));
        String title=text(kind==Kind.SHOP?"fvs_faction_shop":kind==Kind.HOME?"fvs_faction_home":kind==Kind.DUAL?"fvs_faction_dual":selected.role());
        TextView heading=label(text(freedom?"fvs_freedom":"fvs_safety")+" · "+title,16,FvsAlmanacArt.PAPER);
        header.addView(heading,new LayoutParams(0,-1,1));
        header.addView(new View(c),new LayoutParams(dp(42),-1));
        ScrollView scroll=new ScrollView(c);scroll.setFillViewport(true);FvsAlmanacArt.book(scroll);
        addView(scroll,new LayoutParams(-1,0,1));
        LinearLayout content=new LinearLayout(c);content.setOrientation(VERTICAL);content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(12),dp(6),dp(12),dp(10));scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
        if(kind==Kind.SHOP){
            FvsCurrency currency=freedom?FvsCurrency.KEYS:FvsCurrency.EYES;
            content.addView(label(text(currency.title)+": "+wallet.balance(currency),15,FvsAlmanacArt.INK));
            content.addView(label(text("fvs_shop_preview"),13,FvsAlmanacArt.INK));
            LinearLayout shelf=new LinearLayout(c);content.addView(shelf,new LayoutParams(-1,dp(52)));
            for(String key:new String[]{"fvs_shop_abilities","fvs_shop_bosses"}){
                Button b=button(text(key));b.setEnabled(false);b.setAlpha(.7f);
                shelf.addView(b,new LayoutParams(0,-1,1));
            }
        }else if(kind==Kind.HOME){
            FvsCurrency currency=freedom?FvsCurrency.KEYS:FvsCurrency.EYES;
            content.addView(label(text(currency.title)+": "+wallet.balance(currency),15,FvsAlmanacArt.INK));
            LinearLayout rooms=new LinearLayout(c);rooms.setBaselineAligned(false);
            content.addView(rooms,new LayoutParams(-1,-2));
            LinearLayout residence=section(rooms,"fvs_home_heroes");
            residence.addView(label(text("fvs_home_empty"),13,FvsAlmanacArt.INK),new LayoutParams(-1,-2));
            LinearLayout base=section(rooms,"fvs_home_base");
            base.addView(label(text("fvs_home_base_preview"),13,FvsAlmanacArt.INK),new LayoutParams(-1,-2));
            content.addView(label(text("fvs_home_preview"),11,FvsAlmanacArt.MUTED_INK));
        }else if(kind==Kind.DUAL){
            content.addView(label(text("fvs_dual_preview"),14,FvsAlmanacArt.INK));
        }else{
            content.addView(label(text("fvs_chapters_preview"),12,FvsAlmanacArt.MUTED_INK));
            LinearLayout trail=new LinearLayout(c);trail.setGravity(Gravity.CENTER_VERTICAL);
            content.addView(trail,new LayoutParams(-1,dp(43)));
            for(int i=0;i<7;i++){
                Button marker=button(Integer.toString(i+1));
                marker.setContentDescription(text("fvs_chapter")+" "+(i+1));
                marker.setSelected(i==0);marker.setEnabled(false);marker.setAlpha(i==0?1f:.46f);
                trail.addView(marker,new LayoutParams(0,-1,1));
            }
            content.addView(label(text("fvs_pilot_only"),13,FvsAlmanacArt.INK));
            Button play=button(text("fvs_pilot_launch"));
            play.setOnClickListener(v->launch.accept(selected));content.addView(play,new LayoutParams(-1,dp(39)));
        }
    }
    private LinearLayout section(LinearLayout row,String key){
        LinearLayout area=new LinearLayout(getContext());area.setOrientation(VERTICAL);area.setPadding(dp(6),dp(3),dp(6),dp(6));
        row.addView(area,new LayoutParams(0,-2,1));
        TextView heading=label(text(key),14,FvsAlmanacArt.PAPER);FvsAlmanacArt.plaque(heading,tint);
        area.addView(heading,new LayoutParams(-1,dp(32)));return area;
    }
    private Button button(String value){Button b=new Button(getContext());b.setText(value);FvsAlmanacArt.plaque(b,tint);return b;}
    private TextView label(String value,int sp,int color){TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setPadding(0,dp(4),0,dp(4));return t;}
}
