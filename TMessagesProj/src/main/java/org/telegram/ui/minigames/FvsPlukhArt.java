package org.telegram.ui.minigames;

import android.graphics.*;

/** Native playback of the authored Unit Lab 0.3 Plukh, not a second rig solver.
 * Static paint/mark/face/mouth geometry follows the original plukh.svg.
 * The body is already in world space; apply matrices only to the other parts. */
final class FvsPlukhArt {
    private final FvsPosePack pack;
    private final float[] frame=new float[FvsPosePack.STRIDE], matrixValues=new float[9];
    private final Matrix matrix=new Matrix();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body=new Path(),mark=new Path(),mouth=new Path(),lip=new Path();
    private final LinearGradient skin=new LinearGradient(0,112,0,251,0xffb9e2ae,0xff57a784,Shader.TileMode.CLAMP);
    FvsPlukhArt(FvsPosePack pack){
        this.pack=pack;
        mark.moveTo(137,196);mark.quadTo(152,148,191,143);mark.quadTo(163,162,156,191);
        mouth.moveTo(274,207);mouth.quadTo(291,198,296,209);mouth.quadTo(287,222,274,207);mouth.close();
        lip.moveTo(282,213);lip.quadTo(287,210,291,213);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    }
    private void fill(int color){p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);}
    private void stroke(int color,float width){fill(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);}
    private int transform(Canvas c,int o){
        int saved=c.save();
        // SVG matrix(a,b,c,d,e,f) -> Android row-major affine.
        matrixValues[0]=frame[o];matrixValues[1]=frame[o+2];matrixValues[2]=frame[o+4];
        matrixValues[3]=frame[o+1];matrixValues[4]=frame[o+3];matrixValues[5]=frame[o+5];
        matrixValues[6]=0;matrixValues[7]=0;matrixValues[8]=1;
        matrix.setValues(matrixValues);c.concat(matrix);return saved;
    }
    void draw(Canvas c,float x,float y,float scale,int clip,float phase){
        if(!Float.isFinite(scale)||scale<=0)return;
        pack.sample(clip,phase,frame);int alpha=Math.round(frame[50]*255);if(alpha<=0)return;
        int outer=c.save();c.translate(x,y);c.scale(scale,scale);c.translate(-216,-248);
        int layer=alpha<255?c.saveLayerAlpha(0,0,440,320,alpha):c.save();
        body.rewind();body.moveTo(frame[0],frame[1]);
        for(int i=2;i<32;i+=6)body.cubicTo(frame[i],frame[i+1],frame[i+2],frame[i+3],frame[i+4],frame[i+5]);
        body.close();
        fill(0xffffffff);p.setShader(skin);c.drawPath(body,p);
        stroke(0xff263b3b,3.5f);c.drawPath(body,p);
        int markSave=transform(c,32);
        fill(0xffd5efd0);c.drawPath(mark,p);fill(0xff79bd97);c.drawCircle(177,210,9,p);
        c.restoreToCount(markSave);
        int faceSave=transform(c,38);
        fill(0xff253d39);c.drawOval(238,168,254,194,p);c.drawOval(266,175,276,195,p);
        fill(0xfff5f5e1);c.drawCircle(248,176,2.5f,p);c.restoreToCount(faceSave);
        int mouthSave=transform(c,44);
        fill(0xff425f53);c.drawPath(mouth,p);stroke(0xff263b3b,3.5f);c.drawPath(mouth,p);
        stroke(0xffe9b594,2);c.drawPath(lip,p);c.restoreToCount(mouthSave);
        c.restoreToCount(layer);c.restoreToCount(outer);
    }
}
