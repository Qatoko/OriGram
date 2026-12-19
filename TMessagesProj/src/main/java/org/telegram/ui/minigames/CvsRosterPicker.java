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
    private final boolean[] selected;
    private final TextView[] checks;
    private final LinearLayout[] rows;
    private final TextView counter;
    private final Button start;
    private int count;

    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    CvsRosterPicker(Context context, ArrayList<CvsRoster.Fighter> fighters, Runnable exit, Listener listener) {
        super(context);
        candidates = fighters;
        selected = new boolean[fighters.size()];
        checks = new TextView[fighters.size()];
        rows = new LinearLayout[fighters.size()];
        setOrientation(VERTICAL);
        setBackgroundColor(0xff14191e);

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = new Button(context);
        back.setText(text("minigames_exit"));
        back.setOnClickListener(v -> exit.run());
        header.addView(back, new LayoutParams(dp(88), -2));
        LinearLayout heading = new LinearLayout(context);
        heading.setOrientation(VERTICAL);
        TextView title = label(text("cvs_choose_fighters"), 18, 0xfff0f3f5);
        title.setGravity(Gravity.CENTER);
        heading.addView(title);
        counter = label("", 13, 0xffaeb9c4);
        counter.setGravity(Gravity.CENTER);
        heading.addView(counter);
        header.addView(heading, new LayoutParams(0, -2, 1));
        View spacer = new View(context);
        header.addView(spacer, new LayoutParams(dp(88), 1));
        addView(header, new LayoutParams(-1, dp(58)));

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(VERTICAL);
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));
        addView(scroll, new LayoutParams(-1, 0, 1));
        for (int i = 0; i < fighters.size(); i++) {
            final int index = i;
            CvsRoster.Fighter fighter = fighters.get(i);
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
            TextView price = label("★ " + fighter.role.price, 15, 0xffffd477);
            price.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            row.addView(price, new LayoutParams(dp(64), -2));
            TextView check = label("○", 23, 0xff88979f);
            check.setGravity(Gravity.CENTER);
            checks[i] = check;
            row.addView(check, new LayoutParams(dp(34), dp(48)));
            row.setFocusable(true);
            row.setClickable(true);
            row.setContentDescription(fighter.name + ", " + fighter.role.description() + ", " + fighter.role.price);
            row.setOnClickListener(v -> toggle(index));
            list.addView(row, new LayoutParams(-1, dp(70)));
            View divider = new View(context);
            divider.setBackgroundColor(0xff29343a);
            LayoutParams dividerParams = new LayoutParams(-1, dp(1));
            dividerParams.leftMargin = dp(72);
            list.addView(divider, dividerParams);
        }
        start = new Button(context);
        start.setText(text("cvs_start_test"));
        start.setOnClickListener(v -> {
            if (count != CvsRoster.TEAM_SIZE) return;
            CvsRoster.Fighter[] team = new CvsRoster.Fighter[count];
            int next = 0;
            for (int i = 0; i < selected.length; i++) if (selected[i]) team[next++] = candidates.get(i);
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
        if (!selected[i] && count >= CvsRoster.TEAM_SIZE) return;
        selected[i] = !selected[i];
        count += selected[i] ? 1 : -1;
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < selected.length; i++) {
            checks[i].setText(selected[i] ? "✓" : "○");
            checks[i].setTextColor(selected[i] ? 0xff70bea9 : 0xff88979f);
            rows[i].setBackgroundColor(selected[i] ? 0xff243b36 : Color.TRANSPARENT);
            rows[i].setSelected(selected[i]);
        }
        counter.setText(count + " / " + CvsRoster.TEAM_SIZE);
        start.setEnabled(count == CvsRoster.TEAM_SIZE);
    }
}
