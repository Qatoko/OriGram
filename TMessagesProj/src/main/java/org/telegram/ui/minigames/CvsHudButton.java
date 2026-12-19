package org.telegram.ui.minigames;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.Button;

/** Shared game controls, independent of system glyphs and font metrics. */
final class CvsHudButton extends Button {
    enum Icon { BACK, MUSIC, PAUSE, PLAY, ERASE, REROLL, LOCK, SETTINGS }
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private Icon icon;
    CvsHudButton(Context context,Icon icon){
        super(context);this.icon=icon;
        setBackground(null);setStateListAnimator(null);
        setMinWidth(0);setMinHeight(0);setMinimumWidth(0);setMinimumHeight(0);
        setPadding(0,0,0,0);setFocusable(true);setClickable(true);
    }
    void setIcon(Icon value){if(icon!=value){icon=value;invalidate();}}
    static void styleText(Button button){
        button.setBackground(CvsGameUi.surface(button.getContext(),0xff26373b,0xff3d5357,12,true));
        button.setAllCaps(false);button.setTextColor(0xffe6edf0);
        button.setStateListAnimator(null);button.setGravity(Gravity.CENTER);
    }
    private void line(Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
    private void poly(Canvas c,float... xy){
        path.rewind();path.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        c.drawPath(path,p);
    }
    @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
    @Override protected void onDraw(Canvas c){
        float d=getResources().getDisplayMetrics().density;
        float w=getWidth(),h=getHeight(),inset=2*d;
        if(w<=2*inset||h<=2*inset)return;
        float radius=Math.min(11*d,(h-2*inset)*.5f);
        boolean active=isSelected(),pressed=isPressed();
        p.setStyle(Paint.Style.FILL);p.setColor(pressed?0xff34494c:active?0xff2e4943:0xff253439);
        c.drawRoundRect(inset,inset,w-inset,h-inset,radius,radius,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d);p.setColor(active?0xff80cbb2:0xff3c5156);
        c.drawRoundRect(inset+.5f*d,inset+.5f*d,w-inset-.5f*d,h-inset-.5f*d,radius,radius,p);
        if(isFocused()){p.setColor(0xff80cbb2);c.drawRoundRect(inset+2*d,inset+2*d,w-inset-2*d,h-inset-2*d,radius,radius,p);}
        float s=Math.min(22*d,Math.min(w,h)-10*d)/24f;
        if(s<=0)return;
        int save=c.save();c.translate((w-24*s)*.5f,(h-24*s)*.5f);c.scale(s,s);
        p.setColor(active?0xffa5e5ce:0xffdce9e9);p.setAlpha(isEnabled()?255:100);
        p.setStrokeWidth(1.9f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);
        if(icon!=null)switch(icon){
            case BACK: poly(c,14,5,7,12,14,19);line(c,7,12,20,12);break;
            case MUSIC:
                poly(c,9,17,9,5,20,3,20,15);
                line(c,9,9,20,7);
                p.setStyle(Paint.Style.FILL);c.drawOval(3,15,10,20,p);c.drawOval(14,13,21,18,p);break;
            case SETTINGS:
                c.drawCircle(12,12,3.2f,p);path.rewind();
                for(int i=0;i<32;i++){double angle=i*Math.PI/16;float toothRadius=i%4==0||i%4==3?8.2f:10.4f;float x=12+toothRadius*(float)Math.cos(angle),y=12+toothRadius*(float)Math.sin(angle);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
                path.close();c.drawPath(path,p);break;
            case PAUSE:
                p.setStyle(Paint.Style.FILL);c.drawRoundRect(6,4,10,20,1,1,p);c.drawRoundRect(14,4,18,20,1,1,p);break;
            case PLAY:
                p.setStyle(Paint.Style.FILL);path.rewind();path.moveTo(7,4);path.lineTo(20,12);path.lineTo(7,20);path.close();c.drawPath(path,p);break;
            case ERASE:
                poly(c,3,14,13,4,21,12,13,20,9,20,3,14);
                line(c,8,9,16,17);line(c,13,20,21,20);break;
            case LOCK:
                c.drawRoundRect(5,10,19,21,2,2,p);c.drawArc(8,3,16,14,180,180,false,p);
                line(c,8,8,8,10);line(c,16,8,16,10);line(c,12,14,12,17);break;
            case REROLL:
                c.drawArc(4,4,20,20,-72,300,false,p);
                poly(c,20,3,20,9,14,9);break;
        }
        c.restoreToCount(save);
    }
}
