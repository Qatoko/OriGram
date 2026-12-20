package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** The two sides share a layout, not a visual identity. */
final class FvsHomeView extends LinearLayout {
    private final CvsAudio audio;
    private CvsGuideView speaking;
    private LinearLayout headerBar,footerBar;
    private final java.util.ArrayList<LinearLayout> identities=new java.util.ArrayList<>(),routeRows=new java.util.ArrayList<>();
    private int dp(float v){return CvsGameUi.dp(getContext(),v);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    FvsHomeView(Context c,Runnable back,Runnable settings,Runnable army,java.util.function.Consumer<CvsRoute> route,CvsAudio audio,int keys,int eyes){
        super(c);this.audio=audio;setOrientation(VERTICAL);setLayoutDirection(LAYOUT_DIRECTION_LTR);setBackgroundColor(FvsUi.BG);
        setPadding(dp(9),dp(4),dp(9),dp(5));
        LinearLayout header=row(c);headerBar=header;addView(header,new LayoutParams(-1,dp(43)));
        icon(header,CvsHudButton.Icon.BACK,text("minigames_exit"),back);
        TextView title=label(c,text("fvs_title"),21,FvsUi.TEXT);FvsUi.heading(title);fit(title,13,21);header.addView(title,new LayoutParams(0,-1,1));
        icon(header,CvsHudButton.Icon.SETTINGS,text("cvs_audio_settings"),settings);
        LinearLayout body=row(c);body.setBaselineAligned(false);
        LayoutParams bp=new LayoutParams(-1,0,1);bp.topMargin=dp(4);bp.bottomMargin=dp(5);addView(body,bp);
        for(CvsCampaign mentor:CvsCampaign.values()){
            boolean freedom=mentor==CvsCampaign.CHATS;
            int tint=FvsUi.accent(mentor);
            LinearLayout panel=new LinearLayout(c);panel.setOrientation(VERTICAL);panel.setGravity(Gravity.CENTER);
            panel.setPadding(dp(8),dp(5),dp(8),dp(5));
            panel.setBackground(CvsGameUi.shape(c,FvsUi.mix(FvsUi.BG,tint,.065f),FvsUi.mix(FvsUi.BG,tint,.16f),13));
            LayoutParams pp=new LayoutParams(0,-1,1);pp.setMargins(dp(3),0,dp(3),0);body.addView(panel,pp);
            LinearLayout identity=row(c);identities.add(identity);identity.setGravity(Gravity.CENTER);
            identity.addView(new FvsUi.Mark(c,tint),new LayoutParams(dp(26),-1));
            TextView faction=label(c,text(freedom?"fvs_freedom":"fvs_safety"),20,tint);
            faction.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);fit(faction,12,20);identity.addView(faction,new LayoutParams(0,-1,1));
            identity.addView(new View(c),new LayoutParams(dp(26),-1));
            panel.addView(identity,new LayoutParams(-1,dp(29)));
            FrameLayout stage=new FrameLayout(c);
            panel.addView(stage,new LayoutParams(-1,0,1));
            stage.addView(new FactionStage(c,tint,freedom),new FrameLayout.LayoutParams(-1,-1));
            CvsGuideView portrait=new CvsGuideView(c,mentor);portrait.setAnimated(true);
            FrameLayout.LayoutParams portraitLp=new FrameLayout.LayoutParams(-1,-1);portraitLp.topMargin=dp(2);portraitLp.bottomMargin=dp(2);
            stage.addView(portrait,portraitLp);
            portrait.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            portrait.setContentDescription(text(mentor.guide));
            portrait.setOnClickListener(v->{
                if(speaking!=null&&speaking!=portrait){speaking.setSpeaking(false);speaking.setPose(CvsGuideView.Pose.CALM);}
                CvsGuideView.Pose pose=freedom?CvsGuideView.Pose.HAPPY:CvsGuideView.Pose.EXPLAIN;
                boolean playing=audio!=null&&audio.reactGuide(this,mentor,pose,text(mentor.guide)+"!",1250);
                speaking=portrait;portrait.react(pose,playing);
            });
            TextView hero=label(c,text(mentor.guide),14,FvsUi.TEXT);hero.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
            panel.addView(hero,new LayoutParams(-1,dp(22)));
            LinearLayout actions=row(c);routeRows.add(actions);panel.addView(actions,new LayoutParams(-1,dp(49)));
            for(CvsRoute r:CvsRoute.values())if(r.mentor==mentor){
                RouteButton action=new RouteButton(c,r,tint);
                action.setOnClickListener(v->route.accept(r));
                LayoutParams ap=new LayoutParams(0,-1,1);ap.setMargins(dp(2),dp(2),dp(2),0);actions.addView(action,ap);
            }
        }
        LinearLayout footer=row(c);footerBar=footer;footer.setGravity(Gravity.CENTER);
        TextView catalog=label(c,text("fvs_army_catalog"),13,FvsUi.TEXT);FvsUi.action(catalog,FvsUi.FREEDOM);catalog.setOnClickListener(v->army.run());
        footer.addView(new FvsWalletView(c,FvsCurrency.KEYS,Integer.toString(keys)),new LayoutParams(0,-1,1));
        footer.addView(catalog,new LayoutParams(0,-1,1.5f));
        footer.addView(new FvsWalletView(c,FvsCurrency.EYES,Integer.toString(eyes)),new LayoutParams(0,-1,1));addView(footer,new LayoutParams(-1,dp(36)));
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        if(headerBar!=null&&footerBar!=null){
            float h=MeasureSpec.getSize(heightSpec)/getResources().getDisplayMetrics().density;
            boolean compact=FvsLayoutMetrics.compact(h);
            headerBar.getLayoutParams().height=dp(compact?36:43);
            footerBar.getLayoutParams().height=dp(compact?31:36);
            for(LinearLayout identity:identities)identity.getLayoutParams().height=dp(compact?24:29);
            for(LinearLayout routes:routeRows)routes.getLayoutParams().height=dp(compact?42:49);
        }
        super.onMeasure(widthSpec,heightSpec);
    }
    private LinearLayout row(Context c){LinearLayout r=new LinearLayout(c);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private TextView label(Context c,String value,int size,int tint){
        TextView v=new TextView(c);v.setText(value);v.setTextSize(size);v.setTextColor(tint);v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);return v;
    }
    private void fit(TextView v,int min,int max){
        v.setMaxLines(1);
        if(android.os.Build.VERSION.SDK_INT>=26)v.setAutoSizeTextTypeUniformWithConfiguration(min,max,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    }
    private void icon(LinearLayout row,CvsHudButton.Icon icon,String label,Runnable run){
        CvsHudButton b=new CvsHudButton(getContext(),icon);b.setContentDescription(label);b.setOnClickListener(v->run.run());row.addView(b,new LayoutParams(dp(44),-1));
    }
    @Override protected void onDetachedFromWindow(){if(audio!=null)audio.stopGuide(this);super.onDetachedFromWindow();}

    /** One tap target with independently sized action and resource labels. */
    private final class RouteButton extends LinearLayout {
        RouteButton(Context c,CvsRoute route,int tint){
            super(c);setOrientation(VERTICAL);setGravity(Gravity.CENTER);setPadding(dp(5),dp(3),dp(5),dp(3));
            setBackground(new FvsUi.Surface(c,tint,true,true));setClickable(true);setFocusable(true);
            boolean defense=route.mode==CvsCampaign.CHATS;
            TextView name=label(c,text(route.role()),15,FvsUi.TEXT);name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);fit(name,10,15);
            name.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(name,new LayoutParams(-1,0,1.15f));
            LinearLayout resource=row(c);resource.setGravity(Gravity.CENTER);resource.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            addView(resource,new LayoutParams(-1,0,1));
            resource.addView(new ResourceMark(c,defense),new LayoutParams(dp(16),dp(16)));
            TextView amount=label(c,text(defense?"fvs_stars_label":"fvs_route_wifi"),11,defense?0xffefd178:0xff89d6d1);
            fit(amount,9,11);LayoutParams amountLp=new LayoutParams(-2,-1);amountLp.leftMargin=dp(3);resource.addView(amount,amountLp);
            setContentDescription(text(route.ideology())+" · "+text(route.role())+" · "+text(defense?"fvs_defense_desc":"fvs_attack_desc"));
        }
    }
    private static final class ResourceMark extends View {
        private final boolean star;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path q=new Path();
        ResourceMark(Context c,boolean star){super(c);this.star=star;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){
            float s=Math.min(getWidth(),getHeight()),x=getWidth()*.5f,y=getHeight()*.5f;
            if(star)FvsStarArt.glowStar(c,p,q,x,y,s*.34f,1);
            else{CvsWifiArt.signal(c,p,x,y,s*.66f,-1,1);p.setAlpha(255);p.setStyle(Paint.Style.FILL);}
        }
    }
    /** Flat silhouette stage: open arcs and organic forms versus architectural modules.
     * Low contrast keeps the mentor face readable. No shader or per-frame animation. */
    private static final class FactionStage extends View {
        private final int tint;
        private final boolean freedom;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path q=new Path();
        FactionStage(Context c,int tint,boolean freedom){super(c);this.tint=tint;this.freedom=freedom;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),r=Math.min(w*.36f,h*.43f);if(r<=0)return;
            float x=w*.5f,y=h*.49f;
            int shadow=FvsUi.mix(FvsUi.BG,tint,.10f),mid=FvsUi.mix(FvsUi.BG,tint,.18f),line=FvsUi.mix(FvsUi.BG,tint,.28f);
            p.setStyle(Paint.Style.FILL);p.setColor(shadow);
            if(freedom){
                c.drawOval(x-r*1.12f,y-r,x+r*1.12f,y+r,p);
                p.setColor(mid);c.drawOval(x-r*.82f,y-r*.82f,x+r*.82f,y+r*.82f,p);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,r*.014f));p.setStrokeCap(Paint.Cap.ROUND);p.setColor(line);
                c.drawArc(x-r*1.3f,y-r*1.1f,x+r*1.3f,y+r*1.1f,198,120,false,p);
                c.drawArc(x-r*1.3f,y-r*1.1f,x+r*1.3f,y+r*1.1f,18,120,false,p);
                p.setStyle(Paint.Style.FILL);
                for(int i=0;i<2;i++){float k=i==0?-1:1;
                    float a=x+k*r*1.36f,b=y+r*(i==0?.28f:-.30f);
                    p.setColor(mid);c.drawCircle(a,b,r*.085f,p);
                    p.setColor(line);c.drawCircle(a+k*r*.14f,b-r*.17f,r*.035f,p);
                }
            }else{
                float l=x-r*1.05f,t=y-r*.96f,right=x+r*1.05f,b=y+r*.96f;
                FvsUi.outline(q,l,t,right,b,r*.23f);c.drawPath(q,p);
                p.setColor(mid);FvsUi.outline(q,x-r*.80f,y-r*.78f,x+r*.80f,y+r*.78f,r*.16f);c.drawPath(q,p);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,r*.014f));p.setColor(line);
                FvsUi.outline(q,x-r*1.2f,y-r*1.08f,x+r*1.2f,y+r*1.08f,r*.25f);c.drawPath(q,p);
                p.setStyle(Paint.Style.FILL);
                for(int i=0;i<3;i++){float yy=y+r*(i-1)*.34f;
                    c.drawRoundRect(x-r*1.43f,yy-r*.035f,x-r*1.32f,yy+r*.035f,r*.02f,r*.02f,p);
                    c.drawRoundRect(x+r*1.32f,yy-r*.035f,x+r*1.43f,yy+r*.035f,r*.02f,r*.02f,p);}
            }
        }
    }
}
