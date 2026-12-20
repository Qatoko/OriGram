package org.telegram.ui.minigames;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/** Cached, quiet edge-only gradient. Foreground drawable owns no touch region.
 * Two cached sets crossfade without allocating shaders each frame. */
final class FvsModeGlow extends Drawable {
    static final int REMOVE=0xffe98f91;
    private static final long DURATION=165;
    private final Paint p=new Paint();
    private final Shader[] edges=new Shader[4],oldEdges=new Shader[4];
    private int tint,oldTint,alpha=255;
    private float oldOpacity=1,span;
    private long started;
    private float progress(){return Math.max(0,Math.min(1,(SystemClock.uptimeMillis()-started)/(float)DURATION));}
    @Override public void setTint(int value){
        if(tint==value)return;
        float t=progress();
        if(tint==0&&oldTint!=0&&t<1){
            oldOpacity*=1-t;
        }else{
            oldTint=tint;oldOpacity=t;
        }
        tint=value;started=SystemClock.uptimeMillis();rebuild();invalidateSelf();
    }
    @Override protected void onBoundsChange(Rect bounds){rebuild();}
    private void rebuild(){
        Rect b=getBounds();span=Math.min(b.width(),b.height())*.13f;
        fill(edges,tint,b);fill(oldEdges,oldTint,b);
    }
    private void fill(Shader[] out,int color,Rect b){
        if(color==0||span<=0){java.util.Arrays.fill(out,null);return;}
        int solid=(color&0xffffff)|0x40000000,clear=color&0xffffff;
        out[0]=new LinearGradient(b.left,0,b.left+span,0,solid,clear,Shader.TileMode.CLAMP);
        out[1]=new LinearGradient(b.right,0,b.right-span,0,solid,clear,Shader.TileMode.CLAMP);
        out[2]=new LinearGradient(0,b.top,0,b.top+span,solid,clear,Shader.TileMode.CLAMP);
        out[3]=new LinearGradient(0,b.bottom,0,b.bottom-span,solid,clear,Shader.TileMode.CLAMP);
    }
    private void layer(Canvas c,Shader[] shaders,float opacity){
        if(span<=0||shaders[0]==null||opacity<=0)return;
        Rect b=getBounds();p.setAlpha(Math.round(alpha*opacity));
        p.setShader(shaders[0]);c.drawRect(b.left,b.top,b.left+span,b.bottom,p);
        p.setShader(shaders[1]);c.drawRect(b.right-span,b.top,b.right,b.bottom,p);
        p.setShader(shaders[2]);c.drawRect(b.left+span,b.top,b.right-span,b.top+span,p);
        p.setShader(shaders[3]);c.drawRect(b.left+span,b.bottom-span,b.right-span,b.bottom,p);p.setShader(null);
    }
    @Override public void draw(Canvas c){
        float t=progress(),e=t*t*(3-2*t);
        if(t<1)layer(c,oldEdges,oldOpacity*(1-e));
        layer(c,edges,e);
        if(t<1)invalidateSelf();
    }
    @Override public void setAlpha(int value){alpha=value;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){p.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
