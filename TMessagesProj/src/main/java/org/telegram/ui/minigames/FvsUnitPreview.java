package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Independent, non-interactive preview. No simulation or progression mutation. */
final class FvsUnitPreview extends View {
    private final FvsUnitArt art=new FvsUnitArt();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final FvsUnit unit;
    private final FvsUnit.Role role;
    private long previous;
    private float time;
    private final FvsMotion motion=new FvsMotion();
    private final FvsDamage damage=new FvsDamage();
    void detach(int part){if(damage.detach(part)){play(FvsMotion.Clip.HIT);}}
    void repair(){damage.reset();play(role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE);}
    void play(FvsMotion.Clip clip){motion.play(clip);previous=0;time=0;invalidate();}
    FvsUnitPreview(Context context,FvsUnit unit,FvsUnit.Role role){
        super(context);this.unit=unit;this.role=role;
        motion.play(role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=getWidth(),h=getHeight(),s=Math.min(w/174f,h/150f);
        if(s<=0)return;
        long now=android.os.SystemClock.uptimeMillis();
        if(hasWindowFocus()&&isShown()){
            if(previous!=0){float dt=Math.min(.05f,(now-previous)/1000f);time+=dt;motion.step(dt);damage.step(dt);}
            previous=now;
        }else previous=0;
        float ground=h*.92f;
        int tint=FvsUi.accent(unit.faction);p.setColor(FvsUi.BG);c.drawRoundRect(0,0,w,h,8*s,8*s,p);
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.16f));c.drawOval(w*.12f,ground-13*s,w*.88f,ground+6*s,p);
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.20f));p.setStrokeWidth(Math.max(1,s*.6f));
        for(int i=1;i<5;i++)c.drawLine(w*.08f,h*i*.18f,w*.92f,h*i*.18f,p);
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.6f));c.drawRect(w*.08f,ground,w*.92f,ground+1.2f*s,p);
        art.draw(c,unit,role,w*.5f,ground,s,time,motion.clip(),motion.progress(),damage);
        if(hasWindowFocus()&&isShown()&&isAttachedToWindow()&&(motion.clip()!=FvsMotion.Clip.DEATH||motion.progress()<1))postInvalidateDelayed(33);
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);previous=0;if(focused)invalidate();}
}
