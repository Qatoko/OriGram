package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.widget.Button;
import org.telegram.messenger.OriGramSettingsStrings;

/** Icon and time share one touch target. No text glyph is used for the ability icon. */
final class CvsAbilityButton extends Button {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    final int index;
    private final CvsBattleModel battle;
    private final CvsAbilityState state;
    private int shownSeconds=-1,shownProgress=-1;
    private boolean available;
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    CvsAbilityButton(Context c,CvsBattleModel battle,int index){
        super(c);this.battle=battle;this.index=index;state=battle.powers[index];
        setBackground(null);setStateListAnimator(null);
        setMinWidth(0);setMinimumWidth(0);setMinHeight(0);setMinimumHeight(0);setPadding(0,0,0,0);
        setFocusable(true);setEnabled(false);update(false);
    }
    void update(boolean running){
        int seconds=(int)Math.ceil(state.remaining());
        int progress=Math.round(24*CvsSkeleton.clamp01(1-state.remaining()/state.cooldown()));
        boolean ready=running&&battle.running()&&state.ready();
        if(seconds==shownSeconds&&progress==shownProgress&&available==ready)return;
        if(seconds!=shownSeconds||available!=ready){
            setContentDescription(text(CvsBattleModel.POWERS[index].title)+" · "+(seconds>0?seconds+" "+text("pvs_seconds"):text("pvs_ability_ready")));
        }
        shownSeconds=seconds;shownProgress=progress;available=ready;
        setEnabled(ready);invalidate();
    }
    @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
    @Override protected void onDraw(Canvas c){
        float d=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight();
        if(w<12*d||h<12*d)return;
        p.setStyle(Paint.Style.FILL);p.setColor(isPressed()?0xff34494c:isSelected()?0xff36545b:available?0xff2e4943:0xff253439);
        FvsUi.outline(path,2*d,2*d,w-2*d,h-2*d,Math.min(7*d,h*.15f));c.drawPath(path,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d);p.setColor(isSelected()?0xff7ec9dd:available?0xff80cbb2:0xff3c5156);
        c.drawPath(path,p);
        float cx=w*.32f,cy=h*.46f,r=8*d;
        p.setColor(available?0xffa5e5ce:0xffaeb9c4);p.setStrokeWidth(1.7f*d);p.setStrokeCap(Paint.Cap.ROUND);
        if(index==1)c.drawLine(cx,cy-r,cx,cy+r,p);
        else if(index==2){c.drawLine(cx,cy-r,cx,cy+r,p);c.drawLine(cx-r,cy,cx+r,cy,p);}
        else if(index==3)c.drawCircle(cx,cy,r,p);
        else {
        c.drawArc(cx-r,cy-r,cx+r,cy+r,180,180,false,p);
        c.drawLine(cx,cy,cx-r*.62f,cy-r*.4f,p);
        p.setStyle(Paint.Style.FILL);c.drawCircle(cx,cy,1.5f*d,p);}
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(12*d);
        if(shownSeconds>0)c.drawText(Integer.toString(shownSeconds),w*.72f,cy-(p.ascent()+p.descent())*.5f,p);
        else if(isSelected()){p.setStrokeWidth(1.7f*d);p.setStyle(Paint.Style.STROKE);
            float x=w*.72f;c.drawLine(x-4*d,cy-4*d,x+4*d,cy+4*d,p);c.drawLine(x+4*d,cy-4*d,x-4*d,cy+4*d,p);}
        else{path.rewind();path.moveTo(w*.68f-3*d,cy-5*d);path.lineTo(w*.68f+4*d,cy);path.lineTo(w*.68f-3*d,cy+5*d);path.close();c.drawPath(path,p);}
        p.setStyle(Paint.Style.FILL);p.setColor(0xff405358);c.drawRoundRect(7*d,h-7*d,w-7*d,h-4*d,1.5f*d,1.5f*d,p);
        float progress=Math.max(0,shownProgress)/24f;
        if(progress>0){p.setColor(0xff80cbb2);c.drawRoundRect(7*d,h-7*d,7*d+(w-14*d)*progress,h-4*d,1.5f*d,1.5f*d,p);}
    }
}
