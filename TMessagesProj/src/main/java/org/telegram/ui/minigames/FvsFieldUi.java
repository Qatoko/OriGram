package org.telegram.ui.minigames;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Draws the network layer around the playable scene. All positions share its hit-test grid. */
final class FvsFieldUi {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q=new Path();
    void rails(Canvas c,FvsTrial trial,int w,int h,float top,float bottom,float cell){
        float band=Math.max(2,Math.min(top,h-bottom)),lane=(bottom-top)/FvsTrial.LANES;
        int left=FvsUi.accent(trial.defenders),right=FvsUi.accent(trial.attackers());
        p.setStyle(Paint.Style.FILL);p.setColor(0xe41b292e);
        c.drawRect(0,0,w,band,p);c.drawRect(0,h-band,w,h,p);
        p.setColor(FvsUi.mix(FvsUi.BG,left,.72f));c.drawRect(0,band-1,w*.5f,band,p);
        p.setColor(FvsUi.mix(FvsUi.BG,right,.72f));c.drawRect(w*.5f,band-1,w,band,p);
        for(int i=0;i<FvsTrial.COLS;i++){
            float x=(i+.5f)*cell;
            p.setColor(0xff71858b);c.drawRect(x-1,h-band,x+1,h-band+band*.45f,p);
        }
        for(int r=0;r<FvsTrial.LANES;r++){
            float y=top+(r+.5f)*lane;
            edge(c,cell*.12f,y,Math.min(cell*.085f,lane*.08f),left,true);
            edge(c,w-cell*.12f,y,Math.min(cell*.085f,lane*.08f),right,false);
        }
    }
    private void edge(Canvas c,float x,float y,float s,int tint,boolean left){
        float dir=left?1:-1;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,s*.35f));p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(tint);c.drawLine(x-dir*s,y-s,x+dir*s,y,p);c.drawLine(x+dir*s,y,x-dir*s,y+s,p);p.setStyle(Paint.Style.FILL);
    }
    void cell(Canvas c,float x,float y,float w,float h,int tint,boolean active){
        float hw=w*.44f,hh=h*.40f,cut=Math.min(hw,hh)*.24f;
        FvsUi.outline(q,x-hw,y-hh,x+hw,y+hh,cut);
        p.setStyle(Paint.Style.FILL);p.setColor((active?0x55:0x15)<<24|(tint&0xffffff));c.drawPath(q,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,h*(active?.032f:.014f)));
        p.setColor((active?0xee:0x71)<<24|(tint&0xffffff));c.drawPath(q,p);p.setStyle(Paint.Style.FILL);
    }
    void lane(Canvas c,float y,float width,float height,int tint,boolean active){
        p.setStyle(Paint.Style.FILL);p.setColor((active?0x30:0x10)<<24|(tint&0xffffff));
        c.drawRect(0,y-height*.45f,width,y+height*.45f,p);
        p.setColor((active?0xdd:0x65)<<24|(tint&0xffffff));
        float thickness=Math.max(1,height*.025f);
        c.drawRect(0,y-height*.45f,width,y-height*.45f+thickness,p);
        c.drawRect(0,y+height*.45f-thickness,width,y+height*.45f,p);
    }
}
