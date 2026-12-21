package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Picture;
import android.graphics.Shader;

/** Environment only: a continuous parallax skyline and cached, separately authored plazas.
 * Navigation and resident hit targets live in independent layers at the same scene coordinates. */
final class FvsCourtyardArt {
    private static final int CREAM=0xffe6d9bb, STONE=0xffc7b99e, SHADE=0xff9f967f;
    private static final int GREEN=0xff507969, WARM=0xff97715d, BLUE=0xff67838a;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final LinearGradient sky=new LinearGradient(0,0,0,500,0xff9bbdcb,0xffe9d8af,Shader.TileMode.CLAMP);
    private final LinearGradient territory=new LinearGradient(0,0,1000,0,
            new int[]{0x48539d69,0x00539d69,0x00b47762,0x48b47762},new float[]{0,.44f,.56f,1},Shader.TileMode.CLAMP);
    private Picture skyline;
    private final Picture[] pictures=new Picture[FvsWorldCamera.Zone.values().length];
    private void rect(Canvas c,float l,float t,float r,float b,int color){p.setColor(color);c.drawRect(l,t,r,b,p);}
    private void round(Canvas c,float l,float t,float r,float b,float rad,int color){p.setColor(color);c.drawRoundRect(l,t,r,b,rad,rad,p);}
    private void oval(Canvas c,float l,float t,float r,float b,int color){p.setColor(color);c.drawOval(l,t,r,b,p);}
    private void line(Canvas c,float x,float y,float a,float b,float width,int color){
        p.setColor(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,a,b,p);
    }
    private void poly(Canvas c,int color,float... xy){
        path.rewind();path.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        path.close();p.setColor(color);c.drawPath(path,p);
    }
    private void arch(Canvas c,float l,float t,float r,float b,int color){
        float rad=(r-l)*.5f;
        path.rewind();path.moveTo(l,b);path.lineTo(l,t+rad);
        path.quadTo(l,t,(l+r)*.5f,t);path.quadTo(r,t,r,t+rad);
        path.lineTo(r,b);path.close();p.setColor(color);c.drawPath(path,p);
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
        p.setShader(sky);p.setColor(0xffffffff);c.drawRect(0,0,1000,500,p);p.setShader(null);
        c.translate(-cameraX*280,-cameraY*35);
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
        // Three overlapping silhouettes, not a row of identical blocks.
        for(int i=0;i<5;i++){
            float x=90+i*204;
            oval(c,x-64,35+(i%2)*18,x+48,61+(i%2)*18,0x80f4edd8);
            oval(c,x-21,25+(i%2)*18,x+77,64+(i%2)*18,0x80f4edd8);
        }
        for(int i=0;i<9;i++){
            float x=i*112-18,top=112+(i*37%85);
            rect(c,x,top,x+98,310,0xffa7babb);
            rect(c,x+12,top-12,x+85,top,0xffb6c6c3);
            if(i%3==0)rect(c,x+40,top-27,x+45,top,0xff93aaaa);
        }
        for(int i=0;i<8;i++){
            float x=i*125+7,top=158+(i*43%78),r=x+104;
            rect(c,x,top,r,310,0xff899fa3);
            poly(c,0xff789297,x-3,top,r+3,top,r-9,top-10,x+9,top-10);
            rect(c,r-12,top,r,310,0xff7f979a);
            for(int k=0;k<3;k++)for(int row=0;row<3;row++){
                float xx=x+11+k*27,yy=top+18+row*34;
                if(yy+20<310)round(c,xx,yy,xx+14,yy+20,2,0xffb6c9c4);
            }
        }
        for(int i=0;i<13;i++)oval(c,i*82-22,252-(i%3)*8,i*82+83,312,0xff829d8b);
    }
    /** One horizontal street runs from the freedom camp, past the account
     * house, to the safety camp. The kerb matches at every camera seam. */
    private void street(Canvas c){
        rect(c,0,FvsAccountHomeLayout.STREET_TOP-5,1000,500,0xffad9e83);
        rect(c,0,FvsAccountHomeLayout.STREET_TOP,1000,500,0xffc7b99e);
        rect(c,0,354,1000,360,0xffe2d4b8);
        for(int i=1;i<5;i++){
            float y=360+i*28;
            line(c,0,y,1000,y,1.15f,0xffb3a68a);
        }
        for(int row=0;row<5;row++){
            float y=360+row*28,b=Math.min(500,y+28);
            for(int i=0;i<10;i++){
                float x=i*100+(row%2)*50;
                line(c,x,y,x,b,1.1f,0xffb3a68a);
            }
        }
    }
    private void accountHome(Canvas c){
        // Interior viewed from the open front of the house. The side walls
        // recede in perspective; the faction exits are cut INTO those walls.
        rect(c,0,0,1000,500,0xff867762);
        poly(c,0xff756451,0,0,1000,0,840,70,160,70);
        rect(c,160,70,840,330,0xffdfd2b2);
        rect(c,160,290,840,330,0xffa88e70);
        rect(c,160,286,840,291,0xff806c54);
        poly(c,0xffab9274,0,0,160,70,160,330,0,380);
        poly(c,0xffab9274,1000,0,840,70,840,330,1000,380);
        poly(c,0xffbfb095,0,380,160,330,840,330,1000,380,1000,500,0,500);
        int floor=c.save();
        path.rewind();path.moveTo(0,380);path.lineTo(160,330);path.lineTo(840,330);
        path.lineTo(1000,380);path.lineTo(1000,500);path.lineTo(0,500);path.close();c.clipPath(path);
        for(int i=0;i<9;i++)line(c,160+i*85,330,(i-1)*142,500,1.1f,0xffa6987e);
        for(int i=1;i<=5;i++){float y=330+i*i*6;line(c,0,y,1000,y,1.1f,0xffa6987e);}
        // Soft window light on the floor, kept under furniture and residents.
        poly(c,0x24f5e1ac,694,330,805,330,932,470,791,470);
        c.restoreToCount(floor);
        // A woven rug lies flat on the floor, off the hatch opening.
        oval(c,327,420,605,487,0xff9a9074);oval(c,339,428,593,479,0xffb3a584);
        oval(c,360,437,572,470,0xffa99c7e);
        // Actual rear entrance to the library, with its sign attached above it.
        float l=FvsAccountHomeLayout.LIBRARY_LEFT,r=FvsAccountHomeLayout.LIBRARY_RIGHT;
        arch(c,l-7,126,r+7,330,0xff80674e);
        arch(c,l,133,r,330,0xff627e76);
        arch(c,l+11,145,r-11,324,0xff92aca3);
        rect(c,l+12,223,r-12,324,0xff718c82);
        line(c,250,224,250,324,2.4f,0xff4f6c64);
        oval(c,262,272,268,278,0xffe6c993);
        rect(c,l-9,325,r+9,332,0xff78654f);
        window(c,679,94,811,188,0xff647c72);
        // A low shelf fixed to the rear wall, under the compact statistics frame.
        rect(c,398,271,409,293,0xff806c54);rect(c,591,271,602,293,0xff806c54);
        rect(c,387,266,613,274,0xff917859);rect(c,387,265,613,268,0xffc7aa7d);
        for(int i=0;i<5;i++){float x=407+i*15;rect(c,x,245+(i%2)*5,x+11,265, i%2==0?0xff768b77:0xffa38969);}
        round(c,566,249,591,265,3,0xff9e7957);oval(c,568,242,590,251,0xff7c9873);
        // Small cabinet below the window, feet meet the wall-floor junction.
        rect(c,687,301,697,330,0xff73634f);rect(c,752,301,762,330,0xff73634f);
        round(c,680,284,769,317,3,0xffad9170);rect(c,680,283,769,287,0xffc6ae86);
        line(c,724,288,724,313,1.4f,0xff88735b);oval(c,715,297,719,301,0xffe6d9bb);oval(c,729,297,733,301,0xffe6d9bb);
        for(int i=0;i<2;i++){
            float x=i==0?335:665;
            round(c,x-7,74,x+7,91,3,0xff736752);
            round(c,x-4,77,x+4,87,2,0xffe6c993);
        }
    }
    /** The door is hinged to the inner jamb. The projected leaf folds toward
     * that jamb as the camera travels through it, revealing the yard behind. */
    void drawSideDoors(Canvas c,int w,int h,float cameraX){
        int saved=c.save();c.scale(w/1000f,h/500f);
        sideDoor(c,false,FvsAccountHomeLayout.opening(cameraX,false));
        sideDoor(c,true,FvsAccountHomeLayout.opening(cameraX,true));
        c.restoreToCount(saved);
    }
    private void sideDoor(Canvas c,boolean right,float open){
        int saved=c.save();if(right){c.translate(1000,0);c.scale(-1,1);}
        float x0=FvsAccountHomeLayout.SIDE_OUTER,x1=FvsAccountHomeLayout.SIDE_INNER;
        float t0=FvsAccountHomeLayout.SIDE_TOP_OUTER,t1=FvsAccountHomeLayout.SIDE_TOP_INNER;
        float b0=FvsAccountHomeLayout.SIDE_BOTTOM_OUTER,b1=FvsAccountHomeLayout.SIDE_BOTTOM_INNER;
        poly(c,0xff715e49,x0-7,t0-8,x1+7,t1-6,x1+7,b1+5,x0-7,b0+7);
        // The small exterior vista belongs to the opening, not to the wall.
        int gap=c.save();path.rewind();path.moveTo(x0,t0);path.lineTo(x1,t1);
        path.lineTo(x1,b1);path.lineTo(x0,b0);path.close();c.clipPath(path);
        if(open>0)doorVista(c,right?FvsWorldCamera.Zone.SAFETY:FvsWorldCamera.Zone.FREEDOM,x0,t0,x1,b0,right);
        else rect(c,x0,t0,x1,b0,0xffb4c6bc);
        c.restoreToCount(gap);
        float projection=(float)Math.cos(open*Math.PI*.48);
        float freeX=x1-(x1-x0)*projection;
        float freeTop=t1+(t0-t1)*projection,freeBottom=b1+(b0-b1)*projection;
        // A rigid quadrilateral, with all panel details and handle in leaf
        // coordinates. No separate objects left floating in the doorway.
        int leaf=c.save();
        path.rewind();path.moveTo(freeX,freeTop);path.lineTo(x1,t1);
        path.lineTo(x1,b1);path.lineTo(freeX,freeBottom);path.close();c.clipPath(path);
        poly(c,0xff8a7057,freeX,freeTop,x1,t1,x1,b1,freeX,freeBottom);
        for(int i=1;i<5;i++){
            float u=i/5f,xx=freeX+(x1-freeX)*u;
            line(c,xx,freeTop+(t1-freeTop)*u,xx,freeBottom+(b1-freeBottom)*u,1.6f,0xff705b48);
        }
        float handleX=freeX+(x1-freeX)*.17f;
        float handleY=freeTop+(freeBottom-freeTop)*.54f;
        oval(c,handleX-3*projection,handleY-4,handleX+3*projection,handleY+4,0xffe0c58e);
        c.restoreToCount(leaf);
        line(c,x1,t1,x1,b1,4,0xff66523e);
        line(c,x0,b0,x1,b1,4,0xff806e56);
        c.restoreToCount(saved);
    }
    /** A clipped view of the same cached environment, not a second live scene. */
    private void doorVista(Canvas c,FvsWorldCamera.Zone zone,float l,float t,float r,float b,boolean mirror){
        int saved=c.save();c.translate(l,t);
        c.scale((r-l)/350f,(b-t)/500f);
        if(mirror){c.translate(350,0);c.scale(-1,1);}
        c.translate(-325,0);
        drawSky(c,1000,500,zone.x,zone.y);draw(c,zone,1000,500);
        c.restoreToCount(saved);
    }
    void drawCampDoor(Canvas c,int w,int h,boolean freedom,float cameraX){
        int saved=c.save();c.scale(w/1000f,h/500f);
        if(!freedom){c.translate(1000,0);c.scale(-1,1);}
        float x=FvsAccountHomeLayout.CAMP_DOOR_X;
        float l=x-FvsAccountHomeLayout.CAMP_DOOR_W*.5f,r=x+FvsAccountHomeLayout.CAMP_DOOR_W*.5f;
        float b=FvsAccountHomeLayout.CAMP_DOOR_BOTTOM,t=b-FvsAccountHomeLayout.CAMP_DOOR_H;
        float open=FvsAccountHomeLayout.outsideOpening(cameraX,freedom);
        rect(c,l,t,r,b,0xff574d40);
        int inside=c.save();c.clipRect(l+8,t+8,r-8,b-4);
        if(open>0)doorVista(c,FvsWorldCamera.Zone.CENTER,l+8,t+8,r-8,b-4,!freedom);
        float edge=r-8-(r-l-16)*(float)Math.cos(open*Math.PI*.48);
        rect(c,edge,t+8,r-8,b-4,0xff8a7057);
        float width=r-8-edge;
        for(int i=1;i<4;i++){float u=edge+width*i/4;line(c,u,t+12,u,b-8,1.7f,0xff705b48);}
        if(width>3)oval(c,edge+width*.18f-2,t+(b-t)*.55f-3,edge+width*.18f+2,t+(b-t)*.55f+3,0xffe0c58e);
        c.restoreToCount(inside);
        rect(c,l,t,l+8,b,0xff715e49);rect(c,r-8,t,r,b,0xff715e49);rect(c,l,t,r,t+8,0xff715e49);
        rect(c,l-7,b-4,r+7,b+2,0xffa6987e);
        c.restoreToCount(saved);
    }
    private void campBackdrop(Canvas c,boolean freedom){
        // Each side has its own skyline rather than repeating the same tile.
        rect(c,0,0,1000,500,freedom?0xffb3cbc0:0xff9faeb9);
        if(freedom){
            oval(c,130,35,221,126,0xffe6dfbb);
            poly(c,0xffa4b9a2,0,180,112,108,223,174,335,116,458,198,590,129,730,199,872,135,1000,192,1000,310,0,310);
            poly(c,0xff879f86,0,217,144,167,281,222,427,168,594,226,765,180,1000,217,1000,310,0,310);
            for(int i=0;i<8;i++){
                float x=i*139-20,y=229+(i%3)*8;
                rect(c,x+39,y-47,x+44,y+32,0xff7b8f79);
                oval(c,x,y-80,x+82,y+6,0xff8eab87);
                oval(c,x+17,y-85,x+72,y-19,0xff9db892);
            }
            rect(c,0,260,1000,500,0xffa0ab89);
        }else{
            for(int i=0;i<10;i++){
                float x=i*113-19,y=82+(i*43%106);
                rect(c,x,y,x+87,290,0xff899da7);
                poly(c,0xffb9c3c4,x,y,x+22,y-15,x+103,y-15,x+87,y);
                poly(c,0xff788d99,x+87,y,x+103,y-15,x+103,274,x+87,290);
                for(int row=0;row<5;row++){
                    float yy=y+22+row*27;
                    if(yy<269)rect(c,x+13,yy,x+73,yy+9,0xffb8c5c6);
                }
            }
            rect(c,0,260,1000,500,0xff9baba7);
        }
        if(freedom){
            // The paved path bends around grassy pockets instead of covering
            // the entire foreground. Props can occupy their own ground.
            poly(c,0xffb7ad8d,0,376,245,371,525,356,790,349,1000,350,
                    1000,429,815,438,688,494,300,500,222,453,0,434);
            poly(c,0xffc9b99a,0,382,245,377,525,362,790,355,1000,356,
                    1000,423,812,432,682,488,304,494,226,447,0,428);
            for(int i=0;i<5;i++){
                float x=294+i*108;
                line(c,x,434,x+30,474,1.1f,0xffb1a589);
            }
            // Flat soil patches under the crate and the duck; no pedestals.
            oval(c,91,468,191,484,0xff96a481);
            oval(c,838,473,926,488,0xff96a481);
        }else street(c);
    }
    private void campGround(Canvas c,boolean freedom){
        // Ground markings are flush with the terrain. No floating slabs or
        // invented vertical platform faces beneath the houses.
        int n=c.save();
        if(!freedom)c.translate(750,0);
        float home=FvsAccountHomeLayout.residenceY(freedom),shop=FvsAccountHomeLayout.shopY(freedom);
        int paving=freedom?0xffc1b798:0xffaeb9b0;
        poly(c,paving,10,home+5,238,home+5,246,home-18,38,home-18);
        if(freedom){
            poly(c,0xffbdb095,80,home,155,home,180,shop-55,61,shop-55);
            // Small flower bed beside the residence walkway.
            oval(c,174,home-2,230,home+13,0xff849973);
            for(int i=0;i<4;i++)oval(c,180+i*11,home-8+(i%2)*3,190+i*11,home+2+(i%2)*3,0xff9eb37d);
        }else{
            poly(c,0xffa5b1aa,28,home,220,home,226,shop-88,22,shop-88);
            for(int i=0;i<3;i++)line(c,52+i*53,home,48+i*57,shop-88,1.2f,0xff899b94);
        }
        poly(c,freedom?0xffb7ad92:0xff9da9a9,18,shop+3,229,shop+3,244,shop-25,34,shop-25);
        if(!freedom){
            line(c,25,shop-1,222,shop-1,1.6f,0xffd0d5c6);
            for(int i=0;i<5;i++)line(c,37+i*34,shop+1,47+i*34,shop-6,1.3f,0xffd0d5c6);
        }
        c.restoreToCount(n);
        poly(c,freedom?0xffc9bda1:0xffb9bdb4,270,346,730,346,802,409,201,409);
        // Perspective seams, confined to the actual apron.
        for(int i=0;i<6;i++)line(c,290+i*84,347,221+i*110,408,1.3f,0xffa9a18b);
        line(c,246,368,754,368,1.3f,0xffa9a18b);
        line(c,220,391,779,391,1.3f,0xffa9a18b);
    }
    private void drawLayers(Canvas c,FvsWorldCamera.Zone zone){
        if(zone==FvsWorldCamera.Zone.CENTER){accountHome(c);return;}
        if(zone==FvsWorldCamera.Zone.ALMANAC){interior(c,true);return;}
        if(zone==FvsWorldCamera.Zone.ROOTS){underground(c);return;}
        boolean freedom=zone==FvsWorldCamera.Zone.FREEDOM;
        campBackdrop(c,freedom);campGround(c,freedom);
        // The account house remains on the inward edge of each camp.
        int house=c.save();
        if(!freedom){c.translate(1000,0);c.scale(-1,1);}
        // The account wall continues beyond the camera edge. Its recess
        // and side return are part of the same volume as the exterior door.
        poly(c,0xff8b765d,846,112,868,94,868,344,846,357);
        rect(c,868,94,1000,344,0xffab9274);
        poly(c,0xff756451,846,103,868,84,1000,84,1000,94,868,94,846,112);
        rect(c,868,333,1000,344,0xff806c54);
        rect(c,878,146,982,344,0xff92795f);
        poly(c,0xffc7b99e,872,344,988,344,1000,378,848,378);
        c.restoreToCount(house);
        // Tree silhouettes stay behind and OUTSIDE the pavilion's walls.
        if(freedom){tree(c,246,264,.49f,true);tree(c,820,274,.53f,true);}
        else{
            rect(c,215,257,260,271,0xff82968c);rect(c,220,260,255,269,0xffa7b6a3);
            for(int i=0;i<3;i++)oval(c,221+i*10,240,235+i*10,262,0xff819d87);
            rect(c,790,259,835,273,0xff82968c);rect(c,795,262,830,271,0xffa7b6a3);
            for(int i=0;i<3;i++)oval(c,796+i*10,242,810+i*10,264,0xff819d87);
        }
        int front=freedom?0xffcbd0b5:0xffc1c5ba;
        int side=freedom?0xff9eaa92:0xff919d9a;
        // One continuous pavilion, with its two playable doors in the front wall.
        poly(c,0x32565e55,268,345,731,345,775,313,312,313);
        poly(c,side,731,128,770,104,770,322,731,346);
        rect(c,269,128,731,346,front);
        rect(c,269,337,731,346,0xff9e9783);
        if(freedom){
            // Closed roof mesh: both slopes share the same ridge and eaves.
            poly(c,0xff718f79,252,128,304,75,692,75,744,128);
            poly(c,0xff557563,692,75,731,51,783,104,744,128);
            poly(c,0xff587b69,252,128,744,128,783,104,783,111,744,135,252,135);
            for(int i=0;i<2;i++){
                float x=315+i*370;
                line(c,x,135,x,151,2,0xff8ca18a);
                oval(c,x-7,146,x+7,159,0xff8fa987);
            }
            rect(c,274,135,286,337,0xff9c937b);rect(c,714,135,726,337,0xff9c937b);
            // Board-and-batten construction and two actual door surrounds.
            for(int i=0;i<5;i++)line(c,294+i*104,137,294+i*104,206,1,0xffb7bea2);
            rect(c,462,263,538,337,0xffacb69b);
            rect(c,469,272,531,329,0xff9aa98e);
            for(int i=0;i<3;i++)line(c,470,285+i*14,530,285+i*14,1.4f,0xff81977f);
        }else{
            // A slab with consistent parallel edges, rather than a loose roof flap.
            poly(c,0xffa6b5b5,252,116,291,92,783,92,744,116);
            poly(c,0xff586c72,744,116,783,92,783,104,744,128);
            rect(c,252,116,744,128,0xff64787c);
            rect(c,252,116,744,119,0xffb5c3c1);
            round(c,472,119,535,133,3,0xff505c55);
            for(int i=0;i<3;i++)oval(c,480+i*19,122,488+i*19,130,0xff737f6c);
            for(int i=0;i<2;i++){
                float x=i==0?274:714;
                rect(c,x,128,x+12,337,0xff929f9c);
                rect(c,x+3,137,x+8,332,0xffb1bdb5);
            }
            // Central service panel separates the two doors.
            round(c,470,245,530,325,3,0xff83918c);
            round(c,476,252,524,278,2,0xff536a6d);
            for(int i=0;i<3;i++)rect(c,480,286+i*10,520,289+i*10,0xffaebdb4);
            for(int i=0;i<4;i++)rect(c,289+i*113,196,363+i*113,199,0xff9ca7a1);
        }
        for(int i=0;i<2;i++){
            float x=i==0?350:650;
            round(c,x-7,164,x+7,182,3,0xff736752);
            round(c,x-4,167,x+4,178,2,0xffe6c993);
        }
    }
    /** A cutaway room, with solid wall jambs at the page boundaries. */
    private void interior(Canvas c,boolean library){
        int wall=library?0xff3d4d4a:0xffc7bca2;
        int inset=library?0xff455953:0xffdfd2b2;
        int wood=library?0xff5d4c3d:0xff9a7757;
        int dark=library?0xff293735:0xff735b47;
        rect(c,0,0,1000,500,wall);
        poly(c,dark,0,0,1000,0,918,58,82,58);
        rect(c,80,58,920,335,inset);
        rect(c,80,274,920,335,wood);
        rect(c,80,271,920,277,dark);
        for(int i=0;i<10;i++)rect(c,86+i*84,281,88+i*84,331,dark);
        poly(c,library?0xff4a4b41:0xffbaa786,0,500,0,372,80,335,920,335,1000,372,1000,500);
        for(int i=0;i<11;i++)line(c,450+(i-5)*43,335,(i-1)*110,500,1.3f,library?0xff5b5a4b:0xffa49173);
        for(int i=0;i<5;i++){
            float y=339+i*i*10;
            if(y<500)line(c,0,y,1000,y,1.4f,library?0xff5b5a4b:0xffa49173);
        }
        // Cutaway side walls make the boundary an architectural edge, not a split sky.
        poly(c,dark,0,0,80,58,80,335,0,372);
        poly(c,dark,1000,0,920,58,920,335,1000,372);
        rect(c,0,0,15,500,wood);rect(c,985,0,1000,500,wood);
        if(library){
            for(int side=0;side<2;side++){
                float x=side==0?82:730;
                round(c,x,65,x+188,317,5,dark);
                rect(c,x+5,70,x+183,312,wood);
                for(int shelf=0;shelf<4;shelf++){
                    float y=125+shelf*54;
                    rect(c,x+10,y-45,x+178,y,dark);
                    for(int i=0;i<12;i++){
                        float xx=x+14+i*13,hh=23+(i*7+shelf*3)%17;
                        int color=new int[]{0xff8e7054,0xff658479,0xffa08d61,0xff78665c}[i%4];
                        rect(c,xx,y-hh,xx+9,y-2,color);
                    }
                    rect(c,x+5,y,x+183,y+5,wood);
                }
            }
            oval(c,275,355,725,495,0xff384b46);
            oval(c,290,365,710,485,0xff60766b);
        }else{
            // The navigation signs occupy the actual openings on the wall.
            for(int side=0;side<2;side++){
                float x=side==0?150:850;
                arch(c,x-83,94,x+83,336,wood);
                arch(c,x-73,106,x+73,334,side==0?0xff58776a:0xff886e5e);
                arch(c,x-58,121,x+58,332,side==0?0xff91a98c:0xffb99c80);
                rect(c,x-53,228,x+53,332,side==0?0xff63897a:0xff9a7962);
                line(c,x,228,x,332,3,dark);
                rect(c,x-88,330,x+88,340,dark);
                rect(c,x-92,340,x+92,348,STONE);
            }
            arch(c,404,58,596,240,wood);
            arch(c,416,70,584,238,0xff6a8684);
            arch(c,428,82,572,236,0xffaec2b4);
            rect(c,432,156,568,236,0xff7c9485);
            line(c,500,157,500,235,2,dark);
            // Wall lamps and simple timber beams.
            for(int i=0;i<2;i++){
                float x=i==0?305:695;
                round(c,x-13,133,x+13,177,6,dark);
                round(c,x-9,137,x+9,170,4,0xffefd7a1);
                rect(c,x-15,176,x+15,182,wood);
            }
            oval(c,260,365,740,490,0x33735b47);
            oval(c,275,370,725,480,0xff97896d);
            oval(c,286,375,714,475,0xffac9d80);
            p.setShader(territory);p.setColor(0xffffffff);c.drawRect(0,0,1000,500,p);p.setShader(null);
        }
    }

    private void underground(Canvas c){
        rect(c,0,0,1000,500,0xff282d2a);
        arch(c,56,28,944,468,0xff3d4940);
        arch(c,87,46,913,459,0xff344139);
        for(int i=0;i<9;i++){
            float y=62+i*43;
            for(int k=0;k<8;k++){
                float x=26+k*132+(i%2)*48;
                round(c,x,y,Math.min(x+117,1000),y+36,7,0xff465046);
            }
        }
        arch(c,110,56,890,441,0xff313d35);
        poly(c,0xff202d28,0,422,210,397,790,397,1000,422,1000,500,0,500);
        oval(c,64,382,702,485,0xff384b3c);
        oval(c,115,396,640,467,0xff485c45);
        for(int i=0;i<8;i++){
            float x=38+i*133,y=450+(i%3)*11;
            oval(c,x,y,x+15,y+7,0xff698568);
            line(c,x+7,y+3,x+4,y-8,2,0xff78916d);
        }
        rect(c,0,0,1000,13,0xff594a3a);
        rect(c,0,13,1000,17,0xff867051);
    }
    private void pave(Canvas c){
        poly(c,SHADE,0,426,345,284,655,284,1000,426,1000,500,0,500);
        poly(c,STONE,0,437,348,294,652,294,1000,437,1000,500,0,500);
        rect(c,0,370,1000,414,STONE);
        // Perspective joints are clipped to the paving; no lines through the grass.
        int saved=c.save();
        path.rewind();path.moveTo(0,437);path.lineTo(348,294);path.lineTo(652,294);
        path.lineTo(1000,437);path.lineTo(1000,500);path.lineTo(0,500);path.close();c.clipPath(path);
        for(int i=0;i<=12;i++)line(c,500+(i-6)*25,294,(i-1)*100,500,1.3f,0xffb3a78e);
        for(int i=0;i<7;i++){
            float y=306+i*i*5;
            if(y<500)line(c,0,y,1000,y,1.2f,0xffb3a78e);
        }
        c.restoreToCount(saved);
        rect(c,0,413,1000,416,0xffbaa98b);
    }
    private void facade(Canvas c,float l,float t,float r,float b,int roof,boolean organic,boolean right){
        oval(c,l-7,b-8,r+9,b+14,0x36616f60);
        rect(c,l,t,r,b,organic?0xffc9c7aa:0xffcfb69b);
        rect(c,r-20,t,r,b,organic?0xffa4b097:0xffb49980);
        rect(c,l,t,l+10,b,CREAM);rect(c,l,b-14,r,b,SHADE);
        poly(c,roof,l-14,t+5,(l+r)*.5f,t-48,r+14,t+5);
        poly(c,0x26ffffff,l-14,t+5,(l+r)*.5f,t-48,(l+r)*.5f,t+5);
        rect(c,l-10,t+5,r+10,t+11,0xff536c64);
        float mid=(l+r)*.5f;
        window(c,l+22,t+28,l+62,t+72,roof);
        window(c,r-72,t+28,r-32,t+72,roof);
        arch(c,mid-33,b-80,mid+33,b,CREAM);
        arch(c,mid-25,b-70,mid+25,b,0xff526d68);
        line(c,mid,b-63,mid,b-4,2,0xff82968a);
        oval(c,mid+13,b-35,mid+17,b-31,0xffd5bd85);
        for(int i=0;i<2;i++)rect(c,l-4,b+i*4,r+4,b+4+i*4,STONE);
        // Small fabric emblem, clear of the wall-mounted interactive plaque.
        float flag=right?r-24:l+18;
        poly(c,roof,flag-9,t+88,flag+9,t+88,flag+9,t+128,flag,t+135,flag-9,t+128);
        line(c,flag-4,t+106,flag+4,t+106,2,CREAM);
        line(c,flag,t+102,flag,t+111,2,CREAM);
        if(organic){
            for(int i=0;i<8;i++){
                float x=l+8+(float)Math.sin(i*1.6f)*8,y=t+13+i*19;
                oval(c,x-10,y-6,x+12,y+7,0xff71936e);
            }
        }else{
            for(int i=0;i<4;i++)rect(c,l+76,t+105+i*14,r-76,t+107+i*14,0xffb39d85);
        }
    }
    private void window(Canvas c,float l,float t,float r,float b,int roof){
        rect(c,l-4,t-4,r+4,b+4,CREAM);rect(c,l,t,r,b,0xff75979b);
        poly(c,0x32ffffff,l,t,r,t,l,b);
        float mid=(l+r)*.5f;
        line(c,mid,t,mid,b,2.4f,roof);line(c,l,(t+b)*.5f,r,(t+b)*.5f,2.4f,roof);
        rect(c,l-6,b,r+6,b+4,SHADE);
    }
    private void library(Canvas c){
        rect(c,320,99,680,307,0xffc2b9a2);
        poly(c,BLUE,301,100,500,49,699,100);
        rect(c,313,101,687,112,CREAM);
        for(int i=0;i<4;i++){
            float x=333+i*105;
            rect(c,x,113,x+16,307,CREAM);rect(c,x+12,113,x+17,307,STONE);
        }
        arch(c,420,151,580,307,0xff647d7d);
        rect(c,309,304,691,313,SHADE);
    }
    private void tree(Canvas c,float x,float y,float scale,boolean organic){
        int saved=c.save();c.translate(x,y);c.scale(scale,scale);
        oval(c,-43,-6,51,13,0x30617159);
        round(c,-9,-92,9,0,5,0xff8d775f);
        line(c,0,-58,-23,-87,6,0xff8d775f);line(c,1,-57,20,-90,6,0xff8d775f);
        if(organic){
            oval(c,-58,-154,12,-70,0xff6d8d71);
            oval(c,-12,-166,57,-79,0xff6d8d71);
            oval(c,-46,-158,29,-91,0xff91ad7c);
            oval(c,-6,-159,43,-109,0xffa0b88b);
        }else{
            round(c,-47,-146,47,-77,23,0xff789270);
            round(c,-36,-153,33,-99,19,0xff94aa7e);
        }
        c.restoreToCount(saved);
    }
    private void flowers(Canvas c,float x,float y,boolean organic){
        int tint=organic?0xff75916d:0xff89956f;
        oval(c,x-22,y-20,x+25,y+4,tint);
        oval(c,x-8,y-28,x+17,y-5,0xff8ca47c);
        for(int i=0;i<3;i++){
            float a=x-12+i*11,b=y-10-(i%2)*8;
            oval(c,a-3,b-3,a+3,b+3,0xfff1e6d0);
            oval(c,a-1,b-1,a+1,b+1,0xffd5ad61);
        }
    }
    private void hedge(Canvas c,float x,float y,float w){
        round(c,x,y-35,x+w,y,9,0xff71876b);
        round(c,x+4,y-35,x+w-4,y-17,8,0xff8da07a);
        rect(c,x-3,y,x+w+3,y+4,STONE);
    }
    private void lamp(Canvas c,float x,float y){
        oval(c,x-12,y-2,x+16,y+5,0x38616f60);
        round(c,x-4,y-77,x+4,y,2,0xff626d60);
        round(c,x-12,y-91,x+12,y-66,4,0xff626d60);
        round(c,x-8,y-87,x+8,y-70,3,0xfff2d69a);
        poly(c,0xff626d60,x-15,y-91,x,y-103,x+15,y-91);
    }
    private void fountain(Canvas c,float x,float y){
        oval(c,x-142,y-17,x+142,y+56,0x40647163);
        oval(c,x-132,y-27,x+132,y+45,SHADE);
        oval(c,x-132,y-36,x+132,y+32,CREAM);
        oval(c,x-115,y-27,x+115,y+23,0xff6a9699);
        oval(c,x-90,y-20,x+90,y+15,0xff91c0bc);
        oval(c,x-38,y-8,x+38,y+7,0xffa9d0c8);
        oval(c,x-13,y-17,x+13,y+1,STONE);
    }
}
