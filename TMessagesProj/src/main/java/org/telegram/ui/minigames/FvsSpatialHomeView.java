package org.telegram.ui.minigames;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.OriGramSettingsStrings;

/** Four anchored scenes in one cross-shaped world. Native controls remain accessible. */
final class FvsSpatialHomeView extends FrameLayout {
    private final FvsWorldCamera camera;
    private final FvsCourtyardArt art=new FvsCourtyardArt();
    private final FrameLayout[] pages=new FrameLayout[FvsWorldCamera.Zone.values().length];
    private final FvsWorldPropLayer[] propLayers=new FvsWorldPropLayer[FvsWorldCamera.Zone.values().length];
    private final java.util.function.Consumer<FvsWorldCamera.Zone> changed;
    private final CvsAudio audio;
    private final FvsHaptics objectHaptics=new FvsHaptics();
    private CvsGuideView speaking;
    private FvsWorldCamera.Zone target;
    private ValueAnimator animator;
    private VelocityTracker velocity;
    private float downX,downY;
    private boolean dragging,tracking;
    private final int slop;
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}
    FvsSpatialHomeView(Context context,Runnable exit,Runnable settings,Runnable army,
            java.util.function.Consumer<CvsRoute> route,CvsAudio audio,int keys,int eyes,
            FvsWorldCamera.Zone initial,java.util.function.Consumer<FvsWorldCamera.Zone> changed){
        super(context);this.audio=audio;this.changed=changed;this.target=initial;
        camera=new FvsWorldCamera(initial);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setWillNotDraw(false);setClipChildren(true);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        for(FvsWorldCamera.Zone zone:FvsWorldCamera.Zone.values()){
            FrameLayout page=new FrameLayout(context);pages[zone.ordinal()]=page;
            addView(page,new FrameLayout.LayoutParams(-1,-1));
            FvsWorldPropLayer props=new FvsWorldPropLayer(context,zone,audio,objectHaptics);
            propLayers[zone.ordinal()]=props;
            page.addView(props,new FrameLayout.LayoutParams(-1,-1));
        }
        FrameLayout center=page(FvsWorldCamera.Zone.CENTER);
        header(center,text("fvs_title"),exit,settings,true);
        LinearLayout middle=new LinearLayout(context);middle.setGravity(Gravity.CENTER);middle.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(-1,-1);mp.topMargin=dp(92);mp.bottomMargin=dp(12);center.addView(middle,mp);
        LinearLayout left=column(middle,.23f);
        addAction(left,"‹  "+text("fvs_freedom"),FvsUi.FREEDOM,()->go(FvsWorldCamera.Zone.FREEDOM));
        LinearLayout residents=column(middle,.54f);
        LinearLayout heroes=new LinearLayout(context);heroes.setGravity(Gravity.CENTER);
        residents.addView(heroes,new LinearLayout.LayoutParams(-1,0,1));
        addHero(heroes,CvsCampaign.CHATS);addHero(heroes,CvsCampaign.BOTS);
        LinearLayout right=column(middle,.23f);
        addAction(right,text("fvs_safety")+"  ›",FvsUi.accent(CvsCampaign.BOTS),()->go(FvsWorldCamera.Zone.SAFETY));
        TextView almanac=action("↑  "+text("fvs_world_almanac"),FvsUi.FREEDOM,()->go(FvsWorldCamera.Zone.ALMANAC));
        FrameLayout.LayoutParams ap=new FrameLayout.LayoutParams(dp(152),dp(40),Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        ap.topMargin=dp(48);center.addView(almanac,ap);
        buildSide(FvsWorldCamera.Zone.FREEDOM,CvsCampaign.CHATS,route,keys,settings);
        buildSide(FvsWorldCamera.Zone.SAFETY,CvsCampaign.BOTS,route,eyes,settings);
        FrameLayout upper=page(FvsWorldCamera.Zone.ALMANAC);
        header(upper,text("fvs_world_almanac"),()->go(FvsWorldCamera.Zone.CENTER),settings,false);
        LinearLayout books=new LinearLayout(context);books.setOrientation(LinearLayout.VERTICAL);books.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(220),-1,Gravity.CENTER);bp.topMargin=dp(48);upper.addView(books,bp);
        addAction(books,text("fvs_army_catalog"),FvsUi.FREEDOM,army);
        addAction(books,"↓  "+text("fvs_world_courtyard"),FvsUi.FREEDOM,()->go(FvsWorldCamera.Zone.CENTER));
        // Foreground residents sit above the temporary portrait/control layer, with
        // small independent hit targets; their container itself does not consume taps.
        for(FvsWorldCamera.Zone zone:FvsWorldCamera.Zone.values()){
            page(zone).addView(new FvsResidentLayer(context,zone,audio,objectHaptics,propLayers[zone.ordinal()]),new FrameLayout.LayoutParams(-1,-1));
        }
        updatePages();
    }
    private FrameLayout page(FvsWorldCamera.Zone zone){return pages[zone.ordinal()];}
    private void header(FrameLayout page,String title,Runnable back,Runnable settings,boolean exit){
        LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(6),0,dp(6),0);
        row.setBackgroundColor(0xe92c4145);
        page.addView(row,new FrameLayout.LayoutParams(-1,dp(44),Gravity.TOP));
        CvsHudButton b=new CvsHudButton(getContext(),CvsHudButton.Icon.BACK);
        b.setContentDescription(text(exit?"minigames_exit":"fvs_world_courtyard"));b.setOnClickListener(v->back.run());row.addView(b,new LinearLayout.LayoutParams(dp(44),-1));
        TextView titleView=new TextView(getContext());titleView.setText(title);titleView.setTextColor(0xfff5f2e8);titleView.setTextSize(20);
        titleView.setGravity(Gravity.CENTER);titleView.setSingleLine(true);FvsUi.heading(titleView);
        row.addView(titleView,new LinearLayout.LayoutParams(0,-1,1));
        CvsHudButton gear=new CvsHudButton(getContext(),CvsHudButton.Icon.SETTINGS);
        gear.setContentDescription(text("cvs_audio_settings"));gear.setOnClickListener(v->settings.run());row.addView(gear,new LinearLayout.LayoutParams(dp(44),-1));
    }
    private LinearLayout column(LinearLayout parent,float weight){
        LinearLayout col=new LinearLayout(getContext());col.setOrientation(LinearLayout.VERTICAL);col.setGravity(Gravity.CENTER);
        col.setPadding(dp(4),dp(4),dp(4),dp(4));
        parent.addView(col,new LinearLayout.LayoutParams(0,-1,weight));return col;
    }
    private TextView action(String label,int tint,Runnable run){
        TextView button=new TextView(getContext());button.setGravity(Gravity.CENTER);button.setText(label);
        button.setTextSize(14);button.setTextColor(0xfff5f2e8);button.setPadding(dp(6),dp(3),dp(6),dp(3));
        button.setBackground(new FvsUi.Surface(getContext(),tint,true,true));
        button.setFocusable(true);button.setOnClickListener(v->run.run());return button;
    }
    private void addAction(LinearLayout parent,String label,int tint,Runnable run){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(42));lp.topMargin=dp(3);lp.bottomMargin=dp(3);
        parent.addView(action(label,tint,run),lp);
    }
    private void addHero(LinearLayout parent,CvsCampaign side){
        // Temporary Android portrait adapter; replace with exported authored assets.
        CvsGuideView hero=new CvsGuideView(getContext(),side);hero.setAnimated(true);
        hero.setContentDescription(text(side.guide));hero.setFocusable(true);
        hero.setOnClickListener(v->{
            if(speaking!=null&&speaking!=hero){speaking.setSpeaking(false);speaking.setPose(CvsGuideView.Pose.CALM);}
            CvsGuideView.Pose pose=side==CvsCampaign.CHATS?CvsGuideView.Pose.HAPPY:CvsGuideView.Pose.EXPLAIN;
            boolean playing=audio!=null&&audio.reactGuide(this,side,pose,text(side.guide)+"!",1250);
            speaking=hero;hero.react(pose,playing);
        });
        parent.addView(hero,new LinearLayout.LayoutParams(0,-1,1));
    }
    private void buildSide(FvsWorldCamera.Zone zone,CvsCampaign faction,java.util.function.Consumer<CvsRoute> route,int balance,Runnable settings){
        FrameLayout page=page(zone);
        int tint=FvsUi.accent(faction);
        header(page,text(faction==CvsCampaign.CHATS?"fvs_freedom":"fvs_safety"),()->go(FvsWorldCamera.Zone.CENTER),settings,false);
        LinearLayout paths=new LinearLayout(getContext());paths.setGravity(Gravity.CENTER);paths.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(220),-1,Gravity.CENTER);lp.topMargin=dp(47);page.addView(paths,lp);
        FvsCurrency currency=faction==CvsCampaign.CHATS?FvsCurrency.KEYS:FvsCurrency.EYES;
        paths.addView(new FvsWalletView(getContext(),currency,Integer.toString(balance)),new LinearLayout.LayoutParams(-1,dp(32)));
        for(CvsRoute r:CvsRoute.values())if(r.mentor==faction)addAction(paths,text(r.role()),tint,()->route.accept(r));
        addAction(paths,text("fvs_world_courtyard"),tint,()->go(FvsWorldCamera.Zone.CENTER));
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);updatePages();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        art.drawSky(c,w,h,camera.x,camera.y);
        for(FvsWorldCamera.Zone z:FvsWorldCamera.Zone.values()){
            float x=(z.x-camera.x)*w,y=(z.y-camera.y)*h;
            if(x>=w||x<=-w||y>=h||y<=-h)continue;
            int saved=c.save();c.translate(x,y);art.draw(c,z,w,h);c.restoreToCount(saved);
        }
    }
    private void updatePages(){
        int w=getWidth(),h=getHeight();
        for(FvsWorldCamera.Zone z:FvsWorldCamera.Zone.values()){
            FrameLayout p=page(z);float x=(z.x-camera.x)*w,y=(z.y-camera.y)*h;
            p.setTranslationX(x);p.setTranslationY(y);
            boolean visible=Math.abs(z.x-camera.x)<1f&&Math.abs(z.y-camera.y)<1f;
            int visibility=visible?VISIBLE:INVISIBLE;if(p.getVisibility()!=visibility)p.setVisibility(visibility);
            p.setImportantForAccessibility(visible&&z==target&&!dragging&&animator==null?
                    IMPORTANT_FOR_ACCESSIBILITY_AUTO:IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        invalidate();
    }
    private void stopAnimation(){if(animator!=null){ValueAnimator a=animator;animator=null;a.removeAllListeners();a.cancel();}}
    void go(FvsWorldCamera.Zone zone){
        stopAnimation();target=zone;changed.accept(zone);
        float x=camera.x,y=camera.y;
        if(Math.abs(x-zone.x)+Math.abs(y-zone.y)<.001f){camera.set(zone);updatePages();return;}
        ValueAnimator a=ValueAnimator.ofFloat(0,1);animator=a;a.setDuration(270);a.setInterpolator(new DecelerateInterpolator(1.5f));
        a.addUpdateListener(v->{camera.interpolate(x,y,zone,(float)v.getAnimatedValue());updatePages();});
        a.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator animation){
                if(animator!=a)return;animator=null;camera.set(zone);updatePages();
            }
        });a.start();
    }
    boolean backToCenter(){
        if(target==FvsWorldCamera.Zone.CENTER&&Math.abs(camera.x)+Math.abs(camera.y)<.001f)return false;
        go(FvsWorldCamera.Zone.CENTER);return true;
    }
    private void begin(MotionEvent e){
        boolean moving=animator!=null;stopAnimation();
        if(moving){target=camera.nearest();changed.accept(target);}
        downX=e.getX();downY=e.getY();dragging=false;tracking=true;
        if(velocity!=null)velocity.recycle();velocity=VelocityTracker.obtain();velocity.addMovement(e);
    }
    private void endTracking(boolean settle){
        if(velocity!=null){velocity.recycle();velocity=null;}
        tracking=false;dragging=false;
        if(settle)go(camera.nearest());
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:begin(e);return false;
            case MotionEvent.ACTION_MOVE:
                if(!tracking||e.getPointerCount()!=1)return false;
                float dx=e.getX()-downX,dy=e.getY()-downY;
                if(Math.max(Math.abs(dx),Math.abs(dy))>slop){
                    dragging=true;camera.begin(dx,dy);
                    if(velocity!=null)velocity.addMovement(e);
                    camera.drag(dx/Math.max(1,getWidth()),dy/Math.max(1,getHeight()));updatePages();return true;
                }
                return false;
            case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_CANCEL:
                endTracking(true);return false;
            case MotionEvent.ACTION_UP:
                endTracking(false);
                if(animator==null&&Math.abs(camera.x-target.x)+Math.abs(camera.y-target.y)>.001f)go(camera.nearest());
                return false;
            default:return false;
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:if(!tracking)begin(e);return true;
            case MotionEvent.ACTION_MOVE:
                if(!tracking||e.getPointerCount()!=1)return true;
                float dx=e.getX()-downX,dy=e.getY()-downY;
                if(!dragging&&Math.max(Math.abs(dx),Math.abs(dy))>slop){dragging=true;camera.begin(dx,dy);}
                if(velocity!=null)velocity.addMovement(e);
                if(dragging){camera.drag(dx/Math.max(1,getWidth()),dy/Math.max(1,getHeight()));updatePages();}
                return true;
            case MotionEvent.ACTION_UP:
                FvsWorldCamera.Zone next=camera.nearest();
                if(dragging&&velocity!=null){
                    velocity.addMovement(e);velocity.computeCurrentVelocity(1000);
                    next=camera.release(velocity.getXVelocity()/Math.max(1,getWidth()),velocity.getYVelocity()/Math.max(1,getHeight()));
                }
                endTracking(false);go(next);performClick();return true;
            case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_CANCEL:endTracking(true);return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(visibility!=VISIBLE&&camera!=null){stopAnimation();endTracking(false);camera.set(target);updatePages();}
    }
    @Override protected void onDetachedFromWindow(){
        stopAnimation();endTracking(false);if(audio!=null)audio.stopGuide(this);super.onDetachedFromWindow();
    }
}
