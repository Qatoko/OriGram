package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.graphics.drawable.GradientDrawable;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.Random;

/**
 * Small, isolated visual weather demo. Reads saved settings but never changes
 * a weather engine, audio player, sensor listener or shared simulation state.
 * Only the expanded, visible preview advances. Coordinates use local dp.
 */
public final class OriGramWeatherPreview extends View {
    private static final int SNOW=0, RAIN=1, STORM=2, FROST=3, LEAVES=4, FOG=5;
    private static final int MAX=48, GRID_W=48, GRID_H=24, RIPPLES=12;
    private final Theme.ResourcesProvider provider;
    private final int effect;
    private ThemePreviewMessagesCell nativeChat;
    private final Path messageMask = new Path();
    private final String hint, lightningHint;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path(), shape = new Path();
    private final RectF rect = new RectF();
    private final Rect visible = new Rect();
    private final Random random = new Random();
    private final float[] px=new float[MAX], py=new float[MAX], vx=new float[MAX], vy=new float[MAX],
            spin=new float[MAX], sizes=new float[MAX], phase=new float[MAX];
    private final int[] leafTypes=new int[MAX], allowedTypes=new int[6];
    private final float[] rx=new float[RIPPLES], ry=new float[RIPPLES], ra=new float[RIPPLES];
    private final float[] cleared=new float[GRID_W*GRID_H];
    private final int[] pixels=new int[GRID_W*GRID_H];
    private final float[] boltX=new float[13], boltY=new float[13];
    private Bitmap field;
    private float w,h,elapsed,water,snowBank,duckX,duckKick,flash,lastX,lastY;
    private int rippleIndex;
    private long lastFrame;
    private boolean touching;
    private static final int[][] PALETTES={{0xffcc542e,0xffe99432,0xffe9bd42,0xff9f512e,0xffae6b30},
            {0xff87ba65,0xffb7d77c,0xffe9a1b7,0xffe7c2d0,0xff9fc870},
            {0xff477d3c,0xff72a64a,0xff4b9959,0xff93ad45,0xff619044}};
    private static final int[] PETALS={0xffffe8ef,0xffffd6e5,0xfff8bfd4,0xfff3a9c5};

    public OriGramWeatherPreview(Context context, Theme.ResourcesProvider provider, int effect,
                                 String title, String hint, String lightningHint) {
        super(context);
        this.provider=provider;
        this.effect=effect;
        this.hint=hint;
        this.lightningHint=lightningHint;
        setClickable(true);
        setFocusable(true);
        setContentDescription(title+": "+(effect==STORM?lightningHint:hint));
        java.util.Arrays.fill(ra, 2f);
        if(effect==FOG||effect==FROST) field=Bitmap.createBitmap(GRID_W,GRID_H,Bitmap.Config.ARGB_8888);
    }

    /** Native chat sample shared with the appearance settings. One weather layer
     * sits above the cells and reads the real bubble and photo bounds. */
    public static final class ChatPreview extends FrameLayout {
        private final FrameLayout scene;
        private final ThemePreviewMessagesCell chat;
        private final Theme.ResourcesProvider provider;
        private final String title, hint, lightningHint;
        private OriGramWeatherPreview weather;
        private int kind = -1;
        private int naturalHeight, naturalWidth;
        private float fit = 1f;

        public ChatPreview(Context context, INavigationLayout layout, Theme.ResourcesProvider provider,
                           int effect, String title, String hint, String lightningHint) {
            super(context);
            this.provider = provider;
            this.title = title;
            this.hint = hint;
            this.lightningHint = lightningHint;
            setClipChildren(true);
            scene = new FrameLayout(context);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Theme.getColor(Theme.key_windowBackgroundGray, provider));
            bg.setCornerRadius(AndroidUtilities.dp(16));
            scene.setBackground(bg);
            scene.setClipToOutline(true);
            addView(scene, new FrameLayout.LayoutParams(-1, -2));
            chat = new ThemePreviewMessagesCell(context, layout, ThemePreviewMessagesCell.TYPE_ORIGRAM_WEATHER, 0, provider);
            chat.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            scene.addView(chat, new FrameLayout.LayoutParams(-1, -2));
            setEffect(effect);
        }

        public void setEffect(int effect) {
            if (kind == effect) return;
            kind = effect;
            if (weather != null) scene.removeView(weather);
            weather = new OriGramWeatherPreview(getContext(), provider, effect, title, hint, lightningHint);
            weather.nativeChat = chat;
            scene.addView(weather, new FrameLayout.LayoutParams(-1, -1));
            requestLayout();
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            if (naturalWidth != width || chat.isLayoutRequested() || naturalHeight <= 0) {
                chat.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                naturalWidth = width;
                naturalHeight = Math.max(1, chat.getMeasuredHeight());
            }
            int cap = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED
                    ? naturalHeight : Math.max(1, MeasureSpec.getSize(heightSpec));
            fit = Math.min(1f, cap / (float) naturalHeight);
            scene.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(naturalHeight, MeasureSpec.EXACTLY));
            setMeasuredDimension(Math.max(1, Math.round(width * fit)), Math.max(1, Math.round(naturalHeight * fit)));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            scene.layout(0, 0, naturalWidth, naturalHeight);
            scene.setPivotX(0);
            scene.setPivotY(0);
            scene.setScaleX(fit);
            scene.setScaleY(fit);
        }
    }

    private float density(){return getResources().getDisplayMetrics().density;}
    private static float clamp(float x,float min,float max){return Math.max(min,Math.min(max,x));}
    private static float unit(float x){return clamp(x,0f,1f);}
    private int color(int key){return Theme.getColor(key,provider);}
    private void fill(int c){paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setColor(c);}
    private void line(int c,float width){fill(c);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);}
    private void rounded(Canvas c,float l,float t,float r,float b,float radius,int color){
        if(r<=l||b<=t)return;
        fill(color);rect.set(l,t,r,b);c.drawRoundRect(rect,radius,radius,paint);
    }
    private void spawn(int i,boolean initial){
        px[i]=random.nextFloat()*w;py[i]=initial?random.nextFloat()*h:-12-random.nextFloat()*28;
        vx[i]=(random.nextFloat()-.5f)*14;vy[i]=20+random.nextFloat()*25;
        sizes[i]=.6f+random.nextFloat()*.8f;spin[i]=(random.nextFloat()-.5f)*95;phase[i]=random.nextFloat()*360;
        leafTypes[i]=random.nextInt(6);
    }

    @Override protected void onSizeChanged(int width,int height,int oldWidth,int oldHeight){
        super.onSizeChanged(width,height,oldWidth,oldHeight);
        w=width/density();h=height/density();
        for(int i=0;i<MAX;i++)spawn(i,true);
        water=effect==RAIN?Math.min(.22f,OriGramFloodEngine.getMaxPercent()/100f):0f;
        duckX=w*.72f;
        elapsed=effect==FROST?1.5f:0f;
        lastFrame=0;
        clip.rewind();clip.addRoundRect(0,0,w,h,18,18,Path.Direction.CW);
    }

    @Override protected void onVisibilityChanged(View changed,int visibility){
        super.onVisibilityChanged(changed,visibility);
        lastFrame=0;
        if(visibility==VISIBLE)invalidate();
    }
    @Override protected void onDetachedFromWindow(){lastFrame=0;touching=false;super.onDetachedFromWindow();}

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(w<=0||h<=0||!isShown()||!getLocalVisibleRect(visible)){lastFrame=0;return;}
        long now=SystemClock.uptimeMillis();
        float dt=lastFrame==0?0:Math.min(.05f,(now-lastFrame)/1000f);
        lastFrame=now;elapsed+=dt;
        canvas.save();canvas.scale(density(),density());canvas.clipPath(clip);
        if (nativeChat == null) drawChat(canvas);
        int layerSave = canvas.save();
        if (nativeChat != null) clipNativeMessages(canvas);
        switch(effect){
            case SNOW: drawSnow(canvas,dt);break;
            case RAIN: drawRain(canvas,dt);break;
            case STORM: drawStorm(canvas,dt);break;
            case FROST: drawField(canvas,dt,true);break;
            case LEAVES: drawLeaves(canvas,dt);break;
            case FOG: drawField(canvas,dt,false);break;
        }
        canvas.restoreToCount(layerSave);
        if (nativeChat == null) drawHint(canvas);
        canvas.restore();
        int fps=OriGramSnowEngine.getFrameRateMode();
        // One small canvas, no frame callbacks or listeners after collapse/detach.
        if(effect==STORM&&flash<=0) {
            // Poll appearance changes at low cost, without triggering flashes.
            postInvalidateDelayed(200);
        } else if(fps==0)postInvalidateDelayed(33);
        else if(fps==1)postInvalidateDelayed(16);
        else postInvalidateOnAnimation();
    }

    private void clipNativeMessages(Canvas canvas) {
        int engineEffect;
        boolean overMedia;
        switch (effect) {
            case SNOW: engineEffect = OriGramSnowEngine.SNOW; overMedia = OriGramSnowEngine.getOption(7); break;
            case RAIN: engineEffect = OriGramSnowEngine.RAIN; overMedia = OriGramFloodEngine.getOption(5); break;
            case STORM: engineEffect = OriGramSnowEngine.STORM; overMedia = OriGramStormEngine.getOption(3); break;
            case FROST: engineEffect = OriGramSnowEngine.FROST; overMedia = OriGramFrostEngine.getOption(2); break;
            case LEAVES: engineEffect = OriGramSnowEngine.LEAVES; overMedia = OriGramLeafEngine.getOption(3); break;
            default: engineEffect = OriGramSnowEngine.FOG; overMedia = OriGramFogEngine.getOption(3); break;
        }
        boolean overMessages = effect == SNOW ? OriGramSnowEngine.fallOverMessages() : OriGramSnowEngine.overMessages(engineEffect);
        for (ChatMessageCell cell : nativeChat.getCells()) {
            if (cell == null || cell.getMessageObject() == null) continue;
            boolean photo = cell.getMessageObject().type == org.telegram.messenger.MessageObject.TYPE_PHOTO;
            float d = density();
            if (photo && !overMedia) {
                org.telegram.messenger.ImageReceiver image = cell.getPhotoImage();
                if (image != null && image.getImageWidth() > 0) {
                    rect.set((cell.getLeft()+image.getImageX())/d, (cell.getTop()+image.getImageY())/d,
                            (cell.getLeft()+image.getImageX()+image.getImageWidth())/d,
                            (cell.getTop()+image.getImageY()+image.getImageHeight())/d);
                    clipRound(canvas, rect, 9);
                }
            } else if (!photo && !overMessages) {
                rect.set((cell.getLeft()+cell.getBackgroundDrawableLeft())/d,
                        (cell.getTop()+cell.getBackgroundDrawableTop())/d,
                        (cell.getLeft()+cell.getBackgroundDrawableRight())/d,
                        (cell.getTop()+cell.getBackgroundDrawableBottom())/d);
                clipRound(canvas, rect, 9);
            }
        }
    }

    private void clipRound(Canvas canvas, RectF bounds, float radius) {
        if (bounds.isEmpty()) return;
        messageMask.rewind();
        messageMask.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        if (android.os.Build.VERSION.SDK_INT >= 26) canvas.clipOutPath(messageMask);
        else canvas.clipPath(messageMask, android.graphics.Region.Op.DIFFERENCE);
    }

    private void drawChat(Canvas c){
        int bg=color(Theme.key_windowBackgroundGray), bubble=color(Theme.key_windowBackgroundWhite);
        int accent=color(Theme.key_featuredStickers_addButton), ink=color(Theme.key_windowBackgroundWhiteBlackText);
        fill(bg);c.drawRect(0,0,w,h,paint);
        rounded(c,9,8,w-9,28,10,bubble);
        fill(Theme.multAlpha(ink,.3f));c.drawCircle(22,18,6,paint);
        rounded(c,w*.36f,15,w*.64f,20,3,Theme.multAlpha(ink,.25f));
        rounded(c,12,39,w*.68f,69,11,bubble);
        rounded(c,24,49,w*.52f,53,2,Theme.multAlpha(ink,.34f));
        rounded(c,24,57,w*.39f,61,2,Theme.multAlpha(ink,.19f));
        rounded(c,w*.32f,77,w-12,106,11,Theme.multAlpha(accent,.48f));
        rounded(c,w*.42f,86,w-24,90,2,Theme.multAlpha(ink,.38f));
        rounded(c,w*.51f,94,w-24,98,2,Theme.multAlpha(ink,.22f));
        rounded(c,10,h-29,w-10,h-8,11,bubble);
    }

    private void drawHint(Canvas c){
        String text=effect==STORM?lightningHint:hint;
        fill(color(Theme.key_windowBackgroundWhiteBlackText));
        paint.setTextSize(10);paint.setTextAlign(Paint.Align.CENTER);
        if(paint.measureText(text)>w-28)paint.setTextSize(Math.max(8,10*(w-28)/paint.measureText(text)));
        // A readable label sits above the local weather, like a small input capsule.
        rounded(c,10,h-29,w-10,h-8,11,color(Theme.key_windowBackgroundWhite));
        fill(color(Theme.key_windowBackgroundWhiteBlackText));paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(text,w/2,h-15,paint);
    }

    private void move(int i,float dt,float speed,float drift,boolean wrap){
        px[i]+=(vx[i]+drift)*dt;py[i]+=(vy[i]+speed)*dt;phase[i]+=spin[i]*dt;
        vx[i]*=(float)Math.exp(-dt*3);
        if(wrap){if(px[i]<-15)px[i]=w+12;if(px[i]>w+15)px[i]=-12;}
        if(py[i]>h+16)spawn(i,false);
    }

    private void drawSnow(Canvas c,float dt){
        int count=12+OriGramSnowEngine.getIntensity()*12;
        float speed=10+OriGramSnowEngine.getFallSpeed()*.14f;
        if(OriGramSnowEngine.capsEnabled()||OriGramSnowEngine.postsEnabled()||OriGramSnowEngine.messagesEnabled()){
            snowBank=Math.min(1,snowBank+dt*.11f);
            if (nativeChat != null) {
                if (OriGramSnowEngine.messagesEnabled()) {
                    for (ChatMessageCell cell : nativeChat.getCells()) {
                        if (cell == null || cell.getMessageObject() == null) continue;
                        float d = density(), left = (cell.getLeft()+cell.getBackgroundDrawableLeft())/d;
                        float right = (cell.getLeft()+cell.getBackgroundDrawableRight())/d;
                        float top = (cell.getTop()+cell.getBackgroundDrawableTop())/d;
                        rounded(c,left+4,top-5*snowBank,right-4,top+1,4,0xffeef7ff);
                    }
                }
            } else {
                if(OriGramSnowEngine.capsEnabled())rounded(c,12,7,w-12,7+7*snowBank,5,0xffeef7ff);
                if(OriGramSnowEngine.messagesEnabled()||OriGramSnowEngine.postsEnabled()){
                    rounded(c,17,38,w*.65f,38+6*snowBank,4,0xffeef7ff);
                    rounded(c,w*.34f,76,w-16,76+6*snowBank,4,0xffeef7ff);
                }
            }
        }
        for(int i=0;i<count;i++){
            move(i,dt,speed,(float)Math.sin(elapsed*.9f+i)*7,true);
            fill(0xeaf0f9ff);c.drawCircle(px[i],py[i],1.3f*sizes[i],paint);
            if(i%5==0){line(0xcceaf6ff,.7f);for(int k=0;k<3;k++){
                double a=k*Math.PI/3;c.drawLine(px[i]-(float)Math.cos(a)*3,py[i]-(float)Math.sin(a)*3,
                    px[i]+(float)Math.cos(a)*3,py[i]+(float)Math.sin(a)*3,paint);}}
        }
    }

    private void drawRain(Canvas c,float dt){
        int count=Math.min(MAX,8+OriGramFloodEngine.getRainIntensity()/5);
        float max=OriGramFloodEngine.getMaxPercent()/100f;
        if(OriGramFloodEngine.getOption(4))water=Math.min(max,water+dt*.018f*OriGramFloodEngine.getRainIntensity()/100f);
        else water=Math.max(0,water-dt*.3f);
        float surface=h*(1-water);
        line(0x99a9d8ee,1.1f);
        for(int i=0;i<count;i++){
            move(i,dt,80+OriGramFloodEngine.getRainIntensity()*.22f,-8,true);
            c.drawLine(px[i],py[i]-9*sizes[i],px[i]-2,py[i],paint);
            if(py[i]>surface&&water>.01f){if(i%5==0)ripple(px[i],surface);spawn(i,false);}
        }
        if(OriGramFloodEngine.getOption(6)){
            for(int i=0;i<5;i++){
                float x=(i+.5f)*w/5+4*(float)Math.sin(elapsed+i);
                float y=(elapsed*(5+i)+i*23)%Math.max(1,surface);
                fill(0x557fb9d8);c.drawCircle(x,y,3.8f,paint);
                line(0xaadff5ff,.8f);c.drawArc(x-3,y-3,x+3,y+3,210,100,false,paint);
            }
        }
        if(water>.005f){
            shape.rewind();shape.moveTo(0,h);
            for(int i=0;i<=24;i++){float x=w*i/24f,y=surface+(float)Math.sin(i*.65f+elapsed*2.7f)*2.1f;
                for(int r=0;r<RIPPLES;r++)if(ra[r]<1f)y+=(float)Math.sin((x-rx[r])*.17f-ra[r]*14)*Math.max(0,1-Math.abs(x-rx[r])/55)*(1-ra[r])*3;
                shape.lineTo(x,y);}
            shape.lineTo(w,h);shape.close();fill(0x886aaad1);c.drawPath(shape,paint);
            line(0xbbe1f7ff,1f);c.drawLine(0,surface,w,surface,paint);
            if(OriGramFloodEngine.getOption(7)){
                duckX=clamp(duckX,15,w-15);duckKick*=Math.exp(-dt*5);
                float y=surface-3+(float)Math.sin(elapsed*3)*1.5f+duckKick;
                c.save();c.translate(duckX,y);c.rotate((float)Math.sin(elapsed*2)*4);
                fill(0xffe5b52f);c.drawOval(-13,-6,12,6,paint);fill(0xffffd958);c.drawCircle(6,-8,6,paint);
                fill(0xfff08a32);c.drawOval(10,-9,16,-5,paint);fill(0xff352e20);c.drawCircle(8,-10,1,paint);c.restore();
            }
        }
        drawRipples(c,dt);
    }

    private void ripple(float x,float y){int i=rippleIndex++%RIPPLES;rx[i]=x;ry[i]=y;ra[i]=0;}
    private void drawRipples(Canvas c,float dt){
        for(int i=0;i<RIPPLES;i++)if(ra[i]<1){ra[i]=Math.min(1,ra[i]+dt*1.7f);float r=2+ra[i]*22;
            line(Theme.multAlpha(0xffe6f7ff,(1-ra[i])*.8f),1);c.drawOval(rx[i]-r,ry[i]-r*.45f,rx[i]+r,ry[i]+r*.45f,paint);}
    }

    private void strike(float x){
        if(effect!=STORM)return;
        flash=1;float target=clamp(x,12,w-12);
        for(int i=0;i<boltX.length;i++){boltX[i]=clamp(target+(random.nextFloat()-.5f)*34,3,w-3);boltY[i]=i*h*.83f/(boltX.length-1);}
        invalidate();
    }
    private void drawStorm(Canvas c,float dt){
        if(OriGramStormEngine.getOption(2)){fill(0x55202c4a);c.drawRect(0,0,w,h,paint);}
        if(flash>0){
            float power=flash*OriGramStormEngine.getBrightness()/100f;
            // Deliberate single flash only, never automatic repeated flashes.
            fill(Theme.multAlpha(0xffd7e7ff,power*.40f));c.drawRect(0,0,w,h,paint);
            if(OriGramStormEngine.getOption(1)){
                shape.rewind();shape.moveTo(boltX[0],boltY[0]);for(int i=1;i<boltX.length;i++)shape.lineTo(boltX[i],boltY[i]);
                line(Theme.multAlpha(0xffd2e6ff,power*.45f),5);c.drawPath(shape,paint);
                line(Theme.multAlpha(0xfff1f8ff,power),1.5f);c.drawPath(shape,paint);
            }
            flash=Math.max(0,flash-dt*3.2f);
        }
    }

    private void drawLeaves(Canvas c,float dt){
        int n=0;for(int i=0;i<6;i++)if(OriGramLeafEngine.hasType(i))allowedTypes[n++]=i;
        if(n==0)return;
        int count=4+OriGramLeafEngine.getValue(0)*32/100;
        float size=3+OriGramLeafEngine.getValue(2)*.10f, opacity=OriGramLeafEngine.getValue(3)/100f;
        int palette=OriGramLeafEngine.getPalette();
        for(int i=0;i<count;i++){
            if(!OriGramLeafEngine.getOption(1)||py[i]<h-16||vy[i]<0)move(i,dt,9,(float)Math.sin(elapsed+i)*10,true);
            else {py[i]=h-16-(i%3)*3;px[i]=clamp(px[i]+vx[i]*dt,5,w-5);}
            int type=allowedTypes[leafTypes[i]%n];
            int col=type==4?PETALS[i%PETALS.length]:PALETTES[palette==3?i%3:palette][i%5];
            c.save();c.translate(px[i],py[i]);c.rotate(phase[i]);c.scale(size*sizes[i],size*sizes[i]);
            leafShape(type);fill(Theme.multAlpha(col,opacity));c.drawPath(shape,paint);
            if(type!=4){line(Theme.multAlpha(0xff59472b,opacity*.55f),.08f);c.drawLine(0,-.7f,0,.9f,paint);}
            c.restore();
            if(vy[i]<0)vy[i]+=dt*75;
        }
    }
    private void leafShape(int type){
        shape.rewind();
        if(type==0){
            shape.moveTo(0,-1);shape.lineTo(.22f,-.42f);shape.lineTo(.70f,-.65f);shape.lineTo(.53f,-.15f);
            shape.lineTo(.95f,.1f);shape.lineTo(.35f,.48f);shape.lineTo(0,.78f);shape.lineTo(-.35f,.48f);
            shape.lineTo(-.95f,.1f);shape.lineTo(-.53f,-.15f);shape.lineTo(-.7f,-.65f);shape.lineTo(-.22f,-.42f);
        }else if(type==1){
            shape.moveTo(0,-1);shape.cubicTo(.6f,-1,.4f,-.5f,.5f,-.45f);shape.cubicTo(1,-.4f,.8f,.1f,.4f,.15f);
            shape.cubicTo(.8f,.5f,.2f,.85f,0,.9f);shape.cubicTo(-.2f,.85f,-.8f,.5f,-.4f,.15f);
            shape.cubicTo(-.8f,.1f,-1,-.4f,-.5f,-.45f);shape.cubicTo(-.4f,-.5f,-.6f,-1,0,-1);
        }else if(type==3){
            shape.moveTo(0,.85f);shape.cubicTo(-.9f,.3f,-1,-.55f,-.65f,-.8f);shape.quadTo(-.35f,-1,0,-.5f);
            shape.quadTo(.35f,-1,.65f,-.8f);shape.cubicTo(1,-.55f,.9f,.3f,0,.85f);
        }else if(type==4){
            shape.moveTo(0,.9f);shape.cubicTo(-.8f,.4f,-1,-.7f,-.3f,-.95f);shape.quadTo(-.1f,-1,0,-.75f);
            shape.quadTo(.1f,-1,.3f,-.95f);shape.cubicTo(1,-.7f,.8f,.4f,0,.9f);
        }else{
            float k=type==5?.38f:.86f;shape.moveTo(0,-1);shape.cubicTo(k,-.4f,k,.4f,0,1);shape.cubicTo(-k,.4f,-k,-.4f,0,-1);
        }
        shape.close();
    }

    private void drawField(Canvas c,float dt,boolean frost){
        float coverage=frost?Math.min(OriGramFrostEngine.getMaximum()/100f,elapsed/Math.max(3,OriGramFrostEngine.getDuration()/7f))
                :OriGramFogEngine.getValue(0)/100f;
        float speed=frost?0:OriGramFogEngine.getValue(1)/100f;
        float restore=frost?.045f:OriGramFogEngine.getValue(2)/100f*.40f;
        int rgb=frost?0xffd3e8f4:OriGramFogEngine.getStyle()==1?0xffb4d2ec:OriGramFogEngine.getStyle()==2?0xffe7d8bd:0xffd3d9dc;
        for(int y=0;y<GRID_H;y++)for(int x=0;x<GRID_W;x++){
            int i=y*GRID_W+x;
            cleared[i]=Math.max(0,cleared[i]-dt*restore);
            float nx=x/(float)(GRID_W-1),ny=y/(float)(GRID_H-1);
            float edge=Math.min(Math.min(nx,1-nx),Math.min(ny,1-ny))*2;
            float noise=.55f+.20f*(float)Math.sin(nx*17+ny*6+elapsed*speed*2)+.18f*(float)Math.cos(ny*14-nx*7-elapsed*speed);
            float amount=frost?unit(coverage*1.9f-edge*.85f)*(.66f+.34f*noise):coverage*(.45f+noise*.55f);
            if(!frost&&OriGramFogEngine.getOption(4))amount+=coverage*.2f*Math.max(0,(float)Math.sin(nx*7+ny*3+elapsed*.45f));
            pixels[i]=(rgb&0xffffff)|((int)(255*unit(amount*(1-cleared[i]))*(frost?.86f:.76f))<<24);
        }
        if(field!=null){field.setPixels(pixels,0,GRID_W,0,0,GRID_W,GRID_H);fill(Color.WHITE);rect.set(0,0,w,h);c.drawBitmap(field,null,rect,paint);}
        if(frost&&coverage>.25f){
            for(int i=0;i<16;i++){
                float x=(i*41%97)*w/97,y=(i%2==0?7:h-9)+(i*7%10);
                if(cleared[Math.min(GRID_H-1,(int)(y/h*GRID_H))*GRID_W+Math.min(GRID_W-1,(int)(x/w*GRID_W))]>.4f)continue;
                line(Theme.multAlpha(0xfff2fbff,coverage*.6f),.7f);
                for(int k=0;k<6;k++){double a=k*Math.PI/3;c.drawLine(x,y,x+(float)Math.cos(a)*5,y+(float)Math.sin(a)*5,paint);}
            }
            // Local cracks persist briefly and never propagate to the actual ice field.
            for(int i=0;i<RIPPLES;i++)if(ra[i]<1){
                ra[i]=Math.min(1,ra[i]+dt*.65f);line(Theme.multAlpha(0xfff4fbff,1-ra[i]),.8f);
                for(int k=0;k<6;k++){double a=k*Math.PI/3+i;float x=rx[i]+(float)Math.cos(a)*9,y=ry[i]+(float)Math.sin(a)*9;
                    c.drawLine(rx[i],ry[i],x,y,paint);c.drawLine(x,y,x+(float)Math.cos(a+.3)*10,y+(float)Math.sin(a+.3)*10,paint);}
            }
        }
    }

    private void clearAt(float x,float y,float radius){
        for(int j=0;j<GRID_H;j++)for(int i=0;i<GRID_W;i++){
            float dx=x-i*w/(GRID_W-1),dy=y-j*h/(GRID_H-1),d=(float)Math.sqrt(dx*dx+dy*dy);
            if(d<radius)cleared[j*GRID_W+i]=Math.max(cleared[j*GRID_W+i],unit((1-d/radius)*2));
        }
    }
    private void interact(float x,float y,boolean down){
        switch(effect){
            case SNOW:
                snowBank*=.5f;
                for(int i=0;i<MAX;i++)if(Math.abs(px[i]-x)<38&&Math.abs(py[i]-y)<38){vx[i]+=(px[i]-x)*1.5f*OriGramSnowEngine.getGestureStrength()/100f;py[i]+=4;}
                break;
            case RAIN:
                if(down||Math.abs(x-lastX)+Math.abs(y-lastY)>12)ripple(x,y);
                if(Math.abs(x-duckX)<25){duckKick=5;duckX=clamp(x,15,w-15);}break;
            case STORM:if(down)strike(x);break;
            case FROST:
                float coverage=Math.min(OriGramFrostEngine.getMaximum()/100f,elapsed/Math.max(3,OriGramFrostEngine.getDuration()/7f));
                boolean hard=coverage>.62f&&OriGramFrostEngine.getOption(1);
                if(!hard||down){
                    clearAt(x,y,9+(hard?OriGramFrostEngine.getBreakArea():OriGramFrostEngine.getWipeArea())*.38f);
                    if(hard)ripple(x,y);
                }break;
            case LEAVES:
                if(OriGramLeafEngine.getOption(2))for(int i=0;i<MAX;i++)if(Math.abs(px[i]-x)<40&&Math.abs(py[i]-y)<40){
                    vx[i]+=(px[i]-x)*2.4f;vy[i]=-55;py[i]-=3;}
                break;
            case FOG:if(OriGramFogEngine.getOption(1))clearAt(x,y,10+OriGramFogEngine.getValue(3)*.45f);break;
        }
        lastX=x;lastY=y;invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        float x=event.getX()/density(),y=event.getY()/density();
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                touching=true;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                interact(x,y,true);return true;
            case MotionEvent.ACTION_MOVE:
                if(touching)interact(x,y,false);return true;
            case MotionEvent.ACTION_UP:
                if(touching)performClick();touching=false;
                if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);return true;
            case MotionEvent.ACTION_CANCEL:
                touching=false;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();if(!touching)interact(w/2,h/2,true);return true;}
}
