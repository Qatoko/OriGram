package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Original stylized mentor portraits, in shared logical portrait coordinates.
 * The face, body, gesture and speech are independent layers. */
final class CvsGuideView extends View {
    enum Pose { CALM, EXPLAIN, POINT, FLEX, HAPPY, SERIOUS }
    private final CvsCampaign side;
    private final android.graphics.Bitmap authored;
    private final android.graphics.RectF authoredRect=new android.graphics.RectF();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private static final int INK=0xff25222e, SKIN=0xffffd6bd, SHADOW=0xffe6aa94, WHITE=0xfffff7ee;
    private long previous;
    private boolean frameQueued;
    private final Runnable frame=()->{frameQueued=false;if(canAnimate())invalidate();};
    private boolean canAnimate(){return animated&&isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus();}
    private void stopClock(){if(frame!=null)removeCallbacks(frame);frameQueued=false;previous=0;}
    private void wake(){stopClock();if(isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE)invalidate();}
    private float idleAge,gesture,goal,reactionUntil=-1;
    private boolean speaking,animated=true;
    private Pose pose=Pose.CALM;
    CvsGuideView(Context c,CvsCampaign side){this(c,side,false);}
    CvsGuideView(Context c,CvsCampaign side,boolean useAuthored){
        super(c);this.side=side;
        android.graphics.Bitmap image=null;
        if(useAuthored){
            String file=side==CvsCampaign.CHATS?"bezurov.webp":"zapretka.webp";
            try(java.io.InputStream in=c.getAssets().open("origram/fvs_heroes/"+file)){
                image=android.graphics.BitmapFactory.decodeStream(in);
            }catch(java.io.IOException ignored){}
        }
        authored=image;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void setSpeaking(boolean value){if(speaking!=value){speaking=value;invalidate();}}
    void setAnimated(boolean value){animated=value;wake();}
    void react(Pose value){react(value,false);}
    void react(Pose value,boolean voice){setPose(value);setSpeaking(voice);reactionUntil=idleAge+1.35f;invalidate();}
    void setPose(Pose value){
        reactionUntil=-1;
        if(value==null)value=Pose.CALM;
        if(pose==value)return;
        pose=value;goal=value==Pose.POINT||value==Pose.EXPLAIN||value==Pose.FLEX||value==Pose.HAPPY?1:0;
        invalidate();
    }
    private void rect(Canvas c,int color,float l,float t,float r,float b,float radius){
        p.setColor(color);c.drawRoundRect(l,t,r,b,radius,radius,p);
    }
    private void oval(Canvas c,int color,float l,float t,float r,float b){
        p.setColor(color);c.drawOval(l,t,r,b,p);
    }
    private void circle(Canvas c,int color,float x,float y,float radius){
        p.setColor(color);c.drawCircle(x,y,radius,p);
    }
    private void line(Canvas c,int color,float x,float y,float x2,float y2,float width){
        p.setColor(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);
    }
    private void poly(Canvas c,int color,float... xy){
        path.rewind();path.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        path.close();p.setColor(color);c.drawPath(path,p);
    }
    private void begin(float x,float y){path.rewind();path.moveTo(x,y);}
    private void q(float x1,float y1,float x,float y){path.quadTo(x1,y1,x,y);}
    private void l(float x,float y){path.lineTo(x,y);}
    private void fill(Canvas c,int color){path.close();p.setColor(color);c.drawPath(path,p);}
    private void curve(Canvas c,int color,float width,float x,float y,float cx,float cy,float ex,float ey){
        begin(x,y);q(cx,cy,ex,ey);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float scale=Math.min(getWidth()/116f,getHeight()/112f);
        if(scale<=0)return;
        int save=c.save();c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(scale,scale);
        long now=android.os.SystemClock.uptimeMillis();
        if(canAnimate()){
            if(previous!=0){
                float dt=Math.min(.08f,(now-previous)/1000f);
                idleAge+=dt;if(reactionUntil>=0&&idleAge>=reactionUntil){setSpeaking(false);setPose(Pose.CALM);}
                gesture+=(goal-gesture)*Math.min(1,dt*11);
            }
            previous=now;
        }else previous=0;
        if(authored==null)drawModel(c,idleAge,false);else drawAuthored(c);
        c.restoreToCount(save);
        if(canAnimate()&&!frameQueued){frameQueued=true;postDelayed(frame,speaking||Math.abs(gesture-goal)>.02f?33:66);}
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(!focused&&reactionUntil>=0){setSpeaking(false);setPose(Pose.CALM);}wake();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();wake();}
    @Override protected void onVisibilityChanged(View changed,int visibility){super.onVisibilityChanged(changed,visibility);if(frame!=null){if(!isShown()&&reactionUntil>=0){setSpeaking(false);setPose(Pose.CALM);}wake();}}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(frame!=null)wake();}
    @Override protected void onDetachedFromWindow(){stopClock();super.onDetachedFromWindow();}
    /** Source render from the authored PvS-Space rig. A light grounded
     * idle/lean is deliberately separate from the future skeletal player. */
    private void drawAuthored(Canvas c){
        float h=105,w=h*authored.getWidth()/authored.getHeight();
        float breathe=(float)Math.sin(idleAge*2.7f);
        float poseHeight=h*(1+.008f*breathe+.008f*gesture);
        int n=c.save();
        oval(c,0x2d594d3f,-w*.39f,48,w*.39f,54);
        c.translate(0,51);c.rotate(-1.6f*gesture+.28f*breathe);
        authoredRect.set(-w*.5f,-poseHeight,w*.5f,0);
        p.setColor(0xffffffff);p.setAlpha(255);p.setFilterBitmap(true);
        c.drawBitmap(authored,null,authoredRect,p);c.restoreToCount(n);
    }
    void drawModel(Canvas c,float time,boolean happy){
        int model=c.save();
        float breathe=(float)Math.sin(time*2.7f);
        boolean blink=time%4.5f>4.32f;
        boolean talking=speaking&&((int)(time*10)%3!=0);
        Pose current=happy?Pose.HAPPY:pose;
        float g=happy?Math.min(1,time*5):gesture;
        p.setStyle(Paint.Style.FILL);
        c.translate(0,breathe*.65f);
        c.rotate(breathe*(happy?1.8f:.45f));
        if(side==CvsCampaign.CHATS)pasha(c,current,g,blink,talking,happy);
        else rkn(c,current,g,blink,talking,happy);
        c.restoreToCount(model);
    }
    private void rkn(Canvas c,Pose mood,float g,boolean blink,boolean talking,boolean happy){
        final int hair=0xff3d3346, hairLight=0xff62516c, coat=0xff5d647f, shade=0xff41475f, gold=0xffdcb783;
        // Long, asymmetric hair silhouette behind the shoulders.
        begin(-25,-36);q(-28,-55,0,-55);q(30,-55,32,-32);q(29,-9,36,22);q(26,32,14,21);
        q(4,38,-9,25);q(-23,33,-36,25);q(-24,2,-25,-36);fill(c,hair);
        curve(c,hairLight,2,-20,-41,-28,-5,-22,21);
        curve(c,hairLight,2,23,-41,21,0,29,21);
        // Fitted jacket, collar and ribbon.
        begin(-7,-8);q(-25,-8,-31,10);l(-36,51);l(34,51);l(29,12);q(26,-7,11,-8);fill(c,INK);
        begin(-7,-6);q(-23,-6,-27,11);l(-31,49);l(30,49);l(25,11);q(22,-6,11,-6);fill(c,coat);
        poly(c,shade,-23,10,-11,28,-14,49,-29,49);
        rect(c,SHADOW,-5,-17,9,0,5);
        poly(c,WHITE,-10,-6,3,7,13,-6,12,24,-8,24);
        poly(c,shade,-12,-6,-2,8,-11,19,-21,6);
        poly(c,shade,14,-6,5,8,15,19,23,6);
        poly(c,0xffac646c,-5,4,3,8,11,4,7,13,3,10,-2,14);
        poly(c,0xffac646c,2,10,5,10,9,23,3,27,-1,22);
        circle(c,gold,16,15,3);line(c,gold,14,15,18,15,1);
        // Far arm carries a clipboard; near arm gestures or points.
        line(c,INK,-25,9,-35,32,13);line(c,coat,-25,9,-35,32,9);
        rect(c,0xff383a46,-43,18,-17,47,3);
        rect(c,0xffe7deca,-40,21,-20,44,2);rect(c,gold,-35,17,-25,22,2);
        for(int i=0;i<3;i++)line(c,0xff9690a1,-36,28+i*5,-24,28+i*5,1.3f);
        oval(c,SKIN,-39,31,-30,39);
        float handX=30+12*g,handY=32-38*g;
        line(c,INK,23,8,30,26-9*g,12);line(c,coat,23,8,30,26-9*g,9);
        line(c,INK,30,26-9*g,handX,handY,10);line(c,coat,30,26-9*g,handX,handY,7);
        oval(c,SKIN,handX-4,handY-5,handX+5,handY+5);
        if(g>.55f){line(c,SKIN,handX+2,handY-1,handX+9,handY-7,3.8f);}
        // Three-quarter face, soft jaw and a small visible ear.
        oval(c,SHADOW,-23,-29,-14,-13);
        begin(-18,-36);q(-4,-49,17,-39);q(25,-29,21,-17);q(19,-7,8,-3);
        q(-2,1,-11,-7);q(-19,-16,-18,-36);fill(c,SKIN);
        begin(-17,-31);q(-13,-49,3,-49);q(24,-48,26,-32);q(27,-22,19,-12);
        q(21,-30,14,-37);q(9,-29,1,-27);q(4,-32,4,-35);q(-3,-25,-13,-23);
        q(-18,-18,-17,-10);q(-24,-21,-17,-31);fill(c,hair);
        curve(c,hairLight,1.8f,-13,-37,-2,-50,13,-43);
        curve(c,hairLight,1.5f,6,-36,16,-43,22,-32);
        // Small hair clip, not a real institutional badge.
        line(c,gold,-17,-29,-11,-34,2);line(c,gold,-16,-25,-10,-30,1.5f);
        boolean serious=mood==Pose.SERIOUS;
        eye(c,-5,-22,5.8f,blink,serious,0xff8c7eaa);
        eye(c,13,-23,4.7f,blink,serious,0xff8c7eaa);
        curve(c,hair,1.5f,-11,-30,-5,serious?-27:-32,1,-29);
        curve(c,hair,1.4f,8,-30,13,serious?-28:-32,17,-29);
        curve(c,SHADOW,1.1f,5,-21,8,-16,5,-15);
        oval(c,0x55df7b87,-13,-16,-3,-12);oval(c,0x55df7b87,12,-16,19,-13);
        mouth(c,5,-10,talking,happy||mood==Pose.HAPPY,serious);
        circle(c,gold,-17,-13,1.8f);
    }
    private void eye(Canvas c,float x,float y,float w,boolean blink,boolean serious,int iris){
        if(blink){curve(c,INK,1.6f,x-w,y,x,y+1,x+w,y-1);return;}
        oval(c,WHITE,x-w,y-4.8f,x+w,y+4.8f);
        oval(c,0xff514460,x-.8f,y-4,x+w-1,y+4.5f);
        oval(c,iris,x+.2f,y-.5f,x+w-1.6f,y+4f);
        oval(c,INK,x+1,y-2.8f,x+3.1f,y+2.7f);
        circle(c,WHITE,x+.7f,y-2.4f,1.3f);circle(c,WHITE,x+3.5f,y+2.5f,.65f);
        curve(c,INK,1.8f,x-w,y-.3f,x,y-7,x+w,y-.6f);
        line(c,INK,x-w,y-.7f,x-w-1.3f,y-2.7f,1.2f);
        if(serious)curve(c,INK,1.2f,x-w,y-1,x,y-3,x+w,y-1);
    }
    private void mouth(Canvas c,float x,float y,boolean talking,boolean happy,boolean serious){
        if(talking||happy){
            begin(x-4.2f,y);q(x,y+(serious?1:-1),x+5,y-1);q(x+3,y+6,x,y+5);q(x-3,y+4,x-4.2f,y);fill(c,0xff8e4554);
            line(c,WHITE,x-2,y+.2f,x+3,y-.1f,1.4f);
        }else curve(c,0xff965c60,1.45f,x-3.5f,y,x,y+(serious?-1:2.4f),x+4.3f,y-1);
    }
    private void pasha(Canvas c,Pose mood,float g,boolean blink,boolean talking,boolean happy){
        final int shirt=0xff262a35, fabric=0xff414a59, hair=0xff4b332e;
        boolean flex=mood==Pose.FLEX||mood==Pose.HAPPY;
        boolean serious=mood==Pose.SERIOUS;
        // Wider shoulder line and V-shaped torso; fitted black shirt.
        begin(-12,-12);q(-35,-12,-45,10);q(-48,24,-36,30);l(-27,49);l(29,49);
        l(36,28);q(46,27,45,11);q(37,-9,13,-12);fill(c,INK);
        begin(-10,-10);q(-34,-8,-40,8);l(-35,22);l(-25,22);l(-20,49);l(25,49);
        l(32,23);l(42,19);q(41,-6,13,-10);fill(c,shirt);
        curve(c,fabric,2,-31,1,-17,-4,-7,3);curve(c,fabric,2,13,3,29,-5,37,6);
        curve(c,0xff171b25,1.8f,-26,15,-9,23,3,17);
        curve(c,0xff171b25,1.8f,6,17,23,23,34,11);
        line(c,0xff343b48,4,22,5,37,1.4f);
        rect(c,SHADOW,-7,-19,11,-4,4);
        curve(c,fabric,1.8f,-11,-9,1,1,14,-9);
        // Thick arms and separate elbow/hand. FLEX bends the arm upward.
        line(c,INK,-35,15,-39,34,18);line(c,SHADOW,-35,15,-39,34,14);
        line(c,INK,-39,34,-24,44,14);line(c,SKIN,-39,34,-24,44,11);
        oval(c,SKIN,-30,39,-17,49);
        float ex=36+7*g,ey=32-10*g;
        float hx=flex?34+5*g:31+20*g,hy=flex?40-50*g:40-35*g;
        line(c,INK,35,16,ex,ey,19);line(c,SHADOW,35,16,ex,ey,15);
        oval(c,SKIN,ex-7,ey-9,ex+7,ey+7);
        line(c,INK,ex,ey,hx,hy,14);line(c,SKIN,ex,ey,hx,hy,11);
        oval(c,SKIN,hx-6,hy-6,hx+6,hy+6);
        if(flex&&g>.6f)curve(c,SHADOW,1.2f,hx-4,hy,hx,hy+2,hx+4,hy);
        if(!flex&&g>.6f)line(c,SKIN,hx+1,hy-1,hx+6,hy-7,4);
        curve(c,SHADOW,1.8f,-38,22,-31,28,-38,32);
        // Angular adult face, swept hair and a slight rightward gaze.
        oval(c,SHADOW,-22,-31,-12,-16);
        begin(-17,-38);q(0,-50,19,-38);q(24,-26,20,-14);l(11,-5);
        q(3,-1,-5,-5);l(-16,-16);q(-20,-26,-17,-38);fill(c,SKIN);
        begin(-21,-33);q(-25,-49,-7,-54);q(10,-58,23,-47);l(25,-33);
        q(18,-38,14,-43);q(4,-34,-10,-36);l(-15,-22);l(-20,-22);fill(c,hair);
        curve(c,0xff765147,2,-16,-43,-6,-54,12,-48);
        curve(c,0xff765147,1.5f,-8,-39,6,-45,16,-45);
        maleEye(c,-5,-24,5.8f,blink,serious);maleEye(c,13,-25,4.4f,blink,serious);
        line(c,hair,-11,-31,0,serious?-27:-30,2.4f);
        line(c,hair,8,serious?-28:-30,17,-32,2.2f);
        curve(c,SHADOW,1.4f,5,-24,10,-17,6,-16);
        mouth(c,6,-10,talking,happy||flex,serious);
        curve(c,SHADOW,1.2f,-10,-12,-5,-6,1,-5);
        // Paper airplane pin.
        poly(c,0xffb5dae7,-13,7,-2,11,-9,15,-9,12);
    }
    private void maleEye(Canvas c,float x,float y,float w,boolean blink,boolean serious){
        if(blink){line(c,INK,x-w,y,x+w,y,1.6f);return;}
        oval(c,WHITE,x-w,y-2.8f,x+w,y+2.8f);
        circle(c,0xff718c8a,x+1.6f,y,2.5f);circle(c,INK,x+2,y,1.4f);
        circle(c,WHITE,x+.8f,y-1,0.7f);
        curve(c,INK,1.5f,x-w,y,x,y-(serious?2:4),x+w,y-.5f);
    }
}
