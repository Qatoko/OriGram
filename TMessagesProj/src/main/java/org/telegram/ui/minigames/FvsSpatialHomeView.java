package org.telegram.ui.minigames;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/** Five anchored scenes in one cross-shaped world. Native controls remain accessible. */
final class FvsSpatialHomeView extends FrameLayout {
    private final FvsWorldCamera camera;
    private final FvsCourtyardArt art=new FvsCourtyardArt();
    private final FvsRoomPassageArt passageArt=new FvsRoomPassageArt();
    private final FrameLayout[] pages=new FrameLayout[FvsWorldCamera.Zone.values().length];
    private final FvsAmbientLayer[] ambientLayers=new FvsAmbientLayer[FvsWorldCamera.Zone.values().length];
    private boolean ambientQueued;
    private long ambientPrevious;
    private final Runnable ambientFrame=this::tickAmbient;
    private final FvsWorldPropLayer[] propLayers=new FvsWorldPropLayer[FvsWorldCamera.Zone.values().length];
    private final java.util.function.Consumer<FvsWorldCamera.Zone> changed;
    private final CvsAudio audio;
    private FvsArmyView almanac;
    private FvsWorldChrome chrome;
    private FvsWorldCamera.Zone chromeZone;
    private FvsFactionDesk desk;
    private FvsUpgradeRoom room;
    private ValueAnimator roomAnimator;
    private boolean roomOpening;
    private float roomZoom,roomAnchorX=.5f,roomAnchorY=.5f;
    private FrameLayout deskPage;
    private int safeLeft,safeTop,safeRight,safeBottom;
    private FvsCourtyardLandmarks landmarks;
    private final FvsWorldStations[] stations=new FvsWorldStations[FvsWorldCamera.Zone.values().length];
    private final FvsHaptics objectHaptics=new FvsHaptics();
    private FvsWorldCamera.Zone target;
    private ValueAnimator animator;
    private VelocityTracker velocity;
    private float downX,downY,downRawX,downRawY;
    private boolean dragging,tracking,libraryTouch;
    private int libraryDirection;
    private final int slop;
    FvsSpatialHomeView(Context context,Runnable exit,Runnable settings,Runnable army,
            java.util.function.Consumer<CvsRoute> route,CvsAudio audio,int keys,int eyes,int wins,int losses,
            FvsWorldCamera.Zone initial,java.util.function.Consumer<FvsWorldCamera.Zone> changed,FvsWalletStore wallet){
        super(context);this.audio=audio;this.changed=changed;this.target=initial;
        camera=new FvsWorldCamera(initial);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setWillNotDraw(false);setClipChildren(true);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        for(FvsWorldCamera.Zone zone:FvsWorldCamera.Zone.values()){
            FrameLayout page=new FrameLayout(context);pages[zone.ordinal()]=page;
            addView(page,new FrameLayout.LayoutParams(-1,-1));
            if(zone==FvsWorldCamera.Zone.ALMANAC||zone==FvsWorldCamera.Zone.ROOTS)continue;
            FvsAmbientLayer ambient=new FvsAmbientLayer(context,zone);
            ambientLayers[zone.ordinal()]=ambient;
            page.addView(ambient,new FrameLayout.LayoutParams(-1,-1));
            FvsWorldPropLayer props=new FvsWorldPropLayer(context,zone,audio,objectHaptics);
            propLayers[zone.ordinal()]=props;
            page.addView(props,new FrameLayout.LayoutParams(-1,-1));
        }
        FrameLayout center=page(FvsWorldCamera.Zone.CENTER);
        landmarks=new FvsCourtyardLandmarks(context,wins,losses,keys,eyes,
                ()->go(FvsWorldCamera.Zone.FREEDOM),()->go(FvsWorldCamera.Zone.SAFETY),
                ()->go(FvsWorldCamera.Zone.ALMANAC),exit,settings,()->go(FvsWorldCamera.Zone.ROOTS));
        center.addView(landmarks,new FrameLayout.LayoutParams(-1,-1));
        for(FvsWorldCamera.Zone zone:FvsWorldCamera.Zone.values()){
            if(zone==FvsWorldCamera.Zone.CENTER)continue;
            if(zone==FvsWorldCamera.Zone.ALMANAC){
                almanac=new FvsArmyView(context,()->go(FvsWorldCamera.Zone.CENTER),army,true,wallet,()->refreshWallet(wallet));
                page(zone).addView(almanac,new FrameLayout.LayoutParams(-1,-1));
                continue;
            }
            if(zone==FvsWorldCamera.Zone.ROOTS){
                FvsGrowthRoom growth=new FvsGrowthRoom(context,wallet,()->go(FvsWorldCamera.Zone.CENTER));
                growth.useWorldBalance();page(zone).addView(growth,new FrameLayout.LayoutParams(-1,-1));
                continue;
            }
            int balance=zone==FvsWorldCamera.Zone.FREEDOM?keys:eyes;
            stations[zone.ordinal()]=new FvsWorldStations(context,zone,balance,
                    ()->go(FvsWorldCamera.Zone.CENTER),settings,army,
                    ()->go(FvsWorldCamera.Zone.ALMANAC),r->openDesk(zone,wallet,r,FvsFactionDesk.Kind.CAMPAIGN,route),
                    ()->openDesk(zone,wallet,null,FvsFactionDesk.Kind.SHOP,route),
                    ()->openDesk(zone,wallet,null,FvsFactionDesk.Kind.DUAL,route),
                    ()->openDesk(zone,wallet,null,FvsFactionDesk.Kind.HOME,route));
            page(zone).addView(stations[zone.ordinal()],new FrameLayout.LayoutParams(-1,-1));
        }
        // Foreground residents sit above the temporary portrait/control layer, with
        // small independent hit targets; their container itself does not consume taps.
        for(FvsWorldCamera.Zone zone:FvsWorldCamera.Zone.values()){
            if(zone==FvsWorldCamera.Zone.ALMANAC||zone==FvsWorldCamera.Zone.ROOTS)continue;
            page(zone).addView(new FvsResidentLayer(context,zone,audio,objectHaptics,propLayers[zone.ordinal()]),new FrameLayout.LayoutParams(-1,-1));
        }
        chrome=new FvsWorldChrome(context,wallet,settings,()->go(FvsWorldCamera.Zone.ALMANAC));
        addView(chrome,new FrameLayout.LayoutParams(-1,-1));
        chrome.update(initial);chromeZone=initial;
        setSafeInsets(0,0,0,0);
        updatePages();
    }
    private boolean ambientActive(){
        if(!isAttachedToWindow()||!isShown()||getWindowVisibility()!=VISIBLE||!hasWindowFocus()||camera==null||room!=null&&roomZoom>=.999f)return false;
        for(FvsWorldCamera.Zone z:FvsWorldCamera.Zone.values()){
            if(ambientLayers[z.ordinal()]!=null&&Math.abs(z.x-camera.x)<1f&&Math.abs(z.y-camera.y)<1f)return true;
        }
        return false;
    }
    private void scheduleAmbient(){
        if(!ambientQueued&&ambientActive()){ambientQueued=true;postDelayed(ambientFrame,33);}
    }
    private void stopAmbient(){
        if(ambientFrame!=null)removeCallbacks(ambientFrame);
        ambientQueued=false;ambientPrevious=0;
    }
    private void tickAmbient(){
        ambientQueued=false;
        if(!ambientActive()){ambientPrevious=0;return;}
        long now=android.os.SystemClock.uptimeMillis();
        float dt=ambientPrevious==0?0:(now-ambientPrevious)/1000f;
        ambientPrevious=now;
        if(dt>0){
            for(FvsWorldCamera.Zone z:FvsWorldCamera.Zone.values()){
                // No clock advancement for a completely offscreen zone.
                if(ambientLayers[z.ordinal()]!=null&&Math.abs(z.x-camera.x)<1f&&Math.abs(z.y-camera.y)<1f)
                    ambientLayers[z.ordinal()].advance(dt);
            }
        }
        scheduleAmbient();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();scheduleAmbient();}
    @Override protected void onVisibilityChanged(android.view.View changed,int visibility){
        super.onVisibilityChanged(changed,visibility);
        if(ambientLayers!=null){if(ambientActive())scheduleAmbient();else stopAmbient();}
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);if(focus)scheduleAmbient();else stopAmbient();
    }
    void setSafeInsets(int left,int top,int right,int bottom){
        // Paint the whole world behind system areas; only controls are inset.
        safeLeft=left;safeTop=top;safeRight=right;safeBottom=bottom;
        // The anchored props and painted environment must use the SAME viewport.
        // Only ordinary content panels take a safe-area inset.
        if(chrome!=null)chrome.setInsets(left,top,right);
        int contentTop=chrome==null?top:chrome.contentTop();
        page(FvsWorldCamera.Zone.ALMANAC).setPadding(left,contentTop,right,bottom);
        page(FvsWorldCamera.Zone.ROOTS).setPadding(left,contentTop,right,bottom);
        if(desk!=null)desk.setPadding(left,top,right,bottom);
        if(room!=null)room.setPadding(left,top,right,bottom);
    }
    private FrameLayout page(FvsWorldCamera.Zone zone){return pages[zone.ordinal()];}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);updatePages();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        if(room!=null&&roomZoom>=.999f)return;
        int zoomSave=c.save();c.translate(roomOffsetX(w),roomOffsetY(h));c.scale(roomScale(),roomScale());
        art.drawSky(c,w,h,camera.x,camera.y);
        for(FvsWorldCamera.Zone z:FvsWorldCamera.Zone.values()){
            float x=(z.x-camera.x)*w,y=(z.y-camera.y)*h;
            if(x>=w||x<=-w||y>=h||y<=-h)continue;
            int saved=c.save();c.translate(x,y);art.draw(c,z,w,h);
            if(z==FvsWorldCamera.Zone.CENTER)art.drawSideDoors(c,w,h,camera.x);
            else if(z==FvsWorldCamera.Zone.FREEDOM||z==FvsWorldCamera.Zone.SAFETY)
                art.drawCampDoor(c,w,h,z==FvsWorldCamera.Zone.FREEDOM,camera.x);
            c.restoreToCount(saved);
        }
        c.restoreToCount(zoomSave);
    }
    @Override protected boolean drawChild(Canvas c,android.view.View child,long drawingTime){
        // Keep the passage between the translated scenery and the fixed tabs.
        if(child==chrome&&room==null)passageArt.draw(c,getWidth(),getHeight(),camera.x,camera.y);
        return super.drawChild(c,child,drawingTime);
    }
    private void updatePages(){
        int w=getWidth(),h=getHeight();
        for(FvsWorldCamera.Zone z:FvsWorldCamera.Zone.values()){
            FrameLayout p=page(z);float x=(z.x-camera.x)*w,y=(z.y-camera.y)*h;
            p.setPivotX(0);p.setPivotY(0);p.setScaleX(roomScale());p.setScaleY(roomScale());
            p.setTranslationX(x*roomScale()+roomOffsetX(w));p.setTranslationY(y*roomScale()+roomOffsetY(h));
            boolean visible=(room==null||roomZoom<.999f)&&Math.abs(z.x-camera.x)<1f&&Math.abs(z.y-camera.y)<1f;
            int visibility=visible?VISIBLE:INVISIBLE;if(p.getVisibility()!=visibility)p.setVisibility(visibility);
            int importance=visible&&room==null&&z==target&&!dragging&&animator==null?
                    IMPORTANT_FOR_ACCESSIBILITY_AUTO:IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS;
            if(p.getImportantForAccessibility()!=importance)p.setImportantForAccessibility(importance);
        }
        FvsWorldCamera.Zone current=camera.nearest();
        if(chrome!=null&&chromeZone!=current){chromeZone=current;chrome.update(current);}
        invalidate();
        if(ambientActive())scheduleAmbient();else stopAmbient();
    }
    private void stopAnimation(){if(animator!=null){ValueAnimator a=animator;animator=null;a.removeAllListeners();a.cancel();}}
    void go(FvsWorldCamera.Zone zone){
        closeDesk();stopAnimation();target=zone;changed.accept(zone);
        float x=camera.x,y=camera.y;
        if(Math.abs(x-zone.x)+Math.abs(y-zone.y)<.001f){camera.set(zone);updatePages();return;}
        ValueAnimator a=ValueAnimator.ofFloat(0,1);animator=a;a.setDuration(FvsRoomPassage.duration(Math.abs(x-zone.x)+Math.abs(y-zone.y)));a.setInterpolator(new DecelerateInterpolator(1.5f));
        a.addUpdateListener(v->{camera.interpolate(x,y,zone,(float)v.getAnimatedValue());updatePages();});
        a.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator animation){
                if(animator!=a)return;animator=null;camera.set(zone);updatePages();
            }
        });a.start();
    }
    /** Freeze the current camera without snapping while the doorway fills the screen. */
    void freezeForPortal(){
        stopAnimation();endTracking(false);stopAmbient();
    }
    void restoreAfterPortal(){
        if(!isAttachedToWindow())return;
        go(camera.nearest());scheduleAmbient();
    }
    float routePortalX(CvsRoute route){
        return FvsPortalGeometry.clamp(FvsPortalGeometry.routeZone(route).x-camera.x+FvsPortalGeometry.routeX(route));
    }
    float routePortalY(CvsRoute route){
        return FvsPortalGeometry.clamp(FvsPortalGeometry.routeZone(route).y-camera.y+FvsPortalGeometry.routeY());
    }
    private void openDesk(FvsWorldCamera.Zone zone,FvsWalletStore wallet,CvsRoute selected,FvsFactionDesk.Kind kind,java.util.function.Consumer<CvsRoute> route){
        closeDesk();
        if(kind==FvsFactionDesk.Kind.SHOP||kind==FvsFactionDesk.Kind.HOME){
            openRoom(zone,wallet,kind==FvsFactionDesk.Kind.SHOP);return;
        }
        deskPage=page(zone);
        desk=new FvsFactionDesk(getContext(),zone,wallet,selected,kind,()->closeDesk(),r->{closeDesk();route.accept(r);});
        deskPage.addView(desk,new FrameLayout.LayoutParams(-1,-1));
        if(chrome!=null)chrome.setVisibility(INVISIBLE);
        desk.setPadding(safeLeft,safeTop,safeRight,safeBottom);
    }
    private boolean closeDesk(){
        if(room!=null){removeRoom();return true;}
        if(desk==null)return false;
        deskPage.removeView(desk);desk=null;deskPage=null;
        if(chrome!=null){chrome.update(camera.nearest());chrome.setVisibility(VISIBLE);}return true;
    }
    private float roomScale(){return 1+3.1f*roomZoom;}
    private float roomOffsetX(int w){return w*((.5f-roomAnchorX)*roomZoom+roomAnchorX*(1-roomScale()));}
    private float roomOffsetY(int h){return h*((.5f-roomAnchorY)*roomZoom+roomAnchorY*(1-roomScale()));}
    private void openRoom(FvsWorldCamera.Zone zone,FvsWalletStore wallet,boolean shop){
        stopAnimation();endTracking(false);camera.set(zone);target=zone;
        boolean freedom=zone==FvsWorldCamera.Zone.FREEDOM;
        roomAnchorX=FvsAccountHomeLayout.campX(freedom,shop?FvsAccountHomeLayout.SHOP_X:FvsAccountHomeLayout.RESIDENCE_X)/1000f;
        roomAnchorY=(shop?FvsAccountHomeLayout.shopY(freedom)-FvsAccountHomeLayout.SHOP_H*.5f:
                FvsAccountHomeLayout.residenceY(freedom)-FvsAccountHomeLayout.RESIDENCE_H*.5f)/500f;
        roomZoom=0;
        room=new FvsUpgradeRoom(getContext(),zone,shop,wallet,audio,()->animateRoom(false),()->refreshWallet(wallet));
        room.setPadding(safeLeft,safeTop,safeRight,safeBottom);room.setAlpha(0);room.setReady(false);
        addView(room,new FrameLayout.LayoutParams(-1,-1));
        if(chrome!=null)chrome.setVisibility(INVISIBLE);
        animateRoom(true);
    }
    private void cancelRoomAnimation(){
        if(roomAnimator!=null){ValueAnimator a=roomAnimator;roomAnimator=null;a.removeAllListeners();a.cancel();}
    }
    private void animateRoom(boolean open){
        if(room==null)return;
        cancelRoomAnimation();room.setReady(false);roomOpening=open;
        ValueAnimator a=ValueAnimator.ofFloat(roomZoom,open?1:0);roomAnimator=a;
        a.setDuration(Math.max(100,Math.round(460*Math.abs((open?1:0)-roomZoom))));
        a.setInterpolator(new DecelerateInterpolator(1.3f));
        a.addUpdateListener(v->{
            if(room==null)return;
            roomZoom=(float)v.getAnimatedValue();
            room.setAlpha(Math.max(0,Math.min(1,(roomZoom-.48f)/.52f)));
            updatePages();
        });
        a.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator animation){
                if(roomAnimator!=a)return;roomAnimator=null;
                if(open&&room!=null){roomZoom=1;room.setAlpha(1);room.setReady(true);updatePages();}
                else removeRoom();
            }
        });
        a.start();
    }
    private void removeRoom(){
        cancelRoomAnimation();if(room!=null){removeView(room);room=null;}
        roomZoom=0;
        if(chrome!=null){chrome.update(camera.nearest());chrome.setVisibility(VISIBLE);}
        updatePages();
    }
    private void refreshWallet(FvsWalletStore wallet){
        if(chrome!=null)chrome.update(camera.nearest());
    }
    boolean backToCenter(){
        if(room!=null){if(!room.dismissPanel())animateRoom(false);return true;}
        if(closeDesk())return true;
        if(settledLibrary()&&almanac!=null&&almanac.closeExchange())return true;
        if(target==FvsWorldCamera.Zone.CENTER&&Math.abs(camera.x)+Math.abs(camera.y)<.001f)return false;
        go(FvsWorldCamera.Zone.CENTER);return true;
    }
    private void begin(MotionEvent e){
        libraryTouch=settledLibrary();libraryDirection=0;
        boolean moving=animator!=null;stopAnimation();
        if(moving){target=camera.nearest();changed.accept(target);}
        downX=e.getX();downY=e.getY();downRawX=e.getRawX();downRawY=e.getRawY();dragging=false;tracking=true;
        if(velocity!=null)velocity.recycle();velocity=VelocityTracker.obtain();velocity.addMovement(e);
    }
    private void endTracking(boolean settle){
        if(velocity!=null){velocity.recycle();velocity=null;}
        tracking=false;dragging=false;libraryTouch=false;libraryDirection=0;
        if(settle)go(camera.nearest());
    }
    private boolean settledLibrary(){
        return target==FvsWorldCamera.Zone.ALMANAC&&animator==null&&!dragging&&
                Math.abs(camera.x)+Math.abs(camera.y+1)<.001f;
    }
    private boolean startDrag(float dx,float dy){
        if(libraryTouch){
            if(Math.abs(dy)<=Math.abs(dx)*1.25f||Math.abs(dy)<=slop)return false;
            if(almanac!=null&&!almanac.allowsWorldExit(downRawX,downRawY,dy))return false;
            libraryDirection=dy>0?1:-1;
        }else camera.begin(dx,dy);
        dragging=true;return true;
    }
    private void moveDrag(float dx,float dy){
        if(libraryTouch)camera.dragLibraryExit(dy*libraryDirection/Math.max(1,getHeight()));
        else camera.drag(dx/Math.max(1,getWidth()),dy/Math.max(1,getHeight()));
        updatePages();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        if(room!=null)return roomAnimator!=null;
        if(desk!=null)return false;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:{
                // A tap on a moving, partially revealed room must not activate
                // a shop or portal behind the finger. Take over the gesture.
                FvsWorldCamera.Zone nearest=camera.nearest();
                boolean moving=animator!=null||Math.abs(camera.x-nearest.x)+Math.abs(camera.y-nearest.y)>.001f;
                begin(e);return moving;
            }
            case MotionEvent.ACTION_MOVE:
                if(!tracking||e.getPointerCount()!=1)return false;
                float dx=e.getX()-downX,dy=e.getY()-downY;
                if(Math.max(Math.abs(dx),Math.abs(dy))>slop){
                    if(!startDrag(dx,dy))return false;
                    if(velocity!=null)velocity.addMovement(e);
                    moveDrag(dx,dy);return true;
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
        if(desk!=null||room!=null)return true;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:if(!tracking)begin(e);return true;
            case MotionEvent.ACTION_MOVE:
                if(!tracking||e.getPointerCount()!=1)return true;
                float dx=e.getX()-downX,dy=e.getY()-downY;
                if(!dragging&&Math.max(Math.abs(dx),Math.abs(dy))>slop)startDrag(dx,dy);
                if(velocity!=null)velocity.addMovement(e);
                if(dragging)moveDrag(dx,dy);
                return true;
            case MotionEvent.ACTION_UP:
                FvsWorldCamera.Zone next=camera.nearest();
                if(dragging&&velocity!=null){
                    velocity.addMovement(e);velocity.computeCurrentVelocity(1000);
                    float vy=velocity.getYVelocity()/Math.max(1,getHeight());
                    next=libraryTouch?camera.releaseLibraryExit(vy*libraryDirection):camera.release(velocity.getXVelocity()/Math.max(1,getWidth()),vy);
                }
                endTracking(false);go(next);performClick();return true;
            case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_CANCEL:endTracking(true);return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(visibility!=VISIBLE){stopAmbient();if(camera!=null){stopAnimation();endTracking(false);camera.set(target);
            if(room!=null&&roomAnimator!=null){
                if(roomOpening){cancelRoomAnimation();roomZoom=1;room.setAlpha(1);room.setReady(true);}
                else removeRoom();
            }
            updatePages();}}
        else scheduleAmbient();
    }
    @Override protected void onDetachedFromWindow(){
        stopAmbient();stopAnimation();cancelRoomAnimation();endTracking(false);if(audio!=null)audio.stopGuide(this);super.onDetachedFromWindow();
    }
}
