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
    private FvsUnit drawingUnit;
    private static final Path SPAM_COAT=spamCoat(),SPAM_HEAD=spamHead(),TROLL_BODY=trollBody(),TROLL_HEAD=trollHead(),GLUTTON_BODY=gluttonBody(),GLUTTON_MOUTH=gluttonMouth(),CENSOR_HULL=censorHull();
    private static final Path MOTH_WING=mothWing(),MOTH_BODY=mothBody(),PARASITE_SHELL=parasiteShell(),
            ISOLATOR_HULL=isolatorHull(),ISOLATOR_SHIELD=isolatorShield(),REGULATOR_HULL=regulatorHull();
    private static Path mothWing(){
        Path a=new Path();a.moveTo(0,0);a.cubicTo(-18,-35,-49,-49,-51,-25);
        a.cubicTo(-54,-11,-35,-3,-28,3);a.cubicTo(-50,7,-46,31,-27,28);
        a.cubicTo(-12,26,-3,9,0,0);a.close();return a;
    }
    private static Path mothBody(){
        Path a=new Path();a.moveTo(-13,-58);a.cubicTo(-27,-41,-21,-19,-10,-14);
        a.cubicTo(2,-8,17,-23,18,-39);a.cubicTo(17,-54,5,-63,-13,-58);a.close();return a;
    }
    private static Path parasiteShell(){
        Path a=new Path();a.moveTo(-15,0);a.cubicTo(-20,-14,-13,-28,1,-29);
        a.cubicTo(15,-28,20,-16,16,-3);a.quadTo(2,3,-15,0);a.close();return a;
    }
    private static Path isolatorHull(){
        Path a=new Path();a.moveTo(-27,-25);a.lineTo(-29,-69);a.lineTo(-17,-86);
        a.lineTo(9,-86);a.lineTo(23,-70);a.lineTo(24,-28);a.lineTo(12,-18);
        a.lineTo(-16,-18);a.close();return a;
    }
    private static Path isolatorShield(){
        Path a=new Path();a.moveTo(-10,-49);a.lineTo(8,-54);a.lineTo(19,-40);
        a.lineTo(18,30);a.lineTo(3,43);a.lineTo(-13,32);a.close();return a;
    }
    private static Path regulatorHull(){
        Path a=new Path();a.moveTo(-53,-23);a.lineTo(-45,-37);a.quadTo(-31,-49,-4,-48);
        a.lineTo(28,-45);a.lineTo(52,-29);a.lineTo(57,-19);
        a.lineTo(37,-9);a.lineTo(-37,-9);a.close();return a;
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
            float t=damage.detachProgress(index);
            c.translate(FvsDamageMotion.detachX(drawingUnit,index,t),FvsDamageMotion.detachY(drawingUnit,index,t,y));
            c.rotate(FvsDamageMotion.detachAngle(drawingUnit,index,t),x,y);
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
    void draw(Canvas c,FvsUnit unit,boolean attack,float gait,float time,float progress,float act,float mobility,FvsDamage damage){
        drawingUnit=unit;
        boolean moving=attack&&gait>0;
        float stride=mobility*gait;
        float bob=FvsProfilePose.bodyBob(unit,gait,progress,time);
        float blinkAge=(time+unit.ordinal()*.173f)%4.4f;
        float blink=blinkAge>4.12f?1-.86f*(float)Math.sin(Math.PI*(blinkAge-4.12f)/.28f):1;
        switch(unit){
            case SPAMMER:spammer(c,attack,moving,progress,act,stride,damage,bob,blink);break;
            case TROLL:troll(c,attack,moving,progress,act,stride,damage,bob,blink);break;
            case GLUTTON:glutton(c,attack,moving,progress,act,stride,damage,bob,blink);break;
            case CENSOR:censor(c,attack,moving,progress,act,mobility,damage,bob);break;
            case MOTH:moth(c,attack,time,act,mobility,damage,blink);break;
            case PARASITE:parasite(c,attack,moving,progress,act,stride,damage,blink);break;
            case ISOLATOR:isolator(c,attack,moving,progress,act,stride,damage,bob);break;
            case REGULATOR:regulator(c,attack,moving,time,act,mobility,damage);break;
            case MULTIACCOUNT:multiaccount(c,attack,moving,progress,act,stride,damage,blink);break;
            case CONDUCTOR:conductor(c,attack,moving,time,progress,act,mobility,damage);break;
            case SHARD:shard(c,attack,moving,progress,act,stride,damage);break;
            case CAPTCHA:captcha(c,attack,time,act,mobility,damage);break;
            case OBSERVER:observer(c,attack,time,act,mobility,damage);break;
            case PAPERWORK:paperwork(c,attack,moving,progress,act,stride,damage,bob);break;
            case RELAY:relay(c,attack,moving,time,progress,act,mobility,damage);break;
            case REPAIR:repair(c,attack,moving,time,progress,act,mobility,damage);break;
        }
    }
    private void spammer(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float bob,float blink){
        legs(c,damage,moving,phase,mobility,-26,7,10,0xff60764d,0xff9cb77a);
        int torso=c.save();c.translate(0,bob);
        // Mail sack is behind the spine, with a different resting shape for each role.
        int sack=detach(c,damage,1,-25,-43);
        if(sack>=0){
            // The bag follows the torso with a small delayed swing at the strap.
            c.rotate((moving?(float)Math.sin(phase*Math.PI*2-.65f)*5*mobility:0)-act*3,-16,-57);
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
        int arm=c.save();c.rotate(-act*24+(!attack?10:0)+(moving?(float)Math.sin(phase*Math.PI*2)*7*mobility:0),4,-46);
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
                float a=phase*6.283185f;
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

    // Moth: two independent wings, compact side-on head, ground perch versus flight.
    private void moth(Canvas c,boolean attack,float time,float act,float mobility,FvsDamage damage,float blink){
        float flap=(float)Math.sin(time*15*mobility);
        float lift=attack?(14+3*flap)*mobility:0;
        float wingIdle=(float)Math.sin(time*3.2f)*3;
        int body=c.save();c.translate(0,-lift);
        int far=detach(c,damage,0,-10,-50);
        if(far>=0){
            c.translate(-10,-50);c.rotate(-19+(attack?flap*20:wingIdle));
            c.scale(attack?.65f+.25f*flap:.82f,.83f);
            shape(c,MOTH_WING,0xff81668e);oval(c,0xffc9a0bb,-29,-14,12,10);
        }end(c,far);
        if(!attack){
            line(c,INK,-7,-24,-17,-10,5);line(c,0xffb49aaa,-17,-10,-12,-1,4);
            line(c,INK,7,-25,17,-12,5);line(c,0xffd0b1bc,17,-12,25,-1,4);
        }else{
            line(c,0xff86657f,-5,-22,5,-10,4);line(c,0xffc19aaa,7,-20,17,-13,4);
        }
        shape(c,MOTH_BODY,0xffb293b3);
        for(int i=0;i<3;i++)line(c,0xff8e7297,-12,-36+i*6,7,-34+i*6,2);
        int near=detach(c,damage,1,-8,-49);
        if(near>=0){
            c.translate(-8,-49);c.rotate(8+(attack?flap*27:-wingIdle)+act*9);
            c.scale(attack?.83f+.16f*flap:1,1);
            shape(c,MOTH_WING,0xffd5a5bc);
            oval(c,0xffedc9d2,-32,-22,13,9);oval(c,0xffa87da4,-28,13,10,7);
            line(c,0xffb287ab,-6,-2,-35,-24,2.4f);line(c,0xffb287ab,-6,-2,-30,14,2);
        }end(c,near);
        int head=c.save();c.rotate(act*8,6,-57);
        oval(c,INK,11,-67,19,18);oval(c,0xffe6c9ca,11,-67,17,16);
        oval(c,0xffbc9db5,-1,-64,10,11);
        eye(c,23,-68,blink);
        line(c,INK,5,-80,-4,-92,2.5f);oval(c,0xffd3a6bf,-5,-93,3,3);
        line(c,INK,15,-81,23,-91,2.5f);oval(c,0xffd3a6bf,24,-92,3,3);
        c.restoreToCount(head);
        for(int i=0;i<2;i++){
            float y=-47+i*12;
            line(c,INK,9,y,23+act*9,y+8,6);line(c,0xffceacbb,9,y,23+act*9,y+8,4);
            oval(c,0xffe3c5ca,25+act*9,y+8,4,4);
        }
        c.restoreToCount(body);
    }
    // Parasite: low, articulated crawling segments with a separate jaw.
    private void parasite(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float blink){
        float wavePhase=phase*6.283185f;
        for(int i=0;i<5;i++){
            float x=-47+i*17;
            float wave=moving?(float)Math.sin(wavePhase-i*.92f)*4.5f*mobility:0;
            float angle=moving?(float)Math.cos(wavePhase-i*.92f)*12*mobility:0;
            int n=i<2?detach(c,damage,0,-38,-14):c.save();
            if(n>=0){
                c.translate(x,-1-Math.max(0,wave));c.rotate(angle);
                line(c,INK,-5,-6,-8,0,5);line(c,0xff86688e,5,-7,11,-1,4);
                shape(c,PARASITE_SHELL,i%2==0?0xff79698f:0xffa183ab);
                oval(c,0xffc1a0c1,-3,-18,8,5);line(c,0xff5d536e,8,-22,10,-10,2);
            }end(c,n);
        }
        int head=c.save();c.translate(0,-Math.max(0,act)*5);c.rotate(-act*7,25,-14);
        oval(c,INK,36,-20,23,21);oval(c,0xffc29cba,36,-20,21,19);
        oval(c,0xff8e6e98,24,-23,8,13);eye(c,47,-26,blink);
        line(c,INK,31,-36,25,-47,3);line(c,0xffc9abc7,31,-36,25,-47,1.8f);
        line(c,INK,43,-35,47,-47,3);line(c,0xffc9abc7,43,-35,47,-47,1.8f);
        tri(c,INK,50,-23,66,-28,61,-17);
        tri(c,0xffd7bcc9,51,-23,63,-26,59,-19);
        int jaw=detach(c,damage,1,50,-15);
        if(jaw>=0){
            c.rotate(Math.max(0,act)*25,50,-15);
            tri(c,INK,46,-15,65,-11,52,-3);
            tri(c,0xffdbc2cc,49,-14,62,-11,52,-6);
        }end(c,jaw);c.restoreToCount(head);
        if(!attack){line(c,INK,-48,-12,-55,0,4);line(c,INK,-12,-12,-18,0,4);}
    }
    // Isolator: walking chassis, frontal barrier swings open from a physical hinge.
    private void isolator(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float bob){
        legs(c,damage,moving,phase,mobility,-27,10,8,0xff435b67,0xff7c949e);
        int core=c.save();c.translate(0,bob*.5f);
        rect(c,INK,-33,-70,-20,-31,5);rect(c,0xff546b76,-31,-67,-22,-34,3);
        shape(c,ISOLATOR_HULL,0xff758e99);
        tri(c,0xffa8bec1,-26,-68,-17,-84,8,-84);
        rect(c,0xff485c67,-21,-62,15,-34,4);
        for(int i=0;i<3;i++)line(c,0xff9cb2b8,-17,-56+i*8,8,-56+i*8,2);
        rect(c,INK,1,-81,25,-70,3);rect(c,0xffe2c47d,14,-78,26,-74,2);
        line(c,INK,15,-56,31,-49,12);line(c,0xff9cb1b8,15,-56,31,-49,8);
        int shield=detach(c,damage,1,32,-49);
        if(shield>=0){
            c.translate(32,-49);c.rotate((attack?-12:2)-act*13);
            c.scale(attack?.82f:1,attack?.78f:1);
            shape(c,ISOLATOR_SHIELD,0xffa4b9bd);
            rect(c,0xff4b626e,-6,-38,11,26,4);
            for(int i=0;i<5;i++)line(c,0xff7d989f,-4,-28+i*12,9,-28+i*12,4);
            rect(c,0xffd8bb81,7,-42,12,-32,2);
            oval(c,INK,0,0,7,7);oval(c,0xffc7d7d2,0,0,4,4);
        }end(c,shield);
        if(!attack){line(c,INK,-24,-24,-39,-1,5);rect(c,0xff6d858e,-46,-5,-32,0,2);}
        c.restoreToCount(core);
    }
    // Regulator: low hovering sled with separate lift pod and directional emitter.
    private void regulator(Canvas c,boolean attack,boolean moving,float time,float act,float mobility,FvsDamage damage){
        float hover=attack?(8+2.6f*(float)Math.sin(time*5))*mobility:2;
        int core=c.save();c.translate(0,-hover);
        int pod=detach(c,damage,0,-29,-14);
        if(pod>=0){
            oval(c,INK,-29,-12,18,11);oval(c,0xff526b78,-29,-12,15,8);
            oval(c,0xffa7bfbd,-29,-9,10,3);oval(c,0xff81c4c6,-29,-6,8,2);
        }end(c,pod);
        oval(c,INK,29,-12,18,11);oval(c,0xff526b78,29,-12,15,8);
        oval(c,0xffa7bfbd,29,-9,10,3);oval(c,0xff81c4c6,29,-6,8,2);
        shape(c,REGULATOR_HULL,0xff6d858e);
        line(c,0xffb5c8c8,-43,-34,20,-43,3);
        rect(c,0xff445c68,-38,-32,9,-17,4);
        for(int i=0;i<4;i++){
            int light=i<2+(int)((time*2)%3)?0xffe3ca89:0xff536c76;
            rect(c,light,-33+i*9,-28,-27+i*9,-21,1);
        }
        int emitter=detach(c,damage,1,25,-37);
        if(emitter>=0){
            c.rotate(-act*9,25,-37);
            rect(c,INK,12,-58,42,-30,5);rect(c,0xffa4b7b7,14,-56,38,-32,3);
            rect(c,0xff465e6a,27,-51,47,-37,3);rect(c,0xffd9c487,41,-48,51,-40,2);
            line(c,0xffc9d4ce,20,-53,20,-35,2);
        }end(c,emitter);
        if(!attack){
            line(c,INK,-34,-10,-45,1,4);line(c,INK,34,-10,45,1,4);
            rect(c,0xff789098,-52,-2,-39,1,1);rect(c,0xff789098,39,-2,52,1,1);
        }
        c.restoreToCount(core);
    }

    private static final Path ACCOUNT=accountShape(),SPOOL=spoolShape(),CRYSTAL=crystalShape(),
            DRONE=droneShape(),LENS_HULL=lensShape(),CABINET=cabinetShape(),RELAY_BASE=relayShape(),REPAIR_HULL=repairShape();
    private static Path accountShape(){
        Path a=new Path();a.moveTo(-20,-8);a.cubicTo(-30,-25,-23,-58,-8,-65);a.cubicTo(9,-71,26,-60,28,-42);
        a.lineTo(36,-31);a.lineTo(27,-25);a.lineTo(24,-11);a.quadTo(2,2,-20,-8);a.close();return a;
    }
    private static Path spoolShape(){
        Path a=new Path();a.moveTo(-41,-19);a.lineTo(-38,-51);a.quadTo(-21,-69,5,-67);
        a.quadTo(29,-65,39,-42);a.lineTo(42,-19);a.close();return a;
    }
    private static Path crystalShape(){
        Path a=new Path();a.moveTo(-45,-21);a.lineTo(-39,-53);a.lineTo(-21,-85);a.lineTo(-8,-57);
        a.lineTo(17,-76);a.lineTo(35,-51);a.lineTo(48,-45);a.lineTo(35,-19);a.lineTo(-7,-12);a.close();return a;
    }
    private static Path droneShape(){
        Path a=new Path();a.moveTo(-35,-62);a.lineTo(-9,-81);a.lineTo(30,-68);a.lineTo(43,-48);
        a.lineTo(35,-12);a.lineTo(-2,-3);a.lineTo(-34,-24);a.close();return a;
    }
    private static Path lensShape(){
        Path a=new Path();a.moveTo(-49,-45);a.cubicTo(-43,-78,-17,-85,11,-77);
        a.lineTo(34,-65);a.lineTo(34,-24);a.lineTo(11,-12);a.cubicTo(-15,-4,-42,-17,-49,-45);a.close();return a;
    }
    private static Path cabinetShape(){
        Path a=new Path();a.moveTo(-35,-30);a.lineTo(-35,-100);a.lineTo(-17,-114);a.lineTo(22,-114);
        a.lineTo(34,-103);a.lineTo(34,-29);a.lineTo(20,-19);a.lineTo(-23,-19);a.close();return a;
    }
    private static Path relayShape(){
        Path a=new Path();a.moveTo(-43,-5);a.lineTo(-37,-28);a.lineTo(-17,-38);a.lineTo(24,-38);
        a.lineTo(43,-21);a.lineTo(44,-5);a.close();return a;
    }
    private static Path repairShape(){
        Path a=new Path();a.moveTo(-40,-20);a.lineTo(-38,-49);a.lineTo(-22,-67);a.lineTo(17,-67);
        a.lineTo(35,-51);a.lineTo(40,-20);a.close();return a;
    }
    private void wheel(Canvas c,float x,float y,float radius,float phase,int tint){
        oval(c,INK,x,y,radius,radius);oval(c,tint,x,y,radius-3,radius-3);
        float dx=(float)Math.cos(phase)*radius*.55f,dy=(float)Math.sin(phase)*radius*.55f;
        line(c,0xff43515b,x-dx,y-dy,x+dx,y+dy,2.4f);
        line(c,0xff43515b,x-dy,y+dx,x+dy,y-dx,2.4f);oval(c,INK,x,y,3,3);
    }
    private void track(Canvas c,float x,float y,float phase,FvsDamage damage){
        rect(c,INK,x-39,y-11,x+39,y+8,8);rect(c,0xff485c65,x-35,y-8,x+35,y+5,6);
        for(int i=0;i<5;i++){
            float xx=x-28+i*14;int n=i==0?detach(c,damage,0,xx,y):c.save();
            if(n>=0)wheel(c,xx,y,7,phase,0xff9aafad);end(c,n);
        }
        for(int i=0;i<6;i++)line(c,0xff71858b,x-30+i*12,y+6,x-27+i*12,y+6,1.8f);
    }
    // A stack of identities. Each duplicate is a distinct detachable shell.
    private void multiaccount(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float blink){
        float hop=moving?(float)Math.pow(Math.max(0,Math.sin(phase*Math.PI)),1.6)*12*mobility:0;
        int all=c.save();c.translate(0,-hop);
        for(int i=2;i>=0;i--){
            float x=-i*(attack?15:19),y=-i*7;
            int n=i==0?c.save():detach(c,damage,i==2?0:1,x,y-37);
            if(n>=0){
                c.translate(x,y);c.rotate(-i*(attack?4:9)+act*i*9+(moving?(float)Math.sin(phase*Math.PI*2-i*.4f)*i*3*mobility:0),-4,-16);
                c.scale(1-i*.10f,1-i*.07f);
                shape(c,ACCOUNT,i==0?0xffa999c7:i==1?0xff81759e:0xff605a7c);
                rect(c,0xff4a485f,-10,-48,23,-23,7);
                eye(c,17,-37,blink);line(c,0xffbdb0d5,-6,-15,14,-15,3);
                oval(c,INK,-10,-5,9,5);oval(c,INK,16,-5,9,5);
            }end(c,n);
        }
        if(!attack){line(c,INK,-30,-7,-43,0,4);line(c,INK,18,-7,31,0,4);}
        c.restoreToCount(all);
    }
    // Copper winding rotates on its axle; the antenna is a separate working assembly.
    private void conductor(Canvas c,boolean attack,boolean moving,float time,float phase,float act,float mobility,FvsDamage damage){
        int n=detach(c,damage,0,-28,-14);
        if(n>=0)wheel(c,-28,-14,14,phase*6.283185f,0xffb99266);end(c,n);
        wheel(c,27,-14,14,phase*6.283185f,0xffd0a774);
        shape(c,SPOOL,0xff526d70);
        oval(c,INK,-5,-42,27,24);oval(c,0xffba9366,-5,-42,24,21);
        int spool=c.save();c.rotate(time*(attack?105:25)+act*30,-5,-42);
        for(int i=0;i<6;i++){
            int spoke=c.save();c.rotate(i*30,-5,-42);
            line(c,0xffe6c692,-24,-42,14,-42,3.8f);c.restoreToCount(spoke);
        }c.restoreToCount(spool);
        oval(c,INK,-5,-42,9,9);oval(c,0xff83c5b9,-5,-42,6,6);
        rect(c,INK,15,-52,37,-31,5);rect(c,0xff91bdb4,28,-47,39,-39,3);
        int mast=detach(c,damage,1,1,-61);
        if(mast>=0){
            c.rotate(-act*9+(float)Math.sin(time*3.1f)*1.6f,1,-61);line(c,INK,1,-61,attack?-5:12,-91,7);
            line(c,0xff94c6bc,1,-61,attack?-5:12,-91,4);
            oval(c,0xffdfbd84,attack?-5:12,-91,7,7);
            if(!attack)for(int i=0;i<3;i++){float x=24+i*12;line(c,0xff90bfb1,18,-28,x,-3,3);oval(c,0xffe6c98a,x,-3,4,4);}
        }end(c,mast);
    }
    // Crystal creature: faceted silhouette, alternating four-point gait and removable crown.
    private void shard(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage){
        for(int i=0;i<4;i++){
            float x=-28+i*18,foot=x+(moving?FvsProfilePose.footX(phase,i%2==0,7)*mobility:0);
            float fy=-2-(moving?FvsProfilePose.footLift(phase,i%2==0,5)*mobility:0);
            int n=i<2?detach(c,damage,0,-19,-22):c.save();
            if(n>=0)limb(c,i%2==0?0xff547f91:0xff83b8c0,x,-22,foot,fy,14,14,5);end(c,n);
        }
        shape(c,CRYSTAL,0xff78aeb9);
        tri(c,0xffc7e4df,-39,-53,-21,-85,-8,-57);
        tri(c,0xff9cd1d0,-39,-53,-8,-57,-7,-12);
        tri(c,0xff517e94,-8,-57,17,-76,35,-51);
        tri(c,0xff6497ab,-7,-12,35,-51,35,-19);
        oval(c,INK,34,-42,8,7);oval(c,0xffe3efe1,38,-42,3,4);
        int n=detach(c,damage,1,8,-66);
        if(n>=0){
            c.rotate(-act*14,8,-66);
            tri(c,INK,-5,-58,7,-111,27,-61);
            tri(c,0xffa6d9db,-2,-60,7,-107,13,-63);
            tri(c,0xff75b1c2,7,-107,24,-63,13,-63);
        }end(c,n);
        if(!attack){tri(c,0xffd1e8e1,37,-30,62,-41,48,-18);tri(c,0xff8cbcc5,36,-23,60,-14,40,-9);}
    }
    // Verification drone: angled housing and a forward-facing movable check panel.
    private void captcha(Canvas c,boolean attack,float time,float act,float mobility,FvsDamage damage){
        int all=c.save();c.translate(0,-(attack?(13+3*(float)Math.sin(time*5))*mobility:3));
        shape(c,DRONE,0xff718f99);
        tri(c,0xffa5bcbc,-35,-62,-9,-81,30,-68);
        tri(c,0xff4d6978,-34,-24,-2,-3,0,-49);
        rect(c,0xff405864,8,-53,36,-24,5);
        for(int row=0;row<3;row++)for(int col=0;col<2;col++)
            rect(c,(row+col+(int)(time*2))%3==0?0xffebce85:0xff75949a,12+col*11,-49+row*8,20+col*11,-43+row*8,1);
        int rotor=detach(c,damage,0,-8,-76);
        if(rotor>=0){
            line(c,INK,-8,-76,-8,-89,5);
            oval(c,INK,-8,-89,29,5);oval(c,0xffa3c6c3,-8,-89,17+10*Math.abs((float)Math.sin(time*16)),2.8f);
        }end(c,rotor);
        int panel=detach(c,damage,1,30,-39);
        if(panel>=0){
            c.rotate(-act*22,30,-39);
            line(c,INK,30,-39,49,-43,6);
            rect(c,INK,44,-59,62,-24,4);rect(c,0xff9fbebc,47,-56,59,-27,2);
            line(c,0xff547b72,49,-42,52,-38,3);line(c,0xff547b72,52,-38,57,-48,3);
        }end(c,panel);
        if(!attack){line(c,INK,-20,-16,-29,1,4);line(c,INK,16,-9,24,1,4);}
        c.restoreToCount(all);
    }
    // Observer: rear shell, directional lens cylinder and detachable sensor fin.
    private void observer(Canvas c,boolean attack,float time,float act,float mobility,FvsDamage damage){
        int all=c.save();c.translate(0,-(attack?12:5)*mobility-2*(float)Math.sin(time*5)*mobility);
        shape(c,LENS_HULL,0xff708d98);
        oval(c,0xff92adb1,-25,-47,17,25);
        rect(c,0xff415965,-37,-59,-21,-33,4);
        for(int i=0;i<3;i++)line(c,0xff9cb7b8,-33,-54+i*7,-25,-54+i*7,2);
        int fin=detach(c,damage,0,-14,-72);
        if(fin>=0){tri(c,INK,-29,-73,-17,-101,5,-75);tri(c,0xff9eb4b6,-25,-75,-17,-96,0,-75);}end(c,fin);
        int lens=detach(c,damage,1,22,-45);
        if(lens>=0){
            c.rotate(-act*9,22,-45);
            rect(c,INK,12,-70,43,-20,8);rect(c,0xff536c79,14,-67,41,-23,6);
            oval(c,INK,43,-45,15,26);oval(c,0xffa9d2cc,45,-45,11,22);
            oval(c,0xff568e92,49,-45,7,17);oval(c,INK,51,-45,4,10);
            oval(c,0xffe0f0d7,51,-52,2,4);
        }end(c,lens);
        if(!attack){line(c,INK,-17,-15,-24,1,5);line(c,INK,16,-14,23,1,5);}
        c.restoreToCount(all);
    }
    // Walking archive: independent drawer, arm and a readable paper silhouette.
    private void paperwork(Canvas c,boolean attack,boolean moving,float phase,float act,float mobility,FvsDamage damage,float bob){
        legs(c,damage,moving,phase,mobility,-29,9,8,0xff4d636d,0xff859b9e);
        int all=c.save();c.translate(0,bob*.5f);
        shape(c,CABINET,0xff6e8790);
        tri(c,0xffa5b7b6,-35,-100,-17,-114,22,-114);
        rect(c,0xff405761,-29,-99,25,-30,5);
        for(int i=0;i<3;i++){
            float y=-96+i*21;
            int n=i==1?detach(c,damage,1,1,y+8):c.save();
            if(n>=0){float slide=i==1?Math.max(0,act)*13:0;
                rect(c,0xffb0b6aa,-24+slide,y,24+slide,y+18,3);
                rect(c,0xff657773,-5+slide,y+5,10+slide,y+10,2);
            }end(c,n);
        }
        rect(c,INK,2,-111,31,-101,2);rect(c,0xffd5c480,19,-108,32,-104,1);
        int arm=c.save();c.rotate(-act*28,22,-61);
        line(c,INK,22,-61,41,-50,10);line(c,0xff9eb0b2,22,-61,41,-50,7);
        line(c,INK,41,-50,48,-33,8);line(c,0xffa9b9b6,41,-50,48,-33,5);
        rect(c,INK,41,-49,62,-26,2);rect(c,CREAM,43,-47,60,-28,1);
        for(int i=0;i<3;i++)line(c,0xff9e947c,46,-42+i*5,57,-42+i*5,1.3f);
        c.restoreToCount(arm);
        if(!attack){line(c,INK,-28,-26,-42,1,4);rect(c,0xff829695,-48,-4,-36,0,2);}
        c.restoreToCount(all);
    }
    // Relay: telescoping mast on a deployable tripod or moving wheel base.
    private void relay(Canvas c,boolean attack,boolean moving,float time,float phase,float act,float mobility,FvsDamage damage){
        int n=detach(c,damage,0,-28,-8);
        if(n>=0){
            if(attack)wheel(c,-27,-10,10,phase*6.283185f,0xff8ba3a7);
            else {line(c,INK,-23,-28,-43,0,7);line(c,0xff839a9e,-23,-28,-43,0,4);}
        }end(c,n);
        if(attack)wheel(c,27,-10,10,phase*6.283185f,0xff8ba3a7);
        else{line(c,INK,23,-28,43,0,7);line(c,0xff839a9e,23,-28,43,0,4);}
        shape(c,RELAY_BASE,0xff647d88);
        rect(c,INK,-27,-27,28,-13,4);rect(c,0xffa1b7b5,-23,-24,23,-16,3);
        for(int i=0;i<4;i++)rect(c,i==3?0xffd3be81:0xff58747b,-17+i*10,-22,-12+i*10,-18,1);
        float mast=(attack?69:113)+Math.max(0,act)*8;
        rect(c,INK,-7,-mast+12,7,-25,3);rect(c,0xff91a9ad,-4,-mast+12,4,-27,2);
        int aerial=detach(c,damage,1,0,-mast+14);
        if(aerial>=0){
            c.rotate(-act*6+(float)Math.sin(time*2.8f)*1.2f,0,-mast+14);
            rect(c,0xffb6c8c4,-4,-mast,4,-mast+29,2);
            for(int i=0;i<3;i++){
                float yy=-mast+7+i*10;
                line(c,INK,-17+i*4,yy,17-i*4,yy,5);line(c,0xffb8cdca,-17+i*4,yy,17-i*4,yy,3);
            }
            oval(c,INK,0,-mast,6,6);oval(c,0xffe8c986,0,-mast,4,4);
        }end(c,aerial);
    }
    // Repair rover: visible track and a two-joint tool with opening pincers.
    private void repair(Canvas c,boolean attack,boolean moving,float time,float phase,float act,float mobility,FvsDamage damage){
        track(c,0,-8,phase*6.283185f,damage);
        shape(c,REPAIR_HULL,0xff728e90);
        rect(c,0xffa9bfb7,-20,-60,18,-43,4);
        rect(c,INK,1,-56,23,-47,3);rect(c,0xffb9e1d1,14,-53,25,-50,1);
        rect(c,0xff48656c,-30,-37,-8,-23,3);
        line(c,0xffdbe5d3,-26,-30,-12,-30,3);line(c,0xffdbe5d3,-19,-36,-19,-24,3);
        int arm=detach(c,damage,1,21,-43);
        if(arm>=0){
            c.translate(21,-43);c.rotate(-act*24+(attack?5:-14));
            line(c,INK,0,0,15,-22,10);line(c,0xffa5bab6,0,0,15,-22,7);
            oval(c,INK,15,-22,7,7);oval(c,0xffc1d1c5,15,-22,4,4);
            int elbow=c.save();c.translate(15,-22);c.rotate(act*36);
            line(c,INK,0,0,21,10,9);line(c,0xff8ea8a7,0,0,21,10,6);
            float open=4+Math.max(0,act)*5;
            line(c,INK,21,10,29,10-open,4);line(c,INK,21,10,29,10+open,4);
            line(c,0xffd2ddd0,28,10-open,34,8-open,2.5f);line(c,0xffd2ddd0,28,10+open,34,12+open,2.5f);
            c.restoreToCount(elbow);
        }end(c,arm);
        if(!attack){line(c,INK,-30,-21,-42,1,5);rect(c,0xff8fa5a2,-48,-4,-36,1,2);}
    }
}
