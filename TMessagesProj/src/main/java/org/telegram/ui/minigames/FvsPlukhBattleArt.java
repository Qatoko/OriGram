package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Organic Plukh prototype. +X is the actual mouth direction. Missing mass
 * changes the body contour itself, never a separate hand/foot or accessory. */
final class FvsPlukhBattleArt implements FvsCharacterBackend {
    private static final int OUTLINE=0xff304c48, SKIN=0xff79bfa0, SHADE=0xff529e87,
            LIGHT=0xffa4d8b3, GLINT=0xffd0eed0, EYE=0xff263c37;
    // World-space offsets from the ground anchor at the 42% release pose.
    static final float RELEASE_X=62.5f, RELEASE_Y=-29.5f;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body=new Path(),shape=new Path(),cut=new Path();
    FvsPlukhBattleArt(){p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
    private static float clamp(float x){return Float.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
    private static float ease(float x){x=clamp(x);return x*x*(3-2*x);}
    private static float pulse(float t,float start,float peak,float end){
        return t<peak?ease((t-start)/(peak-start)):1-ease((t-peak)/(end-peak));
    }
    private void fill(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void stroke(int tint,float width){p.setColor(tint);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);}
    private void oval(Canvas c,float x,float y,float rx,float ry,int tint){fill(tint);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);}
    private void painted(Canvas c,Path path,int tint){
        fill(tint);c.drawPath(path,p);stroke(OUTLINE,2.2f);c.drawPath(path,p);
    }
    // Both cut shapes share their original outer curve and exact complementary inner edge.
    private void rearOuter(Path q){
        q.cubicTo(-53,1,-65,-13,-57,-30);q.cubicTo(-53,-42,-42,-48,-31,-48);
    }
    private void rearInner(Path q){
        q.cubicTo(-35,-12,-29,-25,-35,-35);q.quadTo(-40,-43,-31,-48);
    }
    private void crestOuter(Path q){
        q.cubicTo(-24,-56,-16,-65,-6,-77);q.cubicTo(5,-88,15,-79,22,-68);
    }
    private void crestInner(Path q){q.cubicTo(-15,-49,2,-58,22,-68);}
    private void contour(int lost){
        body.rewind();body.moveTo(-29,-2);
        if((lost&1)==0)rearOuter(body);else rearInner(body);
        if((lost&2)==0)crestOuter(body);else crestInner(body);
        body.cubicTo(39,-67,46,-53,48,-43);
        body.cubicTo(50,-38,60,-35,60,-26);
        body.cubicTo(62,-10,49,-3,27,-1);
        body.cubicTo(9,1,-10,1,-29,-2);body.close();
    }
    private void detached(Canvas c,int part,float phase){
        float t=clamp(phase);if(t>=1)return;
        int n=c.save();
        float px=part==0?-43:-4,py=part==0?-24:-64;
        c.translate((part==0?-29:-12)*t,-25*t+85*t*t);
        c.rotate((part==0?-1:1)*56*t,px,py);
        c.translate(px,py);float s=1-.70f*ease(t);c.scale(s,s);c.translate(-px,-py);
        int layer=t>.65f?c.saveLayerAlpha(-75,-96,35,15,Math.round(255*(1-ease((t-.65f)/.35f)))):c.save();
        cut.rewind();
        if(part==0){
            cut.moveTo(-29,-2);rearOuter(cut);
            cut.quadTo(-40,-43,-35,-35);cut.cubicTo(-29,-25,-35,-12,-29,-2);
        }else{
            cut.moveTo(-31,-48);crestOuter(cut);cut.cubicTo(2,-58,-15,-49,-31,-48);
        }
        cut.close();painted(c,cut,SKIN);c.restoreToCount(layer);c.restoreToCount(n);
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
    private void shading(Canvas c){
        int n=c.save();c.clipPath(body);
        // Colored layers follow the continuous body, rather than looking like limbs.
        shape.rewind();shape.moveTo(-67,-19);
        shape.cubicTo(-33,-9,-18,-21,5,-11);shape.cubicTo(24,-6,42,-8,64,-20);
        shape.lineTo(69,9);shape.lineTo(-69,9);shape.close();fill(SHADE);c.drawPath(shape,p);
        shape.rewind();shape.moveTo(-42,-39);shape.cubicTo(-24,-43,-12,-67,1,-72);
        shape.cubicTo(-3,-59,-18,-46,-22,-40);shape.cubicTo(-31,-37,-39,-34,-42,-39);
        shape.close();fill(LIGHT);c.drawPath(shape,p);
        shape.rewind();shape.moveTo(6,-64);shape.quadTo(13,-70,19,-64);
        shape.quadTo(12,-65,8,-61);shape.close();fill(GLINT);c.drawPath(shape,p);
        oval(c,-14,-19,7,3.8f,0x3371d7b3);oval(c,-3,-12,3,2,0x3371d7b3);
        c.restoreToCount(n);
    }
    private void face(Canvas c,float blink,float open,boolean dead){
        float eyeY=-44;
        if(!dead&&blink>.14f){
            oval(c,26,eyeY,7,9*blink,EYE);oval(c,43,eyeY+3,4.7f,6.8f*blink,EYE);
            if(blink>.5f){oval(c,28.5f,eyeY-2,2,2.3f,0xffedf8df);oval(c,44.5f,eyeY+1,1.3f,1.6f,0xffedf8df);}
        }else{
            shape.rewind();shape.moveTo(20,eyeY);shape.quadTo(26,eyeY+4,32,eyeY);
            shape.moveTo(39,eyeY+3);shape.quadTo(43,eyeY+6,47,eyeY+3);stroke(EYE,2.2f);c.drawPath(shape,p);
        }
        // Opening is on the leading surface, separate from the eyes and cheek.
        if(open>.06f){
            float rx=3+3.1f*open,ry=2+5.4f*open;
            oval(c,53,-29,rx,ry,EYE);
            if(open>.4f)oval(c,53,-26,rx*.47f,ry*.24f,0xffc7a19a);
        }else{
            shape.rewind();shape.moveTo(46,-29);shape.quadTo(51,-26,55,-30);
            stroke(EYE,2.1f);c.drawPath(shape,p);
        }
    }
    private void puddle(Canvas c,float t){
        if(t<.23f)return;
        float q=ease((t-.23f)/.54f),fade=1-ease((t-.72f)/.28f);
        if(fade<=0)return;
        int n=c.saveLayerAlpha(-100,-95,100,30,Math.round(255*fade));
        for(int i=0;i<5;i++){
            float offset=(i-2)*19;
            float xx=offset*(.66f+.56f*q);
            float yy=-(float)Math.sin(q*Math.PI)*(9+(i%3)*8);
            float rx=(i==2?19:11+i%2*4)*(1+.25f*q);
            float ry=(i==2?12:8)*(1-.68f*q);
            oval(c,xx,yy-ry,rx,ry,SHADE);
            oval(c,xx-2,yy-ry-1,rx*.78f,ry*.68f,SKIN);
            if(q<.7f)oval(c,xx-rx*.35f,yy-ry*1.35f,rx*.24f,ry*.23f,LIGHT);
        }
        c.restoreToCount(n);
    }
    void drawPose(Canvas c,float x,float y,float scale,boolean left,int clip,float phase,
                  float gaitWeight,int lost,float detach0,float detach1,boolean previewEffects){
        if(!Float.isFinite(scale)||scale<=0)return;
        float t=clamp(phase),gait=clamp(gaitWeight),dx=0,lift=0,sx=1,sy=1,open=0,blink=1,alpha=1;
        switch(clip){
            case 1:{
                float w=(float)Math.sin(t*Math.PI*2),hop=(float)Math.sin(t*Math.PI);
                lift=5*hop*gait;sx=1+.09f*w*gait;sy=1-.09f*w*gait;dx=2.5f*w*gait;break;
            }
            case 2:{
                float wind=pulse(t,0,.24f,.42f),release=pulse(t,.24f,.42f,.66f);
                dx=-2*wind+5*release;sx=1-.035f*wind+.085f*release;sy=1+.065f*wind-.025f*release;
                open=pulse(t,.12f,.42f,.69f);blink=1-.28f*wind;break;
            }
            case 3:{
                float recoil=pulse(t,0,.18f,1);
                dx=-4*recoil;sx=1+.08f*recoil;sy=1-.11f*recoil;blink=1-.94f*recoil;break;
            }
            case 4:{
                float sag=ease(t/.48f);
                sx=1+.12f*sag;sy=1-.43f*sag;blink=0;
                alpha=1-ease((t-.22f)/.46f);break;
            }
            case 5:{
                float brace=pulse(t,0,.35f,1);sx=1+.055f*brace;sy=1-.08f*brace;blink=1-.22f*brace;break;
            }
            default:{
                float breathe=(float)Math.sin(t*Math.PI*2);
                sx=1-.015f*breathe;sy=1+.025f*breathe;
                blink=1-.94f*pulse(t,.72f,.78f,.84f);break;
            }
        }
        if(clip==4&&t>=1)return;
        int outer=c.save();c.translate(x,y);c.scale(left?-scale:scale,scale);
        float shadow=clip==4?1-ease((t-.55f)/.45f):1;
        oval(c,0,2,46,5,(Math.round(65*shadow)<<24)|0x00202a2e);
        if(clip==4)puddle(c,t);
        if(alpha>0){
            int layer=alpha<.999f?c.saveLayerAlpha(-115,-112,115,85,Math.round(alpha*255)):c.save();
            c.translate(dx,-lift);c.scale(sx,sy);
            if((lost&1)!=0)detached(c,0,detach0);
            if((lost&2)!=0)detached(c,1,detach1);
            contour(lost);fill(SKIN);c.drawPath(body,p);shading(c);
            stroke(OUTLINE,2.5f);c.drawPath(body,p);face(c,blink,open,clip==4);
            c.restoreToCount(layer);
        }
        // The visible launch begins at the exact same forward socket as battle FX.
        if(previewEffects&&clip==2&&t>=.42f&&t<.84f){
            float q=(t-.42f)/.42f;
            oval(c,RELEASE_X+q*48,RELEASE_Y-q*(1-q)*12,5*(1-.35f*q),4*(1-.35f*q),0xffd5e9a1);
        }
        c.restoreToCount(outer);
    }
}
