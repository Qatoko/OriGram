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
    private final boolean exhibit;
    private long previous;
    private float time;
    private boolean frameQueued;
    private final Runnable frame=()->{frameQueued=false;if(canAnimate())invalidate();};
    boolean isPartLost(int part){return damage.lost(part);}
    private boolean canAnimate(){return isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus()&&(motion.clip()!=FvsMotion.Clip.DEATH||motion.progress()<1);}
    private void stopClock(){if(frame!=null)removeCallbacks(frame);frameQueued=false;previous=0;}
    private void wake(){stopClock();if(isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE)invalidate();}
    private final FvsMotion motion=new FvsMotion();
    private final FvsDamage damage=new FvsDamage();
    void detach(int part){if(damage.detach(part)){play(FvsMotion.Clip.HIT);}}
    void repair(){damage.reset();play(role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE);}
    void play(FvsMotion.Clip clip){motion.play(clip);wake();}
    FvsUnitPreview(Context context,FvsUnit unit,FvsUnit.Role role){this(context,unit,role,false);}
    FvsUnitPreview(Context context,FvsUnit unit,FvsUnit.Role role,boolean exhibit){
        super(context);this.unit=unit;this.role=role;this.exhibit=exhibit;
        motion.play(role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=getWidth(),h=getHeight(),s=Math.min(w/174f,h/150f);
        if(s<=0)return;
        long now=android.os.SystemClock.uptimeMillis();
        if(canAnimate()){
            if(previous!=0){float dt=Math.min(.05f,(now-previous)/1000f);time+=dt;motion.step(dt);damage.step(dt);}
            previous=now;
        }else previous=0;
        float ground=exhibit?h*.97f:h*.92f;
        int tint=FvsUi.accent(unit.faction);if(!exhibit){p.setColor(FvsUi.BG);c.drawRoundRect(0,0,w,h,8*s,8*s,p);}
        p.setColor(exhibit?0x60504031:FvsUi.mix(FvsUi.BG,tint,.16f));c.drawOval(w*.12f,ground-13*s,w*.88f,ground+6*s,p);
        float r=Math.min(w*.37f,h*.42f),x=w*.5f,y=h*.48f;
        if(!exhibit){
            p.setColor(FvsUi.mix(FvsUi.BG,tint,.09f));
            if(unit.faction==FvsUnit.Faction.FREEDOM)c.drawCircle(x,y,r,p);
            else c.drawRoundRect(x-r,y-r,x+r,y+r,r*.12f,r*.12f,p);
        }
        p.setColor(FvsUi.mix(FvsUi.BG,tint,.32f));p.setStrokeWidth(Math.max(1,s*.65f));
        c.drawLine(w*.19f,ground,w*.81f,ground,p);
        art.drawMotion(c,unit,role,w*.5f,ground,s,time,motion,damage,true);
        if(canAnimate()&&!frameQueued){frameQueued=true;postDelayed(frame,33);}
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();wake();}
    @Override protected void onDetachedFromWindow(){stopClock();super.onDetachedFromWindow();}
    @Override protected void onVisibilityChanged(View changedView,int visibility){super.onVisibilityChanged(changedView,visibility);if(frame!=null)wake();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(frame!=null)wake();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);wake();}
}
