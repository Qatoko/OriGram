package org.telegram.ui.minigames;

import android.content.Context;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.view.Gravity;

/** A single-row unit rack; all slots remain reachable on narrow landscape screens. */
final class FvsBattleRack extends HorizontalScrollView {
    private final LinearLayout row;
    FvsBattleRack(Context c){
        super(c);
        setHorizontalScrollBarEnabled(false);setFillViewport(true);setClipToPadding(true);
        setOverScrollMode(OVER_SCROLL_NEVER);
        row=new LinearLayout(c);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row,new android.widget.FrameLayout.LayoutParams(-2,-1));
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
