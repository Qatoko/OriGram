package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** Living illustration: local animation and damage only, never progression. */
final class FvsUnitPreview extends View {
    private final FvsUnitArt art=new FvsUnitArt();
    private final FvsBookIllustration illustration=new FvsBookIllustration();
    private final FvsUnit unit;
    private final FvsUnit.Role role;
    private final boolean exhibit;
    private long previous;
    private float time,nextAction,reviveIn;
    private int plainHits;
    private boolean dead;
    private boolean frameQueued;
    private final Runnable frame=()->{frameQueued=false;if(canAnimate())invalidate();};
    boolean isPartLost(int part){return damage.lost(part);}
    private boolean canAnimate(){return isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus()&&(exhibit||motion.clip()!=FvsMotion.Clip.DEATH||motion.progress()<1);}
    private void stopClock(){if(frame!=null)removeCallbacks(frame);frameQueued=false;previous=0;}
    private void wake(){stopClock();if(isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE)invalidate();}
    private final FvsMotion motion=new FvsMotion();
    private final FvsDamage damage;
    int partCount(){return damage.count();}
    String partKey(int part){return unit.key(damage.stage(part).suffix);}
    void detach(int part){if(damage.detach(part)){play(FvsMotion.Clip.HIT);}}
    void repair(){damage.reset();dead=false;plainHits=0;reviveIn=0;nextAction=time+2.6f;play(role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE);}
    void play(FvsMotion.Clip clip){motion.play(clip);wake();}
    FvsUnitPreview(Context context,FvsUnit unit,FvsUnit.Role role){this(context,unit,role,false);}
    FvsUnitPreview(Context context,FvsUnit unit,FvsUnit.Role role,boolean exhibit){
        super(context);this.unit=unit;this.role=role;this.exhibit=exhibit;damage=new FvsDamage(unit,role);
        motion.play(role==FvsUnit.Role.ATTACK?FvsMotion.Clip.MOVE:FvsMotion.Clip.IDLE);
        nextAction=role==FvsUnit.Role.ATTACK?2.8f:1.9f;
        if(exhibit){
            setClickable(true);setFocusable(true);
            setContentDescription(org.telegram.messenger.OriGramSettingsStrings.ogText(unit.key("name"))+" · "+
                    org.telegram.messenger.OriGramSettingsStrings.ogText(role==FvsUnit.Role.ATTACK?"fvs_attack":"fvs_defense"));
            setOnClickListener(v->damageTap());
        }else setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void damageTap(){
        if(dead){if(motion.progress()>=1)repair();return;}
        int next=-1;float highest=-1;
        for(int i=0;i<damage.count();i++)if(!damage.lost(i)&&damage.stage(i).threshold>highest){
            highest=damage.stage(i).threshold;next=i;
        }
        nextAction=time+2.2f;
        if(next>=0){detach(next);return;}
        if(damage.count()==0&&++plainHits<3){play(FvsMotion.Clip.HIT);return;}
        dead=true;reviveIn=FvsMotion.Clip.DEATH.duration+1.6f;play(FvsMotion.Clip.DEATH);
    }
    private void advance(float dt){
        time+=dt;motion.step(dt);damage.step(dt);
        if(!exhibit)return;
        if(dead){reviveIn-=dt;if(reviveIn<=0)repair();return;}
        FvsMotion.Clip clip=motion.clip();
        if(clip==FvsMotion.Clip.HIT||clip==FvsMotion.Clip.ACTION)return;
        if(time>=nextAction){
            play(FvsMotion.Clip.ACTION);
            nextAction=time+3.1f+(float)(Math.sin(time*.7f+unit.ordinal())*.65f);
        }else if(role==FvsUnit.Role.ATTACK&&clip==FvsMotion.Clip.IDLE){
            motion.play(FvsMotion.Clip.MOVE);
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float w=getWidth(),h=getHeight();
        if(w<12||h<12)return;
        long now=android.os.SystemClock.uptimeMillis();
        if(canAnimate()){
            if(previous!=0){float dt=Math.min(.05f,(now-previous)/1000f);advance(dt);}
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
