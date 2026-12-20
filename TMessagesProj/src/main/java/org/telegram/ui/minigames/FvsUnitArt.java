package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Original flat profile prototypes. Shared local ground origin; identity-specific
 * pieces and motion. No dependency on the old contact/bot character rig. */
final class FvsUnitArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private static final int INK=0xff263038, DARK=0xff394650, LIGHT=0xffd9e7df;
    private void color(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void oval(Canvas c,int tint,float x,float y,float rx,float ry){
        color(tint);c.drawOval(x-rx,y-ry,x+rx,y+ry,p);
    }
    private void disc(Canvas c,int tint,float x,float y,float r){oval(c,tint,x,y,r,r);}
    private void box(Canvas c,int tint,float x,float y,float r,float b,float rad){
        color(tint);c.drawRoundRect(x,y,r,b,rad,rad,p);
    }
    private void line(Canvas c,int tint,float x,float y,float r,float b,float width){
        color(tint);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,r,b,p);
    }
    private void polygon(Canvas c,int tint,float... xy){
        path.rewind();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        path.close();color(tint);c.drawPath(path,p);
    }
    private void eye(Canvas c,float x,float y){disc(c,LIGHT,x,y,4.7f);disc(c,INK,x+1.6f,y,2.1f);}
    private void leg(Canvas c,int tint,float x,float y,float stride,float length){
        float knee=x+stride*.7f,foot=x+stride;
        line(c,INK,x,y,knee,y+length*.49f,9);line(c,INK,knee,y+length*.49f,foot,0,9);
        line(c,tint,x,y,knee,y+length*.49f,5.5f);line(c,tint,knee,y+length*.49f,foot,0,5.5f);
        box(c,INK,foot-5,-4,foot+10,1,2);
    }
    private void wheel(Canvas c,float x,float y,float r,float angle,int tint){
        disc(c,INK,x,y,r);disc(c,tint,x,y,r-3);disc(c,DARK,x,y,3);
        float dx=(float)Math.cos(angle)*r*.62f,dy=(float)Math.sin(angle)*r*.62f;
        line(c,INK,x-dx,y-dy,x+dx,y+dy,2);
    }
    private void anchor(Canvas c,float x,float y){line(c,DARK,x,y,x,0,4);box(c,INK,x-10,-3,x+10,1,1);}
    private void heart(Canvas c,int tint,float x,float y,float s){
        int save=c.save();c.translate(x,y);c.scale(s,s);
        color(tint);path.rewind();path.moveTo(0,6);path.cubicTo(-17,-6,-8,-16,0,-8);path.cubicTo(8,-16,17,-6,0,6);path.close();c.drawPath(path,p);c.restoreToCount(save);
    }
    // Paint the original subassembly along a short local arc, then omit it.
    private int part(Canvas c,FvsDamage damage,int index,float px,float py){
        if(damage!=null&&damage.lost(index)&&damage.detachProgress(index)>=1)return -1;
        int saved=c.save();
        if(damage!=null&&damage.lost(index)){
            float t=damage.detachProgress(index),dir=index==0?-1:1;
            c.translate(dir*28*t,Math.max(0,-py-5)*t*t-13*(float)Math.sin(Math.PI*t));
            c.rotate(dir*140*t,px,py);
        }
        return saved;
    }
    private void endPart(Canvas c,int saved){if(saved>=0)c.restoreToCount(saved);}
    /** Ground origin (x,y), nominal art extent 140 by 145. Defense faces right,
     * attack faces left. Time is simulation time or the local preview clock. */
    void draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,float time){
        draw(c,unit,role,x,y,scale,time,role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE,0);
    }
    void draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,float time,FvsMotion.Clip clip,float progress){
        draw(c,unit,role,x,y,scale,time,clip,progress,null);
    }
    void draw(Canvas c,FvsUnit unit,FvsUnit.Role role,float x,float y,float scale,float time,FvsMotion.Clip clip,float progress,FvsDamage damage){
        if(scale<=0||!Float.isFinite(scale))return;
        float mobility=damage==null?1:damage.movement(),power=damage==null?1:damage.action();
        boolean attack=role==FvsUnit.Role.ATTACK;
        boolean moving=attack&&clip==FvsMotion.Clip.MOVE;
        float phase=time*6.4f*mobility, wave=(float)Math.sin(phase),other=(float)Math.cos(phase);
        float stride=moving?wave*11*mobility:0;
        float act=clip==FvsMotion.Clip.ACTION?FvsMotion.action(progress)*power:0;
        float hit=clip==FvsMotion.Clip.HIT?FvsMotion.hit(progress):0;
        float death=clip==FvsMotion.Clip.DEATH?CvsSkeleton.ease(progress):0;
        int save=c.save();c.translate(x,y);c.scale(scale,scale);
        oval(c,0x55202a2e,0,1,48,5);
        if(attack)c.scale(-1,1);
        if(mobility<1&&attack){c.scale(1,.86f);c.rotate(wave*3,0,0);}
        if(clip==FvsMotion.Clip.ACTION){c.translate(act*4,0);c.rotate(act*3,-8,-12);}
        if(clip==FvsMotion.Clip.HIT){c.translate(-hit*8,0);c.rotate(-hit*11,0,0);}
        if(clip==FvsMotion.Clip.DEATH){
            switch(FvsMotion.death(unit)){
                case COLLAPSE:c.scale(1+death*.20f,1-death*.82f);c.rotate(-death*10);break;
                case FALL:c.translate(0,death*11);c.scale(1,1-death*.65f);c.rotate(-death*16);break;
                case SHUTDOWN:c.scale(1,1-death*.48f);c.rotate(-death*7);break;
                case SHATTER:break;
            }
        }
        int body=death>0?c.saveLayerAlpha(-100,-155,100,70,Math.round(255*(1-death*(FvsMotion.death(unit)==FvsMotion.Death.SHATTER?1f:.25f)))):c.save();
        switch(unit){
            case MOTH:{
                float lift=attack?(17+other*5)*mobility:0;
                c.translate(0,-lift);
                int wing=c.save();c.translate(-8,-49);c.scale(attack?.77f+.22f*wave:1,1);
                {int detached=part(c,damage,0,-21,-9);if(detached>=0){heart(c,0xffd9a8b8,-21,-9,2.5f);}endPart(c,detached);}{int detached=part(c,damage,1,-24,15);if(detached>=0){heart(c,0xff956b99,-24,15,1.8f);}endPart(c,detached);}c.restoreToCount(wing);
                oval(c,0xffb693c1,0,-34,17,26);oval(c,0xffe6d2d7,4,-43,18,14);disc(c,0xffe8d9d4,9,-65,17);
                for(int i=0;i<4;i++){float ay=-44+i*9;line(c,0xff82657f,4,ay,23+(i%2)*6+act*8,ay+wave*3,5);disc(c,0xffe3c7d2,24+(i%2)*6+act*8,ay+wave*3,3);}
                line(c,INK,4,-76,-3,-87,2);line(c,INK,15,-77,23,-87,2);eye(c,17,-67);
                if(!attack){line(c,DARK,-5,-16,-11,0,3);line(c,DARK,9,-16,17,0,3);}
                else heart(c,0xffefb7c8,39,-60+wave*4,.65f);
                break;
            }
            case SPAMMER:{
                {int detached=part(c,damage,0,-8,-26);if(detached>=0){leg(c,0xff91a86f,-8,-26,stride,26);}endPart(c,detached);}leg(c,0xffacc582,10,-26,-stride,26);
                {int detached=part(c,damage,1,-23,-39);if(detached>=0){oval(c,0xff80684c,-23,attack?-39:-27,22,28);
                box(c,0xffa69064,-39,-51,-9,-18,8);line(c,0xffd5bd85,-33,-43,-15,-40,4);}endPart(c,detached);}
                oval(c,0xff82985f,4,-39,19,23);polygon(c,0xffb6cf8b,4,-73,-17,-62,0,-57,19,-64);
                disc(c,0xffa9c47d,8,-61,18);eye(c,17,-64);polygon(c,0xffb7cf8b,21,-62,36,-56,20,-53);
                line(c,0xffa9c47d,10,-42,33+act*9,-36+other*3,7);
                for(int i=0;i<3;i++){float xx=34+i*9+(attack?phase%6:0);box(c,0xffe6d7aa,xx,-43-i*6,xx+9,-31-i*6,1);line(c,0xffa18d6a,xx+2,-39-i*6,xx+7,-39-i*6,1);}
                if(!attack)anchor(c,-28,-14);
                break;
            }
            case TROLL:{
                {int detached=part(c,damage,0,-17,-31);if(detached>=0){leg(c,0xff806e92,-17,-31,stride*.6f,31);}endPart(c,detached);}leg(c,0xffa18ba9,12,-30,-stride*.6f,30);
                oval(c,0xff71617f,-5,-55,31,34);oval(c,0xffb2a1a0,10,-65,23,21);
                polygon(c,0xff80718e,-19,-74,-33,-99,-7,-82);polygon(c,0xff80718e,12,-81,20,-103,25,-79);
                box(c,INK,15,-63,36,-52,4);
                for(int i=0;i<4;i++)polygon(c,LIGHT,17+i*4,-63,20+i*4,-63,19+i*4,-58);
                eye(c,21,-73);{int detached=part(c,damage,1,15,-42);if(detached>=0){line(c,0xff9581a0,-12,-55,(attack?24:37)+act*12,-25+wave*3-act*8,17);disc(c,0xffb29cb6,(attack?29:41)+act*12,-23+wave*3-act*8,11);}endPart(c,detached);}
                break;
            }
            case PARASITE:{
                for(int i=0;i<6;i++){float xx=-39+i*13,yy=-11-(attack?7:2)*(float)Math.sin(phase-i*.65f);
                    int detached=i<2?part(c,damage,0,-29,-11):c.save();if(detached>=0)oval(c,i%2==0?0xff746b97:0xff9a81b4,xx,yy,13,12);endPart(c,detached);}
                oval(c,0xffc19bc0,35,-19,17,15);eye(c,42,-23);
                {int detached=part(c,damage,1,51,-13);if(detached>=0){polygon(c,INK,46,-17,64,-21,56,-12,64,-6,44,-9);}endPart(c,detached);}
                line(c,0xffb29bbf,25,-28,20,-38-wave*3,3);line(c,0xffb29bbf,34,-30,37,-40+wave*3,3);
                break;
            }
            case MULTIACCOUNT:{
                float hop=moving?Math.max(0,wave)*10:0;c.translate(0,-hop);
                for(int i=2;i>=0;i--){float xx=-i*15,yy=-29-i*10;
                    int detached=i==0?c.save():part(c,damage,i==2?0:1,xx,yy);if(detached>=0){oval(c,0xff424b62,xx,yy,23-i*2,30-i*2);box(c,0xffb3a5cc,xx-14,yy-19,xx+15,yy+5,9);
                    disc(c,INK,xx+6,yy-9,3);line(c,INK,xx+1,yy-1,xx+10,yy-1,2);}endPart(c,detached);}
                if(!attack){oval(c,0xff6a758d,-43,-12,10,12);oval(c,0xff6a758d,35,-12,10,12);}
                else {box(c,0xff9b8cb9,-20,-6,-3,0,3);box(c,0xff9b8cb9,5,-6,22,0,3);}
                break;
            }
            case CONDUCTOR:{
                int copper=0xffc89961,wire=0xff8ac5bb;
                {int detached=part(c,damage,0,-24,-14);if(detached>=0){wheel(c,-24,-14,14,moving?phase:0,copper);}endPart(c,detached);}wheel(c,23,-14,14,moving?phase:0,copper);
                oval(c,0xff4c6264,0,-36,31,24);
                for(int i=0;i<5;i++){int ss=c.save();c.rotate(i*32,0,-36);oval(c,wire,0,-36,26,6);c.restoreToCount(ss);}
                disc(c,copper,4,-44,13);eye(c,10,-45);
                {int detached=part(c,damage,1,0,-45);if(detached>=0){if(attack){line(c,wire,-9,-52,-18,-73,3);disc(c,copper,-18,-73,5);box(c,DARK,-15,-64,10,-50,3);}
                else for(int i=0;i<3;i++){float xx=27+i*13;line(c,wire,8,-32,xx,-5-i*2,3);disc(c,0xffe7c980,xx,-6-i*2,4);}}endPart(c,detached);}
                break;
            }
            case GLUTTON:{
                {int detached=part(c,damage,0,-23,-17);if(detached>=0){leg(c,0xffad8571,-23,-17,stride*.35f,17);}endPart(c,detached);}leg(c,0xffad8571,17,-17,-stride*.35f,17);
                oval(c,0xff9c6f65,-5,-43,43,36);oval(c,0xffc18b76,4,-49,39,30);
                float jaw=(attack?5+Math.max(0,wave)*8:9+other*3)+Math.max(0,act)*13;
                oval(c,INK,26,-43,27,17+jaw*.45f);
                for(int i=0;i<5;i++){float xx=8+i*8;polygon(c,0xffe5d6b7,xx,-55,xx+6,-55,xx+3,-45);{int detached=part(c,damage,1,25,-30);if(detached>=0){polygon(c,0xffe5d6b7,xx,-30+jaw*.4f,xx+6,-30+jaw*.4f,xx+3,-39+jaw*.3f);}endPart(c,detached);}}
                eye(c,16,-69);break;
            }
            case SHARD:{
                for(int i=0;i<4;i++){float xx=-24+i*15;int detached=i<2?part(c,damage,0,-17,-19):c.save();if(detached>=0)leg(c,0xff6aaab3,xx,-19,attack?(i%2==0?stride:-stride)*.65f:0,19);endPart(c,detached);}
                polygon(c,0xff709fac,-35,-35,-22,-71,-4,-57,8,-41,24,-58,43,-55,32,-23,-8,-18);
                polygon(c,0xffa9d8d8,-22,-71,-4,-57,-8,-24,-35,-35);
                {int detached=part(c,damage,1,8,-65);if(detached>=0){polygon(c,0xffc0e0df,8,-91,24,-58,8,-41,-4,-57);}endPart(c,detached);}
                polygon(c,0xff527e95,8,-41,24,-58,43,-55,32,-23);
                disc(c,INK,26,-44,4);
                if(!attack)for(int i=0;i<3;i++)polygon(c,0xffa9d8d8,40+i*7,-35-i*10,49+i*7,-32-i*10,43+i*7,-24-i*10);
                break;
            }
            case CENSOR:{
                box(c,INK,-44,-16,43,1,8);for(int i=0;i<5;i++){int detached=i==0?part(c,damage,0,-32,-8):c.save();if(detached>=0)wheel(c,-32+i*16,-8,8,moving?phase:0,0xff788c91);endPart(c,detached);}
                box(c,0xff788b91,-36,-53,28,-15,7);box(c,0xff536a75,-22,-66,18,-48,4);
                polygon(c,0xff40545f,-22,-66,-30,-59,-30,-49,-22,-48);
                box(c,INK,2,-63,20,-53,2);box(c,0xffb4d2cb,13,-60,21,-56,2);
                {int detached=part(c,damage,1,42,-46);if(detached>=0){if(attack){box(c,0xff23282e,21,-49,56,-28,3);line(c,0xffa6b6b4,30,-44,48,-44,2);}
                else {line(c,DARK,22,-32,45,-49,6);box(c,0xff23282e,30,-64,63,-29,3);anchor(c,-28,-14);}}endPart(c,detached);}
                break;
            }
            case CAPTCHA:{
                float lift=attack?(12+wave*4)*mobility:2;c.translate(0,-lift);
                {int detached=part(c,damage,0,0,-61);if(detached>=0){polygon(c,0xff657783,-30,-62,0,-78,33,-60,2,-44);}endPart(c,detached);}
                polygon(c,0xff8aadb2,-30,-62,2,-44,2,-5,-30,-23);
                polygon(c,0xff4f6979,2,-44,33,-60,33,-22,2,-5);
                for(int i=0;i<3;i++)for(int j=0;j<3;j++){
                    float xx=-25+j*9,yy=-56+j*5+i*10;
                    int detached=j==2?part(c,damage,1,-7,-37):c.save();if(detached>=0)box(c,(i+j+(int)(time*2))%3==0?0xffe5cd87:0xff435962,xx,yy,xx+6,yy+7,1);endPart(c,detached);}
                if(!attack)line(c,0xff8badaf,34,-34,56,-4,2);
                else line(c,0xffe0c58a,34,-34,58,-34+other*11,2);
                break;
            }
            case OBSERVER:{
                c.translate(0,-(attack?13*mobility:5)-wave*3*mobility);
                oval(c,0xff4c646e,-9,-44,33,36);oval(c,0xff9db9bb,4,-44,31,32);oval(c,INK,18,-44,19,27);
                box(c,0xff40545f,-37,-59,-29,-29,4);
                {int detached=part(c,damage,1,12,-44);if(detached>=0){oval(c,0xffc0d0cc,23,-44,14,22);oval(c,0xff76aaa9,27,-44,8,15);oval(c,INK,29,-44,4,9);disc(c,LIGHT,30,-49,2.5f);}endPart(c,detached);}
                {int detached=part(c,damage,0,0,-80);if(detached>=0){box(c,DARK,-9,-86,9,-75,4);}endPart(c,detached);}box(c,DARK,-9,-13,9,-2,4);
                if(attack)line(c,0xffe1b870,34,-44,61,-44+wave*7,2);
                else {line(c,0xff7cb6b4,28,-24,58,0,2);line(c,0xff7cb6b4,28,-64,58,-85,2);}
                break;
            }
            case PAPERWORK:{
                {int detached=part(c,damage,0,-16,-27);if(detached>=0){leg(c,0xff819397,-16,-27,stride*.75f,27);}endPart(c,detached);}leg(c,0xff819397,17,-27,-stride*.75f,27);
                box(c,0xff667c83,-29,-101,28,-25,4);
                for(int i=0;i<4;i++){float yy=-95+i*17;int detached=i==1?part(c,damage,1,0,yy+7):c.save();if(detached>=0){box(c,0xffa9aaa0,-23,yy,22,yy+14,2);box(c,0xff58666b,-7,yy+4,7,yy+7,1);}endPart(c,detached);}
                box(c,0xff384b55,-18,-111,18,-97,3);disc(c,0xffb6d3c7,8,-105,3);
                line(c,DARK,24,-67,44,-58+wave*5,5);
                for(int i=0;i<3;i++){float xx=35+i*6,yy=-59+i*7;box(c,0xffe7dfc3,xx,yy,xx+13,yy+8,1);line(c,0xff9f9b8c,xx+3,yy+3,xx+10,yy+3,1);}
                break;
            }
            case ISOLATOR:{
                {int detached=part(c,damage,0,-20,-24);if(detached>=0){leg(c,0xff637b88,-20,-24,stride,24);}endPart(c,detached);}leg(c,0xff637b88,22,-24,-stride,24);
                float spread=(attack?15:31)+Math.max(0,act)*8;
                box(c,0xff667f8b,-spread-9,-84,-spread+8,-21,4);{int detached=part(c,damage,1,spread,-52);if(detached>=0){box(c,0xff9bb0b5,spread-8,-84,spread+9,-21,4);}endPart(c,detached);}
                for(int i=0;i<5;i++){float yy=-78+i*12;line(c,0xff4a606b,-spread,yy,spread,yy,3);}
                for(int i=-1;i<=1;i++)line(c,0xffa9c2c2,i*spread*.5f,-79,i*spread*.5f,-24,2);
                polygon(c,0xff425761,-18,-89,-8,-98,21,-98,28,-90,21,-80,-18,-80);
                box(c,INK,9,-94,28,-84,3);box(c,0xffe1c47d,20,-91,28,-87,2);
                if(!attack){anchor(c,-spread,-24);anchor(c,spread,-24);}
                break;
            }
            case REGULATOR:{
                c.translate(0,-(attack?(7+wave*3)*mobility:2));
                box(c,0xff4b626e,-45,-26,45,-5,9);oval(c,0xffa2b3b0,0,-33,34,14);
                for(int i=0;i<3;i++){float xx=-26+i*26;int detached=i==0?part(c,damage,0,xx,-24):c.save();if(detached>=0)wheel(c,xx,-24,11,phase*(i%2==0?1:-1),0xff8da4a5);endPart(c,detached);}
                {int detached=part(c,damage,1,0,-42);if(detached>=0){box(c,0xff687d84,-20,-50,22,-34,4);
                for(int i=0;i<4;i++)box(c,i<3?0xffdfc783:0xff364b55,-14+i*6,-46,-10+i*6,-39,1);
                polygon(c,0xff435a64,22,-50,33,-43,33,-34,22,-34);box(c,0xffdfc783,27,-44,34,-39,2);}endPart(c,detached);}
                if(!attack){line(c,0x887cb6b4,-35,-13,-62,-1,2);line(c,0x887cb6b4,35,-13,62,-1,2);}
                else line(c,0xffd6c48f,45,-16,62,-16,2);
                break;
            }
            case RELAY:{
                polygon(c,0xff4f6873,-32,-5,0,-31,32,-5);box(c,INK,-35,-5,35,0,2);
                float mast=(attack?48:93)+Math.max(0,act)*9;box(c,0xff899fa6,-6,-mast,6,-17,2);
                {int detached=part(c,damage,1,0,-mast+8);if(detached>=0){for(int i=0;i<3;i++){float yy=-mast+8+i*10;line(c,0xffb1c5c6,-19+i*3,yy,19-i*3,yy,3);}
                disc(c,0xffe2c47f,0,-mast-3,5);}endPart(c,detached);}
                {int detached=part(c,damage,0,-24,-7);if(detached>=0){if(attack)wheel(c,-21,-7,8,moving?phase:0,0xff81969e);else anchor(c,-28,-9);}endPart(c,detached);}
                if(attack)wheel(c,21,-7,8,moving?phase:0,0xff81969e);else anchor(c,28,-9);
                break;
            }
            case REPAIR:{
                box(c,INK,-38,-19,36,0,8);for(int i=0;i<4;i++){int detached=i==0?part(c,damage,0,-25,-9):c.save();if(detached>=0)wheel(c,-25+i*17,-9,8,moving?phase:0,0xff8ca0a0);endPart(c,detached);}
                box(c,0xff6d8b8e,-30,-47,27,-16,6);box(c,0xffb8c5bb,-17,-61,16,-44,3);box(c,INK,0,-56,13,-50,2);
                for(int i=0;i<3;i++){
                    float armY=-43+i*9,tip=(attack?40:48)+act*9;
                    int detached=i==0?part(c,damage,1,30,armY):c.save();if(detached>=0){line(c,DARK,19,armY,30,armY-9+wave*3,5);line(c,0xffa4b7b6,30,armY-9+wave*3,tip,armY-3,4);
                    line(c,0xffc7d0c3,tip,armY-3,tip+6,armY-8,3);line(c,0xffc7d0c3,tip,armY-3,tip+6,armY+2,3);}endPart(c,detached);
                }
                line(c,0xffd5dbca,-18,-31,-6,-31,3);line(c,0xffd5dbca,-12,-37,-12,-25,3);
                break;
            }
        }
        c.restoreToCount(body);
        if(clip==FvsMotion.Clip.ACTION)actionEffect(c,unit,progress);
        if(clip==FvsMotion.Clip.HIT){
            for(int i=0;i<3;i++){float xx=-12-i*9-hit*13,yy=-58+i*12;line(c,0xffe6c6a5,xx,yy,xx-5*hit,yy-5*hit,2);}
        }
        if(clip==FvsMotion.Clip.DEATH)deathEffect(c,unit,death);
        c.restoreToCount(save);
    }
    private void actionEffect(Canvas c,FvsUnit unit,float progress){
        if(progress<.38f||progress>.88f)return;
        float t=(progress-.38f)/.5f;
        int opacity=Math.round(230*(1-t));
        int gold=(opacity<<24)|0x00e5c783,cyan=(opacity<<24)|0x008ad2ce;
        switch(unit){
            case MOTH:heart(c,(opacity<<24)|0x00edb1c9,42+t*25,-59-t*12,.9f);break;
            case SPAMMER:case PAPERWORK:
                for(int i=0;i<3;i++){float xx=35+t*32+i*5,yy=-42-i*10;box(c,gold,xx,yy,xx+9,yy+7,1);}break;
            case TROLL:case GLUTTON:case PARASITE:
                for(int i=0;i<3;i++)line(c,gold,38+t*15,-49+i*9,49+t*15,-54+i*9,3);break;
            case MULTIACCOUNT:for(int i=0;i<2;i++)oval(c,cyan,24+i*24+t*9,-18,9,13);break;
            case CONDUCTOR:case RELAY:
                disc(c,gold,12+t*12,-95-t*9,5);line(c,gold,5,-95,19,-95,2);break;
            case SHARD:for(int i=0;i<4;i++){float xx=36+t*24+i*4,yy=-53+i*12;polygon(c,cyan,xx,yy-4,xx+8,yy,xx,yy+4);}break;
            case CENSOR:box(c,cyan,39,-58,64,-51,2);break;
            case CAPTCHA:case OBSERVER:line(c,cyan,26,-43,67,-43+(t-.5f)*20,3);break;
            case ISOLATOR:case REGULATOR:
                color(cyan);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawOval(19-t*8,-22-t*9,68+t*5,3,p);p.setStyle(Paint.Style.FILL);break;
            case REPAIR:line(c,cyan,49,-48,65,-40,2);line(c,gold,56,-48,56,-35,2);break;
        }
    }
    private void deathEffect(Canvas c,FvsUnit unit,float death){
        if(death<=0||death>=1)return;
        int tint=(Math.round(220*(1-death))<<24)|(unit.faction==FvsUnit.Faction.SAFETY?0x00a8c9ca:0x00c3a2c2);
        if(FvsMotion.death(unit)==FvsMotion.Death.SHATTER){
            for(int i=0;i<7;i++){
                float xx=(i-3)*13*(.5f+death),yy=-45+(i%3)*10+death*death*42-death*12;
                polygon(c,tint,xx,yy-7,xx+6,yy+4,xx-4,yy+6);
            }
        }else if(FvsMotion.death(unit)==FvsMotion.Death.SHUTDOWN){
            for(int i=0;i<4;i++){float xx=(i-1.5f)*13,yy=-26-death*25-i*4;line(c,tint,xx,yy,xx+4,yy-5,2);}
        }
    }
}
