package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared side-view location art. Decoration never changes the collision map.
 * All coordinates use the actual board bounds, not a second independent grid. */
final class CvsCourtyardArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private CvsLocation location=CvsLocation.COURTYARD;
    void setLocation(CvsLocation value){location=value==null?CvsLocation.COURTYARD:value;}
    private void color(int tint){p.setColor(tint);p.setStyle(Paint.Style.FILL);}
    private void rect(Canvas c,int tint,float x,float y,float r,float b){color(tint);c.drawRect(x,y,r,b,p);}
    private void round(Canvas c,int tint,float x,float y,float r,float b,float radius){color(tint);c.drawRoundRect(x,y,r,b,radius,radius,p);}
    private void oval(Canvas c,int tint,float x,float y,float r,float b){color(tint);c.drawOval(x,y,r,b,p);}
    private void line(Canvas c,int tint,float x,float y,float r,float b,float stroke){color(tint);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,r,b,p);}
    private void triangle(Canvas c,int tint,float x,float y,float x2,float y2,float x3,float y3){color(tint);path.rewind();path.moveTo(x,y);path.lineTo(x2,y2);path.lineTo(x3,y3);path.close();c.drawPath(path,p);}
    void surroundings(Canvas c,float w,float h,float left,float right,float top,float bottom,CvsRoute route,boolean night){
        boolean safety=route!=null&&route.mentor==CvsCampaign.BOTS;
        float unit=Math.min(w/680f,h/420f);
        if(unit<=0||right<=left||bottom<=top)return;
        if(location!=CvsLocation.COURTYARD){otherLocation(c,w,h,left,right,top,bottom,unit,safety,night);return;}
        int sky=night?0xff283344:0xff819d9d;
        int wall=night?0xff414756:safety?0xffa0a9a7:0xffb7a99a;
        int trim=night?0xff343b48:safety?0xff667b7c:0xff827b71;
        int glass=night?0xffb6a276:0xff637e83;
        rect(c,sky,0,0,w,h);
        // Flat, layered facade; upper skyline remains visible above the roof.
        float roof=top*.18f,base=top*.78f,door=top*.43f;
        rect(c,night?0xff303949:0xff70898d,0,roof*.45f,w,base);
        rect(c,wall,0,roof,w,base);
        rect(c,trim,0,roof,w,roof+4*unit);
        rect(c,trim,0,base-5*unit,w,base);
        float spacing=78*unit,ww=27*unit,wh=Math.max(9*unit,top*.23f);
        for(float x=15*unit;x<w;x+=spacing){
            if(((int)((x-15*unit)/spacing))%4==2){
                round(c,trim,x,door,x+32*unit,base,3*unit);
                rect(c,0xff3f5155,x+4*unit,door+3*unit,x+28*unit,base);
                line(c,0xffbac3b7,x+23*unit,base-12*unit,x+23*unit,base-7*unit,1.3f*unit);
            }else{
                float y=roof+9*unit;
                rect(c,trim,x-2*unit,y-2*unit,x+ww+2*unit,y+wh+2*unit);
                rect(c,glass,x,y,x+ww,y+wh);
                line(c,trim,x+ww*.5f,y,x+ww*.5f,y+wh,2*unit);
                rect(c,trim,x-3*unit,y+wh,x+ww+3*unit,y+wh+3*unit);
            }
        }
        // Curb and plants stay outside every playable lane.
        rect(c,night?0xff42494b:0xff777b72,0,base,w,top);
        rect(c,night?0xff6a7074:0xffa8a99a,0,top-5*unit,w,top);
        for(int i=0;i<3;i++){
            float x=w*(.16f+.33f*i),y=base+2*unit;
            if(safety){
                line(c,trim,x,y,x,y-18*unit,2*unit);
                round(c,0xff35464d,x-3*unit,y-22*unit,x+10*unit,y-16*unit,2*unit);
                oval(c,0xffb5cfd0,x+6*unit,y-20*unit,x+10*unit,y-16*unit);
                rect(c,0xffc7b475,x-9*unit,y+2*unit,x+9*unit,y+4*unit);
            }else{
                round(c,0xff626e58,x-17*unit,y-3*unit,x+17*unit,y+5*unit,3*unit);
                oval(c,night?0xff354b46:0xff647d5b,x-17*unit,y-15*unit,x+2*unit,y+1*unit);
                oval(c,night?0xff43584b:0xff81946a,x-4*unit,y-18*unit,x+17*unit,y+1*unit);
                rect(c,trim,x+22*unit,y-23*unit,x+35*unit,y-8*unit);
                rect(c,0xffbfa879,x+24*unit,y-21*unit,x+33*unit,y-10*unit);
                line(c,trim,x+25*unit,y-17*unit,x+31*unit,y-17*unit,1*unit);
            }
        }
        rect(c,night?0xff343c43:0xff686e68,0,top,w,bottom);
        // Small end platforms connect the road to the launch/exit zones.
        rect(c,night?0xff50565c:0xff8a8b80,0,top,left,bottom);
        rect(c,night?0xff50565c:0xff8a8b80,right,top,w,bottom);
        rect(c,night?0xff666d70:0xffa2a192,0,bottom,w,Math.min(h,bottom+5*unit));
        rect(c,night?0xff343f3b:0xff66745e,0,Math.min(h,bottom+5*unit),w,h);
        for(int i=0;i<5;i++){
            float x=w*(i+.35f)/5f,y=h-3*unit;
            oval(c,night?0xff40534a:0xff82906b,x-18*unit,y-8*unit,x+18*unit,y+8*unit);
        }
    }
    private void otherLocation(Canvas c,float w,float h,float left,float right,float top,float bottom,float u,boolean safety,boolean night){
        int accent=safety?0xff7c9a9e:0xffbb9e7a;
        int edge=night?0xff56606a:0xffa4a59a;
        float groundTop=top*.84f;
        switch(location){
            case HOUSE:
                rect(c,night?0xff4d454a:0xffb3a091,0,0,w,h);
                rect(c,night?0xff62545b:0xffc7b5a2,0,top*.08f,w,groundTop);
                rect(c,night?0xff3d3d45:0xff82786d,0,groundTop,w,top);
                for(float x=16*u;x<w;x+=105*u){
                    float dw=34*u,y=top*.15f;
                    round(c,0xff54484a,x,y,x+dw,groundTop,3*u);
                    rect(c,safety?0xff677c80:0xff8e6e5d,x+3*u,y+3*u,x+dw-3*u,groundTop);
                    rect(c,0xffd0bfa1,x+dw*.71f,top*.53f,x+dw*.83f,top*.56f);
                    round(c,0xff6a6860,x+dw+9*u,top*.22f,x+dw+39*u,top*.47f,2*u);
                    rect(c,accent,x+dw+12*u,top*.25f,x+dw+36*u,top*.44f);
                    line(c,0xff575c5a,x+dw+24*u,top*.25f,x+dw+24*u,top*.44f,u);
                }
                break;
            case ROOFTOP:
                rect(c,night?0xff263246:0xff829da7,0,0,w,h);
                for(int i=0;i<12;i++){
                    float x=w*i/12f,bw=w/12f-2*u,y=top*(.08f+.09f*(i%4));
                    rect(c,night?0xff343e51:0xff637b8a,x,y,x+bw,top*.78f);
                    for(int j=0;j<3;j++)rect(c,night?0xffb29d76:0xff99aeb2,x+3*u+j*bw*.28f,y+4*u,x+6*u+j*bw*.28f,y+9*u);
                }
                rect(c,0xff626d72,0,groundTop-5*u,w,top);
                rect(c,edge,0,groundTop-6*u,w,groundTop-3*u);
                for(int i=0;i<3;i++){
                    float x=w*(.16f+.33f*i),y=groundTop-8*u;
                    round(c,0xff46575d,x-17*u,y-18*u,x+17*u,y,3*u);
                    for(int j=0;j<5;j++)line(c,0xff81979a,x-12*u+j*6*u,y-14*u,x-12*u+j*6*u,y-4*u,1.4f*u);
                    line(c,0xff3c5056,x+23*u,y,x+23*u,y-25*u,2*u);
                    line(c,accent,x+13*u,y-22*u,x+33*u,y-22*u,1.5f*u);
                }
                break;
            case CANAL:
                rect(c,night?0xff303e4d:0xff92a9ad,0,0,w,h);
                for(int i=0;i<7;i++){
                    float x=w*i/7f,bw=w/7f-3*u,y=top*(.18f+.13f*(i%2));
                    rect(c,night?0xff4b535e:0xff9a9387,x,y,x+bw,groundTop);
                    triangle(c,night?0xff3b444e:0xff686d6b,x-2*u,y,x+bw*.5f,y-9*u,x+bw+2*u,y);
                    for(int j=0;j<3;j++)rect(c,0xff657b80,x+6*u+j*bw*.25f,y+5*u,x+12*u+j*bw*.25f,y+15*u);
                }
                rect(c,0xff677d81,0,groundTop,w,top);
                for(int i=0;i<8;i++){float x=w*i/7f;line(c,0xff434f55,x,groundTop-12*u,x,top,2*u);}
                line(c,accent,0,groundTop-10*u,w,groundTop-10*u,2*u);
                break;
            case SERVER_ROOM:
                rect(c,night?0xff222b3c:0xff4b616a,0,0,w,h);
                rect(c,0xff303e4a,0,top*.06f,w,groundTop);
                for(float x=7*u;x<w;x+=57*u){
                    round(c,0xff192a35,x,top*.13f,x+45*u,groundTop,3*u);
                    for(int i=0;i<4;i++){
                        float y=top*(.2f+.14f*i);
                        round(c,0xff465d67,x+4*u,y,x+41*u,y+top*.10f,1.5f*u);
                        rect(c,safety?0xff91c3c4:0xffd6b271,x+34*u,y+2*u,x+37*u,y+5*u);
                        line(c,0xff253b46,x+7*u,y+top*.05f,x+26*u,y+top*.05f,u);
                    }
                }
                rect(c,0xff52616d,0,groundTop,w,top);
                line(c,accent,0,groundTop-2*u,w,groundTop-2*u,1.5f*u);
                break;
            default: break;
        }
        rect(c,night?0xff3b444d:0xff6b7576,0,top,w,bottom);
        rect(c,edge,0,top,left,bottom);rect(c,edge,right,top,w,bottom);
        rect(c,0xff46565a,0,bottom,w,h);
        rect(c,edge,0,bottom,w,Math.min(h,bottom+3*u));
    }
    void lane(Canvas c,float left,float right,float top,float bottom,int lane,boolean water,boolean active,boolean night){
        if(right<=left||bottom<=top)return;
        float height=bottom-top;
        int ground=!active?(night?0xff3a4944:0xff6a795f):water?(night?0xff385866:0xff628c99):
                night?(lane%2==0?0xff535960:0xff49525a):(lane%2==0?0xff96958b:0xff858782);
        if(active&&!water&&location!=CvsLocation.COURTYARD){
            switch(location){
                case HOUSE:ground=night?(lane%2==0?0xff6e615c:0xff655953):(lane%2==0?0xffad9176:0xffa38a73);break;
                case ROOFTOP:ground=night?(lane%2==0?0xff4c5961:0xff46525a):(lane%2==0?0xff899397:0xff7f8a90);break;
                case CANAL:ground=night?(lane%2==0?0xff5b6263:0xff535c60):(lane%2==0?0xffa1a39a:0xff90988f);break;
                case SERVER_ROOM:ground=night?(lane%2==0?0xff435460:0xff3b4a57):(lane%2==0?0xff748c92:0xff697e88);break;
                default:break;
            }
        }
        rect(c,ground,left,top,right,bottom);
        if(!active)return;
        // Long, natural paving seams and road markings, not one rectangle per cell.
        int edge=water?0xff7599a3:night?0xff727980:0xffb0b0a3;
        line(c,edge,left,top+height*.035f,right,top+height*.035f,Math.max(.7f,height*.035f));
        if(water){
            for(int i=0;i<7;i++){
                float x=left+(i+.3f)*(right-left)/7f,y=top+height*(.35f+.17f*(i%2));
                line(c,0x557fd3df,x,y,Math.min(right,x+(right-left)*.05f),y,Math.max(.8f,height*.025f));
            }
        }else if(location==CvsLocation.HOUSE){
            // Staggered floorboards, deliberately unrelated to logical cell boundaries.
            for(int i=1;i<13;i++){
                float x=left+(i+(lane%2)*.35f)*(right-left)/13f;
                line(c,night?0xff594c48:0xff8c7865,x,top+height*.08f,x,top+height*.96f,Math.max(.5f,height*.012f));
            }
        }else if(location==CvsLocation.SERVER_ROOM){
            for(int i=0;i<7;i++){
                float x=left+(i+.3f)*(right-left)/7f,y=bottom-height*.12f;
                line(c,0xff869e9f,x,y,x+(right-left)*.045f,y,Math.max(.6f,height*.025f));
            }
        }else if(lane==2){
            for(int i=0;i<8;i++){
                float x=left+(i+.3f)*(right-left)/8f;
                line(c,night?0xff72756c:0xffbcb7a0,x,top+height*.92f,x+(right-left)*.047f,top+height*.92f,Math.max(.8f,height*.035f));
            }
        }else{
            for(int i=0;i<8;i++){
                float x=left+(i+.55f+(lane%2)*.15f)*(right-left)/8f;
                line(c,night?0xff444d55:0xff777a75,x,top+height*.04f,x,top+height*.18f,Math.max(.6f,height*.014f));
            }
        }
    }
    void placement(Canvas c,float x,float y,float width,float height){
        float hw=width*.34f,hh=height*.36f,r=Math.min(hw,hh)*.32f;
        round(c,0x226cf0bc,x-hw,y-hh,x+hw,y+hh,r);
        p.setColor(0xa6a0efd1);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,height*.025f));
        c.drawRoundRect(x-hw,y-hh,x+hw,y+hh,r,r,p);p.setStyle(Paint.Style.FILL);
    }
    void launch(Canvas c,float x,float y,float w,float h,boolean ready,boolean cooling,boolean delivered,boolean exit){
        int frame=exit?(delivered?0xff83c7a6:0xff566b66):cooling?0xff586469:ready?0xffd5bf76:0xffa19678;
        round(c,0xff404b4b,x-w,y-h,x+w,y+h,Math.min(w,h)*.35f);
        round(c,frame,x-w*.76f,y-h*.86f,x+w*.76f,y+h*.86f,Math.min(w,h)*.26f);
        float dir=exit?1:-1;
        triangle(c,0xff35494c,x+dir*w*.35f,y,x-dir*w*.23f,y-h*.25f,x-dir*w*.23f,y+h*.25f);
    }
}
