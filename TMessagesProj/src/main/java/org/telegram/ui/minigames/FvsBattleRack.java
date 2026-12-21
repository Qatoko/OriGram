package org.telegram.ui.minigames;

import android.content.Context;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.view.Gravity;
import android.graphics.Canvas;
import android.graphics.Paint;

/** A single-row unit rack; all slots remain reachable on narrow landscape screens. */
final class FvsBattleRack extends HorizontalScrollView {
    private final LinearLayout row;
    private final Paint wood=new Paint(Paint.ANTI_ALIAS_FLAG);
    FvsBattleRack(Context c){
        super(c);
        setHorizontalScrollBarEnabled(false);setFillViewport(true);setClipToPadding(true);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setWillNotDraw(false);
        row=new LinearLayout(c);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
        int inset=Math.max(2,Math.round(c.getResources().getDisplayMetrics().density*3));
        row.setPadding(inset,inset,inset,inset);
        addView(row,new android.widget.FrameLayout.LayoutParams(-2,-1));
    }
    @Override protected void onDraw(Canvas c){
        // Fixed wooden recess behind the scrolling cards; no new animation clock.
        float x=getScrollX(),w=getWidth(),h=getHeight(),lip=Math.max(1,h*.045f);
        wood.setColor(0xff463d32);c.drawRect(x,0,x+w,h,wood);
        wood.setColor(0xff62513d);c.drawRect(x,lip,x+w,h-lip,wood);
        wood.setColor(0xff987653);c.drawRect(x,0,x+w,lip,wood);
        wood.setColor(0xff392f28);c.drawRect(x,h-lip,x+w,h,wood);
        super.onDraw(c);
    }
    void addCard(FvsModelCard card){
        int d=Math.round(getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(d*56,-1);
        lp.leftMargin=Math.max(1,d);lp.rightMargin=Math.max(1,d);
        row.addView(card,lp);
    }
    void clearCards(){row.removeAllViews();scrollTo(0,0);}
    void cardWidth(int pixels){
        for(int i=0;i<row.getChildCount();i++){
            android.view.View v=row.getChildAt(i);
            if(v.getLayoutParams().width!=pixels){v.getLayoutParams().width=pixels;v.requestLayout();}
        }
    }
    void sync(FvsTrialScene scene){
        for(int i=0;i<row.getChildCount();i++){
            FvsModelCard card=(FvsModelCard)row.getChildAt(i);
            card.setSelected(scene.isSelected(card.unit,card.role));
        }
    }
}
