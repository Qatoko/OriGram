package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Revised Plukh trial art. Local +X is the face/attack direction.
 * The entire body, face, and appendages share the same deformation.
 * This is a small editable vector prototype, not a new FVP1 export. */
final class FvsPlukhBattleArt implements FvsCharacterBackend {
    private static final int OUTLINE=0xff294b43, SKIN=0xff80c8a0, LIGHT=0xffb5e3b7,
            EYE=0xff203b35, SAC=0xff9ed5aa;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body=new Path(),shape=new Path();
    FvsPlukhBattleArt(){p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
    private static float clamp(float x){return Float.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
    private static float ease(float x){x=clamp(x);return x*x*(3-2*x);}
    private static float pulse(float t,float start,float peak,float end){
        return t<peak?ease((t-start)/(peak-start)):1-ease((t-peak)/(end-peak));
    }
    private void fill(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void stroke(int tint,float width){p.setColor(tint);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);}
    private void oval(Canvas c,float x,float y,float rx,float ry,int tint){fill(tint);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);}
    private void piece(Canvas c,int part,boolean lost,float progress){
        if(lost&&progress>=1)return;
        float t=lost?clamp(progress):0;
        int n=c.save();
        if(lost){
            c.translate((part==0?-1:1)*26*t,-20*t+46*t*t);
            c.rotate((part==0?-1:1)*65*t,part==0?-46:31,part==0?-8:-16);
        }
        float x=part==0?-45:31,y=part==0?-9:-16,rx=part==0?13:10,ry=part==0?9:8;
        if(lost){c.translate(x,y);c.scale(1-.65f*t,1-.65f*t);c.translate(-x,-y);}
        oval(c,x,y,rx,ry,SAC);stroke(OUTLINE,2.1f);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);
        c.restoreToCount(n);
    }
    @Override public boolean draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,
            float time,FvsMotion.Clip clip,float progress,float gaitWeight,float gaitPhase,int lostParts,
            float detach0,float detach1,boolean previewEffects){
        if(unit!=FvsUnit.SPAMMER)return false;
        int index=clip==FvsMotion.Clip.MOVE?1:clip==FvsMotion.Clip.ACTION?2:clip==FvsMotion.Clip.HIT?3:clip==FvsMotion.Clip.DEATH?4:0;
        float phase=index==1?gaitPhase:index==0?(time/2.1f)%1f:progress;
        drawPose(c,x,y,scale,role==FvsUnit.Role.ATTACK,index,phase,gaitWeight,lostParts,detach0,detach1,previewEffects);
        return true;
    }
    void drawPose(Canvas c,float x,float y,float scale,boolean left,int clip,float phase,
                  float gaitWeight,int lost,float detach0,float detach1,boolean previewEffects){
        if(!Float.isFinite(scale)||scale<=0)return;
        float t=clamp(phase),gait=clamp(gaitWeight),dx=0,lift=0,sx=1,sy=1,open=0,blink=1,alpha=1;
        switch(clip){
            case 1:{
                float wave=(float)Math.sin(t*Math.PI*2),hop=(float)Math.sin(t*Math.PI);
                lift=5*hop*gait; sx=1+.075f*wave*gait;sy=1-.065f*wave*gait;
                dx=3*wave*gait;break;
            }
            case 2:{
                float wind=pulse(t,0,.24f,.42f),release=pulse(t,.24f,.42f,.72f);
                dx=-6*wind+8*release;sx=1-.075f*wind+.095f*release;sy=1+.06f*wind-.07f*release;
                open=pulse(t,.14f,.42f,.65f);blink=1-.30f*wind;break;
            }
            case 3:{
                float recoil=pulse(t,0,.18f,1);
                dx=-7*recoil;sx=1+.06f*recoil;sy=1-.12f*recoil;blink=1-.90f*recoil;break;
            }
            case 4:{
                float collapse=ease(t/.76f);sx=1+.15f*collapse;sy=1-.82f*collapse;
                blink=1-ease(t/.28f);alpha=1-ease((t-.72f)/.28f);break;
            }
            case 5:{
                float brace=pulse(t,0,.35f,1);sx=1+.06f*brace;sy=1-.11f*brace;blink=1-.25f*brace;break;
            }
            default:{
                float breathe=(float)Math.sin(t*Math.PI*2);
                sx=1-.015f*breathe;sy=1+.025f*breathe;
                blink=1-.94f*pulse(t,.72f,.78f,.84f);break;
            }
        }
        if(alpha<=0)return;
        int outer=c.save();c.translate(x,y);c.scale(left?-scale:scale,scale);
        oval(c,0,2,47,5,((int)(70*alpha)<<24)|0x00202a2e);
        int layer=alpha<.999f?c.saveLayerAlpha(-115,-112,115,85,Math.round(alpha*255)):c.save();
        c.translate(dx,-lift);c.scale(sx,sy);
        // Low back on the left, unmistakable raised head and muzzle on the right.
        piece(c,0,(lost&1)!=0,detach0);
        body.rewind();body.moveTo(-49,-7);
        body.cubicTo(-61,-19,-54,-37,-39,-44);
        body.cubicTo(-24,-51,-18,-49,-8,-57);
        body.cubicTo(1,-68,12,-78,27,-75);
        body.cubicTo(42,-72,45,-61,47,-48);
        body.cubicTo(49,-40,59,-35,57,-22);
        body.cubicTo(55,-8,42,0,24,0);
        body.cubicTo(-5,0,-36,3,-49,-7);body.close();
        fill(SKIN);c.drawPath(body,p);stroke(OUTLINE,2.6f);c.drawPath(body,p);
        // A small soft highlight, with no shape change when damage persists.
        shape.rewind();shape.moveTo(-38,-35);shape.cubicTo(-28,-46,-18,-44,-10,-48);
        shape.cubicTo(-15,-39,-26,-33,-37,-31);shape.close();fill(LIGHT);c.drawPath(shape,p);
        piece(c,1,(lost&2)!=0,detach1);
        // Face sits high on the raised front, and remains attached to it.
        float eyeY=-49;
        if(blink>.13f){
            oval(c,19,eyeY,5.5f,8*blink,EYE);oval(c,37,eyeY+2,4.4f,7*blink,EYE);
            if(blink>.55f){oval(c,20.5f,eyeY-2,1.7f,1.8f,0xffedf8df);oval(c,38,eyeY,1.3f,1.4f,0xffedf8df);}
        }else{
            stroke(EYE,2.1f);c.drawLine(14,eyeY,24,eyeY,p);c.drawLine(33,eyeY+2,41,eyeY+2,p);
        }
        float mx=44,my=-32;
        if(open>.075f){
            oval(c,mx,my,4.4f+3.4f*open,2+6*open,EYE);
        }else{
            shape.rewind();shape.moveTo(mx-4,my);shape.quadTo(mx,my+2.7f,mx+4,my-.8f);
            stroke(EYE,2);c.drawPath(shape,p);
        }
        // Preview only: match the release to the simulation contact at 42%.
        if(previewEffects&&clip==2&&t>=.42f&&t<.84f){
            float q=(t-.42f)/.42f;
            oval(c,mx+9+q*48,my-q*(1-q)*12,5*(1-.35f*q),4*(1-.35f*q),0xffd5e9a1);
        }
        c.restoreToCount(layer);c.restoreToCount(outer);
    }
}
