package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Six compact cards. Same prepared avatar as the board, no additional image loads. */
final class CvsDeckView extends LinearLayout {
    interface Listener { void select(int index); }
    private final LinearLayout[] cards;
    private final CvsRoster.Fighter[] team;
    private final TextView[] costs;
    private final int[] shownSeconds;
    private final boolean[] affordable;
    private final View[] progress;
    private final int[] shownProgress;
    private int selected = -2;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    CvsDeckView(Context context, CvsRoster.Fighter[] team, Listener listener) {
        super(context);
        this.team = team.clone();
        cards = new LinearLayout[team.length];
        costs = new TextView[team.length];
        shownSeconds = new int[team.length];
        java.util.Arrays.fill(shownSeconds, -1);
        affordable = new boolean[team.length];
        progress = new View[team.length];
        shownProgress = new int[team.length];
        java.util.Arrays.fill(shownProgress,-1);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        setPadding(dp(2), dp(2), dp(2), dp(2));
        for (int i = 0; i < team.length; i++) {
            final int index = i;
            CvsRoster.Fighter fighter = team[i];
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(2), dp(3), dp(2), dp(3));
            cards[i] = card;
            View avatar = new View(context) {
                private final CvsFighterAvatar renderer = new CvsFighterAvatar();
                @Override protected void onDraw(Canvas canvas) {
                    renderer.draw(canvas, fighter, getWidth() / 2f, getHeight() / 2f,
                            Math.min(getWidth(), getHeight()) / 2f);
                }
            };
            card.addView(avatar, new LayoutParams(dp(30), dp(30)));
            TextView name = label(fighter.name, 10, 0xffe6edf0);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(name, new LayoutParams(-1, -2));
            TextView cost = label("★ " + fighter.role.price, 12, 0xffffd477);
            costs[i] = cost;
            card.addView(cost, new LayoutParams(-1, -2));
            View bar = new View(context) {
                private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas) {
                    float fraction = Math.max(0,shownProgress[index]) / 20f;
                    paint.setColor(0xff39464c);
                    canvas.drawRoundRect(0,0,getWidth(),getHeight(),dp(2),dp(2),paint);
                    if(fraction>0) {
                        paint.setColor(fighter.role.color);
                        canvas.drawRoundRect(0,0,getWidth()*fraction,getHeight(),dp(2),dp(2),paint);
                    }
                }
            };
            progress[i] = bar;
            LayoutParams barParams = new LayoutParams(-1, dp(3));
            barParams.topMargin = dp(2);
            barParams.leftMargin = barParams.rightMargin = dp(5);
            card.addView(bar,barParams);
            card.setContentDescription(fighter.name + ", " + fighter.role.description() + ", " + fighter.role.price);
            card.setFocusable(true);
            card.setClickable(true);
            card.setOnClickListener(v -> {
                setActive(index);
                listener.select(index);
            });
            LayoutParams params = new LayoutParams(0, -1, 1);
            params.leftMargin = dp(2);
            params.rightMargin = dp(2);
            addView(card, params);
        }
        setActive(0);
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        view.setIncludeFontPadding(false);
        return view;
    }

    void updateBattle(CvsBattleModel battle) {
        for (int i = 0; i < cards.length; i++) {
            int seconds = (int) Math.ceil(battle.cooldowns[i]);
            boolean can = battle.canPlace(i);
            int fraction = Math.round(20*CvsSkeleton.clamp01(1-battle.cooldowns[i]/battle.team[i].cooldown));
            if(shownProgress[i]!=fraction) {
                shownProgress[i]=fraction;
                progress[i].invalidate();
            }
            if (shownSeconds[i] != seconds || affordable[i] != can) {
                shownSeconds[i] = seconds;
                affordable[i] = can;
                costs[i].setText(seconds > 0 ? seconds + " s" : "★ " + team[i].role.price);
                cards[i].setAlpha(can ? 1f : .55f);
            }
        }
    }

    void setActive(int index) {
        if(selected==index) return;
        selected=index;
        for (int i = 0; i < cards.length; i++) {
            boolean active = i == index;
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(active ? 0xff263c36 : 0xff202b31);
            bg.setCornerRadius(dp(10));
            bg.setStroke(dp(1), active ? team[i].role.color : 0xff39464c);
            cards[i].setBackground(bg);
            cards[i].setSelected(active);
        }
    }
}
