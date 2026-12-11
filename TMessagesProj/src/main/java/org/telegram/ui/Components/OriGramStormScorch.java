package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Cells.ChatMessageCell;
import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** Temporary, view-local lightning scorch marks; no permanent content changes. */
final class OriGramStormScorch {
    private static final int LIMIT = 32;
    private static final long LIFE = 90000L;
    private static final ArrayList<Mark> marks = new ArrayList<>();
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Rect visible = new Rect();
    private static final int[] origin = new int[2], hostOrigin = new int[2];
    private static final RadialGradient soot = new RadialGradient(0f, 0f, 1f,
            new int[]{0xff130f0d, 0xee241c18, 0xb3452c20, 0x665c3521, 0x005c3521},
            new float[]{0f, .29f, .55f, .79f, 1f}, Shader.TileMode.CLAMP);

    private static final class Mark {
        final WeakReference<View> target;
        final WeakReference<Object> message;
        float x, y, strength;
        long at;
        Mark(View v, float x, float y, float amount, long now) {
            target = new WeakReference<>(v);
            message = new WeakReference<>(v instanceof ChatMessageCell ? ((ChatMessageCell)v).getMessageObject() : null);
            this.x = x; this.y = y; strength = amount; at = now;
        }
        boolean valid(View v) {
            return v != null && (!(v instanceof ChatMessageCell) || message.get() != null
                    && message.get() == ((ChatMessageCell)v).getMessageObject());
        }
    }

    private OriGramStormScorch() {}
    static void clear() { marks.clear(); }
    private static boolean contains(View v, float x, float y) {
        if (!v.isShown() || v.getAlpha() < .05f || !v.getGlobalVisibleRect(visible)) return false;
        v.getLocationOnScreen(origin);
        return x >= origin[0] && y >= origin[1] && x < origin[0] + v.getWidth() && y < origin[1] + v.getHeight();
    }

    // Prefer the actual message cell or clickable/drawn control under the endpoint.
    private static View find(View v, float x, float y, int depth) {
        if (depth > 24 || !contains(v,x,y)) return null;
        if (v instanceof ChatMessageCell) return v;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)v;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View hit = find(group.getChildAt(i), x, y, depth + 1);
                if (hit != null) return hit;
            }
        }
        return v.isClickable() || v.getBackground() != null ? v : null;
    }

    private static float decay(Mark m,long now) {
        return Math.max(0f, Math.min(1f, (LIFE - (now - m.at)) / 60000f));
    }

    static void hit(View host, float x, float y, float power) {
        if (power <= 0f || x < 0f || y < 0f || x >= host.getWidth() || y >= host.getHeight()) return;
        host.getLocationOnScreen(hostOrigin);
        float sx = hostOrigin[0] + x, sy = hostOrigin[1] + y;
        View target = find(host, sx, sy, 0);
        if (target == null) return;
        target.getLocationOnScreen(origin);
        float fx = (sx - origin[0]) / Math.max(1,target.getWidth());
        float fy = (sy - origin[1]) / Math.max(1,target.getHeight());
        long now = SystemClock.uptimeMillis();
        float amount = Math.min(.72f, .24f + power * .65f);
        for (int i=marks.size()-1;i>=0;i--) {
            Mark m=marks.get(i); View owner=m.target.get();
            if (!m.valid(owner) || now-m.at >= LIFE) { marks.remove(i); continue; }
            if (owner == target) {
                m.strength=Math.min(1f,m.strength*decay(m,now)+amount);
                m.x=m.x*.65f+fx*.35f; m.y=m.y*.65f+fy*.35f; m.at=now;
                return;
            }
        }
        if (marks.size() >= LIMIT) marks.remove(0);
        marks.add(new Mark(target,fx,fy,amount,now));
    }

    static void draw(Canvas canvas, View host, float top, float bottom) {
        long now=SystemClock.uptimeMillis();
        host.getLocationOnScreen(hostOrigin);
        for (int i=marks.size()-1;i>=0;i--) {
            Mark m=marks.get(i); View target=m.target.get();
            if (!m.valid(target) || now-m.at>=LIFE) { marks.remove(i); continue; }
            if (!target.isAttachedToWindow() || !target.isShown() || target.getRootView()!=host.getRootView()) continue;
            // Do not paint the same target into a sibling overlay.
            boolean descendant=false;
            for (View v=target;v!=null;) {
                if (v==host) { descendant=true; break; }
                v=v.getParent() instanceof View ? (View)v.getParent() : null;
            }
            if (!descendant || target.getWidth()<=0 || target.getHeight()<=0) continue;
            target.getLocationOnScreen(origin);
            float left=origin[0]-hostOrigin[0], y=origin[1]-hostOrigin[1];
            float w=target.getWidth(), h=target.getHeight();
            float strength=m.strength*decay(m,now);
            float radius=Math.min(AndroidUtilities.dpf2(115f), Math.max(AndroidUtilities.dpf2(18f), Math.min(w,h)*(.40f+.50f*strength)));
            int save=canvas.save();
            canvas.clipRect(0,top,host.getWidth(),bottom);
            canvas.clipRect(left,y,left+w,y+h);
            canvas.translate(left+m.x*w,y+m.y*h);
            canvas.scale(radius,radius);
            paint.setShader(soot);
            paint.setAlpha(Math.round(225f*strength));
            canvas.drawCircle(0f,0f,1f,paint);
            paint.setShader(null);
            paint.setColor(0xff211914);
            for (int j=0;j<13;j++) {
                float a=j*2.399963f, d=.12f+(j%5)*.155f;
                paint.setAlpha(Math.round(115f*strength*(1f-d)));
                canvas.drawCircle((float)Math.cos(a)*d,(float)Math.sin(a)*d,.025f+(j%3)*.016f,paint);
            }
            canvas.restoreToCount(save);
        }
    }
}
