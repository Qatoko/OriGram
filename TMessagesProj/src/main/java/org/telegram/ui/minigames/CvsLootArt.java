package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** The currency layer has no touch targets. Both scenes project the death position before flight. */
final class CvsLootArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int shown=-1;
    private String digits="";
    private void icon(Canvas c,boolean eye){
        if(eye){
            p.setColor(0xff24303c);c.drawCircle(0,0,10,p);
            p.setColor(0xfffcf8f2);c.drawCircle(0,0,9,p);
            p.setColor(0xff80cbb2);c.drawCircle(1,-.5f,6.1f,p);
            p.setColor(0xff202638);c.drawCircle(1,-.5f,3.8f,p);
            p.setColor(0xffffffff);c.drawCircle(-1,-3,1.9f,p);
        }else{
            c.rotate(18);
            p.setColor(0xfff7e4bf);c.drawRoundRect(-3,-11,3,-7,1,1,p);
            p.setColor(0xff25313a);c.drawRoundRect(-7,-9,7,11,3,3,p);
            p.setColor(0xffffce7b);c.drawRoundRect(-5.6f,-8,5.6f,9.5f,2,2,p);
            p.setColor(0xff644833);c.drawRect(-5.6f,-2,5.6f,8,p);
            p.setColor(0xfffee4a9);c.drawRect(-3,2,3,3.6f,p);c.drawRect(-.8f,0,.8f,5.6f,p);
        }
    }
    static View wallet(Context context,CvsCampaignProgress progress){
        LinearLayout row=new LinearLayout(context);row.setGravity(Gravity.CENTER);
        View symbol=new View(context){
            final CvsLootArt art=new CvsLootArt();
            @Override protected void onDraw(Canvas c){
                int save=c.save();c.translate(getWidth()*.5f,getHeight()*.5f);
                float s=getHeight()/30f;c.scale(s,s);
                art.icon(c,progress.campaign==CvsCampaign.BOTS);
                c.restoreToCount(save);
            }
        };
        int size=CvsGameUi.dp(context,32);
        row.addView(symbol,new LinearLayout.LayoutParams(size,size));
        TextView label=new TextView(context);label.setTextSize(18);label.setTextColor(0xfff0debb);
        label.setText(OriGramSettingsStrings.ogText(progress.campaign.walletTitle())+"  "+progress.balance);
        row.addView(label);return row;
    }
    void draw(Canvas c,CvsLoot loot,CvsBoardGeometry board,float width,float height,float fieldHeight){
        drawInternal(c,loot,board,width,height,fieldHeight,false);
    }
    void drawRaidHorizontal(Canvas c,CvsLoot loot,int width,int height){drawInternal(c,loot,null,width,0,height,true);}
    private void drawInternal(Canvas c,CvsLoot loot,CvsBoardGeometry board,float width,float height,float fieldHeight,boolean raidHorizontal){
        boolean eye=loot.campaign==CvsCampaign.BOTS;
        float unit=raidHorizontal?Math.min(width/420f,fieldHeight/300f):board!=null&&board.horizontal()?.8f:width/420f,cy=raidHorizontal?CvsRaidGeometry.band((int)fieldHeight)/2:board==null?height/2:board.waveY();
        if(shown!=loot.balance){shown=loot.balance;digits=Integer.toString(shown);}
        p.setTextSize(15);p.setTextAlign(Paint.Align.LEFT);
        float span=p.measureText(digits)*.5f+12;
        float center=width*(eye?.65f:.5f);
        float tx=center+(10-span)*unit;
        if(loot.flying())for(int i=0;i<loot.drops.length;i++){
            CvsLoot.Drop d=loot.drops[i];
            if(d.amount==0||d.age>=CvsLoot.FLIGHT)continue;
            float x=raidHorizontal?CvsRaidGeometry.x(d.col,(int)width):board==null?width*d.lane/5:board.x(d.col,d.lane);
            float y=raidHorizontal?CvsRaidGeometry.y(d.lane,(int)fieldHeight):board==null?height+fieldHeight*(1-(.5f+d.col)/11):board.y(d.col,d.lane);
            float side=(i%2==0?1:-1),t=Math.min(1,d.age/.84f);
            float b=t<.65f?t/.65f:(t-.65f)/.35f;
            float lift=4*b*(1-b)*(t<.65f?29:9);
            float fly=CvsSkeleton.ease((d.age-.84f)/(CvsLoot.FLIGHT-.84f));
            x+=unit*side*(eye?30:19)*t;
            y-=unit*(12+lift);
            int save=c.save();
            c.translate(CvsSkeleton.lerp(x,tx,fly),CvsSkeleton.lerp(y,cy,fly)-100*unit*fly*(1-fly));
            c.scale(unit,unit);c.rotate(side*t*(eye?220:70)*(1-fly));
            if(!eye&&t<.7f){
                p.setColor(0xffffdf8c);p.setStrokeWidth(1.7f);
                c.drawLine(10,-6,15,-9,p);c.drawLine(-10,2,-14,4,p);
            }
            icon(c,eye);c.restoreToCount(save);
        }
        int save=c.save();c.translate(center,cy);
        float s=unit*(1+.14f*(float)Math.sin(loot.pulse*Math.PI));c.scale(s,s);
        p.setColor(0xec1b262f);c.drawRoundRect(-span-8,-13,span+8,13,13,13,p);
        p.setColor(0xfff5e4ca);c.drawText(digits,24-span,5,p);
        c.translate(10-span,0);icon(c,eye);c.restoreToCount(save);
    }
}
