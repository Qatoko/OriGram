package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** Square import viewport. All crop coordinates refer to the untransformed image. */
final class OriGramAvatarShapeCropView extends View {
    private Bitmap image;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF imageRect=new RectF(),cropRect=new RectF();
    private final Theme.ResourcesProvider provider;
    private final ScaleGestureDetector pinch;
    private float left,top,side,displayScale=1f;
    private float lastX,lastY,downX,downY,startSide,anchorX,anchorY;
    private int dirX,dirY;
    private boolean fitAll,dragging,resizing,multiTouch;

    OriGramAvatarShapeCropView(Context context,Bitmap bitmap,Theme.ResourcesProvider provider){
        super(context);image=bitmap;this.provider=provider;
        side=Math.min(bitmap.getWidth(),bitmap.getHeight());
        left=(bitmap.getWidth()-side)/2f;top=(bitmap.getHeight()-side)/2f;
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector detector){
                dragging=false;resizing=false;return !fitAll&&image!=null;
            }
            @Override public boolean onScale(ScaleGestureDetector detector){
                float x=(detector.getFocusX()-imageRect.left)/displayScale;
                float y=(detector.getFocusY()-imageRect.top)/displayScale;
                float factor=detector.getScaleFactor();
                if(!Float.isFinite(factor)||factor<=0)return false;
                float next=clamp(side/factor,minSide(),maxSide());
                float rx=clamp((x-left)/side,0,1),ry=clamp((y-top)/side,0,1);
                setCrop(x-rx*next,y-ry*next,next);
                invalidate();return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
    }
    private static int dp(float v){return AndroidUtilities.dp(v);}
    private static float clamp(float x,float min,float max){return Math.max(min,Math.min(max,x));}
    private float maxSide(){return Math.min(image.getWidth(),image.getHeight());}
    private float minSide(){return Math.min(maxSide(),Math.max(1f,maxSide()*.08f));}
    private void setCrop(float x,float y,float size){
        side=clamp(size,minSide(),maxSide());
        left=clamp(x,0,image.getWidth()-side);top=clamp(y,0,image.getHeight()-side);
    }
    boolean isFitAll(){return fitAll;}
    void setFitAll(boolean value){fitAll=value;dragging=resizing=multiTouch=false;invalidate();}
    void release(){Bitmap b=image;image=null;if(b!=null)b.recycle();invalidate();}
    Bitmap createMask(){return renderMask(image,left,top,side,fitAll);}
    float[] cropSpec(){return new float[]{image.getWidth(),image.getHeight(),left,top,side,fitAll?1f:0f};}

    /** Crop (or letterbox) without renormalizing the opaque bounds. */
    static Bitmap renderMask(Bitmap bitmap,float left,float top,float side,boolean fit){
        int n=OriGramAvatarShape.MASK_SIDE;
        Bitmap result=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(result);
        float scale=fit?n/(float)Math.max(bitmap.getWidth(),bitmap.getHeight()):n/side;
        float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;
        float x=fit?(n-w)/2f:-left*scale,y=fit?(n-h)/2f:-top*scale;
        canvas.drawBitmap(bitmap,null,new RectF(x,y,x+w,y+h),new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG));
        return result;
    }
    private void geometry(){
        if(image==null)return;
        float availableW=Math.max(1,getWidth()-dp(20)),availableH=Math.max(1,getHeight()-dp(20));
        float w=image.getWidth(),h=image.getHeight();
        if(fitAll){
            float s=Math.min(availableW,availableH);
            cropRect.set((getWidth()-s)/2f,(getHeight()-s)/2f,(getWidth()+s)/2f,(getHeight()+s)/2f);
            displayScale=s/Math.max(w,h);
        }else displayScale=Math.min(availableW/w,availableH/h);
        float iw=w*displayScale,ih=h*displayScale;
        imageRect.set((getWidth()-iw)/2f,(getHeight()-ih)/2f,(getWidth()+iw)/2f,(getHeight()+ih)/2f);
        if(!fitAll)cropRect.set(imageRect.left+left*displayScale,imageRect.top+top*displayScale,
                imageRect.left+(left+side)*displayScale,imageRect.top+(top+side)*displayScale);
    }
    private void checker(Canvas canvas,RectF rect){
        int bg=Theme.getColor(Theme.key_dialogBackground,provider);
        int contrast=ColorUtils.blendARGB(bg,Theme.getColor(Theme.key_dialogTextGray2,provider),.18f);
        paint.setStyle(Paint.Style.FILL);paint.setColor(bg);canvas.drawRect(rect,paint);
        int save=canvas.save();canvas.clipRect(rect);paint.setColor(contrast);
        float cell=Math.max(1,dp(8));int row=0;
        for(float y=rect.top;y<rect.bottom;y+=cell,row++){
            for(float x=rect.left+(row%2)*cell;x<rect.right;x+=cell*2)canvas.drawRect(x,y,x+cell,y+cell,paint);
        }
        canvas.restoreToCount(save);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);if(image==null||image.isRecycled())return;
        geometry();
        checker(canvas,fitAll?cropRect:imageRect);
        paint.setColor(0xffffffff);paint.setStyle(Paint.Style.FILL);canvas.drawBitmap(image,null,imageRect,paint);
        if(!fitAll){
            paint.setColor(0x99000000);
            canvas.drawRect(imageRect.left,imageRect.top,imageRect.right,cropRect.top,paint);
            canvas.drawRect(imageRect.left,cropRect.bottom,imageRect.right,imageRect.bottom,paint);
            canvas.drawRect(imageRect.left,cropRect.top,cropRect.left,cropRect.bottom,paint);
            canvas.drawRect(cropRect.right,cropRect.top,imageRect.right,cropRect.bottom,paint);
        }
        int accent=Theme.getColor(Theme.key_featuredStickers_addButton,provider);
        paint.setColor(accent);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));
        canvas.drawRect(cropRect,paint);
        if(!fitAll){
            float l=cropRect.left,r=cropRect.right,t=cropRect.top,b=cropRect.bottom;
            paint.setStyle(Paint.Style.FILL);
            for(int i=0;i<4;i++){
                float x=(i&1)==0?l:r,y=(i&2)==0?t:b;
                paint.setColor(0xffffffff);canvas.drawCircle(x,y,dp(5),paint);
                paint.setColor(accent);canvas.drawCircle(x,y,dp(3),paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(fitAll||image==null)return false;
        int action=event.getActionMasked();
        geometry();
        if(action==MotionEvent.ACTION_DOWN){
            float x=event.getX(),y=event.getY();
            float near=dp(22);
            if(x<cropRect.left-near||x>cropRect.right+near||y<cropRect.top-near||y>cropRect.bottom+near)return false;
            getParent().requestDisallowInterceptTouchEvent(true);
            multiTouch=false;dragging=true;lastX=downX=x;lastY=downY=y;
            dirX=Math.abs(x-cropRect.left)<Math.abs(x-cropRect.right)?-1:1;
            dirY=Math.abs(y-cropRect.top)<Math.abs(y-cropRect.bottom)?-1:1;
            float cornerX=dirX<0?cropRect.left:cropRect.right,cornerY=dirY<0?cropRect.top:cropRect.bottom;
            resizing=Math.abs(x-cornerX)<=near&&Math.abs(y-cornerY)<=near;
            startSide=side;anchorX=dirX<0?left+side:left;anchorY=dirY<0?top+side:top;
            pinch.onTouchEvent(event);return true;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN){multiTouch=true;dragging=false;resizing=false;}
        pinch.onTouchEvent(event);
        if(action==MotionEvent.ACTION_MOVE&&!multiTouch&&dragging){
            float x=event.getX(),y=event.getY();
            if(resizing){
                float requested=startSide+((x-downX)*dirX+(y-downY)*dirY)/(2f*displayScale);
                float limit=Math.min(dirX<0?anchorX:image.getWidth()-anchorX,dirY<0?anchorY:image.getHeight()-anchorY);
                float size=clamp(requested,minSide(),limit);
                setCrop(dirX<0?anchorX-size:anchorX,dirY<0?anchorY-size:anchorY,size);
            }else setCrop(left+(x-lastX)/displayScale,top+(y-lastY)/displayScale,side);
            lastX=x;lastY=y;invalidate();
        }else if(action==MotionEvent.ACTION_POINTER_UP&&event.getPointerCount()==2){
            int remaining=event.getActionIndex()==0?1:0;
            lastX=event.getX(remaining);lastY=event.getY(remaining);
            multiTouch=false;dragging=true;resizing=false;
        }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            multiTouch=dragging=resizing=false;
            getParent().requestDisallowInterceptTouchEvent(false);
            if(action==MotionEvent.ACTION_UP)performClick();
        }
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
