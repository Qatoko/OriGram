package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The battle is another courtyard of the same world. Scenery does not participate
 * in hit testing, lane layout, movement, or any of the surface rules. */
final class FvsBattlefieldArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    private void rect(Canvas c,int tint,float x,float y,float r,float b){
        p.setColor(tint);p.setStyle(Paint.Style.FILL);c.drawRect(x,y,r,b,p);
    }
    private void round(Canvas c,int tint,float x,float y,float r,float b,float radius){
        p.setColor(tint);p.setStyle(Paint.Style.FILL);c.drawRoundRect(x,y,r,b,radius,radius,p);
    }
    private void oval(Canvas c,int tint,float x,float y,float r,float b){
        p.setColor(tint);p.setStyle(Paint.Style.FILL);c.drawOval(x,y,r,b,p);
    }
    private void line(Canvas c,int tint,float x,float y,float r,float b,float stroke){
        p.setColor(tint);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,r,b,p);
    }
    private void polygon(Canvas c,int tint,float... xy){
        q.rewind();q.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)q.lineTo(xy[i],xy[i+1]);
        q.close();p.setColor(tint);p.setStyle(Paint.Style.FILL);c.drawPath(q,p);
    }
    private static int climate(FvsEnvironment.Mode mode,int color){
        switch(mode){
            case FOG:return FvsUi.mix(color,0xff899b9d,.19f);
            case SNOW:return FvsUi.mix(color,0xffa4bdc9,.28f);
            case AUTUMN:return FvsUi.mix(color,0xffa27a53,.20f);
            case WATER:return FvsUi.mix(color,0xff4b8190,.16f);
            case AIR:return FvsUi.mix(color,0xff809fb7,.32f);
            default:return color;
        }
    }
    private static int tone(FvsEnvironment.Mode mode,int day,int night){
        return climate(mode,mode==FvsEnvironment.Mode.NIGHT?night:day);
    }
    void surroundings(Canvas c,FvsTrial trial,int w,int h,float top,float bottom){
        FvsEnvironment.Mode mode=trial.environment.active;
        boolean safety=trial.defenders==FvsUnit.Faction.SAFETY;
        int sky=tone(mode,0xffa4bdc0,0xff273746);
        int haze=tone(mode,0xffc1c8b3,0xff344752);
        int wall=tone(mode,safety?0xffb49c83:0xffb1b8a0,0xff48544f);
        int roof=tone(mode,safety?0xff886f5e:0xff547c6b,0xff384c51);
        int shade=tone(mode,0xff7b8174,0xff293a41);
        int glass=tone(mode,0xff718f91,0xff8e8067);
        int stone=tone(mode,0xffbcb096,0xff5d6765);
        int plants=tone(mode,safety?0xff80906d:0xff789576,0xff3d594e);
        float u=Math.max(.5f,Math.min(w/680f,h/340f));
        rect(c,sky,0,0,w,h);
        // Keep the entire skyline inside the existing shallow, noninteractive strip.
        int saved=c.save();c.clipRect(0,0,w,top);
        rect(c,haze,0,top*.48f,w,top);
        float segment=w/9f;
        for(int i=0;i<9;i++){
            float l=i*segment,r=l+segment*.88f,t=top*(.04f+(i*3%5)*.045f);
            rect(c,FvsUi.mix(sky,roof,.36f),l,t,r,top*.75f);
            if(i%3==0)rect(c,FvsUi.mix(sky,roof,.25f),l+segment*.2f,t-top*.045f,r-segment*.2f,t);
        }
        float base=top*.83f;
        int count=Math.max(4,Math.min(11,Math.round(w/(100*u))));
        float section=w/(float)count;
        for(int i=0;i<count;i++){
            float l=i*section+section*.04f,r=l+section*.92f,x=(l+r)*.5f;
            float rt=top*(.22f+(safety?0:(i%3)*.035f));
            int facade=FvsUi.mix(wall,shade,(i%3)*.045f);
            rect(c,facade,l,rt,r,base);
            rect(c,FvsUi.mix(facade,shade,.24f),r-section*.06f,rt,r,base);
            if(safety){
                rect(c,roof,l-section*.018f,rt-top*.045f,r+section*.018f,rt+top*.05f);
                rect(c,FvsUi.mix(roof,stone,.24f),l,rt+top*.05f,r,rt+top*.075f);
            }else{
                polygon(c,roof,l-section*.025f,rt,x,rt-top*.17f,r+section*.025f,rt);
                polygon(c,0x24ffffff,l,rt,x,rt-top*.17f,x,rt);
            }
            float yt=rt+top*.13f,yb=base-top*.09f;
            if(yb>yt){
                if(safety){
                    float a=section*.21f;
                    rect(c,shade,x-a,yt,x+a,yb);
                    rect(c,glass,x-a+section*.025f,yt+top*.025f,x+a-section*.025f,yb-top*.025f);
                    for(int j=-1;j<=1;j++)line(c,shade,x+j*a*.49f,yt,x+j*a*.49f,yb,Math.max(.7f,u*.75f));
                }else{
                    for(int j=-1;j<=1;j+=2){
                        float xx=x+j*section*.19f,a=section*.115f;
                        round(c,stone,xx-a-section*.025f,yt-top*.03f,xx+a+section*.025f,yb+top*.025f,top*.03f);
                        round(c,glass,xx-a,yt,xx+a,yb,top*.028f);
                        line(c,shade,xx,yt,xx,yb,Math.max(.7f,u*.65f));
                    }
                }
            }
            if(i%2==0){
                float xx=r-section*.09f;
                if(safety)round(c,plants,xx-section*.09f,base-top*.21f,xx+section*.09f,base,top*.035f);
                else{
                    line(c,shade,xx,base-top*.19f,xx,base,Math.max(.8f,u));
                    oval(c,plants,xx-section*.105f,base-top*.31f,xx+section*.105f,base-top*.09f);
                    oval(c,FvsUi.mix(plants,wall,.18f),xx-section*.07f,base-top*.34f,xx+section*.06f,base-top*.16f);
                }
            }
        }
        rect(c,stone,0,base,w,top);
        rect(c,FvsUi.mix(stone,shade,.35f),0,top-Math.max(1,1.3f*u),w,top);
        c.restoreToCount(saved);
        // Matching planted foreground strip: details never cover the playable area.
        saved=c.save();c.clipRect(0,bottom,w,h);
        rect(c,plants,0,bottom,w,h);
        rect(c,stone,0,bottom,w,Math.min(h,bottom+2*u));
        float size=Math.min(11*u,(h-bottom)*.40f);
        for(int i=0;i<7&&size>0;i++){
            float x=w*(i+.5f)/7f,y=bottom+(h-bottom)*.67f;
            if(safety){
                round(c,FvsUi.mix(plants,shade,.25f),x-size*1.6f,y-size*.5f,x+size*1.6f,y+size*.5f,size*.25f);
                rect(c,FvsUi.mix(plants,stone,.18f),x-size*1.4f,y-size*.5f,x+size*1.4f,y-size*.2f);
            }else{
                oval(c,FvsUi.mix(plants,shade,.15f),x-size*1.6f,y-size,x+size*.2f,y+size);
                oval(c,FvsUi.mix(plants,stone,.16f),x-size*.3f,y-size*.9f,x+size*1.6f,y+size);
                oval(c,stone,x-size*.12f,y-size*.25f,x+size*.12f,y-size*.01f);
            }
        }
        c.restoreToCount(saved);
    }
    void lane(Canvas c,FvsTrial trial,int w,float top,float bottom,int lane){
        FvsEnvironment.Mode mode=trial.environment.active;
        boolean safety=trial.defenders==FvsUnit.Faction.SAFETY;
        float h=bottom-top;
        // Low-chroma surfaces maintain contrast with both teams' unit art.
        int grass=tone(mode,lane%2==0?0xff7c9176:0xff83977b,lane%2==0?0xff465e54:0xff4c655b);
        int stone=tone(mode,lane%2==0?0xffa49b88:0xffaaa08b,lane%2==0?0xff566065:0xff5c6669);
        int ground=safety?stone:grass;
        int edge=FvsUi.mix(ground,0xff313e3e,.25f);
        int light=FvsUi.mix(ground,0xfff0e2bf,.17f);
        float e=Math.max(1,h*.027f),cell=w/(float)FvsTrial.COLS;
        rect(c,ground,0,top,w,bottom);
        // A readable continuous horizontal strip; restrained markings near its borders.
        rect(c,light,0,top,w,top+e);
        rect(c,edge,0,bottom-e,w,bottom);
        if(safety){
            int seam=FvsUi.mix(ground,edge,.25f);
            for(int i=1;i<FvsTrial.COLS;i++){
                float x=i*cell;
                line(c,seam,x,top+e,x,top+h*.13f,Math.max(.7f,e*.6f));
                line(c,seam,x,bottom-h*.13f,x,bottom-e,Math.max(.7f,e*.6f));
            }
            line(c,FvsUi.mix(ground,light,.4f),0,top+h*.15f,w,top+h*.15f,Math.max(.7f,e*.5f));
        }else{
            float curb=h*.075f;
            int path=FvsUi.mix(ground,stone,.55f);
            rect(c,path,0,top+e,w,top+curb);
            int tuft=FvsUi.mix(ground,edge,.32f);
            for(int i=0;i<FvsTrial.COLS;i++){
                float x=(i+.28f+((i+lane)%3)*.16f)*cell,y=bottom-h*.13f;
                line(c,tuft,x,y,x-cell*.035f,y-h*.055f,Math.max(.7f,e*.5f));
                line(c,tuft,x,y,x+cell*.04f,y-h*.045f,Math.max(.7f,e*.5f));
            }
        }
    }
    void endpoints(Canvas c,FvsTrial trial,int w,float top,float bottom,float cell){
        float h=(bottom-top)/FvsTrial.LANES;
        int left=FvsUi.accent(trial.defenders),right=FvsUi.accent(trial.attackers());
        FvsEnvironment.Mode mode=trial.environment.active;
        int stone=tone(mode,0xffb1a68d,0xff566468);
        float width=Math.max(2,cell*.12f);
        // Side markers resemble short gate pillars. Never extend across a placement cell.
        for(int i=0;i<FvsTrial.LANES;i++){
            float y=top+(i+.5f)*h,a=y-h*.28f,b=y+h*.28f;
            round(c,FvsUi.mix(FvsUi.BG,stone,.68f),0,a,width,b,width*.35f);
            round(c,FvsUi.mix(FvsUi.BG,stone,.68f),w-width,a,w,b,width*.35f);
            rect(c,FvsUi.mix(FvsUi.BG,left,.73f),0,y-h*.12f,width,y+h*.12f);
            rect(c,FvsUi.mix(FvsUi.BG,right,.73f),w-width,y-h*.12f,w,y+h*.12f);
        }
    }
}
