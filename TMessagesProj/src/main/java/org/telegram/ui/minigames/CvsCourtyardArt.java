package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared side-view location art. Decoration never changes the collision map.
 * All coordinates use the actual board bounds, not a second independent grid. */
final class CvsCourtyardArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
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
    void lane(Canvas c,float left,float right,float top,float bottom,int lane,boolean water,boolean active,boolean night){
        if(right<=left||bottom<=top)return;
        float height=bottom-top;
        int ground=!active?(night?0xff3a4944:0xff6a795f):water?(night?0xff385866:0xff628c99):
                night?(lane%2==0?0xff535960:0xff49525a):(lane%2==0?0xff96958b:0xff858782);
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
