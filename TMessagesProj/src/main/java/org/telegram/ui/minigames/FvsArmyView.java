package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import android.widget.Button;
import org.telegram.messenger.OriGramSettingsStrings;

/** Army browser: compare the two playable forms before opening optional rig tests. */
final class FvsArmyView extends LinearLayout {
    private final LinearLayout list,stage,details,tests;
    private final TextView name,identity;
    private final Button freedom,safety,tools;
    private FvsUnit.Faction faction=FvsUnit.Faction.FREEDOM;
    private FvsUnit selected,previewed;
    private FvsUnit.Faction listedFaction;
    private FvsUnitPreview defensePreview,attackPreview;
    private boolean showTests;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsArmyView(Context c,Runnable back,Runnable trial){this(c,back,trial,false);}
    FvsArmyView(Context c,Runnable back,Runnable trial,boolean interior){
        super(c);setOrientation(VERTICAL);setBackgroundColor(interior?0x00000000:FvsUi.BG);setLayoutDirection(LAYOUT_DIRECTION_LTR);setPadding(dp(6),dp(4),dp(6),dp(4));
        LinearLayout header=row(c);if(interior)header.setBackgroundColor(0xb05d4c3d);addView(header,new LayoutParams(-1,dp(44)));
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());header.addView(exit,new LayoutParams(dp(44),-1));
        TextView title=label(text(interior?"fvs_world_almanac":"fvs_army_title"),19,FvsUi.TEXT);FvsUi.heading(title);header.addView(title,new LayoutParams(0,-1,1));
        header.addView(new View(c),new LayoutParams(dp(44),-1));
        LinearLayout tabs=row(c);if(interior)tabs.setBackgroundColor(0x885d4c3d);addView(tabs,new LayoutParams(-1,dp(38)));
        freedom=button(text("fvs_freedom"),FvsUi.FREEDOM);safety=button(text("fvs_safety"),FvsUi.SAFETY);
        tabs.addView(freedom,new LayoutParams(0,-1,1));tabs.addView(safety,new LayoutParams(0,-1,1));
        freedom.setOnClickListener(v->chooseFaction(FvsUnit.Faction.FREEDOM));safety.setOnClickListener(v->chooseFaction(FvsUnit.Faction.SAFETY));
        HorizontalScrollView strip=new HorizontalScrollView(c);strip.setHorizontalScrollBarEnabled(false);strip.setFillViewport(true);
        list=row(c);list.setGravity(Gravity.CENTER_VERTICAL);strip.addView(list,new HorizontalScrollView.LayoutParams(-2,-1));addView(strip,new LayoutParams(-1,dp(62)));
        LinearLayout body=row(c);body.setBaselineAligned(false);addView(body,new LayoutParams(-1,0,1));
        stage=row(c);stage.setBaselineAligned(false);body.addView(stage,new LayoutParams(0,-1,2.1f));
        ScrollView scroll=new ScrollView(c);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);body.addView(scroll,new LayoutParams(0,-1,1));
        details=new LinearLayout(c);details.setOrientation(VERTICAL);details.setGravity(Gravity.CENTER_HORIZONTAL);details.setPadding(dp(8),dp(5),dp(8),dp(5));
        scroll.addView(details,new ScrollView.LayoutParams(-1,-2));
        name=label("",17,FvsUi.TEXT);FvsUi.heading(name);details.addView(name,new LayoutParams(-1,-2));
        identity=label("",13,FvsUi.MUTED);details.addView(identity,new LayoutParams(-1,-2));
        tools=button(text("fvs_army_tools"),FvsUi.FREEDOM);tools.setOnClickListener(v->{showTests=!showTests;refreshTools();});details.addView(tools,new LayoutParams(-1,dp(34)));
        tests=new LinearLayout(c);tests.setOrientation(VERTICAL);details.addView(tests,new LayoutParams(-1,-2));
        LinearLayout footer=row(c);footer.setGravity(Gravity.CENTER);addView(footer,new LayoutParams(-1,dp(42)));
        Button lab=button(text("fvs_trial_title"),FvsUi.FREEDOM);FvsUi.primary(lab,FvsUi.FREEDOM);lab.setOnClickListener(v->trial.run());footer.addView(lab,new LayoutParams(dp(180),-1));
        chooseFaction(faction);
    }
    private LinearLayout row(Context c){LinearLayout r=new LinearLayout(c);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private TextView label(String value,int sp,int tint){
        TextView t=new TextView(getContext());t.setText(value);t.setTextColor(tint);t.setTextSize(sp);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setPadding(0,dp(3),0,dp(3));return t;
    }
    private Button button(String value,int tint){Button b=new Button(getContext());b.setText(value);b.setTextSize(13);FvsUi.action(b,tint);return b;}
    private void chooseFaction(FvsUnit.Faction value){
        if(faction==value&&selected!=null)return;
        faction=value;selected=FvsUnit.army(value).get(0);((HorizontalScrollView)list.getParent()).scrollTo(0,0);refresh();
    }
    private void refresh(){
        freedom.setSelected(faction==FvsUnit.Faction.FREEDOM);safety.setSelected(faction==FvsUnit.Faction.SAFETY);
        int tint=FvsUi.accent(faction);
        if(listedFaction!=faction){
            listedFaction=faction;list.removeAllViews();
            for(FvsUnit unit:FvsUnit.army(faction)){
                FvsModelCard b=new FvsModelCard(getContext(),unit,FvsUnit.Role.DEFENSE,-1,true);
                b.setOnClickListener(v->{if(selected!=unit){selected=unit;refresh();}});
                LayoutParams lp=new LayoutParams(dp(80),-1);lp.setMargins(dp(2),0,dp(2),0);list.addView(b,lp);
            }
        }
        for(int i=0;i<list.getChildCount();i++){
            FvsModelCard card=(FvsModelCard)list.getChildAt(i);card.setSelected(card.unit==selected);
        }
        if(previewed==selected)return;
        previewed=selected;
        FvsUi.panel(details,tint);name.setText(text(selected.key("name")));name.setTextColor(tint);identity.setText(text(selected.key("identity")));
        stage.removeAllViews();
        addForm(FvsUnit.Role.DEFENSE,"fvs_defense","defense",tint);
        addForm(FvsUnit.Role.ATTACK,"fvs_attack","attack",tint);
        refreshTools();
    }
    private void refreshTools(){
        tools.setSelected(showTests);tools.setText(text(showTests?"fvs_army_hide_tools":"fvs_army_tools"));
        tests.removeAllViews();tests.setVisibility(showTests?VISIBLE:GONE);if(!showTests)return;
        int tint=FvsUi.accent(faction);
        tests.addView(label(text("fvs_army_motion"),11,FvsUi.MUTED));
        LinearLayout controls=null;
        int n=0;
        for(FvsMotion.Clip clip:FvsMotion.Clip.values()){
            if(n++%2==0){controls=row(getContext());tests.addView(controls,new LayoutParams(-1,dp(34)));}
            Button b=button(text(clip.key()),tint);controls.addView(b,new LayoutParams(0,-1,1));
            b.setOnClickListener(v->{defensePreview.play(clip==FvsMotion.Clip.MOVE?FvsMotion.Clip.IDLE:clip);attackPreview.play(clip);});
        }
        tests.addView(label(text("fvs_army_damage"),11,FvsUi.MUTED));
        for(int part=0;part<FvsDamage.PARTS;part++){
            final int index=part;
            Button b=button(text(selected.key("part"+part)),tint);tests.addView(b,new LayoutParams(-1,dp(34)));
            b.setEnabled(!defensePreview.isPartLost(index)||!attackPreview.isPartLost(index));
            b.setOnClickListener(v->{defensePreview.detach(index);attackPreview.detach(index);b.setEnabled(false);});
        }
        Button repair=button(text("fvs_damage_reset"),tint);tests.addView(repair,new LayoutParams(-1,dp(34)));
        repair.setOnClickListener(v->{defensePreview.repair();attackPreview.repair();refreshTools();});
    }
    private void addForm(FvsUnit.Role role,String title,String desc,int tint){
        LinearLayout card=new LinearLayout(getContext());card.setOrientation(VERTICAL);card.setPadding(dp(6),dp(4),dp(6),dp(4));FvsUi.panel(card,tint);
        LayoutParams lp=new LayoutParams(0,-1,1);lp.setMargins(dp(2),dp(3),dp(2),dp(3));stage.addView(card,lp);
        card.addView(label(text(title),15,tint),new LayoutParams(-1,dp(26)));
        FvsUnitPreview preview=new FvsUnitPreview(getContext(),selected,role);
        if(role==FvsUnit.Role.DEFENSE)defensePreview=preview;else attackPreview=preview;
        card.addView(preview,new LayoutParams(-1,0,1));
        ScrollView info=new ScrollView(getContext());info.setFillViewport(true);info.setVerticalScrollBarEnabled(false);
        info.addView(label(text(selected.key(desc)),11,FvsUi.MUTED),new ScrollView.LayoutParams(-1,-2));
        card.addView(info,new LayoutParams(-1,dp(47)));
    }
}
