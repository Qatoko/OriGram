package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Six compact cards. Same prepared avatar as the board, no additional image loads. */
final class CvsDeckView extends LinearLayout {
    interface Listener { void select(int index); }
    interface DragListener {
        boolean begin(int index);
        void move(float rawX,float rawY);
        void finish(float rawX,float rawY);
        void cancel();
    }
    private DragListener dragListener;
    void setDragListener(DragListener value) { dragListener=value; }
    private final LinearLayout[] cards;
    private final CvsRoster.Fighter[] team;
    private final TextView[] costs;
    private final int[] shownSeconds;
    private final int[] shownDeficit;
    private final View[] portraits;
    private final TextView[] states;
    private final GradientDrawable[] backgrounds;
    private final View[] progress;
    private final int[] shownProgress;
    private int selected = -2;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    CvsDeckView(Context context, CvsRoster.Fighter[] team, Listener listener) {
        this(context,team,listener,false);
    }
    CvsDeckView(Context context, CvsRoster.Fighter[] team, Listener listener,boolean portrait) {
        super(context);
        this.team = team.clone();
        cards = new LinearLayout[team.length];
        costs = new TextView[team.length];
        shownSeconds = new int[team.length];
        java.util.Arrays.fill(shownSeconds, -1);
        shownDeficit = new int[team.length];
        java.util.Arrays.fill(shownDeficit,-1);
        portraits=new View[team.length];
        states=new TextView[team.length];
        backgrounds=new GradientDrawable[team.length];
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
            card.setPadding(dp(2), dp(1), dp(2), dp(1));
            cards[i] = card;
            GradientDrawable bg=new GradientDrawable();
            bg.setCornerRadius(dp(10));
            backgrounds[i]=bg;
            card.setBackground(bg);
            View avatar = new View(context) {
                private final CvsFighterAvatar renderer = new CvsFighterAvatar();
                @Override protected void onDraw(Canvas canvas) {
                    renderer.draw(canvas, fighter, getWidth() / 2f, getHeight() / 2f,
                            Math.min(getWidth(), getHeight()) / 2f);
                }
            };
            portraits[i]=avatar;
            LinearLayout emblem=new LinearLayout(context);
            emblem.setOrientation(HORIZONTAL);
            emblem.setGravity(Gravity.CENTER);
            emblem.addView(avatar,new LayoutParams(dp(portrait?25:20),dp(portrait?25:20)));
            View roleIcon=new View(context) {
                private final CvsRoleIcon icon=new CvsRoleIcon();
                @Override protected void onDraw(Canvas canvas) {
                    icon.draw(canvas,CvsBattleModel.Kind.valueOf(fighter.role.name()),getWidth(),getHeight(),portrait?fighter.role.color:0xffe6edf0);
                }
            };
            roleIcon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            LayoutParams iconParams=new LayoutParams(dp(16),dp(16));
            iconParams.leftMargin=dp(3);
            emblem.addView(roleIcon,iconParams);
            card.addView(emblem,new LayoutParams(-1,dp(portrait?25:20)));
            if(!portrait){
                TextView name = label(fighter.name, 10, 0xffe6edf0);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                card.addView(name, new LayoutParams(-1, -2));
            }
            TextView cost = label("★ " + fighter.role.price, 12, 0xffffd477);
            costs[i] = cost;
            LinearLayout bottom=new LinearLayout(context);
            bottom.setOrientation(portrait?VERTICAL:HORIZONTAL);bottom.setGravity(Gravity.CENTER);
            bottom.addView(cost,new LayoutParams(-2,-2));
            TextView state=label(" ",9,0xffaeb9c4);
            state.setSingleLine(true);
            states[i]=state;
            LayoutParams stateParams=new LayoutParams(-2,-2);
            stateParams.leftMargin=portrait?0:dp(3);
            bottom.addView(state,stateParams);
            card.addView(bottom,new LayoutParams(-1,-2));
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
            LayoutParams barParams = new LayoutParams(-1, dp(2));
            barParams.topMargin = dp(1);
            barParams.leftMargin = barParams.rightMargin = dp(5);
            card.addView(bar,barParams);
            card.setContentDescription(fighter.name + ", " + fighter.role.description() + ", " + fighter.role.price);
            card.setFocusable(true);
            card.setClickable(true);
            card.setOnClickListener(v -> listener.select(index));
            card.setOnTouchListener(new View.OnTouchListener() {
                private final int slop=ViewConfiguration.get(context).getScaledTouchSlop();
                private float x,y;
                private boolean moved,dragging,cancelled;
                @Override public boolean onTouch(View v,MotionEvent event) {
                    switch(event.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            x=event.getRawX();y=event.getRawY();
                            moved=dragging=cancelled=false;
                            v.setPressed(true);
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            if(cancelled)return true;
                            float dx=event.getRawX()-x,dy=event.getRawY()-y;
                            if(!moved && dx*dx+dy*dy>slop*slop) {
                                moved=true;v.setPressed(false);
                                dragging=dragListener!=null && dragListener.begin(index);
                                if(dragging)v.getParent().requestDisallowInterceptTouchEvent(true);
                            }
                            if(dragging)dragListener.move(event.getRawX(),event.getRawY());
                            return true;
                        case MotionEvent.ACTION_UP:
                            if(dragging)dragListener.finish(event.getRawX(),event.getRawY());
                            else if(!moved && !cancelled)v.performClick();
                            v.setPressed(false);
                            dragging=false;
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                            return true;
                        case MotionEvent.ACTION_POINTER_DOWN:
                        case MotionEvent.ACTION_CANCEL:
                            if(dragging)dragListener.cancel();
                            cancelled=true;dragging=false;v.setPressed(false);
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                            return true;
                        default:return true;
                    }
                }
            });
            LayoutParams params = new LayoutParams(0, -1, 1);
            params.leftMargin = dp(2);
            params.rightMargin = dp(2);
            addView(card, params);
        }
        setActive(-1);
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
            int deficit=Math.max(0,battle.team[i].price-battle.balance);
            int fraction = Math.round(20*CvsSkeleton.clamp01(1-battle.cooldowns[i]/battle.team[i].cooldown));
            if(shownProgress[i]!=fraction) {
                shownProgress[i]=fraction;
                progress[i].invalidate();
            }
            if (shownSeconds[i] != seconds || shownDeficit[i] != deficit) {
                shownSeconds[i] = seconds;
                shownDeficit[i] = deficit;
                costs[i].setTextColor(deficit>0?0xffffa69a:0xffffd477);
                states[i].setText(seconds>0?"⏱ "+seconds+"s":deficit>0?"−"+deficit+" ★":" ");
                states[i].setTextColor(seconds>0?0xffb5c3d5:0xffffa69a);
                portraits[i].setAlpha(deficit>0?.42f:seconds>0?.65f:1f);
                cards[i].setContentDescription(team[i].name+", "+team[i].role.description()+", "+team[i].role.price
                        +(deficit>0?", "+ "−"+deficit+" ★":"")
                        +(seconds>0?", "+seconds+" s":""));
                updateBackground(i);
            }
        }
    }

    void setActive(int index) {
        if(selected==index) return;
        selected=index;
        for (int i = 0; i < cards.length; i++) updateBackground(i);
    }

    private void updateBackground(int i) {
        boolean active=i==selected;
        boolean poor=shownDeficit[i]>0;
        boolean charging=shownSeconds[i]>0;
        GradientDrawable bg=backgrounds[i];
        bg.setColor(active?0xff263c36:poor?0xff32262a:charging?0xff222a37:0xff202b31);
        bg.setStroke(dp(active?2:1),active?team[i].role.color:poor?0xff895d5e:charging?0xff53657c:0xff39464c);
        cards[i].setSelected(active);
    }
}
