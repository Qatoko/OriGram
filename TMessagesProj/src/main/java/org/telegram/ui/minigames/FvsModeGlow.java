package org.telegram.ui.minigames;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Cached, quiet edge-only gradient. Foreground drawable owns no touch region. */
final class FvsModeGlow extends Drawable {
    static final int REMOVE=0xffe98f91;
    private final Paint p=new Paint();
    private final Shader[] edges=new Shader[4];
    private int tint;
    private float span;
    @Override public void setTint(int value){if(tint==value)return;tint=value;rebuild();invalidateSelf();}
    @Override protected void onBoundsChange(Rect bounds){rebuild();}
    private void rebuild(){
        Rect b=getBounds();span=Math.min(b.width(),b.height())*.13f;
        if(tint==0||span<=0)return;
        int solid=0x40ffffff&tint|0x40000000;int clear=tint&0xffffff;
        edges[0]=new LinearGradient(b.left,0,b.left+span,0,solid,clear,Shader.TileMode.CLAMP);
        edges[1]=new LinearGradient(b.right,0,b.right-span,0,solid,clear,Shader.TileMode.CLAMP);
        edges[2]=new LinearGradient(0,b.top,0,b.top+span,solid,clear,Shader.TileMode.CLAMP);
        edges[3]=new LinearGradient(0,b.bottom,0,b.bottom-span,solid,clear,Shader.TileMode.CLAMP);
    }
    @Override public void draw(Canvas c){
        if(tint==0||span<=0||edges[0]==null)return;
        Rect b=getBounds();p.setShader(edges[0]);c.drawRect(b.left,b.top,b.left+span,b.bottom,p);
        p.setShader(edges[1]);c.drawRect(b.right-span,b.top,b.right,b.bottom,p);
        p.setShader(edges[2]);c.drawRect(b.left+span,b.top,b.right-span,b.top+span,p);
        p.setShader(edges[3]);c.drawRect(b.left+span,b.bottom-span,b.right-span,b.bottom,p);p.setShader(null);
    }
    @Override public void setAlpha(int alpha){p.setAlpha(alpha);}
    @Override public void setColorFilter(ColorFilter filter){p.setColorFilter(filter);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
