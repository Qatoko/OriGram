package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.OriGramSettingsStrings;

import java.util.ArrayList;

/** Portrait forwarding-style list: identity, role, price and selection, no chat messages. */
final class CvsRosterPicker extends LinearLayout {
    interface Listener { void start(CvsRoster.Fighter[] team); }
    private final ArrayList<CvsRoster.Fighter> candidates;
    private final CvsTeamSelection selection;
    private final boolean story;
    private final int limit;
    private final View[] roleIcons;
    private final LinearLayout[] rows;
    private final TextView counter;
    private final TextView advice;
    private final Button start;
    private final LinearLayout slots;
    private final TextView[] slotLabels;
    private final android.graphics.Paint emptySlotPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    CvsRosterPicker(Context context, ArrayList<CvsRoster.Fighter> fighters, Runnable exit, Runnable audioSettings, Listener listener) {
        this(context,fighters,exit,audioSettings,listener,false);
    }

    CvsRosterPicker(Context context, ArrayList<CvsRoster.Fighter> fighters, Runnable exit, Runnable audioSettings, Listener listener,boolean story) {
        super(context);
        candidates = new ArrayList<>(fighters);
        CvsRoster.sortByUnlockOrder(candidates);
        this.story=story;
        limit=story?Math.min(fighters.size(),CvsRoster.TEAM_SIZE):CvsRoster.TEAM_SIZE;
        selection = new CvsTeamSelection(fighters.size(), limit);
        slotLabels = new TextView[limit];
        roleIcons = new View[candidates.size()];
        rows = new LinearLayout[fighters.size()];
        setOrientation(VERTICAL);
        setBackgroundColor(0xff14191e);

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        header.setPadding(dp(8),dp(6),dp(8),dp(6));
        CvsHudButton back = new CvsHudButton(context,CvsHudButton.Icon.BACK);
        back.setContentDescription(text("cvs_menu_back"));
        back.setOnClickListener(v -> exit.run());
        header.addView(back, new LayoutParams(dp(52), dp(44)));
        LinearLayout heading = new LinearLayout(context);
        heading.setOrientation(VERTICAL);
        TextView title = label(text(story?"pvs_story_choose":"cvs_choose_fighters"), 18, 0xfff0f3f5);
        title.setGravity(Gravity.CENTER);
        heading.addView(title);
        counter = label("", 13, 0xffaeb9c4);
        counter.setGravity(Gravity.CENTER);
        heading.addView(counter);
        header.addView(heading, new LayoutParams(0, -2, 1));
        CvsHudButton sound=new CvsHudButton(context,CvsHudButton.Icon.MUSIC);
        sound.setContentDescription(text("cvs_audio_settings"));
        sound.setOnClickListener(v -> audioSettings.run());
        header.addView(sound,new LayoutParams(dp(52),dp(44)));
        addView(header, new LayoutParams(-1, dp(58)));
        emptySlotPaint.setColor(0xff334047);
        emptySlotPaint.setStyle(android.graphics.Paint.Style.STROKE);
        emptySlotPaint.setStrokeWidth(dp(1));
        slots = new LinearLayout(context);
        slots.setGravity(Gravity.CENTER);
        slots.setPadding(dp(12), 0, dp(12), dp(6));
        for (int i = 0; i < slotLabels.length; i++) {
            final int slot = i;
            LinearLayout cell = new LinearLayout(context);
            cell.setOrientation(VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(2), dp(6), dp(2), dp(6));
            View portrait = new View(context) {
                private final CvsFighterAvatar renderer = new CvsFighterAvatar();
                @Override protected void onDraw(Canvas canvas) {
                    if (slot < selection.count()) {
                        renderer.draw(canvas, candidates.get(selection.at(slot)),
                                getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) / 2f);
                    } else {
                        android.graphics.Paint p = emptySlotPaint;
                        canvas.drawCircle(getWidth() / 2f, getHeight() / 2f,
                                Math.min(getWidth(), getHeight()) / 2f - dp(1), p);
                    }
                }
            };
            cell.addView(portrait, new LayoutParams(dp(32), dp(32)));
            TextView number = label(Integer.toString(i + 1), 11, 0xffaeb9c4);
            number.setGravity(Gravity.CENTER);
            number.setSingleLine(true);
            number.setEllipsize(TextUtils.TruncateAt.END);
            slotLabels[i] = number;
            cell.addView(number, new LayoutParams(-1, -2));
            cell.setOnClickListener(v -> {
                if (slot < selection.count()) toggle(selection.at(slot));
            });
            LayoutParams cellParams=new LayoutParams(0,-2,1);
            cellParams.setMargins(dp(2),0,dp(2),0);
            slots.addView(cell,cellParams);
        }
        addView(slots, new LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(VERTICAL);
        list.setPadding(dp(12),dp(6),dp(12),dp(6));
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));
        addView(scroll, new LayoutParams(-1, 0, 1));
        for (int i = 0; i < fighters.size(); i++) {
            final int index = i;
            CvsRoster.Fighter fighter = candidates.get(i);
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(6), dp(12), dp(6));
            rows[i] = row;

            View avatar = new View(context) {
                private final CvsFighterAvatar renderer = new CvsFighterAvatar();
                @Override protected void onDraw(Canvas canvas) {
                    renderer.draw(canvas, fighter, getWidth() / 2f, getHeight() / 2f,
                            Math.min(getWidth(), getHeight()) / 2f);
                }
            };
            row.addView(avatar, new LayoutParams(dp(48), dp(48)));
            LinearLayout identity = new LinearLayout(context);
            identity.setOrientation(VERTICAL);
            identity.setPadding(dp(12), 0, dp(8), 0);
            TextView name = label(fighter.name, 16, 0xfff0f3f5);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            identity.addView(name);
            TextView desc = label(fighter.role.description(), 13, 0xffaeb9c4);
            desc.setMaxLines(2);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            identity.addView(desc);
            row.addView(identity, new LayoutParams(0, -2, 1));
            CvsHudValue price=new CvsHudValue(context,14);
            price.setValue(Integer.toString(fighter.role.price),CvsHudValue.Icon.STAR,0xffffd477);
            price.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(price,new LayoutParams(dp(58),dp(30)));
            View emblem=new View(context) {
                private final CvsRoleIcon icon=new CvsRoleIcon();
                private final android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                private final CvsBattleModel.Kind kind=CvsBattleModel.Kind.valueOf(fighter.role.name());
                @Override protected void onDraw(Canvas c){
                    super.onDraw(c);
                    int position=selection.position(index);
                    float cx=getWidth()*.5f,cy=getHeight()*.5f;
                    if(position>=0){
                        p.setColor(fighter.role.color);p.setStyle(android.graphics.Paint.Style.STROKE);
                        p.setStrokeWidth(dp(1.5f));
                        c.drawCircle(cx,cy,dp(16),p);
                    }
                    int size=dp(22),save=c.save();
                    c.translate(cx-size*.5f,cy-size*.5f);
                    icon.draw(c,kind,size,size,fighter.role.color);
                    c.restoreToCount(save);
                    if(position>=0){
                        float x=cx+dp(12),y=cy-dp(12);
                        p.setStyle(android.graphics.Paint.Style.FILL);p.setColor(0xff14191e);
                        c.drawCircle(x,y,dp(8),p);
                        p.setColor(fighter.role.color);c.drawCircle(x,y,dp(7),p);
                        p.setColor(0xff14191e);p.setTextAlign(android.graphics.Paint.Align.CENTER);
                        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);p.setTextSize(dp(10));
                        c.drawText(Integer.toString(position+1),x,y-(p.ascent()+p.descent())*.5f,p);
                    }
                }
            };
            emblem.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            roleIcons[i]=emblem;
            row.addView(emblem,new LayoutParams(dp(42),dp(48)));
            row.setFocusable(true);
            row.setClickable(true);
            row.setContentDescription(fighter.name + ", " + fighter.role.description() + ", " + fighter.role.price);
            row.setOnClickListener(v -> toggle(index));
            LayoutParams rowParams=new LayoutParams(-1,dp(72));
            rowParams.bottomMargin=dp(6);
            list.addView(row,rowParams);
        }
        TextView fiction = label(text("cvs_fiction_notice"), 11, 0xffaeb9c4);
        fiction.setGravity(Gravity.CENTER);
        fiction.setPadding(dp(12), dp(3), dp(12), 0);
        addView(fiction, new LayoutParams(-1, -2));
        advice = label("", 12, 0xffaeb9c4);
        advice.setGravity(Gravity.CENTER);
        advice.setPadding(dp(12), dp(4), dp(12), 0);
        addView(advice, new LayoutParams(-1, -2));
        start = new Button(context);
        CvsHudButton.styleText(start);
        start.setText(text(story?"pvs_story_start":"cvs_start_test"));
        start.setOnClickListener(v -> {
            if (!canStart()) return;
            CvsRoster.Fighter[] team = new CvsRoster.Fighter[selection.count()];
            for (int i = 0; i < team.length; i++) team[i] = candidates.get(selection.at(i));
            listener.start(team);
        });
        LayoutParams bottom = new LayoutParams(-1, dp(54));
        bottom.setMargins(dp(12), dp(6), dp(12), dp(8));
        addView(start, bottom);
        refresh();
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private void toggle(int i) {
        if (selection.toggle(i)) refresh();
    }

    private boolean canStart(){return story?selection.count()>0:selection.full();}

    private void refresh() {
        for (int i = 0; i < candidates.size(); i++) {
            int position = selection.position(i);
            boolean checked = position >= 0;
            roleIcons[i].invalidate();
            rows[i].setBackground(CvsGameUi.surface(getContext(),checked?0xff243b36:0xff222d32,
                    checked?0xff80cbb2:0xff3c5156,14,true));
            rows[i].setSelected(checked);
        }
        for (int i = 0; i < slotLabels.length; i++) {
            LinearLayout cell = (LinearLayout) slots.getChildAt(i);
            boolean filled = i < selection.count();
            slotLabels[i].setText(filled ? candidates.get(selection.at(i)).name : Integer.toString(i + 1));
            cell.setContentDescription(slotLabels[i].getText());
            cell.setEnabled(filled);
            cell.setBackground(CvsGameUi.surface(getContext(),filled?0xff243b36:0xff1a2328,
                    filled?0xff527b6b:0xff334047,10,filled));
            cell.getChildAt(0).invalidate();
        }
        counter.setText(selection.count() + " / " + limit);
        start.setEnabled(canStart());
        start.setAlpha(canStart()?1f:.55f);
        CvsBattleModel.Kind[] kinds = new CvsBattleModel.Kind[selection.count()];
        for (int i = 0; i < kinds.length; i++)
            kinds[i] = CvsBattleModel.Kind.valueOf(candidates.get(selection.at(i)).role.name());
        CvsTeamAdvice.Advice recommendation = CvsTeamAdvice.evaluate(kinds);
        advice.setText(text(recommendation == CvsTeamAdvice.Advice.ADD_ATTACKER
                ? "cvs_advice_attack" : recommendation == CvsTeamAdvice.Advice.ADD_ECONOMY
                ? "cvs_advice_economy" : "cvs_advice_ready"));
        advice.setTextColor(recommendation == CvsTeamAdvice.Advice.READY ? 0xff70bea9 : 0xffd5b875);
    }
}
