package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Matrix;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;

/** A deterministic illustration of enabled weather; never advances the live simulation. */
public final class OriGramStaticWeatherPreview {
    private static final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int[] LEAF_COLORS = {0xffd69035,0xffc05838,0xffe8b84c,0xff83a953,0xffeda4bb};
    private static final float[] FLAKE_X = new float[6], FLAKE_Y = new float[6];
    static {
        for (int k = 0; k < 6; k++) {
            double angle = k * Math.PI / 3;
            FLAKE_X[k] = (float) Math.cos(angle);
            FLAKE_Y[k] = (float) Math.sin(angle);
        }
    }
    private static final PreviewGradient fogGradient = new PreviewGradient(true), frostGradient = new PreviewGradient(false);
    private static final Path cellMessage = new Path(), cellMedia = new Path();
    private static final Matrix cellMatrix = new Matrix();
    private static final float[] maskEdge = new float[5], maskRadii = new float[8];
    private static final float[] edge = new float[5];
    private static final RadialGradient glow = new RadialGradient(0f,0f,1f,
            new int[]{0xfffffac2,0x88c8ff66,0x00a9e65a},new float[]{0f,.3f,1f},Shader.TileMode.CLAMP);
    private static float dp(float v) { return AndroidUtilities.dpf2(v); }
    private static float rand(int i,int seed) {
        int n=(i+1)*0x45d9f3b+seed*0x119de1f3; n=(n^(n>>>16))*0x45d9f3b;
        return (n & 0x7fffffff)/2147483647f;
    }
    private static void color(int c) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(c); }
    private static void line(Canvas c,float x,float y,float a,float b,float width,int ink) {
        color(ink); p.setStrokeWidth(dp(width)); p.setStrokeCap(Paint.Cap.ROUND); c.drawLine(x,y,a,b,p);
    }
    /** Reuse shaders across preview sizes. Only a color change rebuilds the gradient. */
    private static final class PreviewGradient {
        private final boolean vertical;
        private final Matrix matrix = new Matrix();
        private LinearGradient shader;
        private int first, middle, last;
        private float extent;

        PreviewGradient(boolean vertical) { this.vertical = vertical; }

        LinearGradient get(float size, int a, int b, int c) {
            if (shader == null || first != a || middle != b || last != c) {
                first = a; middle = b; last = c;
                shader = new LinearGradient(0, 0, vertical ? 0 : 1, vertical ? 1 : 0,
                        new int[]{a, b, c}, null, Shader.TileMode.CLAMP);
                extent = -1;
            }
            if (extent != size) {
                extent = size;
                matrix.setScale(vertical ? 1f : size, vertical ? size : 1f);
                shader.setLocalMatrix(matrix);
            }
            return shader;
        }
    }

    /** The header is the outer top of the combined preview card. */
    public static void drawCardCap(Canvas c, View card) {
        if (card.getParent() instanceof View) drawCardCap(c, (View) card.getParent(), card);
    }

    public static void drawCardCap(Canvas c, View host, View card) {
        if (card.getWidth() <= 0) return;
        if (OriGramSnowEngine.decorationsBelowSnow()) {
        OriGramSnowEngine.drawFrozenGarland(c, host, card.getX(), card.getY(), card.getX() + card.getWidth());
        }
        if (OriGramSnowEngine.capsEnabled()) OriGramSnowEngine.drawFrozenSurfaceCap(c, card.getX(), card.getY(), card.getWidth(), card.getHeight(), dp(16));
        if (!OriGramSnowEngine.decorationsBelowSnow()) {
        OriGramSnowEngine.drawFrozenGarland(c, host, card.getX(), card.getY(), card.getX() + card.getWidth());
        }
    }

    // The preview uses the same body insets and real corner radii as the chat.
    static void appendCellMasks(ThemePreviewMessagesCell chat, ChatMessageCell cell, Path messages, Path media) {
        if (cell.getVisibility() != View.VISIBLE || cell.getAlpha() <= .02f) return;
        cellMessage.rewind();
        cellMedia.rewind();
        cell.buildOriGramMessageFallMask(cellMessage, maskEdge, maskRadii);
        cell.buildOriGramMediaFallMask(cellMedia, maskRadii);
        if (!cellMedia.isEmpty()) cellMessage.op(cellMedia, Path.Op.DIFFERENCE);
        cellMatrix.set(cell.getMatrix());
        cellMatrix.postTranslate(cell.getLeft(), cell.getTop());
        cellMatrix.postConcat(chat.getMatrix());
        cellMatrix.postTranslate(chat.getLeft(), chat.getTop());
        messages.addPath(cellMessage, cellMatrix);
        media.addPath(cellMedia, cellMatrix);
    }

    public static void draw(Canvas c,View host,ThemePreviewMessagesCell chat) {
        float w=host.getWidth(),h=host.getHeight();if(w<=0||h<=0)return;
        final boolean snowCaps = OriGramSnowEngine.messagesEnabled();
        final boolean garlands = OriGramSnowEngine.contentDecorEnabled(false);
        final boolean otherDecor = OriGramSnowEngine.contentDecorEnabled(true);
        if (snowCaps || garlands || otherDecor) for(ChatMessageCell cell:chat.getCells()) {
            if(cell==null||cell.getMessageObject()==null)continue;
            float x=chat.getX()+cell.getX(), y=chat.getY()+cell.getY()+cell.getPaddingTop();
            if(!cell.isPinnedTop() && cell.getOriGramSnowTopEdge(edge)) {
                if (snowCaps) OriGramSnowEngine.drawFrozenMessageCap(c, x+edge[0], y+edge[1], x+edge[2], edge[3], edge[4]);
                OriGramSnowEngine.drawContentDecor(c, host, x+edge[0], y+edge[1], x+edge[2],
                        edge[3], edge[4], cell.getAlpha(), !garlands, false, true);
            }
        }
        drawWeather(c, host, true);
    }

    public static void drawBackground(Canvas c, View wallpaper) {
        drawWeather(c, wallpaper, false);
    }

    private static void drawWeather(Canvas c, View host, boolean foreground) {
        float w=host.getWidth(), h=host.getHeight();
        if(w<=0||h<=0)return;
        if (OriGramSnowEngine.overInterface(OriGramSnowEngine.SNOW) == foreground && (OriGramSnowEngine.fallEnabled())) {
            int save=c.save();
            int type=OriGramSnowEngine.getParticleType(), count=Math.min(100,Math.max(8,OriGramSnowEngine.getIntensity()/3));
            for(int i=0;i<count;i++){
                float x=rand(i,1)*w,y=rand(i,2)*h,r=dp(1f+rand(i,3)*1.3f);
                if(type==2){int s=c.save();c.translate(x,y);c.scale(r*4,r*4);color(0xffffffff);p.setShader(glow);if(OriGramSnowEngine.getAccentSnow())p.setColorFilter(OriGramSnowEngine.accentGlowFilter(i));c.drawCircle(0,0,1,p);p.setShader(null);p.setColorFilter(null);c.restoreToCount(s);}
                else if(type==1){for(int k=0;k<6;k++){float dx=FLAKE_X[k]*r*2.7f,dy=FLAKE_Y[k]*r*2.7f;line(c,x,y,x+dx,y+dy,.65f,OriGramSnowEngine.snowTint(0xddebfaff,i));line(c,x+dx*.6f,y+dy*.6f,x+dx*.85f-dy*.27f,y+dy*.85f+dx*.27f,.55f,OriGramSnowEngine.snowTint(0xddebfaff,i));line(c,x+dx*.6f,y+dy*.6f,x+dx*.85f+dy*.27f,y+dy*.85f-dx*.27f,.55f,OriGramSnowEngine.snowTint(0xddebfaff,i));}}
                else{color(OriGramSnowEngine.snowTint(0xcceaf6ff,i));c.drawCircle(x,y,r,p);}
            }c.restoreToCount(save);
        }
        if (OriGramSnowEngine.overInterface(OriGramSnowEngine.RAIN) == foreground && (OriGramFloodEngine.getOption(0)||OriGramFloodEngine.getWaterPercent()>0)) {
            int save=c.save();
            if(OriGramFloodEngine.getOption(0)) for(int i=0;i<Math.min(70,Math.max(8,OriGramFloodEngine.getRainIntensity()/2));i++){
                float x=rand(i,4)*w,y=rand(i,5)*h;line(c,x,y,x-dp(2),y+dp(8+rand(i,6)*12),.8f,0xaa9bd9ff);
            }
            float level=OriGramFloodEngine.getWaterPercent()/100f;
            if(level<=0&&OriGramFloodEngine.getOption(0)&&OriGramFloodEngine.getOption(4))level=Math.min(.18f,OriGramFloodEngine.getMaxPercent()/100f);
            if(level>0){float y=h*(1-level);color(0x6643bada);c.drawRect(0,y,w,h,p);line(c,0,y,w,y,1.3f,0xbb99e5ff);
                if(OriGramFloodEngine.getOption(7)){float x=w*.73f; color(0xffffd247);c.drawOval(x-dp(12),y-dp(5),x+dp(12),y+dp(8),p);c.drawCircle(x+dp(8),y-dp(7),dp(6),p);color(0xffff9134);c.drawOval(x+dp(11),y-dp(8),x+dp(18),y-dp(4),p);color(0xff332715);c.drawCircle(x+dp(10),y-dp(8),dp(1),p);}
            }c.restoreToCount(save);
        }
        if (OriGramSnowEngine.overInterface(OriGramSnowEngine.LEAVES) == foreground && (OriGramLeafEngine.enabled())) {
            int save=c.save();
            for(int i=0;i<18;i++){float x=rand(i,8)*w,y=rand(i,9)*h; if(OriGramLeafEngine.getOption(1)&&i<5)y=h-dp(5+rand(i,10)*7);
                int s=c.save();c.translate(x,y);c.rotate(rand(i,11)*360);float r=dp(3+rand(i,12)*4);color(OriGramLeafEngine.getPalette()==4?OriGramDecorColors.color(OriGramDecorColors.LEAVES,i):LEAF_COLORS[i%LEAF_COLORS.length]);c.drawOval(-r,-r*1.7f,r,r*1.7f,p);line(c,0,-r*1.4f,0,r*1.8f,.55f,0x88614125);c.restoreToCount(s);}
            c.restoreToCount(save);
        }
        if (OriGramSnowEngine.overInterface(OriGramSnowEngine.FOG) == foreground && (OriGramFogEngine.enabled())) {
            int save=c.save();
            int tint=OriGramFogEngine.getStyle()==3?(OriGramDecorColors.color(OriGramDecorColors.FOG)&0xffffff):OriGramFogEngine.getStyle()==1?0xb9d7ed:OriGramFogEngine.getStyle()==2?0xead8c2:0xd8dce1;
            int alpha=Math.min(180,Math.max(0,OriGramFogEngine.getValue(0)*2));
            color(0xffffffff);p.setShader(fogGradient.get(h,(OriGramDecorColors.usesSaved(OriGramDecorColors.FOG)?OriGramDecorColors.color(OriGramDecorColors.FOG,19)&0xffffff:tint)|(alpha<<24),(OriGramDecorColors.usesSaved(OriGramDecorColors.FOG)?OriGramDecorColors.color(OriGramDecorColors.FOG,23)&0xffffff:tint)|(alpha/3<<24),(OriGramDecorColors.usesSaved(OriGramDecorColors.FOG)?OriGramDecorColors.color(OriGramDecorColors.FOG,41)&0xffffff:tint)|(alpha<<24)));c.drawRect(0,0,w,h,p);p.setShader(null);
            c.restoreToCount(save);
        }
        if (OriGramSnowEngine.overInterface(OriGramSnowEngine.FROST) == foreground && (OriGramFrostEngine.enabled())) {
            int save=c.save();
            int alpha=Math.min(210,OriGramFrostEngine.getMaximum()*2);if(alpha>0){
            color(0xffffffff);p.setShader(frostGradient.get(w,0xbedcf0|(alpha<<24),0x0fbaddef,0xbedcf0|(alpha<<24)));c.drawRect(0,0,w,h,p);p.setShader(null);
            for(int i=0;i<24;i++){float y=rand(i,13)*h,x=i%2==0?0:w,dx=(i%2==0?1:-1)*dp(6+rand(i,14)*22);line(c,x,y,x+dx,y+dp(4),.7f,0xbbe8f8ff);line(c,x+dx*.5f,y+dp(2),x+dx*.8f,y-dp(6),.5f,0x99e8f8ff);}
            }
            c.restoreToCount(save);
        }
        if (OriGramSnowEngine.overInterface(OriGramSnowEngine.FIREWORKS) == foreground && (OriGramFireworksEngine.enabled())) {
            int save=c.save();
            OriGramFireworksEngine.drawFrozen(c,w,h);c.restoreToCount(save);
        }
        if (OriGramSnowEngine.overInterface(OriGramSnowEngine.STORM) == foreground) {
            int stormSave=c.save();
            OriGramStormEngine.drawFrozenBolt(c, host.getWidth(), host.getHeight());
            c.restoreToCount(stormSave);
        }
    }
    private OriGramStaticWeatherPreview(){}
}
