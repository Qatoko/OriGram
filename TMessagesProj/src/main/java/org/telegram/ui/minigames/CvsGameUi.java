package org.telegram.ui.minigames;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

final class CvsGameUi {
    private CvsGameUi(){}
    static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
    static ColorStateList toggleTint(int on,int off){
        return new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{on,off});
    }
    static GradientDrawable shape(Context c,int fill,int stroke,float radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(fill);d.setCornerRadius(dp(c,radius));d.setStroke(Math.max(1,dp(c,1)),stroke);
        return d;
    }
    static RippleDrawable surface(Context c,int fill,int stroke,float radius,boolean interactive){
        return new RippleDrawable(ColorStateList.valueOf(interactive?0x24ffffff:0),
                shape(c,fill,stroke,radius),null);
    }
}
