package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import android.widget.Button;
import org.telegram.messenger.OriGramSettingsStrings;

/** Browse both planned forms together. This does not unlock or purchase units. */
final class FvsArmyView extends LinearLayout {
    private final LinearLayout list,detail,stage;
    private final Button freedom,safety;
    private FvsUnit.Faction faction=FvsUnit.Faction.FREEDOM;
    private FvsUnit selected;
    private FvsUnitPreview defensePreview,attackPreview;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsArmyView(Context context,Runnable back,Runnable trial){
        super(context);setOrientation(VERTICAL);setBackgroundColor(FvsUi.BG);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);FvsUi.panel(header,FvsUi.FREEDOM);
        CvsHudButton exit=new CvsHudButton(context,CvsHudButton.Icon.BACK);
        exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());
        header.addView(exit,new LayoutParams(dp(48),dp(44)));
        TextView title=label(text("fvs_army_catalog"),18,0xffe6edf0);FvsUi.heading(title);header.addView(title,new LayoutParams(0,-2,1));
        Button lab=button(text("fvs_trial_title"));lab.setOnClickListener(v->trial.run());header.addView(lab,new LayoutParams(dp(118),dp(40)));
        addView(header,new LayoutParams(-1,dp(42)));
        LinearLayout tabs=new LinearLayout(context);
        freedom=button(text("fvs_freedom"));safety=button(text("fvs_safety"));
        FvsUi.action(safety,FvsUi.SAFETY);tabs.addView(freedom,new LayoutParams(0,dp(32),1));tabs.addView(safety,new LayoutParams(0,dp(32),1));
        freedom.setOnClickListener(v->chooseFaction(FvsUnit.Faction.FREEDOM));safety.setOnClickListener(v->chooseFaction(FvsUnit.Faction.SAFETY));
        addView(tabs,new LayoutParams(-1,-2));
        LinearLayout middle=new LinearLayout(context);middle.setOrientation(VERTICAL);middle.setBaselineAligned(false);middle.setPadding(dp(6),dp(4),dp(6),dp(6));
        addView(middle,new LayoutParams(-1,0,1));
        HorizontalScrollView left=new HorizontalScrollView(context);left.setHorizontalScrollBarEnabled(false);left.setFillViewport(true);list=new LinearLayout(context);list.setOrientation(HORIZONTAL);
        left.addView(list,new HorizontalScrollView.LayoutParams(-2,-1));middle.addView(left,new LayoutParams(-1,dp(66)));
        LinearLayout content=new LinearLayout(context);content.setBaselineAligned(false);middle.addView(content,new LayoutParams(-1,0,1));
        stage=new LinearLayout(context);stage.setOrientation(HORIZONTAL);stage.setBaselineAligned(false);content.addView(stage,new LayoutParams(0,-1,1));
        ScrollView right=new ScrollView(context);right.setFillViewport(true);detail=new LinearLayout(context);detail.setOrientation(VERTICAL);detail.setPadding(dp(6),dp(4),dp(6),dp(4));
        right.addView(detail,new ScrollView.LayoutParams(-1,-2));content.addView(right,new LayoutParams(dp(226),-1));
        chooseFaction(faction);
    }
    private TextView label(String value,int sp,int tint){
        TextView t=new TextView(getContext());t.setText(value);t.setTextColor(tint);t.setTextSize(sp);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(3),0,dp(3));return t;
    }
    private Button button(String value){Button b=new Button(getContext());FvsUi.action(b,FvsUi.FREEDOM);b.setText(value);b.setTextSize(13);b.setPadding(dp(4),0,dp(4),0);b.setMinHeight(0);b.setMinimumHeight(0);return b;}
    private void chooseFaction(FvsUnit.Faction value){
        faction=value;selected=FvsUnit.army(value).get(0);((HorizontalScrollView)list.getParent()).scrollTo(0,0);refresh();
    }
    private void refresh(){
        freedom.setTextColor(faction==FvsUnit.Faction.FREEDOM?0xffffda8b:0xffe6edf0);
        safety.setTextColor(faction==FvsUnit.Faction.SAFETY?0xffffda8b:0xffe6edf0);
        freedom.setSelected(faction==FvsUnit.Faction.FREEDOM);safety.setSelected(faction==FvsUnit.Faction.SAFETY);
        int scrollX=((HorizontalScrollView)list.getParent()).getScrollX();
        list.removeAllViews();
        for(FvsUnit unit:FvsUnit.army(faction)){
            FvsModelCard b=new FvsModelCard(getContext(),unit,FvsUnit.Role.DEFENSE,-1,true);
            b.setSelected(unit==selected);b.setOnClickListener(v->{selected=unit;refresh();});
            LayoutParams lp=new LayoutParams(dp(91),-1);lp.rightMargin=dp(3);list.addView(b,lp);
        }
        ((HorizontalScrollView)list.getParent()).post(()->((HorizontalScrollView)list.getParent()).scrollTo(scrollX,0));
        detail.removeAllViews();stage.removeAllViews();((ScrollView)detail.getParent()).scrollTo(0,0);
        FvsUi.panel(detail,FvsUi.accent(faction));
        detail.addView(label(text(selected.key("name")),18,FvsUi.accent(faction)));
        detail.addView(label(text(selected.key("identity")),14,0xffd0dbdc));
        LinearLayout controls=new LinearLayout(getContext());
        detail.addView(controls,new LayoutParams(-1,-2));
        for(FvsMotion.Clip clip:FvsMotion.Clip.values()){
            Button b=button(text(clip.key()));b.setTextSize(10);controls.addView(b,new LayoutParams(0,dp(38),1));
            b.setOnClickListener(v->{if(defensePreview!=null)defensePreview.play(clip==FvsMotion.Clip.MOVE?FvsMotion.Clip.IDLE:clip);if(attackPreview!=null)attackPreview.play(clip);});
        }
        LinearLayout damageControls=new LinearLayout(getContext());detail.addView(damageControls,new LayoutParams(-1,-2));
        for(int part=0;part<FvsDamage.PARTS;part++){
            final int index=part;
            Button b=button(text(selected.key("part"+part)));b.setTextSize(11);damageControls.addView(b,new LayoutParams(0,dp(40),1));
            b.setOnClickListener(v->{defensePreview.detach(index);attackPreview.detach(index);b.setEnabled(false);});
        }
        Button repair=button(text("fvs_damage_reset"));repair.setTextSize(11);damageControls.addView(repair,new LayoutParams(0,dp(40),1));
        repair.setOnClickListener(v->{defensePreview.repair();attackPreview.repair();for(int i=0;i<FvsDamage.PARTS;i++)damageControls.getChildAt(i).setEnabled(true);});
        addForm(stage,"fvs_defense",selected.key("defense"),0xff80cbb2,FvsUnit.Role.DEFENSE);
        addForm(stage,"fvs_attack",selected.key("attack"),0xffe4bd7d,FvsUnit.Role.ATTACK);
        detail.addView(label(text("fvs_defense")+" · "+text(selected.key("defense")),12,FvsUi.MUTED));
        detail.addView(label(text("fvs_attack")+" · "+text(selected.key("attack")),12,FvsUi.MUTED));
        detail.addView(label(text("fvs_army_draft"),11,0xffaeb9c4));
    }
    private void addForm(LinearLayout forms,String title,String key,int tint,FvsUnit.Role role){
        LinearLayout card=new LinearLayout(getContext());card.setOrientation(VERTICAL);card.setPadding(dp(8),dp(5),dp(8),dp(5));FvsUi.panel(card,tint);
        LayoutParams lp=new LayoutParams(0,-1,1);lp.setMargins(dp(2),dp(3),dp(2),0);forms.addView(card,lp);
        card.addView(label(text(title),16,tint));
        FvsUnitPreview preview=new FvsUnitPreview(getContext(),selected,role);
        if(role==FvsUnit.Role.DEFENSE)defensePreview=preview;else attackPreview=preview;
        card.addView(preview,new LayoutParams(-1,0,1));
    }
}
