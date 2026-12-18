package org.telegram.ui.Components;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.net.Uri;
import org.telegram.messenger.FileLog;

/** Samples GIF alpha into a bounded mask animation, with one crop for every frame. */
final class OriGramAvatarGifImport {
    private OriGramAvatarGifImport(){}
    @SuppressWarnings("deprecation")
    static OriGramAvatarShape decode(ContentResolver resolver,Uri uri,float[] crop){
        try{
            BitmapFactory.Options info=new BitmapFactory.Options();
            info.inJustDecodeBounds=true;
            try(java.io.InputStream in=resolver.openInputStream(uri)){BitmapFactory.decodeStream(in,null,info);}
            if(!"image/gif".equals(info.outMimeType)||info.outWidth<=0||info.outHeight<=0
                    ||info.outWidth>2048||info.outHeight>2048||(long)info.outWidth*info.outHeight>4000000L)return null;
            Movie movie;
            try(java.io.InputStream in=resolver.openInputStream(uri)){movie=Movie.decodeStream(in);}
            if(movie==null||movie.width()<=0||movie.height()<=0||movie.duration()<160)return null;
            int duration=Math.min(12000,movie.duration());
            int count=Math.min(OriGramAvatarShape.MAX_ANIMATION_FRAMES,Math.max(2,duration/83));
            int frameMs=Math.max(80,Math.round(duration/(float)count));
            byte[][] frames=new byte[count][];
            int n=OriGramAvatarShape.MASK_SIDE;
            float w=crop[0],h=crop[1],side=crop[4];
            boolean fit=crop[5]!=0;
            float scale=fit?n/Math.max(w,h):n/side;
            float x=fit?(n-w*scale)/2f:-crop[2]*scale;
            float y=fit?(n-h*scale)/2f:-crop[3]*scale;
            Bitmap bitmap=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
            try{
                Canvas canvas=new Canvas(bitmap);
                for(int i=0;i<count;i++){
                    bitmap.eraseColor(0);
                    movie.setTime(Math.min(duration-1,Math.round(i*duration/(float)count)));
                    int save=canvas.save();
                    canvas.translate(x,y);
                    canvas.scale(scale*w/movie.width(),scale*h/movie.height());
                    movie.draw(canvas,0,0);
                    canvas.restoreToCount(save);
                    frames[i]=OriGramAvatarShape.maskBytes(bitmap);
                }
            }finally{bitmap.recycle();}
            return OriGramAvatarShape.fromAnimation(frames,frameMs);
        }catch(Exception e){FileLog.e(e);return null;}
    }
}
