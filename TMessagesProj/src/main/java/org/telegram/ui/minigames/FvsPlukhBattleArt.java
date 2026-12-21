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
    static float formX(boolean attack){return attack?1.08f:1;}
    static float formY(boolean attack){return attack?.88f:1;}
    static float releaseX(boolean attack){return attack?RELEASE_X*formX(true):59;}
    static float releaseY(boolean attack){return attack?RELEASE_Y*formY(true):-51;}
    private float rearWave,crestWave,frontWave,frontBulge,middleWave;
    private float px(float x,float y){
        float rear=clamp(-x/48f),front=clamp(x/50f);
        return x+rear*rearWave+front*frontWave;
    }
    private float py(float x,float y){
        float height=clamp(-y/55f),rear=clamp(-x/40f),front=clamp(x/50f);
        float middle=1-clamp(Math.abs(x)/43f);
        return y+height*(rear*crestWave-front*frontBulge+middle*middleWave);
    }
    private void m(Path q,float x,float y){q.moveTo(px(x,y),py(x,y));}
    private void b(Path q,float x1,float y1,float x2,float y2,float x3,float y3){
        q.cubicTo(px(x1,y1),py(x1,y1),px(x2,y2),py(x2,y2),px(x3,y3),py(x3,y3));
    }
    private void quad(Path q,float x1,float y1,float x2,float y2){q.quadTo(px(x1,y1),py(x1,y1),px(x2,y2),py(x2,y2));}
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
        b(q,-53,1,-65,-13,-57,-30);b(q,-53,-42,-42,-48,-31,-48);
    }
    private void rearInner(Path q){
        b(q,-35,-12,-29,-25,-35,-35);quad(q,-40,-43,-31,-48);
    }
    private void crestOuter(Path q){
        b(q,-24,-56,-16,-65,-6,-77);b(q,5,-88,15,-79,22,-68);
    }
    private void crestInner(Path q){b(q,-15,-49,2,-58,22,-68);}
    private void contour(int lost){
        body.rewind();m(body,-29,-2);
        if((lost&1)==0)rearOuter(body);else rearInner(body);
        if((lost&2)==0)crestOuter(body);else crestInner(body);
        b(body,39,-67,46,-53,48,-43);
        b(body,50,-38,60,-35,60,-26);
        b(body,62,-10,49,-3,27,-1);
        b(body,9,1,-10,1,-29,-2);body.close();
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
            m(cut,-29,-2);rearOuter(cut);
            quad(cut,-40,-43,-35,-35);b(cut,-29,-25,-35,-12,-29,-2);
        }else{
            m(cut,-31,-48);crestOuter(cut);b(cut,2,-58,-15,-49,-31,-48);
        }
        cut.close();painted(c,cut,SKIN);c.restoreToCount(layer);c.restoreToCount(n);
    }
    @Override public boolean draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,
            float time,FvsMotion.Clip clip,float progress,float gaitWeight,float gaitPhase,FvsDamage damage,boolean previewEffects){
        if(unit!=FvsUnit.SPAMMER)return false;
        drawFacing(c,role,role==FvsUnit.Role.ATTACK,x,y,scale,time,clip,progress,gaitWeight,gaitPhase,damage,previewEffects);
        return true;
    }
    void drawFacing(Canvas c,FvsUnit.Role role,boolean left,float x,float y,float scale,float time,
            FvsMotion.Clip clip,float progress,float gaitWeight,float gaitPhase,FvsDamage damage,boolean previewEffects){
        int lostParts=damage==null?0:(damage.lost(0)?1:0)|(damage.lost(1)?2:0);
        float detach0=damage==null?0:damage.detachProgress(0),detach1=damage==null?0:damage.detachProgress(1);
        int index=clip==FvsMotion.Clip.MOVE?1:clip==FvsMotion.Clip.ACTION?2:clip==FvsMotion.Clip.HIT?3:clip==FvsMotion.Clip.DEATH?4:0;
        float phase=index==1?gaitPhase:index==0?(time/2.1f)%1f:progress;
        drawPose(c,x,y,scale,left,role==FvsUnit.Role.ATTACK,index,phase,gaitWeight,lostParts,detach0,detach1,previewEffects);
    }
    private void shading(Canvas c){
        int n=c.save();c.clipPath(body);
        // Colored layers follow the continuous body, rather than looking like limbs.
        shape.rewind();m(shape,-67,-19);
        b(shape,-33,-9,-18,-21,5,-11);b(shape,24,-6,42,-8,64,-20);
        shape.lineTo(69,9);shape.lineTo(-69,9);shape.close();fill(SHADE);c.drawPath(shape,p);
        shape.rewind();m(shape,-42,-39);b(shape,-24,-43,-12,-67,1,-72);
        b(shape,-3,-59,-18,-46,-22,-40);b(shape,-31,-37,-39,-34,-42,-39);
        shape.close();fill(LIGHT);c.drawPath(shape,p);
        shape.rewind();m(shape,6,-64);quad(shape,13,-70,19,-64);
        quad(shape,12,-65,8,-61);shape.close();fill(GLINT);c.drawPath(shape,p);
        oval(c,px(-14,-19),py(-14,-19),7,3.8f,0x3371d7b3);oval(c,px(-3,-12),py(-3,-12),3,2,0x3371d7b3);
        c.restoreToCount(n);
    }
    private void face(Canvas c,float blink,float open,boolean dead){
        int n=c.save();
        c.translate(px(39,-44)-39,py(39,-44)+44);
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
        c.restoreToCount(n);
    }
    private void charge(Canvas c,float t){
        if(t<.04f||t>=.42f)return;
        float q=ease((t-.04f)/.38f);
        float x=-22+75*q,y=-29-10*(float)Math.sin(q*Math.PI);
        float size=(6+8*(float)Math.sin(q*Math.PI))*(.5f+.5f*ease((t-.04f)/.09f));
        int n=c.save();c.clipPath(body);
        oval(c,x-4,y,size*1.35f,size*.92f,0x8065a67c);
        oval(c,x,y,size,size*.8f,0xffd5e9a1);
        oval(c,x+size*.22f,y-size*.25f,size*.48f,size*.30f,0xffeef3c4);
        c.restoreToCount(n);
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
    // The defender is a rooted, upright living siphon, rather than a scaled
    // crawler. Its lower mass braces on the ground while the raised head spits.
    private void rootOuter(Path q){
        b(q,-62,0,-66,-18,-49,-27);b(q,-42,-33,-42,-46,-37,-51);
    }
    private void rootInner(Path q){
        b(q,-40,-10,-34,-32,-37,-51);
    }
    private void crownOuter(Path q){
        b(q,-51,-76,-27,-112,-6,-100);b(q,2,-96,4,-86,16,-87);
    }
    private void crownInner(Path q){b(q,-32,-73,-13,-86,16,-87);}
    private void defenderContour(int lost){
        body.rewind();m(body,-30,-2);
        if((lost&1)==0)rootOuter(body);else rootInner(body);
        if((lost&2)==0)crownOuter(body);else crownInner(body);
        b(body,34,-91,48,-77,46,-64);
        b(body,60,-61,64,-45,49,-40);
        b(body,37,-34,32,-22,47,-15);
        b(body,66,-6,39,2,20,-1);
        b(body,5,2,-14,1,-30,-2);body.close();
    }
    private void defenderFragment(Canvas c,int part,float phase){
        float t=clamp(phase);if(t>=1)return;
        float px=part==0?-45:-15,py=part==0?-25:-83;
        int n=c.save();
        c.translate((part==0?-25:-16)*t,-18*t+84*t*t);
        c.rotate((part==0?-1:1)*44*t,px,py);
        c.translate(px,py);float size=1-.65f*ease(t);c.scale(size,size);c.translate(-px,-py);
        int layer=t>.60f?c.saveLayerAlpha(-92,-128,40,25,Math.round(255*(1-ease((t-.60f)/.40f)))):c.save();
        cut.rewind();
        if(part==0){
            m(cut,-30,-2);rootOuter(cut);b(cut,-34,-32,-40,-10,-30,-2);
        }else{
            m(cut,-37,-51);crownOuter(cut);b(cut,-13,-86,-32,-73,-37,-51);
        }
        cut.close();painted(c,cut,SKIN);c.restoreToCount(layer);c.restoreToCount(n);
    }
    private void defenderSurface(Canvas c){
        int n=c.save();c.clipPath(body);
        shape.rewind();m(shape,-68,-18);b(shape,-38,-5,-22,-23,-5,-20);
        b(shape,17,-16,28,-5,65,-20);shape.lineTo(72,10);shape.lineTo(-72,10);shape.close();
        fill(SHADE);c.drawPath(shape,p);
        shape.rewind();m(shape,-34,-46);b(shape,-42,-64,-23,-99,-10,-91);
        b(shape,-2,-85,-19,-74,-22,-64);b(shape,-25,-57,-25,-50,-34,-46);shape.close();
        fill(LIGHT);c.drawPath(shape,p);
        shape.rewind();m(shape,-24,-82);quad(shape,-17,-94,-11,-90);quad(shape,-18,-86,-21,-79);shape.close();
        fill(GLINT);c.drawPath(shape,p);
        // The narrow throat and broad basal mass share continuous color layers.
        shape.rewind();m(shape,12,-33);b(shape,22,-42,33,-40,37,-31);
        b(shape,30,-23,34,-14,44,-11);b(shape,23,-12,12,-18,12,-33);shape.close();
        fill(0x46529e87);c.drawPath(shape,p);
        oval(c,px(-22,-17),py(-22,-17),6,4,0x3371d7b3);
        oval(c,px(-8,-10),py(-8,-10),3.3f,2,0x3371d7b3);
        c.restoreToCount(n);
    }
    private void defenderFace(Canvas c,float blink,float open,boolean dead){
        int n=c.save();
        c.translate(px(40,-65)-40,py(40,-65)+65);
        if(!dead&&blink>.14f){
            oval(c,25,-70,6.8f,8.5f*blink,EYE);oval(c,40,-66,4.7f,6.4f*blink,EYE);
            if(blink>.5f){oval(c,27,-72,1.9f,2.1f,0xffedf8df);oval(c,41,-68,1.2f,1.5f,0xffedf8df);}
        }else{
            shape.rewind();shape.moveTo(19,-70);shape.quadTo(25,-66,31,-70);
            shape.moveTo(36,-66);shape.quadTo(40,-63,44,-66);
            stroke(EYE,2.1f);c.drawPath(shape,p);
        }
        if(open>.06f){
            float rx=2.8f+2.2f*open,ry=2+5.0f*open;
            oval(c,49,-52,rx,ry,EYE);
            if(open>.4f)oval(c,49,-49.5f,rx*.47f,ry*.24f,0xffc7a19a);
        }else{
            shape.rewind();shape.moveTo(44,-52);shape.quadTo(49,-49,53,-53);
            stroke(EYE,2.1f);c.drawPath(shape,p);
        }
        c.restoreToCount(n);
    }
    private void defenderCharge(Canvas c,float t){
        if(t<.04f||t>=.42f)return;
        float q=ease((t-.04f)/.38f);
        // The glob climbs through the upright body before turning to its mouth.
        float x=-11+60*q,y=-19-33*q-15*(float)Math.sin(q*Math.PI);
        float size=(5+8*(float)Math.sin(q*Math.PI))*(.5f+.5f*ease((t-.04f)/.09f));
        int n=c.save();c.clipPath(body);
        oval(c,x-3,y+3,size*1.35f,size,0x8065a67c);
        oval(c,x,y,size,size*.84f,0xffd5e9a1);
        oval(c,x+size*.22f,y-size*.25f,size*.48f,size*.30f,0xffeef3c4);
        c.restoreToCount(n);
    }
    private void defenderPose(Canvas c,float x,float y,float scale,boolean left,int clip,float t,
                              int lost,float detach0,float detach1,boolean previewEffects){
        rearWave=crestWave=frontWave=frontBulge=middleWave=0;
        float dx=0,sx=1,sy=1,blink=1,open=0,alpha=1;
        switch(clip){
            case 2:{
                float wind=pulse(t,0,.24f,.42f),release=pulse(t,.24f,.42f,.66f);
                // Rear/root mass stays planted. Only the throat and crown wind up.
                crestWave=-11*wind;middleWave=-7*wind;frontBulge=8*wind;
                dx=3*release;sx=1+.04f*release;sy=1+.045f*wind-.02f*release;
                open=pulse(t,.29f,.42f,.69f);blink=1-.35f*wind;
                break;
            }
            case 3:{
                float recoil=pulse(t,0,.18f,1);
                crestWave=9*recoil;frontWave=-5*recoil;middleWave=8*recoil;
                blink=1-.94f*recoil;break;
            }
            case 4:{
                float sag=ease(t/.58f);
                rearWave=-7*sag;crestWave=28*sag;middleWave=34*sag;
                frontWave=10*sag;frontBulge=-22*sag;
                sx=1+.08f*sag;sy=1-.32f*sag;
                blink=0;alpha=1-ease((t-.34f)/.43f);break;
            }
            case 5:{
                float brace=pulse(t,0,.35f,1);rearWave=-6*brace;
                crestWave=8*brace;middleWave=6*brace;break;
            }
            default:{
                float breathe=(float)Math.sin(t*Math.PI*2);
                crestWave=2.8f*breathe;middleWave=2*breathe;
                frontBulge=1.5f*breathe;
                blink=1-.94f*pulse(t,.81f,.86f,.91f);
                open=.11f*pulse(t,.12f,.29f,.46f);break;
            }
        }
        if(clip==4&&t>=1)return;
        int outer=c.save();c.translate(x,y);c.scale(left?-scale:scale,scale);
        float shadow=clip==4?1-ease((t-.55f)/.45f):1;
        oval(c,0,2,Math.max(30,49-rearWave*.24f),5,(Math.round(65*shadow)<<24)|0x00202a2e);
        if(clip==4)puddle(c,t);
        if(alpha>0){
            int layer=alpha<.999f?c.saveLayerAlpha(-115,-130,115,85,Math.round(alpha*255)):c.save();
            c.translate(dx,0);c.scale(sx,sy);
            if((lost&1)!=0)defenderFragment(c,0,detach0);
            if((lost&2)!=0)defenderFragment(c,1,detach1);
            defenderContour(lost);fill(SKIN);c.drawPath(body,p);defenderSurface(c);
            if(clip==2)defenderCharge(c,t);
            stroke(OUTLINE,2.5f);c.drawPath(body,p);defenderFace(c,blink,open,clip==4);
            c.restoreToCount(layer);
        }
        if(previewEffects&&clip==2&&t>=.42f&&t<.84f){
            float q=(t-.42f)/.42f,xx=releaseX(false)+48*q,yy=releaseY(false)-q*(1-q)*12;
            int opacity=Math.round(255*(1-ease((q-.64f)/.36f)));
            oval(c,xx,yy,5*(1-.35f*q),4*(1-.35f*q),(opacity<<24)|0x00d5e9a1);
            if(q>.08f)oval(c,xx-7,yy+1,2.7f*(1-q),1.9f*(1-q),(Math.round(opacity*.65f)<<24)|0x00a4d8b3);
        }
        c.restoreToCount(outer);
    }
    void drawPose(Canvas c,float x,float y,float scale,boolean left,int clip,float phase,
                  float gaitWeight,int lost,float detach0,float detach1,boolean previewEffects){
        drawPose(c,x,y,scale,left,left,clip,phase,gaitWeight,lost,detach0,detach1,previewEffects);
    }
    void drawPose(Canvas c,float x,float y,float scale,boolean left,boolean attackForm,int clip,float phase,
                  float gaitWeight,int lost,float detach0,float detach1,boolean previewEffects){
        if(!Float.isFinite(scale)||scale<=0)return;
        if(!attackForm){defenderPose(c,x,y,scale,left,clip,clamp(phase),lost,detach0,detach1,previewEffects);return;}
        rearWave=crestWave=frontWave=frontBulge=middleWave=0;
        float t=clamp(phase),gait=clamp(gaitWeight),dx=0,lift=0,sx=1,sy=1,open=0,blink=1,alpha=1;
        switch(clip){
            case 1:{
                // Four continuous phases: extend the nose, anchor it, pull the
                // rear mass up, then settle. Different points deform independently.
                float reach=pulse(t,0,.32f,.78f);
                float gather=pulse(t,.28f,.68f,1);
                float roll=pulse(t,.08f,.50f,.94f);
                frontWave=(19*reach-5*gather)*gait;
                rearWave=(-8*reach+25*gather)*gait;
                crestWave=(9*reach-13*gather)*gait;
                frontBulge=(-9*reach+8*gather)*gait;
                middleWave=(12*reach-15*roll)*gait;
                lift=0;break;
            }
            case 2:{
                float wind=pulse(t,0,.24f,.42f),release=pulse(t,.24f,.42f,.66f);
                dx=-2*wind+5*release;sx=1-.035f*wind+.085f*release;sy=1+.065f*wind-.025f*release;
                open=pulse(t,.29f,.42f,.69f);blink=1-.35f*wind;
                float charge=pulse(t,.03f,.20f,.42f);
                crestWave=-14*charge;rearWave=-8*charge;
                frontBulge=12*pulse(t,.18f,.34f,.42f);
                break;
            }
            case 3:{
                float recoil=pulse(t,0,.18f,1);
                dx=-4*recoil;sx=1+.08f*recoil;sy=1-.11f*recoil;blink=1-.94f*recoil;break;
            }
            case 4:{
                float sag=ease(t/.48f);
                // Collapse unevenly, then separate into soft puddles.
                sx=1+.18f*sag;sy=1-.30f*sag;blink=0;
                rearWave=-13*sag;crestWave=18*sag;middleWave=23*sag;
                frontWave=9*sag;frontBulge=-8*sag;
                alpha=1-ease((t-.30f)/.43f);break;
            }
            case 5:{
                float brace=pulse(t,0,.35f,1);sx=1+.055f*brace;sy=1-.08f*brace;blink=1-.22f*brace;break;
            }
            default:{
                float breathe=(float)Math.sin(t*Math.PI*2);
                sx=1-.015f*breathe;sy=1+.025f*breathe;
                blink=1-.94f*pulse(t,.81f,.86f,.91f);
                open=.10f*pulse(t,.12f,.29f,.46f);break;
            }
        }
        if(clip==4&&t>=1)return;
        int outer=c.save();c.translate(x,y);c.scale(left?-scale:scale,scale);
        float shadow=clip==4?1-ease((t-.55f)/.45f):1;
        c.scale(formX(attackForm),formY(attackForm));
        oval(c,(rearWave+frontWave)*.24f,2,Math.max(27,(46+(frontWave-rearWave)*.30f)*sx),5,(Math.round(65*shadow)<<24)|0x00202a2e);
        if(clip==4)puddle(c,t);
        if(alpha>0){
            int layer=alpha<.999f?c.saveLayerAlpha(-115,-112,115,85,Math.round(alpha*255)):c.save();
            c.translate(dx,-lift);c.scale(sx,sy);
            if((lost&1)!=0)detached(c,0,detach0);
            if((lost&2)!=0)detached(c,1,detach1);
            contour(lost);fill(SKIN);c.drawPath(body,p);shading(c);
            if(clip==2)charge(c,t);
            stroke(OUTLINE,2.5f);c.drawPath(body,p);face(c,blink,open,clip==4);
            c.restoreToCount(layer);
        }
        // The visible launch begins at the exact same forward socket as battle FX.
        if(previewEffects&&clip==2&&t>=.42f&&t<.84f){
            float q=(t-.42f)/.42f;
            float xx=RELEASE_X+q*48,yy=RELEASE_Y-q*(1-q)*12;
            int opacity=Math.round(255*(1-ease((q-.64f)/.36f)));
            int tint=(opacity<<24)|0x00d5e9a1;
            oval(c,xx,yy,5*(1-.35f*q),4*(1-.35f*q),tint);
            if(q>.08f){
                oval(c,xx-7,yy+1,2.7f*(1-q),1.9f*(1-q),(Math.round(opacity*.65f)<<24)|0x00a4d8b3);
                oval(c,xx-12,yy+2,1.8f*(1-q),1.2f*(1-q),(Math.round(opacity*.35f)<<24)|0x00a4d8b3);
            }
        }
        c.restoreToCount(outer);
    }
}
