package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Layered side-profile masters. Local axes point toward the opponent (+X);
 * FvsUnitArt owns mirroring, hit/death, and the world transform. */
final class FvsProfileRig {
    private static final int INK=0xff252d35,CREAM=0xfff1e4c8;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch=new Path();
    private static final Path SPAM_COAT=spamCoat(),SPAM_HEAD=spamHead(),TROLL_BODY=trollBody(),TROLL_HEAD=trollHead(),GLUTTON_BODY=gluttonBody(),GLUTTON_MOUTH=gluttonMouth(),CENSOR_HULL=censorHull();
    static boolean supports(FvsUnit unit){
        return unit==FvsUnit.SPAMMER||unit==FvsUnit.TROLL||unit==FvsUnit.GLUTTON||unit==FvsUnit.CENSOR;
    }
    private static Path spamCoat(){
        Path a=new Path();a.moveTo(-14,-63);a.cubicTo(-30,-58,-31,-42,-23,-24);a.lineTo(-28,-11);
        a.cubicTo(-14,-7,4,-9,16,-14);a.lineTo(13,-32);a.cubicTo(27,-45,15,-58,7,-63);a.close();return a;
    }
    private static Path spamHead(){
        Path a=new Path();a.moveTo(-17,-87);a.cubicTo(-13,-105,13,-108,24,-95);a.lineTo(28,-81);
        a.lineTo(39,-76);a.quadTo(41,-73,34,-71);a.lineTo(29,-69);a.quadTo(23,-60,10,-61);
        a.cubicTo(-10,-62,-22,-73,-17,-87);a.close();return a;
    }
    private static Path trollBody(){
        Path a=new Path();a.moveTo(-16,-76);a.cubicTo(-42,-72,-48,-43,-32,-21);
        a.cubicTo(-18,-9,12,-9,31,-22);a.cubicTo(44,-40,32,-66,10,-73);a.close();return a;
    }
    private static Path trollHead(){
        Path a=new Path();a.moveTo(-18,-83);a.lineTo(-30,-105);a.quadTo(-10,-106,0,-94);
        a.lineTo(9,-112);a.quadTo(22,-106,21,-93);a.cubicTo(36,-94,44,-81,41,-70);
        a.lineTo(48,-65);a.quadTo(42,-57,32,-59);a.cubicTo(19,-53,-11,-58,-18,-72);a.close();return a;
    }
    private static Path gluttonBody(){
        Path a=new Path();a.moveTo(-48,-34);a.cubicTo(-55,-61,-32,-93,4,-91);
        a.cubicTo(32,-92,51,-72,54,-52);a.cubicTo(62,-20,35,-7,3,-7);
        a.cubicTo(-25,-8,-45,-13,-48,-34);a.close();return a;
    }
    private static Path gluttonMouth(){
        Path a=new Path();a.moveTo(6,-54);a.cubicTo(21,-66,46,-64,58,-52);
        a.cubicTo(52,-38,30,-32,12,-38);a.quadTo(5,-44,6,-54);a.close();return a;
    }
    private static Path censorHull(){
        Path a=new Path();a.moveTo(-45,-21);a.lineTo(-39,-58);a.lineTo(-22,-67);a.lineTo(26,-67);
        a.lineTo(42,-53);a.lineTo(46,-22);a.lineTo(33,-15);a.lineTo(-35,-15);a.close();return a;
    }
    private void color(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void fill(Canvas c,Path a,int tint){color(tint);c.drawPath(a,p);}
    private void shape(Canvas c,Path a,int tint){fill(c,a,INK);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3.2f);p.setStrokeJoin(Paint.Join.ROUND);c.drawPath(a,p);fill(c,a,tint);}
    private void oval(Canvas c,int tint,float x,float y,float rx,float ry){color(tint);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);}
    private void rect(Canvas c,int tint,float l,float top,float r,float b,float radius){color(tint);c.drawRoundRect(l,top,r,b,radius,radius,p);}
    private void line(Canvas c,int tint,float x,float y,float xx,float yy,float width){color(tint);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,p);}
    private void tri(Canvas c,int tint,float x,float y,float xx,float yy,float xxx,float yyy){scratch.rewind();scratch.moveTo(x,y);scratch.lineTo(xx,yy);scratch.lineTo(xxx,yyy);scratch.close();fill(c,scratch,tint);}
    private void eye(Canvas c,float x,float y,float blink){
        oval(c,INK,x,y,6,6*blink+1);oval(c,CREAM,x+.5f,y,4.7f,4.5f*blink+.5f);
        oval(c,INK,x+2.6f,y,2,2.5f*blink+.4f);
    }
    private int detach(Canvas c,FvsDamage damage,int index,float x,float y){
        if(damage!=null&&damage.lost(index)&&damage.detachProgress(index)>=1)return -1;
        int n=c.save();
        if(damage!=null&&damage.lost(index)){
            float t=damage.detachProgress(index),side=index==0?-1:1;
            c.translate(side*34*t,Math.max(0,-y-8)*t*t-16*(float)Math.sin(Math.PI*t));
            c.rotate(side*155*t,x,y);
        }
        return n;
    }
    private void end(Canvas c,int n){if(n>=0)c.restoreToCount(n);}
    private void limb(Canvas c,int tint,float hx,float hy,float fx,float fy,float upper,float lower,float width){
        float kx=FvsProfilePose.kneeX(hx,hy,fx,fy,upper,lower),ky=FvsProfilePose.kneeY(hx,hy,fx,fy,upper,lower);
        line(c,INK,hx,hy,kx,ky,width+3);line(c,INK,kx,ky,fx,fy,width+3);
        line(c,tint,hx,hy,kx,ky,width);line(c,tint,kx,ky,fx,fy,width);
        oval(c,tint,kx,ky,width*.5f,width*.5f);
        rect(c,INK,fx-5,fy-3,fx+10,fy+2,3);
        rect(c,tint,fx-3,fy-2,fx+7,fy,1);
    }
    private void legs(Canvas c,FvsDamage damage,boolean moving,float phase,float mobility,float hipY,float width,float stride,int far,int near){
        float farX=-7+(moving?FvsProfilePose.footX(phase,true,stride)*mobility:0);
        float nearX=5+(moving?FvsProfilePose.footX(phase,false,stride)*mobility:0);
        float farY=-2-(moving?FvsProfilePose.footLift(phase,true,7)*mobility:0);
        float nearY=-2-(moving?FvsProfilePose.footLift(phase,false,7)*mobility:0);
        float len=(-hipY+6)*.5f;
        limb(c,far,-7,hipY,farX,farY,len,len,width);
        int n=detach(c,damage,0,5,hipY);if(n>=0)limb(c,near,5,hipY,nearX,nearY,len,len,width);end(c,n);
    }
    void draw(Canvas c,FvsUnit unit,boolean attack,boolean moving,float time,float progress,float act,float mobility,FvsDamage damage){
        float idle=FvsProfilePose.idle(time),bob=moving?FvsProfilePose.bob(progress):idle*.8f;
        float blink=time%4f>3.78f?.2f:1;
        switch(unit){
            case SPAMMER:spammer(c,attack,moving,progress,act,mobility,damage,bob,blink);break;
            case TROLL:troll(c,attack,moving,progress,act,mobility,damage,bob,blink);break;
            case GLUTTON:glutton(c,attack,moving,progress,act,mobility,damage,bob,blink);break;
            case CENSOR:censor(c,attack,moving,progress,act,mobility,damage,bob);break;
        }
    }
    private void spammer(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float bob,float blink){
        legs(c,damage,moving,phase,mobility,-26,7,10,0xff60764d,0xff9cb77a);
        int torso=c.save();c.translate(0,bob);
        // Mail sack is behind the spine, with a different resting shape for each role.
        int sack=detach(c,damage,1,-25,-43);
        if(sack>=0){
            oval(c,INK,-24,attack?-42:-34,23,29);oval(c,0xff9c8058,-24,attack?-42:-34,21,27);
            rect(c,0xffceb387,-39,-56,-15,-40,4);line(c,0xff795e41,-38,-41,-13,-35,4);
            for(int i=0;i<3;i++){int x=-39+i*8;rect(c,CREAM,x,-67+i*3,x+11,-50+i*3,1);line(c,0xffb5a078,x+1,-63+i*3,x+8,-60+i*3,1);}
        }end(c,sack);
        line(c,0xff576b4b,0,-49,19,-34,9);
        shape(c,SPAM_COAT,0xff839c60);
        line(c,0xffa4bc78,-14,-50,-12,-23,3);
        rect(c,0xff526347,-19,-22,13,-16,3);rect(c,0xffdfc17a,4,-23,12,-16,2);
        int head=c.save();c.rotate(act*7,4,-63);shape(c,SPAM_HEAD,0xffb1cb86);
        oval(c,0xff738d59,-7,-82,8,11);oval(c,0xffc7dca0,4,-97,13,5);
        // Only the near eye is exposed; muzzle and ear clearly indicate the side.
        eye(c,24,-82,blink);line(c,INK,24,-67,32,-69,1.8f);c.restoreToCount(head);
        int arm=c.save();c.rotate(-act*24+(!attack?10:0),4,-46);
        line(c,INK,4,-46,18,-34,12);line(c,0xff94ad70,4,-46,18,-34,9);
        line(c,INK,18,-34,36,-42,10);line(c,0xffacc582,18,-34,36,-42,7);
        rect(c,INK,32,-49,51,-35,3);rect(c,CREAM,34,-47,49,-37,2);
        line(c,0xffab9270,35,-46,41,-41,1.3f);line(c,0xffab9270,41,-41,48,-46,1.3f);c.restoreToCount(arm);
        if(!attack){line(c,INK,-25,-13,-29,1,6);rect(c,0xff9d805a,-38,-4,-20,1,2);}
        c.restoreToCount(torso);
    }
    private void troll(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float bob,float blink){
        legs(c,damage,moving,phase,mobility,-31,10,8,0xff64556e,0xff947f9e);
        int torso=c.save();c.translate(0,bob);c.rotate(act*5,-3,-23);
        line(c,INK,-23,-58,-31,-35,16);line(c,0xff63566f,-23,-58,-31,-35,12);
        shape(c,TROLL_BODY,0xff786784);oval(c,0xff9984a0,1,-44,25,24);
        rect(c,0xff51495e,-29,-23,25,-17,4);rect(c,0xffc2a087,6,-25,17,-16,3);
        int head=c.save();c.rotate(act*6,7,-71);shape(c,TROLL_HEAD,0xffad98aa);
        tri(c,0xffd0b5c5,-25,-101,-14,-100,-7,-91);
        tri(c,0xffd0b5c5,10,-106,17,-99,14,-94);
        eye(c,31,-80,blink);line(c,INK,23,-87,37,-85,3);
        rect(c,INK,24,-68,43,-59,3);for(int i=0;i<3;i++)tri(c,CREAM,26+i*5,-67,30+i*5,-67,28+i*5,-63);
        c.restoreToCount(head);
        int n=detach(c,damage,1,6,-51);
        if(n>=0){
            c.rotate(-act*36+(moving?bob*4:0),6,-51);
            line(c,INK,6,-51,20,-28,20);line(c,0xff927d98,6,-51,20,-28,16);
            line(c,INK,20,-28,39,-27,20);line(c,0xffad98aa,20,-28,39,-27,16);
            oval(c,INK,43,-27,13,12);oval(c,0xffbca6bc,43,-27,11,10);
            for(int i=0;i<3;i++)line(c,0xff816b89,43+i*3,-32,45+i*3,-25,1.7f);
        }end(c,n);c.restoreToCount(torso);
    }
    private void glutton(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float bob,float blink){
        legs(c,damage,moving,phase,mobility,-17,12,5,0xff805d57,0xffb68170);
        int body=c.save();c.translate(0,bob);c.rotate(act*4,-6,-10);
        shape(c,GLUTTON_BODY,0xffb87d70);oval(c,0xffcf9a83,-10,-44,31,30);
        oval(c,0xff8c5c58,-31,-39,8,14);line(c,0xffe6b29a,-27,-69,-10,-77,4);
        eye(c,32,-73,blink);line(c,INK,27,-80,38,-80,2.5f);
        int jaw=detach(c,damage,1,9,-46);
        if(jaw>=0){
            c.rotate(Math.max(0,act)*22+(attack?bob*3:2),9,-46);
            oval(c,INK,32,-43,27,17);oval(c,0xff905456,31,-40,21,10);
            for(int i=0;i<5;i++)tri(c,CREAM,14+i*7,-35,20+i*7,-35,17+i*7,-43);
            oval(c,0xffd19a84,29,-29,23,7);
        }end(c,jaw);
        // Upper skull remains in place even when the lower jaw is lost.
        shape(c,GLUTTON_MOUTH,0xff9b645c);
        for(int i=0;i<5;i++)tri(c,CREAM,14+i*7,-48,20+i*7,-48,17+i*7,-39);
        c.restoreToCount(body);
    }
    private void censor(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float bob){
        rect(c,INK,-45,-21,45,0,9);rect(c,0xff455760,-41,-19,41,-2,7);
        for(int i=0;i<5;i++){
            float x=-32+i*16;int n=i==0?detach(c,damage,0,x,-10):c.save();
            if(n>=0){
                oval(c,INK,x,-10,8,8);oval(c,0xff899fa3,x,-10,6,6);
                float a=moving?phase*6.283185f*mobility:0;
                line(c,0xff3d505b,x-(float)Math.cos(a)*4,-10-(float)Math.sin(a)*4,x+(float)Math.cos(a)*4,-10+(float)Math.sin(a)*4,2);
            }end(c,n);
        }
        int hull=c.save();c.translate(0,bob*.3f);shape(c,CENSOR_HULL,0xff738a94);
        tri(c,0xffa9bdbe,-38,-56,-22,-67,26,-67);
        rect(c,0xff455d67,-34,-48,-13,-28,3);for(int i=0;i<3;i++)line(c,0xff91a9ad,-30,-44+i*5,-17,-44+i*5,2);
        rect(c,0xff526671,-11,-54,28,-27,4);rect(c,INK,2,-50,29,-39,3);
        rect(c,0xff9bd1c4,17,-47,31,-42,2);
        int n=detach(c,damage,1,24,-46);
        if(n>=0){
            c.rotate(-act*12,24,-46);
            line(c,INK,24,-46,40,-53,12);line(c,0xff81979e,24,-46,40,-53,8);
            if(attack){
                rect(c,INK,36,-62,61,-42,5);rect(c,0xff586c76,38,-60,58,-44,3);rect(c,0xffc1d9d3,55,-56,63,-48,2);
            }else{
                rect(c,INK,36,-70,52,-29,4);rect(c,0xff627984,39,-67,49,-32,2);
                for(int i=0;i<4;i++)line(c,0xffa9c5c3,41,-62+i*8,47,-62+i*8,2);
            }
        }end(c,n);
        if(!attack){line(c,INK,-34,-24,-39,0,5);line(c,INK,31,-22,38,0,5);}
        c.restoreToCount(hull);
    }
}
