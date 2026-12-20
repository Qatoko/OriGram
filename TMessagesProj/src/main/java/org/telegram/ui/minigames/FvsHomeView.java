package org.telegram.ui.minigames;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** The new game's only main menu: two equal factions, four direct routes. */
final class FvsHomeView extends LinearLayout {
    private final CvsAudio audio;
    private CvsGuideView speaking;
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    FvsHomeView(Context c,Runnable back,Runnable settings,Runnable army,java.util.function.Consumer<CvsRoute> route,CvsAudio audio){
        super(c);this.audio=audio;setOrientation(VERTICAL);setLayoutDirection(LAYOUT_DIRECTION_LTR);setBackgroundColor(FvsUi.BG);
        setPadding(dp(8),dp(6),dp(8),dp(6));
        LinearLayout header=row(c);addView(header,new LayoutParams(-1,dp(44)));
        icon(header,CvsHudButton.Icon.BACK,text("minigames_exit"),back);
        TextView title=label(c,text("fvs_title"),19,FvsUi.TEXT);FvsUi.heading(title);header.addView(title,new LayoutParams(0,-1,1));
        icon(header,CvsHudButton.Icon.SETTINGS,text("cvs_audio_settings"),settings);
        LinearLayout body=row(c);body.setBaselineAligned(false);
        LayoutParams bp=new LayoutParams(-1,0,1);bp.topMargin=dp(6);bp.bottomMargin=dp(6);addView(body,bp);
        for(CvsCampaign mentor:CvsCampaign.values()){
            int tint=FvsUi.accent(mentor);
            LinearLayout panel=new LinearLayout(c);panel.setOrientation(VERTICAL);panel.setGravity(Gravity.CENTER);
            panel.setPadding(dp(8),dp(6),dp(8),dp(6));FvsUi.panel(panel,tint);
            LayoutParams pp=new LayoutParams(0,-1,1);pp.setMargins(dp(3),0,dp(3),0);body.addView(panel,pp);
            LinearLayout identity=row(c);identity.setGravity(Gravity.CENTER);
            TextView faction=label(c,text(mentor==CvsCampaign.CHATS?"fvs_freedom":"fvs_safety"),21,tint);
            faction.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);identity.addView(faction,new LayoutParams(-1,-1));
            panel.addView(identity,new LayoutParams(-1,dp(30)));
            CvsGuideView portrait=new CvsGuideView(c,mentor);portrait.setAnimated(true);
            panel.addView(portrait,new LayoutParams(-1,0,1));
            portrait.setContentDescription(text(mentor.guide));
            portrait.setOnClickListener(v->{
                if(speaking!=null)speaking.setSpeaking(false);
                CvsGuideView.Pose pose=mentor==CvsCampaign.CHATS?CvsGuideView.Pose.HAPPY:CvsGuideView.Pose.EXPLAIN;
                boolean playing=audio!=null&&audio.reactGuide(this,mentor,pose,text(mentor.guide)+"!",1250);
                speaking=portrait;portrait.react(pose,playing);
            });
            panel.addView(label(c,text(mentor.guide),13,FvsUi.MUTED),new LayoutParams(-1,dp(22)));
            LinearLayout actions=row(c);panel.addView(actions,new LayoutParams(-1,dp(48)));
            for(CvsRoute r:CvsRoute.values())if(r.mentor==mentor){
                TextView action=label(c,text(r.role())+"\n"+text(r.mode==CvsCampaign.CHATS?"fvs_route_stars":"fvs_route_wifi"),14,FvsUi.TEXT);
                FvsUi.primary(action,tint);action.setOnClickListener(v->route.accept(r));
                action.setContentDescription(text(r.ideology())+" · "+text(r.role())+" · "+text(r.mode==CvsCampaign.CHATS?"fvs_defense_desc":"fvs_attack_desc"));
                LayoutParams ap=new LayoutParams(0,-1,1);ap.setMargins(dp(3),0,dp(3),0);actions.addView(action,ap);
            }
        }
        LinearLayout footer=row(c);footer.setGravity(Gravity.CENTER);
        TextView catalog=label(c,text("fvs_army_catalog"),13,FvsUi.TEXT);FvsUi.action(catalog,FvsUi.FREEDOM);catalog.setOnClickListener(v->army.run());
        footer.addView(catalog,new LayoutParams(dp(176),-1));addView(footer,new LayoutParams(-1,dp(38)));
    }
    private LinearLayout row(Context c){LinearLayout r=new LinearLayout(c);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private TextView label(Context c,String value,int size,int tint){
        TextView v=new TextView(c);v.setText(value);v.setTextSize(size);v.setTextColor(tint);v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);return v;
    }
    private void icon(LinearLayout row,CvsHudButton.Icon icon,String label,Runnable run){
        CvsHudButton b=new CvsHudButton(getContext(),icon);b.setContentDescription(label);b.setOnClickListener(v->run.run());row.addView(b,new LayoutParams(dp(44),-1));
    }
    @Override protected void onDetachedFromWindow(){if(audio!=null)audio.stopGuide(this);super.onDetachedFromWindow();}
}
