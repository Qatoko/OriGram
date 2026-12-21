package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared vector art for both bear forms, rolling wheel and abandoned vehicle. */
final class FvsBearArt implements FvsCharacterBackend {
    private static final int INK=0xff333939, RUBBER=0xff343b40, RIM=0xffa4aaa2,
            BODY=0xffcc9960, DARK=0xff8a6045, LIGHT=0xffe6bb86,
            FUR=0xff956b50, MUZZLE=0xffd5aa80, GLASS=0xff9ec8c2;
    static final float THROW_X=48, THROW_Y=-91;
    private static float smooth(float t){t=clamp(t);return t*t*(3-2*t);}
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path(),cabWindow=new Path();
    private final Path silhouette=new Path(),piece=new Path();
    FvsBearArt(){p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
    private static float clamp(float t){return Float.isFinite(t)?Math.max(0,Math.min(1,t)):0;}
    private void fill(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void stroke(int tint,float width){p.setColor(tint);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);}
    private void oval(Canvas c,float x,float y,float rx,float ry,int tint){
        fill(tint);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);
    }
    private void rounded(Canvas c,float l,float t,float r,float b,float rad,int tint){
        fill(tint);c.drawRoundRect(l,t,r,b,rad,rad,p);stroke(INK,2);c.drawRoundRect(l,t,r,b,rad,rad,p);
    }
    private void path(Canvas c,int tint){fill(tint);c.drawPath(q,p);stroke(INK,2);c.drawPath(q,p);}
    private void line(Canvas c,float x,float y,float xx,float yy,float width,int tint){
        stroke(tint,width);c.drawLine(x,y,xx,yy,p);
    }
    void wheel(Canvas c,float x,float y,float radius,float rotation){
        if(radius<=0)return;
        int n=c.save();c.translate(x,y);c.rotate(rotation);c.scale(radius/17,radius/17);
        oval(c,0,0,17,17,RUBBER);stroke(INK,1.8f);c.drawCircle(0,0,17,p);
        for(int i=0;i<8;i++){
            int s=c.save();c.rotate(i*45);line(c,-2,-15,2,-12,1.9f,0xff666d6b);c.restoreToCount(s);
        }
        oval(c,0,0,10.5f,10.5f,RIM);oval(c,0,0,7.8f,7.8f,0xff747f7c);
        for(int i=0;i<5;i++){
            int s=c.save();c.rotate(i*72);oval(c,0,-6,1.5f,1.5f,0xffd9d5bd);c.restoreToCount(s);
        }
        oval(c,0,0,3.8f,3.8f,INK);oval(c,0,0,2.1f,2.1f,RIM);c.restoreToCount(n);
    }
    private void joinOval(float x,float y,float rx,float ry){
        piece.rewind();piece.addOval(x-rx,y-ry,x+rx,y+ry,Path.Direction.CW);
        silhouette.op(piece,Path.Op.UNION);
    }
    private void joinLimb(float x,float y,float xx,float yy,float width){
        q.rewind();q.moveTo(x,y);q.lineTo(xx,yy);
        stroke(INK,width);piece.rewind();p.getFillPath(q,piece);
        silhouette.op(piece,Path.Op.UNION);
    }
    private void paintSilhouette(Canvas c,int tint){
        fill(tint);c.drawPath(silhouette,p);
        stroke(INK,2);c.drawPath(silhouette,p);
    }
    private void head(Canvas c,float x,float y,float size,boolean blink){
        int n=c.save();c.translate(x,y);c.scale(size,size);
        // Merge ears, muzzle and head before inking. Only the outside
        // silhouette gets a contour; overlapping circles never leave seams.
        silhouette.rewind();silhouette.addOval(-20,-18,20,18,Path.Direction.CW);
        joinOval(-13,-13,7,7);joinOval(11,-14,7,7);joinOval(10,7,12,8);
        joinOval(20,4,4.7f,3.5f);
        fill(FUR);c.drawPath(silhouette,p);
        int inside=c.save();c.clipPath(silhouette);
        oval(c,-13,-13,3.6f,3.6f,DARK);oval(c,11,-14,3.6f,3.6f,DARK);
        oval(c,10,7,12,8,MUZZLE);
        c.restoreToCount(inside);
        stroke(INK,2);c.drawPath(silhouette,p);
        oval(c,20,4,4.7f,3.5f,INK);
        if(blink){line(c,3,-5,9,-5,2,INK);line(c,13,-4,17,-4,1.8f,INK);}
        else{oval(c,6,-6,2.5f,3.8f,INK);oval(c,15,-5,1.8f,3.1f,INK);oval(c,6.6f,-7,.8f,1,0xfff1debb);}
        q.rewind();q.moveTo(20,8);q.quadTo(15,13,9,10);stroke(INK,1.5f);c.drawPath(q,p);
        c.restoreToCount(n);
    }
    private void roofTorso(Canvas c,float x,float y){
        // Torso, thighs and feet are a single connected mass. The soles
        // meet the actual roof at y=-78, even during the wind-up.
        silhouette.rewind();silhouette.addOval(x-25,y-15,x+11,y+23,Path.Direction.CW);
        joinLimb(x-12,y+13,-7,-85,12);
        joinLimb(x+2,y+12,14,-85,12);
        joinOval(-7,-83,9,5);joinOval(15,-83,9,5);
        paintSilhouette(c,FUR);
        int inside=c.save();c.clipPath(silhouette);
        oval(c,x-3,y+10,11,10,MUZZLE);
        c.restoreToCount(inside);
    }
    private void arm(Canvas c,float x,float y,float ex,float ey,boolean near){
        // Round outlined limb, with the shoulder seam concealed by fur.
        float mx=(x+ex)*.5f-3,my=(y+ey)*.5f+4;
        q.rewind();q.moveTo(x,y);q.quadTo(mx,my,ex,ey);
        stroke(INK,11);c.drawPath(q,p);
        stroke(near?FUR:DARK,7.5f);c.drawPath(q,p);
        oval(c,ex,ey,4.5f,4.5f,near?FUR:DARK);
        if(near)oval(c,x,y,5.1f,5.1f,FUR);
    }
    private void cabin(Canvas c,boolean driver,boolean wreck,float time,float movement){
        // Paint all interior parts inside the actual window opening. The mask
        // is separate from q, which head() and the other art helpers reuse.
        cabWindow.rewind();
        cabWindow.moveTo(-7,-69);cabWindow.quadTo(-5,-73,0,-73);
        cabWindow.lineTo(23,-73);cabWindow.lineTo(42,-43);
        cabWindow.lineTo(-12,-43);cabWindow.close();
        fill(0xff586c68);c.drawPath(cabWindow,p);
        int inside=c.save();c.clipPath(cabWindow);
        fill(GLASS);c.drawRect(-14,-75,44,-42,p);
        // Seat, headrest, dash and steering column are behind the door sill.
        rounded(c,-10,-65,-1,-43,3,0xff6d6055);
        rounded(c,30,-47,43,-38,3,0xff49544f);
        if(driver){
            float nod=(float)Math.sin(time*10-1.1f)*movement;
            float steer=(float)Math.sin(time*3.2f)*movement;
            oval(c,4,-43,11,13,FUR);
            int h=c.save();c.rotate(nod*3,3,-58);
            head(c,wreck?9:3,wreck?-49:-59+nod*.75f,.63f,wreck||time%4.3f>4.18f);
            c.restoreToCount(h);
            line(c,9,-45,17,-48,5.4f,DARK);
            line(c,30,-41,24,-47,2.4f,INK);
            int rim=c.save();c.rotate(-24+steer*10,24,-48);
            stroke(INK,2.3f);c.drawOval(20,-55,28,-41,p);
            line(c,24,-54,24,-42,1.3f,INK);
            c.restoreToCount(rim);
            line(c,10,-44,22,-46+steer,5.2f,FUR);
            oval(c,22,-46+steer,3.2f,3.1f,MUZZLE);
            oval(c,26,-50-steer,2.8f,2.8f,FUR);
        }
        // Subtle glass reflection is clipped just like the occupants.
        fill(0x20e5f4dd);q.rewind();q.moveTo(11,-76);q.lineTo(17,-76);
        q.lineTo(0,-40);q.lineTo(-6,-40);q.close();c.drawPath(q,p);
        c.restoreToCount(inside);
        stroke(INK,2.2f);c.drawPath(cabWindow,p);
        // A narrow forward pillar and the sill sit IN FRONT of the interior.
        line(c,27,-66,40,-44,2.8f,wreck?DARK:BODY);
        line(c,-11,-42,42,-42,3.5f,wreck?DARK:BODY);
    }
    private void chassis(Canvas c,boolean driver,boolean wreck,float roll,FvsDamage damage,float time,float movement,float suspension,float pitch){
        // The chassis oscillates on its suspension, but the tires remain on the ground.
        int shell=c.save();c.translate(0,suspension);c.rotate(pitch,0,-15);
        rounded(c,-64,-35,63,-12,6,wreck?DARK:BODY);
        rounded(c,-53,-19,52,-10,3,0xff555a52);
        rounded(c,-63,-51,-17,-32,4,wreck?DARK:BODY);
        line(c,-58,-47,-21,-47,2,LIGHT);
        line(c,-58,-42,-23,-42,2,DARK);line(c,-58,-38,-23,-38,1.3f,LIGHT);
        q.rewind();q.moveTo(-17,-36);q.lineTo(-12,-69);q.quadTo(-10,-78,0,-78);
        q.lineTo(25,-78);q.lineTo(48,-43);q.lineTo(62,-39);q.lineTo(62,-29);q.lineTo(-17,-29);q.close();
        path(c,wreck?DARK:BODY);
        cabin(c,driver,wreck,time,movement);
        rounded(c,-13,-38,43,-17,3,wreck?DARK:BODY);
        line(c,-8,-32,37,-32,1.5f,LIGHT);line(c,21,-36,21,-20,1.6f,DARK);
        rounded(c,9,-29,17,-26,1,0xff82634a);
        line(c,-50,-25,55,-25,2.4f,0xff97704d);
        rounded(c,45,-34,61,-22,2,wreck?DARK:BODY);
        if(!lost(damage,2))rounded(c,57,-33,64,-25,2,wreck?0xff7f796a:0xfff4dfa4);
        else rounded(c,57,-33,64,-25,2,0xff585750);
        rounded(c,57,-19,69,-12,2,0xff858c86);
        rounded(c,59,-31,65,-21,2,0xff555b54);
        for(int i=0;i<3;i++)line(c,60,-29+i*3,64,-29+i*3,1,0xffaeb2a6);
        if(!wreck){if(!lost(damage,3))oval(c,-57,-30,3,4,0xffb87354);line(c,31,-68,37,-59,1.4f,0xffd9e8d2);}
        if(!wreck&&!lost(damage,0))rounded(c,-68,-20,-55,-13,2,0xff858c86);
        if(!wreck&&!lost(damage,1)){rounded(c,-61,-55,-43,-49,2,0xff738b80);}
        c.restoreToCount(shell);
        wheel(c,-43,-15,15,roll);wheel(c,43,-15,15,roll);
    }
    void wreck(Canvas c,float x,float y,float scale,float rotation,float age,boolean attack,float fuse){
        if(scale<=0)return;
        float danger=clamp(age/fuse);
        int n=c.save();c.translate(x,y);c.scale(attack?-scale:scale,scale);
        oval(c,0,2,62,5,0x50202a2e);
        float shake=(float)Math.sin(age*20)*(1+2*danger);
        chassis(c,attack,true,attack?-rotation:0,null,age,0,shake*.6f,shake);
        if(!attack){
            int body=c.save();c.translate(7,-82+shake*.6f);c.rotate(55+15*danger);
            silhouette.rewind();silhouette.addOval(-25,-12,5,12,Path.Direction.CW);
            paintSilhouette(c,FUR);head(c,5,-4,.71f,true);
            c.restoreToCount(body);
        }
        for(int i=0;i<5;i++){
            float q=(age*.95f+i*.21f)%1f;
            float sx=48-q*20+(float)Math.sin(q*5+i)*4,sy=-45-q*49;
            int opacity=Math.round(130*(1-q)*(.35f+.65f*danger));
            oval(c,sx,sy,5+7*q,4+6*q,(opacity<<24)|0x00515a55);
        }
        oval(c,50,-37,4+5*danger,3+3*danger,0xffbd7950);
        c.restoreToCount(n);
    }
    void blast(Canvas c,float x,float y,float rx,float ry,float progress){
        float t=clamp(progress);
        if(t>=1||rx<=0||ry<=0)return;
        float spread=.14f+.86f*smooth(t/.65f),fade=1-smooth(t);
        int n=c.save();c.translate(x,y);
        int alpha=Math.round(180*fade);
        oval(c,0,0,rx*spread,ry*spread,(Math.round(45*fade)<<24)|0x00d39156);
        stroke((alpha<<24)|0x00e5b678,Math.max(1,Math.min(rx,ry)*.035f));
        c.drawOval(-rx*spread,-ry*spread,rx*spread,ry*spread,p);
        for(int i=0;i<9;i++){
            double angle=i*Math.PI*2/9+.28;
            float q=.18f+.70f*smooth(t),dx=(float)Math.cos(angle)*rx*q,dy=(float)Math.sin(angle)*ry*q;
            float size=Math.min(rx,ry)*(.15f+.11f*t)*(1-.45f*t);
            oval(c,dx,dy-size*.42f,size,size*.77f,(Math.round(205*fade)<<24)|(i%3==0?0x00b47750:0x00df9a56));
        }
        float core=(1-smooth(t/.55f))*Math.min(rx,ry);
        if(core>0)oval(c,0,-core*.18f,core*.60f,core*.43f,(Math.round(235*fade)<<24)|0x00f6d79d);
        for(int i=0;i<5;i++){
            double angle=i*Math.PI*2/5+.42;
            float dx=(float)Math.cos(angle)*rx*spread*.72f,dy=(float)Math.sin(angle)*ry*spread*.72f;
            int pSave=c.save();c.translate(dx,dy);c.rotate(i*47+t*150);
            fill((Math.round(180*fade)<<24)|0x00696052);
            float size=Math.min(rx,ry)*.07f;c.drawRoundRect(-size,-size*.5f,size,size*.5f,1,1,p);
            c.restoreToCount(pSave);
        }
        c.restoreToCount(n);
    }
    private static boolean lost(FvsDamage damage,int part){return damage!=null&&damage.lost(part);}
    private void loosePart(Canvas c,int i,float phase){
        float t=clamp(phase);if(t>=1)return;
        float px=i==0?-61.5f:i==1?-52:i==2?60.5f:-57;
        float py=i==0?-16.5f:i==1?-52:i==2?-29:-30;
        float side=i==2?1:-1;
        int n=c.save();c.translate(px+side*24*t,py-20*t+62*t*t);c.rotate(side*100*t);
        if(i==0)rounded(c,-6.5f,-3.5f,6.5f,3.5f,2,0xff858c86);
        else if(i==1)rounded(c,-9,-3,9,3,2,0xff738b80);
        else if(i==2)rounded(c,-3.5f,-4,3.5f,4,2,0xfff4dfa4);
        else oval(c,0,0,3,4,0xffb87354);
        c.restoreToCount(n);
    }
    @Override public boolean draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,
            float time,FvsMotion.Clip clip,float progress,float gaitWeight,float gaitPhase,FvsDamage damage,boolean previewEffects){
        if(unit!=FvsUnit.GLUTTON)return false;
        if(scale<=0||!Float.isFinite(scale))return true;
        boolean attack=role==FvsUnit.Role.ATTACK,dead=clip==FvsMotion.Clip.DEATH;
        float t=clamp(progress);
        if(dead){
            // Actual battle death is owned by the independent wreck/area effect.
            // In the book, play the same visual sequence compressed into one clip.
            if(previewEffects&&t<1){
                float drift=attack?32*scale*smooth(t/.60f):0;
                if(t<.60f)wreck(c,x-drift,y,scale,-t*160,t/.60f,attack,1);
                else blast(c,x-drift,y-45*scale,86*scale,44*scale,(t-.60f)/.40f);
            }
            return true;
        }
        int n=c.save();c.translate(x,y);c.scale(attack?-scale:scale,scale);
        oval(c,0,2,62,5,0x50202a2e);
        {
            float movement=attack?clamp(gaitWeight):0;
            float shock=clip==FvsMotion.Clip.HIT?FvsMotion.hit(t):0;
            float bob=(float)Math.sin(time*12)*2.1f*movement+shock*2;
            float pitch=(float)Math.sin(time*12-.85f)*1.6f*movement-shock*3;
            float roll=attack?gaitPhase*360:0;
            chassis(c,attack,false,roll,damage,time,movement,bob,pitch);
            if(!attack){
                boolean action=clip==FvsMotion.Clip.ACTION;
                float pull=action?(t<.24f?smooth(t/.24f):1-smooth((t-.24f)/.18f)):0;
                float push=action?(t<.42f?smooth((t-.24f)/.18f):1-smooth((t-.42f)/.48f)):0;
                float lean=-7*pull+8*push;
                float breathing=(float)Math.sin(time*3.4f)*(1-pull)*(1-push);
                float torsoX=4+lean+breathing*.7f,torsoY=-102+4*pull+breathing*1.1f;
                float wheelX=lerp(32,THROW_X,push)-15*pull;
                float wheelY=lerp(-92,THROW_Y,push)-13*pull;
                int roof=c.save();c.translate(0,bob);c.rotate(pitch,0,-15);
                boolean holding=!action||t<.42f;
                float recover=holding?0:smooth((t-.42f)/.48f);
                float farX=lerp(wheelX-10,torsoX+3,recover);
                float farY=lerp(wheelY-8,torsoY+15,recover);
                float nearX=lerp(wheelX-7,torsoX+13,recover);
                float nearY=lerp(wheelY+9,torsoY+16,recover);
                // Rear arm behind the body and wheel, front arm above them.
                arm(c,torsoX+3,torsoY-5,farX,farY,false);
                roofTorso(c,torsoX,torsoY);
                int h=c.save();c.rotate(-5*pull+5*push+breathing*1.3f,torsoX,torsoY-17);
                head(c,torsoX,torsoY-17,.88f,(time%3.8f)>.0f&&(time%3.8f)<.11f);c.restoreToCount(h);
                if(holding)wheel(c,wheelX,wheelY,17,40*pull-45*push);
                arm(c,torsoX+9,torsoY+5,nearX,nearY,true);
                c.restoreToCount(roof);
                if(previewEffects&&action&&t>=.42f){
                    float q=clamp((t-.42f)/.58f);
                    float xx=THROW_X+q*65,yy=-17+(THROW_Y+17)*(1-q)*(1-q);
                    float fade=1-smooth((q-.66f)/.34f);
                    if(fade>0){
                        int effect=c.saveLayerAlpha(xx-21,yy-21,xx+21,5,Math.round(255*fade));
                        oval(c,xx,1,14,3,0x50202a2e);
                        wheel(c,xx,yy,17,q*260);
                        c.restoreToCount(effect);
                    }
                }
            }
            if(damage!=null)for(int i=0;i<damage.count();i++)if(damage.lost(i))loosePart(c,i,damage.detachProgress(i));
        }
        c.restoreToCount(n);return true;
    }
}
