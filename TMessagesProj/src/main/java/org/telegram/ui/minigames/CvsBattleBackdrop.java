package org.telegram.ui.minigames;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import org.telegram.ui.ActionBar.Theme;

/** Small local snapshot; never modifies or downloads the original wallpaper. */
final class CvsBattleBackdrop {
    private final Bitmap image;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF target=new RectF();
    private CvsBattleBackdrop(Bitmap image){this.image=image;}
    static CvsBattleBackdrop capture(){
        Drawable source=Theme.getCachedWallpaperNonBlocking();
        if(source==null)return null;
        Bitmap image=null;
        try{
            image=Bitmap.createBitmap(420,760,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(image);c.drawColor(0xff192328);
            if(source instanceof BitmapDrawable){
                Bitmap b=((BitmapDrawable)source).getBitmap();
                if(b==null||b.isRecycled()){image.recycle();return null;}
                float scale=Math.max(420f/b.getWidth(),760f/b.getHeight());
                float w=b.getWidth()*scale,h=b.getHeight()*scale;
                c.drawBitmap(b,null,new RectF((420-w)/2,(760-h)/2,(420+w)/2,(760+h)/2),new Paint(Paint.FILTER_BITMAP_FLAG));
            }else{
                Drawable.ConstantState state=source.getConstantState();
                if(state==null){image.recycle();return null;}
                Drawable copy=state.newDrawable().mutate();
                if(copy==source){image.recycle();return null;}
                copy.setBounds(0,0,420,760);copy.draw(c);
            }
            c.drawColor(0x99101920);return new CvsBattleBackdrop(image);
        }catch(RuntimeException|OutOfMemoryError error){
            if(image!=null&&!image.isRecycled())image.recycle();return null;
        }
    }
    void draw(Canvas c,float w,float h){
        if(w<=0||h<=0||image.isRecycled())return;
        float scale=Math.max(w/image.getWidth(),h/image.getHeight());
        float dw=image.getWidth()*scale,dh=image.getHeight()*scale;
        target.set((w-dw)/2,(h-dh)/2,(w+dw)/2,(h+dh)/2);
        int save=c.save();c.clipRect(0,0,w,h);c.drawBitmap(image,null,target,paint);c.restoreToCount(save);
    }
}
