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
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Symmetric, scrollable local menu. Campaign cards share exactly the same geometry. */
final class CvsMenuView extends FrameLayout {
    interface Listener { void campaign(CvsRoute route); }
    interface LevelListener { void level(CvsStoryLevel level); }
    private static final int BACKGROUND=0xff14191e, CARD=0xff222b31, PRIMARY=0xfff0f3f5, SECONDARY=0xffaeb9c4;
    private int actionTint=FvsUi.FREEDOM;
    private final CvsAudio guideAudio;
    private CvsGuideView speakingGuide;
    private void bindGuide(CvsGuideView portrait,CvsCampaign mentor){
        portrait.setContentDescription(text(mentor.guide));portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        portrait.setOnClickListener(v->{
            if(speakingGuide!=null)speakingGuide.setSpeaking(false);
            CvsGuideView.Pose pose=mentor==CvsCampaign.CHATS?CvsGuideView.Pose.HAPPY:CvsGuideView.Pose.EXPLAIN;
            boolean playing=guideAudio!=null&&guideAudio.reactGuide(this,mentor,pose,text(mentor.guide)+"!",1250);
            speakingGuide=portrait;portrait.react(pose,playing);
        });
    }
    @Override protected void onDetachedFromWindow(){if(guideAudio!=null)guideAudio.stopGuide(this);super.onDetachedFromWindow();}
    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }
    private int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }

    CvsMenuView(Context context,CvsCampaign selected,CvsRoute activeRoute,Runnable back,Runnable audio,Runnable test,Listener listener,CvsCampaignProgress progress,LevelListener levels,Runnable collection,Runnable shop,Runnable army,java.util.function.IntConsumer modes,java.util.function.IntConsumer raid,Runnable pilot,CvsAudio guideAudio) {
        super(context);this.guideAudio=guideAudio;
        actionTint=activeRoute==null?FvsUi.FREEDOM:FvsUi.accent(activeRoute.mentor);
        setBackgroundColor(FvsUi.BG);
        if(selected==null)addView(new FvsMenuBackdrop(context,0),new LayoutParams(-1,-1));
        LinearLayout shell=new LinearLayout(context);
        shell.setOrientation(LinearLayout.VERTICAL);
        addView(shell,new LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8),dp(6),dp(8),dp(6));
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        FvsUi.panel(header,activeRoute==null?FvsUi.FREEDOM:FvsUi.accent(activeRoute.mentor));
        header.addView(headerButton(CvsHudButton.Icon.BACK,text(selected==null?"minigames_exit":"cvs_menu_back"),back),new LinearLayout.LayoutParams(dp(52),dp(44)));
        TextView heading=label(selected==null?text("fvs_title"):text(activeRoute.ideology())+" · "+text(activeRoute.role()),19,PRIMARY);
        FvsUi.heading(heading);heading.setPadding(dp(4),0,dp(4),0);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(headerButton(CvsHudButton.Icon.MUSIC,text("cvs_audio_settings"),audio),new LinearLayout.LayoutParams(dp(52),dp(44)));
        shell.addView(header,new LinearLayout.LayoutParams(-1,dp(48)));

        HorizontalScrollView scroll=new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);scroll.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(context);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setGravity(Gravity.CENTER);
        body.setPadding(dp(12),dp(6),dp(12),dp(10));
        scroll.addView(body,new HorizontalScrollView.LayoutParams(-2,-1));
        if(selected==null) {
            java.util.ArrayList<LinearLayout> factionPanels=new java.util.ArrayList<>();
            LinearLayout factions=new LinearLayout(context);factions.setOrientation(LinearLayout.HORIZONTAL);factions.setBaselineAligned(false);factions.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            body.addView(factions,new LinearLayout.LayoutParams(-2,-1));
            for(CvsCampaign mentor:CvsCampaign.values()){
                LinearLayout faction=new LinearLayout(context);faction.setOrientation(LinearLayout.VERTICAL);faction.setGravity(Gravity.CENTER);
                FvsUi.panel(faction,FvsUi.accent(mentor));faction.setPadding(dp(8),dp(4),dp(8),dp(4));
                LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(dp(310),-1);fp.setMargins(dp(4),0,dp(4),0);factions.addView(faction,fp);factionPanels.add(faction);
                LinearLayout banner=new LinearLayout(context);banner.setGravity(Gravity.CENTER_VERTICAL);banner.setBaselineAligned(false);
                FrameLayout hero=new FrameLayout(context);hero.setClipChildren(true);
                faction.addView(hero,new LinearLayout.LayoutParams(-1,0,1.15f));
                hero.addView(new FvsMenuBackdrop(context,FvsUi.accent(mentor)),new FrameLayout.LayoutParams(-1,-1));
                hero.addView(banner,new FrameLayout.LayoutParams(-1,-1));
                CvsGuideView portrait=new CvsGuideView(context,mentor);portrait.setAnimated(true);
                banner.addView(portrait,new LinearLayout.LayoutParams(0,-1,1.12f));
                LinearLayout identity=column(context);banner.addView(identity,new LinearLayout.LayoutParams(0,-1,1));
                identity.addView(new FvsUi.Mark(context,FvsUi.accent(mentor)),new LinearLayout.LayoutParams(dp(31),dp(31)));
                TextView factionTitle=label(text(mentor==CvsCampaign.CHATS?"fvs_freedom":"fvs_safety"),23,FvsUi.accent(mentor));
                factionTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);identity.addView(factionTitle,new LinearLayout.LayoutParams(-1,-2));
                addLabel(identity,text(mentor.guide),13,SECONDARY,3);
                portrait.setContentDescription(text(mentor.guide));portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                bindGuide(portrait,mentor);
                LinearLayout cards=new LinearLayout(context);
                cards.setOrientation(LinearLayout.HORIZONTAL);cards.setGravity(Gravity.CENTER);
                cards.setBaselineAligned(false);
                LinearLayout.LayoutParams row=new LinearLayout.LayoutParams(-1,0,1.15f);row.topMargin=dp(3);
                faction.addView(cards,row);
                for(CvsRoute route:CvsRoute.values()){
                    if(route.mentor!=mentor)continue;
                    LinearLayout card=campaignCard(route,()->listener.campaign(route));
                    card.setOnTouchListener((v,event)->{
                        if(event.getActionMasked()==android.view.MotionEvent.ACTION_DOWN)portrait.setPose(route.mode==CvsCampaign.CHATS?CvsGuideView.Pose.EXPLAIN:CvsGuideView.Pose.POINT);
                        else if(event.getActionMasked()==android.view.MotionEvent.ACTION_CANCEL||event.getActionMasked()==android.view.MotionEvent.ACTION_UP)portrait.setPose(CvsGuideView.Pose.CALM);
                        return false;
                    });
                    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-1,1);
                    cp.setMargins(dp(4),0,dp(4),0);cards.addView(card,cp);
                }
            }
            scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{
                int width=Math.max(dp(252),Math.min(dp(420),(r-l-dp(40))/2));
                for(LinearLayout faction:factionPanels){android.view.ViewGroup.LayoutParams lp=faction.getLayoutParams();if(lp.width!=width){lp.width=width;faction.setLayoutParams(lp);}}
            });
            LinearLayout utilities=column(context);FvsUi.panel(utilities,FvsUi.FREEDOM);body.addView(utilities,new LinearLayout.LayoutParams(dp(210),-1));
            FvsUi.Formation utilityArt=new FvsUi.Formation(context,FvsUnit.Faction.FREEDOM,FvsUnit.Role.ATTACK);
            utilities.addView(utilityArt,new LinearLayout.LayoutParams(-1,0,1));
            addLabel(utilities,text("fvs_subtitle"),12,SECONDARY,0);
            TextView armyButton=action(text("fvs_army_catalog"),army);
            LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,dp(42));ap.topMargin=dp(6);utilities.addView(armyButton,ap);
            TextView testButton=action(text("pvs_portrait_test"),test);
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,dp(42));
            tp.setMargins(dp(4),dp(8),dp(4),0);
            utilities.addView(testButton,tp);
            addLabel(utilities,text("pvs_portrait_desc"),11,SECONDARY,3);
        } else if(selected==CvsCampaign.BOTS&&progress!=null){
            LinearLayout overview=column(context);FvsUi.panel(overview,actionTint);body.addView(overview,new LinearLayout.LayoutParams(dp(240),-1));
            CvsGuideView guide=new CvsGuideView(context,activeRoute.mentor);overview.addView(guide,new LinearLayout.LayoutParams(-1,0,1));bindGuide(guide,activeRoute.mentor);
            addLabel(overview,text(activeRoute.guide()),18,activeRoute.mentor.accent,0);
            addLabel(overview,text("fvs_attack_desc"),13,SECONDARY,4);
            addLabel(overview,progress.completed+" / "+CvsRaid.MISSIONS,14,PRIMARY,4);
            overview.addView(CvsLootArt.wallet(context,progress),new LinearLayout.LayoutParams(-1,dp(36)));
            overview.addView(action(text("pvs_raid_shop"),shop),new LinearLayout.LayoutParams(-1,dp(44)));
            View frontier=null;
            for(int i=1;i<=CvsRaid.MISSIONS;i++){
                int level=i;
                TextView button=action((i<=progress.completed?"✓  ":"")+i+" · "+text(activeRoute.missionTitle(i)),()->raid.accept(level));
                button.setEnabled(i<=progress.completed+1);
                button.setAlpha(button.isEnabled()?1f:.5f);
                button.setPadding(dp(8),dp(8),dp(8),dp(8));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(156),dp(120));lp.setMargins(dp(4),0,dp(4),0);
                body.addView(button,lp);
                if(i==Math.min(CvsRaid.MISSIONS,progress.completed+1))frontier=button;
            }
            if(progress.completed>0)centerOn(scroll,body,frontier);
        } else if(selected==CvsCampaign.CHATS && progress!=null){
            LinearLayout dashboard=column(context);
            dashboard.setPadding(dp(8),dp(6),dp(8),dp(6));
            FvsUi.panel(dashboard,FvsUi.accent(activeRoute.mentor));
            body.addView(dashboard,new LinearLayout.LayoutParams(dp(216),-1));
            CvsGuideView guide=new CvsGuideView(context,activeRoute.mentor);dashboard.addView(guide,new LinearLayout.LayoutParams(-1,0,1));bindGuide(guide,activeRoute.mentor);
            addLabel(dashboard,text(activeRoute.guide()),15,activeRoute.mentor.accent,0);
            dashboard.addView(CvsLootArt.wallet(context,progress),new LinearLayout.LayoutParams(-1,dp(36)));
            dashboard.addView(action(text("pvs_collection"),collection),new LinearLayout.LayoutParams(-1,dp(42)));
            dashboard.addView(action(text("pvs_shop_title"),shop),new LinearLayout.LayoutParams(-1,dp(42)));
            addLabel(dashboard,text("cvs_story_levels"),17,PRIMARY,4);
            int total=CvsStoryLevel.values().length;
            addLabel(dashboard,Math.min(progress.completed,total)+" / "+total,13,SECONDARY,2);
            CvsCampaignMap route=new CvsCampaignMap(context,progress,levels,modes);
            LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-2,-1);mp.leftMargin=dp(12);body.addView(route,mp);
            if(progress.completed>0)scroll.post(()->{
                View current=route.frontier();
                if(scroll.isAttachedToWindow()&&current!=null)scroll.scrollTo(body.getLeft()+route.getLeft()+current.getLeft()+current.getWidth()/2-scroll.getWidth()/2,0);
            });
        } else {
            LinearLayout fallback=column(context);body.addView(fallback,new LinearLayout.LayoutParams(dp(300),-1));
            Emblem emblem=new Emblem(context,selected);
            fallback.addView(emblem,new LinearLayout.LayoutParams(dp(112),dp(112)));
            addLabel(fallback,text(activeRoute.role()),25,PRIMARY,12);
            addLabel(fallback,text(activeRoute.guide()),17,activeRoute.mentor.accent,12);
            addLabel(fallback,text(selected==CvsCampaign.CHATS?"fvs_defense_desc":"fvs_attack_desc"),15,SECONDARY,8);
            addLabel(fallback,text("cvs_story_save_error"),14,SECONDARY,26);
            TextView returnButton=action(text("cvs_menu_back"),back);
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(52));
            bp.setMargins(dp(4),dp(20),dp(4),0);fallback.addView(returnButton,bp);
        }
        TextView notice=label(text("cvs_fiction_notice"),11,SECONDARY);
        notice.setPadding(dp(10),0,dp(10),dp(4));
        if(selected!=null&&progress!=null){
            LinearLayout footer=new LinearLayout(context);footer.setGravity(Gravity.CENTER_VERTICAL);
            footer.addView(notice,new LinearLayout.LayoutParams(0,-2,1));
            footer.addView(action(text("fvs_pilot_title"),pilot),new LinearLayout.LayoutParams(dp(190),dp(34)));shell.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        }else shell.addView(notice,new LinearLayout.LayoutParams(-1,-2));
    }

    private LinearLayout column(Context c){
        LinearLayout v=new LinearLayout(c);v.setOrientation(LinearLayout.VERTICAL);v.setGravity(Gravity.CENTER);v.setPadding(dp(6),0,dp(6),0);return v;
    }
    private void centerOn(HorizontalScrollView scroll,LinearLayout body,View current){
        if(current!=null)scroll.post(()->{if(scroll.isAttachedToWindow())scroll.scrollTo(body.getLeft()+current.getLeft()+current.getWidth()/2-scroll.getWidth()/2,0);});
    }
    private LinearLayout campaignCard(CvsRoute route,Runnable click) {
        CvsCampaign campaign=route.mode;
        LinearLayout card=new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(5),dp(4),dp(5),dp(4));
        card.setBackground(new FvsUi.Surface(getContext(),FvsUi.accent(route.mentor),true));
        card.setClickable(true);card.setFocusable(true);
        card.setContentDescription(text(route.role())+", "+text(route.guide())+", "+text("cvs_story_levels"));
        card.setOnClickListener(v->click.run());
        card.addView(new FvsUi.Formation(getContext(),FvsUnit.faction(route),FvsUnit.role(route)),new LinearLayout.LayoutParams(-1,0,1));
        TextView title=label(text(route.role()),17,PRIMARY);
        title.setMaxLines(3);
        FvsUi.heading(title);card.addView(title,new LinearLayout.LayoutParams(-1,-2));
        
        return card;
    }
    private CvsHudButton headerButton(CvsHudButton.Icon symbol,String description,Runnable click) {
        CvsHudButton v=new CvsHudButton(getContext(),symbol);
        v.setContentDescription(description);
        v.setOnClickListener(w->click.run());return v;
    }
    private TextView action(String title,Runnable click) {
        TextView v=label(title,16,PRIMARY);
        FvsUi.action(v,actionTint);v.setFocusable(true);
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
