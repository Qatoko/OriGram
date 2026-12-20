package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** The pilot uses a local ordered deck. No progress, purchase or unlock is changed here. */
final class FvsLoadoutView extends LinearLayout {
    interface Listener {void start(FvsUnit[] deck);}
    private final FvsUnit[] roster;
    private final FvsUnit.Role role;
    private final int tint;
    private final CvsTeamSelection selection;
    private final FvsModelCard[] cards,deckCards;
    private final FrameLayout[] slotBoxes;
    private final TextView[] emptySlots;
    private final int[] slotContents;
    private int previewed=-1;
    private final LinearLayout slots;
    private final TextView count,unitName,detail;
    private final FrameLayout stage;
    private final Button start,moveLeft,moveRight,toggleUnit;
    private int focused;
    private LinearLayout headerBar,footerBar,toolsBar;
    private View detailScroll,deckRow,rosterHeading;
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    FvsLoadoutView(Context c,CvsRoute route,Runnable back,Listener listener){
        super(c);setOrientation(VERTICAL);setLayoutDirection(LAYOUT_DIRECTION_LTR);setBackgroundColor(FvsUi.BG);setPadding(dp(6),dp(4),dp(6),dp(4));
        FvsUnit.Faction faction=FvsUnit.faction(route);
        role=FvsUnit.role(route);tint=FvsUi.accent(faction);roster=FvsTrial.roster(faction);
        selection=new CvsTeamSelection(roster.length,roster.length);cards=new FvsModelCard[roster.length];
        deckCards=new FvsModelCard[roster.length];slotBoxes=new FrameLayout[roster.length];emptySlots=new TextView[roster.length];slotContents=new int[roster.length];java.util.Arrays.fill(slotContents,-1);
        for(int i=0;i<roster.length;i++)selection.toggle(i);
        LinearLayout header=row(c);headerBar=header;
        CvsHudButton exit=new CvsHudButton(c,CvsHudButton.Icon.BACK);exit.setContentDescription(text("cvs_menu_back"));exit.setOnClickListener(v->back.run());
        header.addView(exit,new LayoutParams(dp(42),dp(40)));
        
        TextView title=label(text(route.ideology())+" · "+text(route.role()),17,FvsUi.TEXT);FvsUi.heading(title);FvsUi.fit(title,10,17,1);header.addView(title,new LayoutParams(0,-1,1));
        header.addView(new FvsUi.Mark(c,tint),new LayoutParams(dp(42),-1));
        count=label("",13,tint);addView(header,new LayoutParams(-1,dp(42)));
        LinearLayout body=row(c);body.setBaselineAligned(false);addView(body,new LayoutParams(-1,0,1));
        LinearLayout inspector=new LinearLayout(c);inspector.setOrientation(VERTICAL);inspector.setPadding(dp(6),dp(4),dp(6),dp(4));FvsUi.panel(inspector,tint);
        LayoutParams inspectorLp=new LayoutParams(0,-1,1.05f);inspectorLp.rightMargin=dp(3);body.addView(inspector,inspectorLp);
        unitName=label("",16,tint);FvsUi.heading(unitName);FvsUi.fit(unitName,10,16,1);unitName.setTextColor(tint);inspector.addView(unitName,new LayoutParams(-1,dp(28)));
        stage=new FrameLayout(c);inspector.addView(stage,new LayoutParams(-1,0,1));
        detail=label("",11,FvsUi.MUTED);
        android.widget.ScrollView info=new android.widget.ScrollView(c);detailScroll=info;info.setFillViewport(true);info.addView(detail,new android.widget.ScrollView.LayoutParams(-1,-2));inspector.addView(info,new LayoutParams(-1,dp(53)));
        toggleUnit=button("");toggleUnit.setOnClickListener(v->{selection.toggle(focused);refresh(false);});inspector.addView(toggleUnit,new LayoutParams(-1,dp(38)));
        LinearLayout list=new LinearLayout(c);list.setOrientation(VERTICAL);list.setPadding(dp(6),dp(4),dp(6),dp(4));FvsUi.panel(list,tint);body.addView(list,new LayoutParams(0,-1,2.4f));
        TextView rosterTitle=label(text("fvs_loadout_available"),13,FvsUi.MUTED);rosterHeading=rosterTitle;list.addView(rosterTitle,new LayoutParams(-1,dp(24)));
        HorizontalScrollView choices=new HorizontalScrollView(c);choices.setHorizontalScrollBarEnabled(false);choices.setFillViewport(true);
        LinearLayout candidates=row(c);candidates.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);choices.addView(candidates,new HorizontalScrollView.LayoutParams(-2,-1));list.addView(choices,new LayoutParams(-1,0,1));
        for(int i=0;i<roster.length;i++){
            final int index=i;
            FvsModelCard card=new FvsModelCard(c,roster[i],role,FvsCampaignBattle.cost(roster[i],role),true);
            cards[i]=card;LayoutParams lp=new LayoutParams(dp(76),-1);lp.setMargins(dp(1),0,dp(1),0);candidates.addView(card,lp);
            card.setOnClickListener(v->{focused=index;refresh(true);});
            card.setOnLongClickListener(v->{focused=index;refresh(true);return true;});
        }
        LinearLayout tools=row(c);toolsBar=tools;list.addView(tools,new LayoutParams(-1,dp(34)));
        TextView deckTitle=label(text("fvs_loadout_order"),12,FvsUi.TEXT);tools.addView(deckTitle,new LayoutParams(0,-1,1));tools.addView(count,new LayoutParams(dp(60),-1));
        moveLeft=button("‹");moveLeft.setContentDescription(text("fvs_loadout_left"));moveLeft.setOnClickListener(v->move(-1));tools.addView(moveLeft,new LayoutParams(dp(34),-1));
        moveRight=button("›");moveRight.setContentDescription(text("fvs_loadout_right"));moveRight.setOnClickListener(v->move(1));tools.addView(moveRight,new LayoutParams(dp(34),-1));
        HorizontalScrollView deckScroll=new HorizontalScrollView(c);deckRow=deckScroll;deckScroll.setHorizontalScrollBarEnabled(false);deckScroll.setFillViewport(true);
        slots=row(c);slots.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);deckScroll.addView(slots,new HorizontalScrollView.LayoutParams(-2,-1));list.addView(deckScroll,new LayoutParams(-1,dp(66)));
        createSlots();
        LinearLayout footer=row(c);footerBar=footer;addView(footer,new LayoutParams(-1,dp(44)));
        TextView hint=label(text("fvs_loadout_hint"),11,FvsUi.MUTED);footer.addView(hint,new LayoutParams(0,-1,1));
        Button all=button(text("fvs_loadout_all"));all.setOnClickListener(v->{for(int i=0;i<roster.length;i++)if(selection.position(i)<0)selection.toggle(i);refresh(false);});footer.addView(all,new LayoutParams(dp(92),-1));
        start=button(text("fvs_battle_start"));FvsUi.primary(start,tint);start.setOnClickListener(v->{if(selection.count()==0)return;FvsUnit[] chosen=new FvsUnit[selection.count()];for(int i=0;i<chosen.length;i++)chosen[i]=roster[selection.at(i)];listener.start(chosen);});
        footer.addView(start,new LayoutParams(dp(128),-1));refresh(true);
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        if(headerBar!=null&&footerBar!=null&&toolsBar!=null){
            float h=MeasureSpec.getSize(heightSpec)/getResources().getDisplayMetrics().density;
            boolean compact=FvsLayoutMetrics.compact(h);
            headerBar.getLayoutParams().height=dp(compact?36:42);
            footerBar.getLayoutParams().height=dp(compact?36:44);
            toolsBar.getLayoutParams().height=dp(compact?28:34);
            unitName.getLayoutParams().height=dp(compact?23:28);
            detailScroll.getLayoutParams().height=dp(compact?38:53);
            toggleUnit.getLayoutParams().height=dp(compact?31:38);
            rosterHeading.getLayoutParams().height=dp(compact?20:24);
            deckRow.getLayoutParams().height=dp(compact?48:66);
        }
        super.onMeasure(widthSpec,heightSpec);
    }
    private LinearLayout row(Context c){LinearLayout r=new LinearLayout(c);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private TextView label(String value,int sp,int color){TextView v=new TextView(getContext());v.setText(value);v.setTextSize(sp);v.setTextColor(color);v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);return v;}
    private Button button(String value){Button b=new Button(getContext());FvsUi.action(b,tint);b.setText(value);b.setTextSize(12);b.setPadding(dp(2),0,dp(2),0);return b;}
    private void move(int delta){int at=selection.position(focused);if(at>=0&&at+delta>=0&&at+delta<selection.count()){selection.put(focused,at+delta);refresh(false);}}
    private void createSlots(){
        Context c=getContext();
        for(int i=0;i<roster.length;i++){
            final int index=i;
            FrameLayout box=new FrameLayout(c);slotBoxes[i]=box;
            LayoutParams lp=new LayoutParams(dp(55),-1);lp.setMargins(dp(1),0,dp(1),0);slots.addView(box,lp);
            FvsUi.panel(box,tint);
            TextView empty=label("–",18,FvsUi.MUTED);emptySlots[i]=empty;
            empty.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            box.addView(empty,new FrameLayout.LayoutParams(-1,-1));
            TextView order=label(Integer.toString(i+1),9,FvsUi.TEXT);order.setBackgroundColor(FvsUi.BG);
            order.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            box.addView(order,new FrameLayout.LayoutParams(dp(15),dp(15),Gravity.TOP|Gravity.LEFT));
            FvsModelCard card=new FvsModelCard(c,roster[i],role,-1,false);deckCards[i]=card;
            card.setOnClickListener(v->{focused=index;refresh(true);});
            card.setOnLongClickListener(v->{selection.toggle(index);refresh(false);return true;});
        }
    }
    private int desiredSlot(int i){return i<selection.count()?selection.at(i):-1;}
    private void updateSlots(){
        // First detach changed positions, then attach. Unchanged cards keep their
        // view identity, render cache, focus and press state.
        for(int i=0;i<slotContents.length;i++){
            int old=slotContents[i];
            if(old!=desiredSlot(i)&&old>=0)slotBoxes[i].removeView(deckCards[old]);
        }
        for(int i=0;i<slotContents.length;i++){
            int next=desiredSlot(i);
            if(slotContents[i]!=next){
                if(next>=0)slotBoxes[i].addView(deckCards[next],0,new FrameLayout.LayoutParams(-1,-1));
                slotContents[i]=next;
                emptySlots[i].setVisibility(next<0?VISIBLE:GONE);
            }
            if(next>=0)deckCards[next].setSelected(next==focused);
        }
    }
    private void refresh(boolean inspect){
        String total=selection.count()+" / "+roster.length;if(!total.contentEquals(count.getText()))count.setText(total);
        for(int i=0;i<cards.length;i++){cards[i].setSelected(i==focused);cards[i].membership(selection.position(i)>=0);}
        boolean included=selection.position(focused)>=0;String action=text(included?"fvs_loadout_remove":"fvs_loadout_add");if(!action.contentEquals(toggleUnit.getText()))toggleUnit.setText(action);toggleUnit.setSelected(included);
        updateSlots();
        int pos=selection.position(focused);moveLeft.setEnabled(pos>0);moveRight.setEnabled(pos>=0&&pos+1<selection.count());
        start.setEnabled(selection.count()>0);start.setAlpha(start.isEnabled()?1:.5f);
        if(previewed!=focused||stage.getChildCount()==0){
            previewed=focused;
            FvsUnit u=roster[focused];unitName.setText(text(u.key("name")));detail.setText(text(u.key(role==FvsUnit.Role.DEFENSE?"defense":"attack")));
            stage.removeAllViews();FvsUnitPreview preview=new FvsUnitPreview(getContext(),u,role);stage.addView(preview,new FrameLayout.LayoutParams(-1,-1));
            preview.setAlpha(.84f);preview.animate().alpha(1).setDuration(135).start();
        }
    }
}
