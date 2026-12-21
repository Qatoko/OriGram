package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Picture;

/** Cached, replaceable layered environment sketch; no gameplay or input state. */
final class FvsCourtyardArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final android.graphics.LinearGradient territory=new android.graphics.LinearGradient(0,0,1000,0,
            new int[]{0x70509568,0x00509568,0x00b27f65,0x70b27f65},new float[]{0,.44f,.56f,1},android.graphics.Shader.TileMode.CLAMP);
    private Picture skyline;
    private final Picture[] pictures=new Picture[FvsWorldCamera.Zone.values().length];
    private void rect(Canvas c,float l,float t,float r,float b,int color){p.setColor(color);c.drawRect(l,t,r,b,p);}
    private void oval(Canvas c,float l,float t,float r,float b,int color){p.setColor(color);c.drawOval(l,t,r,b,p);}
    private void poly(Canvas c,int color,float... points){
        path.rewind();path.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);
        path.close();p.setColor(color);c.drawPath(path,p);
    }
    void draw(Canvas c,FvsWorldCamera.Zone zone,int w,int h){
        int saved=c.save();c.scale(w/1000f,h/500f);c.clipRect(0,0,1000,500);
        if(android.os.Build.VERSION.SDK_INT>=23||!c.isHardwareAccelerated()){
            Picture picture=pictures[zone.ordinal()];
            if(picture==null){picture=new Picture();drawLayers(picture.beginRecording(1000,500),zone);picture.endRecording();pictures[zone.ordinal()]=picture;}
            c.drawPicture(picture);
        }else drawLayers(c,zone);
        c.restoreToCount(saved);
    }
    void drawSky(Canvas c,int w,int h,float cameraX,float cameraY){
        c.drawColor(0xffa4b9ba);
        int save=c.save();c.scale(w/1000f,h/500f);
        // Repeating skyline: distant objects travel at only 28% of the camera speed.
        float shift=-cameraX*280,vertical=-cameraY*35;
        c.translate(shift,vertical);
        boolean cached=android.os.Build.VERSION.SDK_INT>=23||!c.isHardwareAccelerated();
        if(cached&&skyline==null){skyline=new Picture();drawSkyline(skyline.beginRecording(1000,500));skyline.endRecording();}
        for(int i=-1;i<=1;i++){
            int tile=c.save();c.translate(i*1000,0);
            if(cached)c.drawPicture(skyline);else drawSkyline(c);
            c.restoreToCount(tile);
        }
        c.restoreToCount(save);
    }
    private void drawSkyline(Canvas c){
        for(int i=0;i<8;i++){
            float x=i*125+7,top=54+(i*47%96);
            rect(c,x,top,x+111,310,0xff8da4a6);
            for(int k=0;k<3;k++)for(int row=0;row<3;row++)
                rect(c,x+12+k*30,top+18+row*36,x+26+k*30,top+34+row*36,0xffaabdbb);
        }
    }
    private void drawLayers(Canvas c,FvsWorldCamera.Zone zone){
        boolean library=zone==FvsWorldCamera.Zone.ALMANAC;
        int roof=zone==FvsWorldCamera.Zone.FREEDOM?0xff537d72:zone==FvsWorldCamera.Zone.SAFETY?0xff8c7764:0xff657b83;
        rect(c,0,276,1000,500,0xff899d80);
        if(library){
            rect(c,230,92,770,312,0xffb5ada0);
            poly(c,roof,200,94,500,24,800,94);
            for(int i=0;i<5;i++)rect(c,270+i*110,112,292+i*110,310,0xffe1d6be);
            rect(c,457,173,543,312,0xff4b6269);
        }else{
            house(c,30,128,245,306,zone==FvsWorldCamera.Zone.CENTER?0xff537d72:roof);house(c,755,128,970,306,zone==FvsWorldCamera.Zone.CENTER?0xff8c7764:roof);
            for(int i=0;i<3;i++)tree(c,275+i*225,285);
        }
        poly(c,0xffc7ba9b,0,420,340,290,660,290,1000,420,1000,500,0,500);
        rect(c,0,472,1000,500,0xffb5aa92);
        rect(c,0,370,1000,414,0xffc7ba9b);
        if(zone==FvsWorldCamera.Zone.CENTER){
            // Stone paths, fountain and shrubs are separate depth cues behind the landmarks.
            poly(c,0xffb5aa90,438,276,562,276,628,367,372,367);
            for(int i=0;i<5;i++)rect(c,430-i*8,278+i*11,570+i*8,281+i*11,0xffd9ccb0);
            oval(c,359,299,641,400,0xff9b9b81);oval(c,373,299,627,388,0xffd8cbb1);
            oval(c,393,307,607,377,0xff698f94);oval(c,423,317,577,365,0xff8bb7b5);
            oval(c,490,318,510,350,0xffc6d9cd);
            for(int i=0;i<5;i++){
                oval(c,35+i*32,300-(i%2)*9,85+i*32,329,0xff688967);
                oval(c,805+i*32,300-(i%2)*9,855+i*32,329,0xff81906c);
            }
            p.setShader(territory);p.setColor(0xffffffff);c.drawRect(0,0,1000,500,p);p.setShader(null);
        }else if(!library){
            // Low platform behind the two campaign entrances; the entrances themselves are interactive.
            oval(c,250,316,750,381,0xffa49a80);
            oval(c,267,316,733,369,0xffd5c6a9);
        }
    }
    private void house(Canvas c,float l,float t,float r,float b,int roof){
        rect(c,l,t,r,b,0xffc4b8a2);poly(c,roof,l-12,t,r+12,t,(l+r)*.5f,t-48);
        for(int i=0;i<2;i++)rect(c,l+28+i*97,t+31,l+70+i*97,t+79,0xff779496);
        rect(c,(l+r)*.5f-22,b-72,(l+r)*.5f+22,b,0xff6e7774);
    }
    private void tree(Canvas c,float x,float y){
        rect(c,x-5,y-65,x+5,y,0xff82705e);oval(c,x-37,y-115,x+37,y-40,0xff6e8b77);
        oval(c,x-22,y-126,x+30,y-66,0xff829d82);
    }
}
