package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** Independent, non-interactive preview. No simulation or progression mutation. */
final class FvsUnitPreview extends View {
    private final FvsUnitArt art=new FvsUnitArt();
    private final FvsBookIllustration illustration=new FvsBookIllustration();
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
    private final FvsDamage damage;
    int partCount(){return damage.count();}
    String partKey(int part){return unit.key(damage.stage(part).suffix);}
    void detach(int part){if(damage.detach(part)){play(FvsMotion.Clip.HIT);}}
    void repair(){damage.reset();play(role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE);}
    void play(FvsMotion.Clip clip){motion.play(clip);wake();}
    FvsUnitPreview(Context context,FvsUnit unit,FvsUnit.Role role){this(context,unit,role,false);}
    FvsUnitPreview(Context context,FvsUnit unit,FvsUnit.Role role,boolean exhibit){
        super(context);this.unit=unit;this.role=role;this.exhibit=exhibit;damage=new FvsDamage(unit,role);
        motion.play(role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=getWidth(),h=getHeight();
        if(w<12||h<12)return;
        long now=android.os.SystemClock.uptimeMillis();
        if(canAnimate()){
            if(previous!=0){float dt=Math.min(.05f,(now-previous)/1000f);time+=dt;motion.step(dt);damage.step(dt);}
            previous=now;
        }else previous=0;
        int saved=illustration.begin(c,w,h,unit,role,exhibit);
        try{
            if(illustration.scale>0)art.drawMotion(c,unit,role,illustration.x,illustration.ground,
                    illustration.scale,time,motion,damage,true);
        }finally{illustration.end(c,saved);}
        if(canAnimate()&&!frameQueued){frameQueued=true;postDelayed(frame,33);}
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();wake();}
    @Override protected void onDetachedFromWindow(){stopClock();super.onDetachedFromWindow();}
    @Override protected void onVisibilityChanged(View changedView,int visibility){super.onVisibilityChanged(changedView,visibility);if(frame!=null)wake();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(frame!=null)wake();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);wake();}
}
