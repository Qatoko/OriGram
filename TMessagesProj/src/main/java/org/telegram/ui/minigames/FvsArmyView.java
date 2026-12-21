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

/** The accessible catalog itself is the library: books, exhibit stands and a reading desk. */
final class FvsArmyView extends LinearLayout {
    private final LinearLayout list,stage,details,tests,header,bookPages;
    private final TextView name,identity;
    private final Button freedom,safety,tools;
    private final HorizontalScrollView shelfScroll;
    private final ScrollView reading;
    private FvsUnit.Faction faction=FvsUnit.Faction.FREEDOM;
    private FvsUnit selected,previewed;
    private FvsUnit.Faction listedFaction;
    private FvsUnitPreview defensePreview,attackPreview;
    private boolean showTests;
    private FvsExchangeView exchange;
    private FvsLibrarian librarian;
    private LinearLayout shelfRow;
    private boolean exchangeOpen;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    FvsArmyView(Context c,Runnable back,Runnable trial){this(c,back,trial,false);}
    FvsArmyView(Context c,Runnable back,Runnable trial,boolean interior){this(c,back,trial,interior,null,()->{});}
    FvsArmyView(Context c,Runnable back,Runnable trial,boolean interior,FvsWalletStore wallet,Runnable changed){
        super(c);setOrientation(VERTICAL);setBackgroundColor(interior?0x00000000:0xff3d4d4a);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);setPadding(dp(7),dp(3),dp(7),dp(5));
        header=row(c);addView(header,new LayoutParams(-1,dp(38)));
        Button exit=button("‹",0xffb6976b);exit.setContentDescription(text("cvs_menu_back"));
        exit.setOnClickListener(v->{if(!closeExchange())back.run();});header.addView(exit,new LayoutParams(dp(42),-1));
        freedom=button(text("fvs_freedom"),FvsUi.FREEDOM);safety=button(text("fvs_safety"),FvsUi.SAFETY);
        header.addView(freedom,new LayoutParams(0,-1,1));
        TextView title=label(text("fvs_world_almanac"),17,FvsAlmanacArt.PAPER);FvsUi.heading(title);title.setTextColor(FvsAlmanacArt.PAPER);
        FvsUi.fit(title,10,17,1);header.addView(title,new LayoutParams(0,-1,1.25f));
        header.addView(safety,new LayoutParams(0,-1,1));
        Button lab=button(text("fvs_trial_title"),0xffb6976b);lab.setOnClickListener(v->trial.run());
        header.addView(lab,new LayoutParams(dp(84),-1));
        freedom.setOnClickListener(v->chooseFaction(FvsUnit.Faction.FREEDOM));safety.setOnClickListener(v->chooseFaction(FvsUnit.Faction.SAFETY));

        LinearLayout body=row(c);body.setBaselineAligned(false);addView(body,new LayoutParams(-1,0,1));
        stage=row(c);stage.setBaselineAligned(false);body.addView(stage,new LayoutParams(0,-1,1.12f));
        reading=new ScrollView(c);reading.setFillViewport(true);reading.setVerticalScrollBarEnabled(false);
        LayoutParams readLp=new LayoutParams(0,-1,1);readLp.setMargins(dp(4),dp(3),0,dp(3));
        body.addView(reading,readLp);FvsAlmanacArt.book(reading);
        details=new LinearLayout(c);details.setOrientation(VERTICAL);details.setGravity(Gravity.CENTER_HORIZONTAL);
        details.setPadding(dp(12),dp(7),dp(12),dp(12));reading.addView(details,new ScrollView.LayoutParams(-1,-2));
        name=label("",17,FvsAlmanacArt.INK);name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);details.addView(name,new LayoutParams(-1,-2));
        identity=label("",11,FvsAlmanacArt.MUTED_INK);details.addView(identity,new LayoutParams(-1,-2));
        bookPages=row(c);bookPages.setBaselineAligned(false);bookPages.setGravity(Gravity.TOP);
        details.addView(bookPages,new LayoutParams(-1,-2));
        tools=button(text("fvs_army_tools"),0xffae936b);tools.setOnClickListener(v->{showTests=!showTests;refreshTools();});
        details.addView(tools,new LayoutParams(-1,dp(31)));
        tests=new LinearLayout(c);tests.setOrientation(VERTICAL);details.addView(tests,new LayoutParams(-1,-2));

        shelfScroll=new HorizontalScrollView(c);shelfScroll.setHorizontalScrollBarEnabled(false);shelfScroll.setFillViewport(true);
        shelfScroll.setOverScrollMode(OVER_SCROLL_NEVER);FvsAlmanacArt.shelf(shelfScroll);
        list=row(c);list.setGravity(Gravity.CENTER);list.setPadding(dp(4),dp(3),dp(4),dp(7));
        shelfScroll.addView(list,new HorizontalScrollView.LayoutParams(-2,-1));
        shelfRow=row(c);
        if(wallet!=null){
            librarian=new FvsLibrarian(c,()->toggleExchange(!exchangeOpen));
            shelfRow.addView(librarian,new LayoutParams(dp(96),-1));
            exchange=new FvsExchangeView(c,wallet,changed,()->toggleExchange(false));
            exchange.setVisibility(GONE);details.addView(exchange,new LayoutParams(-1,-2));
        }
        shelfRow.addView(shelfScroll,new LayoutParams(0,-1,1));
        addView(shelfRow,new LayoutParams(-1,dp(82)));
        chooseFaction(faction);
    }
    @Override protected void onMeasure(int ws,int hs){
        if(header!=null&&shelfScroll!=null){
            float h=MeasureSpec.getSize(hs)/getResources().getDisplayMetrics().density;
            header.getLayoutParams().height=dp(h<300?32:38);
            int shelf=Math.max(58,Math.min(86,Math.round(h*.23f)));
            shelfRow.getLayoutParams().height=dp(shelf);
            if(librarian!=null)librarian.getLayoutParams().width=dp(Math.max(76,shelf+12));
            for(int i=0;i<list.getChildCount();i++){
                list.getChildAt(i).getLayoutParams().width=dp(Math.max(53,Math.min(83,Math.round(shelf*.93f))));
            }
        }
        super.onMeasure(ws,hs);
    }
    boolean closeExchange(){if(!exchangeOpen)return false;toggleExchange(false);return true;}
    private void toggleExchange(boolean open){
        if(exchange==null)return;
        exchangeOpen=open;librarian.setSelected(open);
        name.setVisibility(open?GONE:VISIBLE);identity.setVisibility(open?GONE:VISIBLE);
        bookPages.setVisibility(open?GONE:VISIBLE);tools.setVisibility(open?GONE:VISIBLE);
        tests.setVisibility(!open&&showTests?VISIBLE:GONE);exchange.setVisibility(open?VISIBLE:GONE);
        if(open)exchange.reload(true);reading.scrollTo(0,0);
    }
    private LinearLayout row(Context c){LinearLayout r=new LinearLayout(c);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private TextView label(String value,int sp,int tint){
        TextView t=new TextView(getContext());t.setText(value);t.setTextColor(tint);t.setTextSize(sp);
        t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setPadding(0,dp(3),0,dp(3));return t;
    }
    private Button button(String value,int tint){
        Button b=new Button(getContext());b.setText(value);b.setTextSize(12);FvsAlmanacArt.plaque(b,tint);return b;
    }
    private void chooseFaction(FvsUnit.Faction value){
        closeExchange();
        if(faction==value&&selected!=null)return;
        faction=value;selected=FvsUnit.army(value).get(0);shelfScroll.scrollTo(0,0);refresh();
    }
    private void refresh(){
        freedom.setSelected(faction==FvsUnit.Faction.FREEDOM);safety.setSelected(faction==FvsUnit.Faction.SAFETY);
        int tint=FvsUi.accent(faction);
        if(listedFaction!=faction){
            listedFaction=faction;list.removeAllViews();
            for(FvsUnit unit:FvsUnit.army(faction)){
                FvsAlmanacArt.Volume volume=new FvsAlmanacArt.Volume(getContext(),unit);
                volume.setOnClickListener(v->{closeExchange();if(selected!=unit){selected=unit;refresh();}});
                LayoutParams lp=new LayoutParams(dp(74),-1);lp.setMargins(dp(1),0,dp(1),0);list.addView(volume,lp);
            }
        }
        for(int i=0;i<list.getChildCount();i++){
            FvsAlmanacArt.Volume volume=(FvsAlmanacArt.Volume)list.getChildAt(i);volume.setSelected(volume.unit==selected);
        }
        if(previewed==selected)return;
        previewed=selected;
        name.setText(text(selected.key("name")));identity.setText(text(selected.key("identity")));
        stage.removeAllViews();bookPages.removeAllViews();
        addForm(FvsUnit.Role.DEFENSE,"fvs_defense","defense",tint);
        addForm(FvsUnit.Role.ATTACK,"fvs_attack","attack",tint);
        refreshTools();reading.scrollTo(0,0);
    }
    private void refreshTools(){
        tools.setSelected(showTests);tools.setText(text(showTests?"fvs_army_hide_tools":"fvs_army_tools"));
        tests.removeAllViews();tests.setVisibility(showTests&&!exchangeOpen?VISIBLE:GONE);if(!showTests)return;
        int tint=FvsUi.accent(faction);
        Button model=button(text("fvs_model_lab"),FvsUi.FREEDOM);
        tests.addView(model,new LayoutParams(-1,dp(34)));
        model.setOnClickListener(v->{if(getContext() instanceof android.app.Activity)FvsModelLab.open((android.app.Activity)getContext());});
        tests.addView(label(text("fvs_army_motion"),11,FvsAlmanacArt.INK));
        LinearLayout controls=null;int n=0;
        for(FvsMotion.Clip clip:FvsMotion.Clip.values()){
            if(n++%2==0){controls=row(getContext());tests.addView(controls,new LayoutParams(-1,dp(34)));}
            Button b=button(text(clip.key()),tint);controls.addView(b,new LayoutParams(0,-1,1));
            b.setOnClickListener(v->{defensePreview.play(clip==FvsMotion.Clip.MOVE?FvsMotion.Clip.IDLE:clip);attackPreview.play(clip);});
        }
        if(defensePreview.partCount()+attackPreview.partCount()>0){
            tests.addView(label(text("fvs_army_damage"),11,FvsAlmanacArt.INK));
            LinearLayout forms=row(getContext());
            forms.setGravity(Gravity.TOP);
            tests.addView(forms,new LayoutParams(-1,-2));
            damageControls(forms,defensePreview,"fvs_defense",tint);
            damageControls(forms,attackPreview,"fvs_attack",tint);
            Button repair=button(text("fvs_damage_reset"),tint);tests.addView(repair,new LayoutParams(-1,dp(34)));
            repair.setOnClickListener(v->{defensePreview.repair();attackPreview.repair();refreshTools();});
        }
    }
    private void damageControls(LinearLayout forms,FvsUnitPreview preview,String title,int tint){
        LinearLayout column=new LinearLayout(getContext());column.setOrientation(VERTICAL);
        forms.addView(column,new LayoutParams(0,-2,1));
        column.addView(label(text(title),11,FvsAlmanacArt.INK),new LayoutParams(-1,-2));
        for(int part=0;part<preview.partCount();part++){
            final int index=part;
            Button b=button(text(preview.partKey(part)),tint);column.addView(b,new LayoutParams(-1,dp(34)));
            b.setEnabled(!preview.isPartLost(part));
            b.setOnClickListener(v->{preview.detach(index);b.setEnabled(false);});
        }
    }
    private void addForm(FvsUnit.Role role,String title,String desc,int tint){
        LinearLayout exhibit=new LinearLayout(getContext());exhibit.setOrientation(VERTICAL);exhibit.setPadding(dp(2),dp(2),dp(2),dp(4));
        LayoutParams lp=new LayoutParams(0,-1,1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));stage.addView(exhibit,lp);
        TextView tag=label(text(title),12,FvsAlmanacArt.PAPER);FvsAlmanacArt.plaque(tag,tint);
        exhibit.addView(tag,new LayoutParams(-1,dp(24)));
        FvsUnitPreview preview=new FvsUnitPreview(getContext(),selected,role,true);
        if(role==FvsUnit.Role.DEFENSE)defensePreview=preview;else attackPreview=preview;
        exhibit.addView(preview,new LayoutParams(-1,0,1));
        View stand=new View(getContext());FvsAlmanacArt.exhibit(stand);
        exhibit.addView(stand,new LayoutParams(-1,dp(22)));

        LinearLayout page=new LinearLayout(getContext());page.setOrientation(VERTICAL);
        page.setPadding(dp(4),0,dp(4),dp(4));bookPages.addView(page,new LayoutParams(0,-2,1));
        TextView heading=label(text(title),12,FvsAlmanacArt.INK);heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        page.addView(heading,new LayoutParams(-1,-2));
        TextView info=label(text(selected.key(desc)),10,FvsAlmanacArt.INK);info.setGravity(Gravity.START);
        page.addView(info,new LayoutParams(-1,-2));
        FvsTrial.Stats stats=FvsTrial.stats(selected,role);
        String data=text("fvs_book_base")+"\n"+text("fvs_book_hp")+" "+(int)stats.hp
                +"\n"+text("fvs_book_damage")+" "+(int)stats.damage;
        TextView numbers=label(data,10,FvsAlmanacArt.MUTED_INK);numbers.setGravity(Gravity.START);
        page.addView(numbers,new LayoutParams(-1,-2));
    }
}
