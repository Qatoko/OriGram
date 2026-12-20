package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import org.telegram.messenger.OriGramSettingsStrings;

/** The HUD presents actual match state, without owning any simulation. */
final class FvsBattleHud extends View {
    private final FvsCampaignBattle battle;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    private final int tint;
    private String description="";
    private int observedWallet,delta;
    private float changedAt=-10;
    FvsBattleHud(Context c,FvsCampaignBattle battle){
        super(c);this.battle=battle;tint=FvsUi.accent(battle.faction);observedWallet=battle.wallet;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    void refresh(){
        if(observedWallet!=battle.wallet){delta=battle.wallet-observedWallet;observedWallet=battle.wallet;changedAt=battle.trial.clock;}
        String d=(battle.role==FvsUnit.Role.DEFENSE?"★ ":"Wi-Fi ")+battle.wallet+" · "+
                (battle.ended?text(battle.won?"fvs_pilot_win":"fvs_pilot_loss"):text("fvs_pilot_wave")+" "+battle.wave+"/"+FvsCampaignBattle.WAVES);
        if(!description.equals(d)){description=d;setContentDescription(d);}invalidate();
    }
    private void label(Canvas c,String s,float x,float y,float max,float size,int color){
        p.setColor(color);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(size);
        float width=p.measureText(s);if(width>max)p.setTextSize(size*max/width);
        c.drawText(s,x,y-(p.ascent()+p.descent())*.5f,p);
    }
    private void star(Canvas c,float x,float y,float r){
        q.rewind();
        for(int i=0;i<10;i++){
            double a=-Math.PI*.5+i*Math.PI/5;float v=i%2==0?r:r*.45f;
            float xx=x+(float)Math.cos(a)*v,yy=y+(float)Math.sin(a)*v;
            if(i==0)q.moveTo(xx,yy);else q.lineTo(xx,yy);
        }q.close();p.setStyle(Paint.Style.FILL);p.setColor(0xffefd178);c.drawPath(q,p);
    }
    private void wifi(Canvas c,float x,float y,float r){
        p.setColor(0xff89d6d1);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(r*.16f);p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=1;i<=3;i++){float k=r*i/3;c.drawArc(x-k,y-k,x+k,y+k,225,90,false,p);}
        p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,r*.12f,p);
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;if(w<1||h<1)return;
        float unit=Math.min(d,h/38f),walletW=w*.25f,scoreW=w*.25f;
        boolean defense=battle.role==FvsUnit.Role.DEFENSE;
        float walletX=defense?walletW*.5f:w-walletW*.5f;
        float scoreX=defense?w-scoreW*.5f:scoreW*.5f;
        float l=defense?walletW+4*unit:scoreW+4*unit,r=defense?w-scoreW-4*unit:w-walletW-4*unit;
        float mid=(l+r)*.5f;
        float feedback=Math.max(0,1-(battle.trial.clock-changedAt)/.9f);
        int pulseTint=delta>=0?(defense?0xffefd178:0xff89d6d1):0xffe5a89a;
        if(feedback>0){p.setColor(FvsUi.mix(FvsUi.PANEL,pulseTint,.14f*feedback));c.drawRoundRect(walletX-walletW*.46f,3*unit,walletX+walletW*.46f,h-3*unit,7*unit,7*unit,p);}
        if(defense)star(c,walletX-walletW*.30f,h*.5f,8*unit);else wifi(c,walletX-walletW*.30f,h*.63f,10*unit);
        label(c,Integer.toString(battle.wallet),walletX+walletW*.12f,h*(feedback>0?.36f:.5f),walletW*.59f,17*unit,defense?0xffefd178:0xff89d6d1);
        if(feedback>0)label(c,(delta>0?"+":"")+delta,walletX+walletW*.12f,h*.76f,walletW*.59f,10*unit,pulseTint);
        label(c,battle.ended?text(battle.won?"fvs_pilot_win":"fvs_pilot_loss"):text("fvs_pilot_wave")+" "+battle.wave+"/"+FvsCampaignBattle.WAVES,
                mid,h*.32f,Math.max(1,r-l),13*unit,battle.ended&&!battle.won?0xffef9b92:FvsUi.TEXT);
        float y=h*.74f,gap=4*unit,segment=Math.max(0,(r-l-gap*(FvsCampaignBattle.WAVES-1))/FvsCampaignBattle.WAVES);
        for(int i=0;i<FvsCampaignBattle.WAVES;i++){
            float x=l+i*(segment+gap);
            p.setColor(FvsUi.mix(FvsUi.PANEL,FvsUi.MUTED,.19f));c.drawRoundRect(x,y,x+segment,y+4*unit,unit,unit,p);
            float progress=i+1<battle.wave?1:i+1==battle.wave?battle.waveProgress():0;
            if(progress>0){p.setColor(tint);c.drawRoundRect(x,y,x+segment*progress,y+4*unit,unit,unit,p);}
        }
        if(defense){
            label(c,text("fvs_trial_defeated"),scoreX,h*.31f,scoreW*.96f,9.5f*unit,FvsUi.MUTED);
            label(c,Integer.toString(battle.trial.defeated),scoreX,h*.72f,scoreW*.85f,15*unit,FvsUi.TEXT);
        }else{
            label(c,text("pvs_breach"),scoreX,h*.31f,scoreW*.96f,10*unit,FvsUi.MUTED);
            float s=Math.min(8*unit,scoreW/7);
            for(int i=0;i<3;i++){
                float x=scoreX+(i-1)*s*1.65f;
                p.setColor(i<battle.trial.breaches?tint:0xff43535c);
                c.drawRoundRect(x-s*.56f,h*.72f-s*.55f,x+s*.56f,h*.72f+s*.55f,2*unit,2*unit,p);
            }
        }
    }
    static final class Bank extends View{
        private final CvsStarBank bank;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path q=new Path();
        Bank(Context c,CvsStarBank bank){super(c);this.bank=bank;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),s=Math.min(w/80f,h/120f);if(s<=0)return;
            int n=c.save();c.translate(w*.5f,h*.5f);c.scale(s,s);
            FvsUi.outline(q,-31,-54,31,54,9);p.setColor(0xff384952);c.drawPath(q,p);
            FvsUi.outline(q,-26,-49,26,49,6);p.setColor(0xff132027);c.drawPath(q,p);
            float fill=bank.ready()?bank.payout()/(2f*CvsStarBank.CAPACITY):bank.principal()/(float)CvsStarBank.CAPACITY;
            int clip=c.save();c.clipPath(q);p.setColor(bank.burst()>0?0xffffe6a1:bank.ready()?0xffd9bc72:bank.processing()?FvsUi.mix(0xff9f864d,0xffffe6a1,1-bank.remaining()/CvsStarBank.DURATION):0xff9f864d);c.drawRect(-26,49-98*fill,26,49,p);c.restoreToCount(clip);
            p.setStrokeWidth(1);p.setColor(0xffb5aa86);
            for(int i=1;i<5;i++){float y=49-i*19.6f;c.drawLine(18,y,25,y,p);}
            p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(15);p.setColor(0xfff0dfb0);
            c.drawText(bank.ready()?"✓":"★",0,5,p);
            if(bank.processing()){
                p.setColor(0xff253238);c.drawRect(-30,56,30,60,p);p.setColor(0xffe6c981);
                c.drawRect(-30,56,-30+60*(1-bank.remaining()/CvsStarBank.DURATION),60,p);
            }
            c.restoreToCount(n);
        }
    }
}
