package org.telegram.ui.minigames;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Account-local class catalogue, no message content or network fetches. */
final class CvsCollectionView extends LinearLayout {
    interface Listener {void reroll(CvsRoster.Role role);}
    private static final int PRIMARY=0xffedf2f2, SECONDARY=0xffaeb9c4, ACCENT=0xff80cbb2;
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    private TextView label(String value,int sp,int color) {
        TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp);
        t.setTextColor(color);t.setGravity(Gravity.CENTER);return t;
    }
    private GradientDrawable shape(int tint,int radius){
        return CvsGameUi.shape(getContext(),tint,0xff3c5156,radius);
    }
    private CvsHudButton iconAction(CvsHudButton.Icon icon,String description,Runnable run){
        CvsHudButton v=new CvsHudButton(getContext(),icon);
        v.setContentDescription(description);v.setOnClickListener(w->run.run());return v;
    }
    CvsCollectionView(Context context,CvsRoster.Fighter[] fighters,Runnable back,Runnable audio,Listener listener) {
        super(context);setOrientation(VERTICAL);setBackgroundColor(FvsUi.BG);
        LinearLayout header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);FvsUi.panel(header,FvsUi.FREEDOM);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        header.addView(iconAction(CvsHudButton.Icon.BACK,text("cvs_menu_back"),back),new LayoutParams(dp(54),dp(44)));
        TextView heading=label(text("pvs_collection")+" · "+fighters.length+"/"+CvsRoster.Role.values().length,18,PRIMARY);
        FvsUi.heading(heading);header.addView(heading,new LayoutParams(0,-2,1));
        header.addView(iconAction(CvsHudButton.Icon.MUSIC,text("cvs_audio_settings"),audio),new LayoutParams(dp(54),dp(44)));
        header.setPadding(dp(8),dp(6),dp(8),dp(6));addView(header,new LayoutParams(-1,dp(58)));
        TextView hint=label(text("pvs_collection_hint"),13,SECONDARY);hint.setPadding(dp(16),dp(4),dp(16),dp(12));
        addView(hint,new LayoutParams(-1,-2));
        HorizontalScrollView scroll=new HorizontalScrollView(context);scroll.setFillViewport(true);scroll.setHorizontalScrollBarEnabled(false);scroll.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        addView(scroll,new LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(context);body.setOrientation(HORIZONTAL);body.setGravity(Gravity.CENTER_VERTICAL);
        body.setPadding(dp(12),0,dp(12),dp(14));scroll.addView(body,new HorizontalScrollView.LayoutParams(-2,-1));
        for(CvsRoster.Role role:CvsRoster.orderedRoles()) {
            CvsRoster.Fighter found=null;
            for(CvsRoster.Fighter fighter:fighters)if(fighter.role==role){found=fighter;break;}
            final CvsRoster.Fighter fighter=found;
            LinearLayout row=new LinearLayout(context);row.setOrientation(VERTICAL);row.setGravity(Gravity.CENTER);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);row.setPadding(dp(10),dp(8),dp(10),dp(8));
            FvsUi.panel(row,FvsUi.FREEDOM);
            View portrait=new View(context) {
                private final CvsFighterAvatar avatar=new CvsFighterAvatar();
                private final CvsRoleIcon icon=new CvsRoleIcon();
                @Override protected void onDraw(Canvas c) {
                    if(fighter!=null)avatar.draw(c,fighter,getWidth()*.5f,getHeight()*.5f,Math.min(getWidth(),getHeight())*.5f);
                    else icon.draw(c,CvsBattleModel.Kind.valueOf(role.name()),getWidth(),getHeight());
                }
            };
            row.addView(portrait,new LayoutParams(dp(82),dp(82)));
            LinearLayout identity=new LinearLayout(context);identity.setOrientation(VERTICAL);
            identity.setPadding(dp(8),0,dp(8),0);
            TextView title=label(text("cvs_class_"+role.name().toLowerCase(java.util.Locale.ROOT)),15,PRIMARY);
            title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.END);
            identity.addView(title,new LayoutParams(-1,-2));
            TextView name=label(fighter==null?text("cvs_story_locked"):fighter.name,13,SECONDARY);
            name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);
            identity.addView(name,new LayoutParams(-1,-2));
            row.addView(identity,new LayoutParams(-1,-2));
            if(fighter!=null) {
                CvsHudButton redraw=iconAction(CvsHudButton.Icon.REROLL,text("pvs_reroll")+" · "+title.getText(),()->listener.reroll(role));
                row.addView(redraw,new LayoutParams(dp(44),dp(44)));
            } else {
                CvsHudButton lock=new CvsHudButton(context,CvsHudButton.Icon.LOCK);
                lock.setEnabled(false);lock.setClickable(false);lock.setFocusable(false);
                lock.setContentDescription(text("cvs_story_locked"));
                row.addView(lock,new LayoutParams(dp(44),dp(44)));
                row.setAlpha(.65f);
            }
            LayoutParams rp=new LayoutParams(dp(156),-1);rp.rightMargin=dp(6);body.addView(row,rp);
        }
    }
}
