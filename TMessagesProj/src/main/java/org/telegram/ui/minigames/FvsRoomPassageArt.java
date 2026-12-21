package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;

/** Foreground door jambs briefly occlude the join while the world follows the finger.
 * Drawn above the moving pages, without a touch layer or an animation clock. */
final class FvsRoomPassageArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LinearGradient shade=new LinearGradient(-1,0,1,0,
            new int[]{0x00483b30,0x98514436,0x00483b30},
            new float[]{0,.5f,1},Shader.TileMode.CLAMP);
    void draw(Canvas c,int w,int h,float x,float y){
        if(w<=0||h<=0)return;
        // The horizontal camps share the same outdoor street: no artificial door jamb.
        if(Math.abs(x)>.0001f)return;
        if(Math.abs(y)>.0001f)drawJoin(c,w,h,FvsRoomPassage.seam(y),true);
    }
    private void drawJoin(Canvas c,int w,int h,float edge,boolean horizontal){
        float visibility=FvsRoomPassage.visibility(edge);
        if(visibility<=0)return;
        int saved=c.save();
        if(horizontal){c.translate(0,edge*h);c.rotate(-90);}
        else c.translate(edge*w,0);
        float extent=horizontal?w:h;
        float half=Math.max(2,Math.min(w,h)*.085f);
        c.scale(half,1);
        p.setShader(shade);p.setAlpha(Math.round(255*visibility));
        c.drawRect(-1,0,1,extent,p);p.setShader(null);
        // Solid timber at the exact join, with a bevel and a thin brass strip.
        rect(c,-.52f,0,.52f,extent,0xff64503d,visibility);
        rect(c,-.43f,0,-.30f,extent,0xffa58b65,visibility);
        rect(c,.30f,0,.43f,extent,0xff8a7154,visibility);
        rect(c,-.13f,0,.13f,extent,0xff503e32,visibility);
        rect(c,.47f,0,.52f,extent,0xffc7ad7d,visibility);
        p.setAlpha(255);c.restoreToCount(saved);
    }
    private void rect(Canvas c,float l,float t,float r,float b,int tint,float visibility){
        p.setColor(tint);p.setAlpha(Math.round(255*visibility));c.drawRect(l,t,r,b,p);
    }
}
