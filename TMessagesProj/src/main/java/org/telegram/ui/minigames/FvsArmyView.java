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
    private final LinearLayout list,stage,details,header,bookPages,spread,overview;
    private final TextView name,unitClass,identity;
    private final Button freedom,safety;
    private final HorizontalScrollView shelfScroll;
    private final ScrollView reading;
    private FvsUnit.Faction faction=FvsUnit.Faction.FREEDOM;
    private FvsUnit selected,previewed;
    private FvsUnit.Faction listedFaction;
    private FvsUnitPreview defensePreview,attackPreview;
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
        spread=row(c);spread.setBaselineAligned(false);spread.setGravity(Gravity.TOP);
        details.addView(spread,new LayoutParams(-1,-2));
        overview=new LinearLayout(c);overview.setOrientation(VERTICAL);
        overview.setPadding(0,0,dp(9),0);spread.addView(overview,new LayoutParams(0,-2,1));
        name=label("",19,FvsAlmanacArt.INK);name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);name.setGravity(Gravity.START);
        overview.addView(name,new LayoutParams(-1,-2));
        unitClass=label("",11,FvsAlmanacArt.MUTED_INK);unitClass.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);unitClass.setGravity(Gravity.START);
        overview.addView(unitClass,new LayoutParams(-1,-2));
        identity=label("",12,FvsAlmanacArt.INK);identity.setGravity(Gravity.START);identity.setLineSpacing(dp(2),1);
        overview.addView(identity,new LayoutParams(-1,-2));
        stage.setContentDescription(text("fvs_book_touch_hint"));
        bookPages=new LinearLayout(c);bookPages.setOrientation(VERTICAL);
        bookPages.setPadding(dp(9),0,0,0);spread.addView(bookPages,new LayoutParams(0,-2,1));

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
    // The book can still scroll on compact displays. A vertical gesture
    // starting at its corresponding edge belongs to the world camera.
    private final int[] readingLocation=new int[2];
    boolean allowsWorldExit(float rawX,float rawY,float fingerDy){
        reading.getLocationOnScreen(readingLocation);
        boolean inside=rawX>=readingLocation[0]&&rawX<readingLocation[0]+reading.getWidth()
                &&rawY>=readingLocation[1]&&rawY<readingLocation[1]+reading.getHeight();
        return !inside||!reading.canScrollVertically(fingerDy>0?-1:1);
    }
    boolean closeExchange(){if(!exchangeOpen)return false;toggleExchange(false);return true;}
    private void toggleExchange(boolean open){
        if(exchange==null)return;
        exchangeOpen=open;librarian.setSelected(open);
        spread.setVisibility(open?GONE:VISIBLE);exchange.setVisibility(open?VISIBLE:GONE);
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
        name.setText(text(selected.key("name")));unitClass.setText(text(selected.key("class")));
        identity.setText(text(selected.key("book")));
        stage.removeAllViews();bookPages.removeAllViews();
        addForm(FvsUnit.Role.DEFENSE,"fvs_defense",0xff41776f);
        addForm(FvsUnit.Role.ATTACK,"fvs_attack",0xffa05d43);
        reading.scrollTo(0,0);
    }
    private void addForm(FvsUnit.Role role,String title,int tint){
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
        page.setPadding(dp(4),dp(2),dp(4),dp(3));
        android.graphics.drawable.GradientDrawable surface=new android.graphics.drawable.GradientDrawable();
        surface.setColor(FvsUi.mix(FvsAlmanacArt.PAPER,tint,.10f));surface.setCornerRadius(dp(5));
        page.setBackground(surface);
        LayoutParams block=new LayoutParams(-1,-2);block.bottomMargin=dp(5);bookPages.addView(page,block);
        TextView heading=label(text(title),12,tint);heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.START);page.addView(heading,new LayoutParams(-1,-2));
        FvsTrial.Stats stats=FvsTrial.stats(selected,role);
        stat(page,true,(int)stats.hp,tint);
        if(FvsBookProfile.showsDamage(selected,role))stat(page,false,(int)stats.damage,tint);
        FvsBookProfile.Feature[] features=FvsBookProfile.features(selected,role);
        if(features.length>0){
            LinearLayout icons=row(getContext());icons.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            page.addView(icons,new LayoutParams(-1,dp(25)));
            for(FvsBookProfile.Feature feature:features){
                FvsBookGlyph glyph=new FvsBookGlyph(getContext(),feature,tint);
                String titleText=text(feature.key());
                glyph.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
                glyph.setContentDescription(titleText);
                glyph.setOnClickListener(v->android.widget.Toast.makeText(getContext(),titleText,android.widget.Toast.LENGTH_SHORT).show());
                if(android.os.Build.VERSION.SDK_INT>=26)glyph.setTooltipText(titleText);
                LayoutParams glp=new LayoutParams(dp(25),-1);glp.rightMargin=dp(3);icons.addView(glyph,glp);
            }
        }
    }
    private void stat(LinearLayout page,boolean health,int value,int tint){
        LinearLayout line=row(getContext());line.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        page.addView(line,new LayoutParams(-1,dp(26)));
        int ink=health?0xff397268:0xff9b573d;
        FvsBookGlyph glyph=new FvsBookGlyph(getContext(),health,ink);
        line.addView(glyph,new LayoutParams(dp(23),-1));
        TextView number=label(Integer.toString(value),19,ink);
        number.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);number.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        number.setSingleLine(true);FvsUi.fit(number,10,19,1);
        number.setContentDescription(text(health?"fvs_book_hp":"fvs_book_damage")+" "+value);
        line.addView(number,new LayoutParams(0,-1,1));
    }
}
