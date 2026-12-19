package org.telegram.ui.minigames;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Symmetric, scrollable local menu. Campaign cards share exactly the same geometry. */
final class CvsMenuView extends FrameLayout {
    interface Listener { void campaign(CvsCampaign campaign); }
    interface LevelListener { void level(CvsStoryLevel level); }
    private static final int BACKGROUND=0xff14191e, CARD=0xff222b31, PRIMARY=0xfff0f3f5, SECONDARY=0xffaeb9c4;
    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }
    private int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }

    CvsMenuView(Context context,CvsCampaign selected,Runnable back,Runnable audio,Runnable test,Listener listener,CvsCampaignProgress progress,LevelListener levels,Runnable collection) {
        super(context);
        setBackgroundColor(BACKGROUND);
        LinearLayout shell=new LinearLayout(context);
        shell.setOrientation(LinearLayout.VERTICAL);
        addView(shell,new LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8),dp(6),dp(8),dp(6));
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        header.addView(headerButton(CvsHudButton.Icon.BACK,text(selected==null?"minigames_exit":"cvs_menu_back"),back),new LinearLayout.LayoutParams(dp(52),dp(44)));
        TextView heading=label(text(selected==null?"cvs_menu_title":selected.title),19,PRIMARY);
        heading.setPadding(dp(4),0,dp(4),0);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(headerButton(CvsHudButton.Icon.MUSIC,text("cvs_audio_settings"),audio),new LinearLayout.LayoutParams(dp(52),dp(44)));
        shell.addView(header,new LinearLayout.LayoutParams(-1,dp(60)));

        ScrollView scroll=new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER);
        body.setPadding(dp(16),dp(16),dp(16),dp(24));
        scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        if(selected==null) {
            addLabel(body,"PvS",48,PRIMARY,0);
            addLabel(body,text("cvs_menu_subtitle"),14,SECONDARY,4);
            LinearLayout cards=new LinearLayout(context);
            cards.setOrientation(LinearLayout.HORIZONTAL);
            cards.setGravity(Gravity.CENTER);
            cards.setBaselineAligned(false);
            LinearLayout.LayoutParams row=new LinearLayout.LayoutParams(-1,-2);
            row.topMargin=dp(24);body.addView(cards,row);
            for(CvsCampaign campaign:CvsCampaign.values()) {
                LinearLayout card=campaignCard(campaign,()->listener.campaign(campaign));
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(232),1);
                cp.setMargins(dp(4),0,dp(4),0);
                cards.addView(card,cp);
            }
            TextView testButton=action(text("pvs_portrait_test"),test);
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,dp(54));
            tp.setMargins(dp(4),dp(18),dp(4),0);
            body.addView(testButton,tp);
            addLabel(body,text("pvs_portrait_desc"),12,SECONDARY,6);
        } else {
            Emblem emblem=new Emblem(context,selected);
            body.addView(emblem,new LinearLayout.LayoutParams(dp(112),dp(112)));
            addLabel(body,text(selected.title),25,PRIMARY,12);
            addLabel(body,text(selected.guide),17,selected.accent,12);
            addLabel(body,text(selected.description),15,SECONDARY,8);
            if(selected==CvsCampaign.CHATS && progress!=null) {
                addLabel(body,text("cvs_story_coins")+": "+progress.coins,14,selected.accent,18);
                TextView collectionButton=action(text("pvs_collection"),collection);
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(52));
                cp.setMargins(dp(4),dp(10),dp(4),0);
                body.addView(collectionButton,cp);
                for(CvsStoryLevel level:CvsStoryLevel.values()) {
                    boolean ready=level.available(progress);
                    String state=!level.playable?text("cvs_campaign_pending_short")
                            :level.number<=progress.completed?text("cvs_story_completed")
                            :ready?text("cvs_story_play"):text("cvs_story_locked");
                    LinearLayout entry=new LinearLayout(context);
                    entry.setOrientation(LinearLayout.VERTICAL);entry.setGravity(Gravity.CENTER);
                    entry.setPadding(dp(8),dp(10),dp(8),dp(10));
                    boolean completed=level.number<=progress.completed;
                    entry.setBackground(CvsGameUi.surface(context,ready?0xff253439:0xff1a2328,
                            completed?0xff527b6b:ready?0xff52686a:0xff2b383e,14,true));
                    addLabel(entry,text("cvs_story_level")+" "+level.number+" · "+text("cvs_story_level_"+level.number),16,PRIMARY,0);
                    addLabel(entry,state,12,completed?0xff80cbb2:SECONDARY,4);
                    entry.setContentDescription(text("cvs_story_level")+" "+level.number+" · "+text("cvs_story_level_"+level.number)+" · "+state);
                    entry.setOnClickListener(v->levels.level(level));
                    entry.setEnabled(ready);entry.setFocusable(ready);entry.setAlpha(ready?1f:.65f);
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
                    lp.setMargins(dp(4),dp(8),dp(4),0);body.addView(entry,lp);
                }
            } else addLabel(body,text(selected==CvsCampaign.CHATS?"cvs_story_save_error":"cvs_campaign_pending"),14,SECONDARY,26);
            TextView returnButton=action(text("cvs_menu_back"),back);
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(52));
            bp.setMargins(dp(4),dp(20),dp(4),0);body.addView(returnButton,bp);
        }
        addLabel(body,text("cvs_fiction_notice"),11,SECONDARY,20);
    }

    private LinearLayout campaignCard(CvsCampaign campaign,Runnable click) {
        LinearLayout card=new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(10),dp(12),dp(10),dp(12));
        card.setBackground(surface(CARD,20));
        card.setClickable(true);card.setFocusable(true);
        card.setContentDescription(text(campaign.title)+", "+text(campaign.guide)+", "+text(campaign==CvsCampaign.CHATS?"cvs_story_levels":"cvs_campaign_pending_short"));
        card.setOnClickListener(v->click.run());
        card.addView(new Emblem(getContext(),campaign),new LinearLayout.LayoutParams(dp(66),dp(66)));
        TextView title=label(text(campaign.title),17,PRIMARY);
        title.setMaxLines(3);
        card.addView(title,new LinearLayout.LayoutParams(-1,0,1));
        addLabel(card,text(campaign.guide),13,campaign.accent,3);
        addLabel(card,text(campaign==CvsCampaign.CHATS?"cvs_story_levels":"cvs_campaign_pending_short"),11,SECONDARY,10);
        return card;
    }
    private CvsHudButton headerButton(CvsHudButton.Icon symbol,String description,Runnable click) {
        CvsHudButton v=new CvsHudButton(getContext(),symbol);
        v.setContentDescription(description);
        v.setOnClickListener(w->click.run());return v;
    }
    private TextView action(String title,Runnable click) {
        TextView v=label(title,16,PRIMARY);
        v.setBackground(surface(CARD,18));v.setFocusable(true);
        v.setOnClickListener(w->click.run());return v;
    }
    private RippleDrawable surface(int color,int radius) {
        return CvsGameUi.surface(getContext(),color,0xff3c5156,radius,true);
    }
    private TextView label(String value,int size,int color) {
        TextView v=new TextView(getContext());
        v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER);
        return v;
    }
    private void addLabel(LinearLayout parent,String value,int size,int color,int margin) {
        TextView v=label(value,size,color);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(margin);parent.addView(v,lp);
    }

    /** Original neutral symbols, not final character portraits or real logos. */
    private static final class Emblem extends View {
        private final CvsCampaign campaign;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        Emblem(Context context,CvsCampaign campaign){super(context);this.campaign=campaign;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float scale=Math.min(getWidth(),getHeight())/100f;
            int save=canvas.save();canvas.translate(getWidth()*.5f,getHeight()*.5f);canvas.scale(scale,scale);
            paint.setColor(0xff303c42);canvas.drawCircle(0,0,47,paint);
            paint.setColor(campaign.accent);
            if(campaign==CvsCampaign.CHATS) {
                canvas.drawRoundRect(-30,-23,30,17,12,12,paint);
                path.rewind();path.moveTo(-20,12);path.lineTo(-20,27);path.lineTo(-4,15);path.close();canvas.drawPath(path,paint);
                paint.setColor(0xff303c42);
                for(int i=-1;i<=1;i++)canvas.drawCircle(i*13,-3,3.8f,paint);
            } else {
                canvas.drawRoundRect(-29,-22,29,25,11,11,paint);
                canvas.drawRoundRect(-37,-6,-25,10,4,4,paint);
                canvas.drawRoundRect(25,-6,37,10,4,4,paint);
                canvas.drawRoundRect(-2,-34,2,-20,2,2,paint);canvas.drawCircle(0,-34,5,paint);
                paint.setColor(0xff303c42);canvas.drawRoundRect(-20,-12,20,11,6,6,paint);
                paint.setColor(campaign.accent);canvas.drawCircle(-9,-1,3.5f,paint);canvas.drawCircle(9,-1,3.5f,paint);
            }
            canvas.restoreToCount(save);
        }
    }
}
