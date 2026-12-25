package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.LruCache;
import android.view.View;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Reusable story perimeter. Only custom avatar shapes allocate this cache. */
public final class OriGramAvatarStoryContour {
    private final Path photo = new Path(), expanded = new Path(), outer = new Path(), piece = new Path();
    private final Matrix matrix = new Matrix();
    private final PathMeasure measure = new PathMeasure();
    private final Paint expansionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF photoBounds = new RectF(), ringBounds = new RectF();
    private final float[] pos = new float[2];
    private OriGramAvatarShape shape;
    private float length, phase, expansionProgress;
    private OriGramAvatarShape.Expansion profileExpansion;
    private boolean clockwise;
    private boolean emptyMask;
    private Path animatedOutput;

    public OriGramAvatarStoryContour() {
        expansionPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        expansionPaint.setStrokeJoin(Paint.Join.ROUND);
        expansionPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void prepare(OriGramAvatarShape next, RectF image, RectF ring) {
        prepare(next,image,ring,0f);
    }

    public void prepare(OriGramAvatarShape next,RectF image,RectF ring,float progress) {
        if (shape == next && photoBounds.equals(image) && ringBounds.equals(ring) && expansionProgress==progress) return;
        shape = next;
        expansionProgress=progress;
        photoBounds.set(image); ringBounds.set(ring);
        length = 0;
        emptyMask = false;
        if (next == null || image.isEmpty() || ring.isEmpty()) return;
        // The native story animation determines the available gap. Offset the
        // actual path rather than merely scaling it (important for concavity).
        final float gap = Math.min((ring.width()-image.width())/2f, (ring.height()-image.height())/2f);
        final RectF bounds = gap > 0f ? image : ring;
        if (progress>0f) {
            if (profileExpansion==null) profileExpansion=new OriGramAvatarShape.Expansion();
            profileExpansion.copy(next,progress,bounds,photo);
        } else {
            next.copyPath(photo);
            matrix.setScale(bounds.width(), bounds.height());
            matrix.postTranslate(bounds.left, bounds.top);
            photo.transform(matrix);
        }
        finishContour(gap, ring);
    }

    private void finishContour(float gap, RectF ring) {
        // A transparent animation frame must not fall back to a circular story ring.
        if (photo.isEmpty()) {
            emptyMask = true;
            return;
        }
        Path source = photo;
        if (gap > .01f) {
            expansionPaint.setStrokeWidth(2f*gap);
            expanded.rewind();
            if (expansionPaint.getFillPath(photo, expanded)) {
                // Resolve overlapping strokes; keep the outermost contour.
                if (expanded.op(photo, Path.Op.UNION)) source = expanded;
            }
        }
        measure.setPath(source, true);
        int longestIndex = 0, index = 0;
        float longest = 0;
        do {
            float l = measure.getLength();
            if (l > longest) { longest=l; longestIndex=index; }
            index++;
        } while (measure.nextContour());
        measure.setPath(source, true);
        for (int j=0;j<longestIndex;j++) measure.nextContour();
        outer.rewind();
        if (longest <= 0 || !measure.getSegment(0,longest,outer,true)) return;
        outer.close();
        measure.setPath(outer,true);
        length=measure.getLength();
        if (length <= 0) return;

        // Start near 12 o'clock and follow clockwise even if Path.op changed
        // the orientation or the first vertex. Angles represent arc length.
        final int samples=96;
        float best=Float.MAX_VALUE, area=0, firstX=0, firstY=0, lastX=0, lastY=0;
        phase=0;
        for(int j=0;j<samples;j++){
            float distance=length*j/samples;
            if (!measure.getPosTan(distance,pos,null)) continue;
            float x=pos[0],y=pos[1];
            float dx=x-ring.centerX(),dy=y-ring.top;
            float score=dx*dx+dy*dy;
            if(score<best){best=score;phase=distance;}
            if(j==0){firstX=x;firstY=y;}else{area+=lastX*y-lastY*x;}
            lastX=x;lastY=y;
        }
        area+=lastX*firstY-lastY*firstX;
        clockwise=area>=0f;
    }

    public boolean draw(Canvas canvas, Paint paint, float startAngle, float sweep) {
        if (emptyMask) return true;
        if (length<=0 || paint==null) return false;
        if (Math.abs(sweep)>=359.999f) {canvas.drawPath(outer,paint);return true;}
        if (Math.abs(sweep)<=.001f) return true;
        // Paint has no direction-dependent shader, so reverse ranges may be
        // drawn forward while preserving the same visible arc.
        float angle = sweep<0f ? startAngle+sweep : startAngle;
        float span = Math.abs(sweep)*length/360f;
        float start = phase+(clockwise ? angle+90f : -(angle+90f))*length/360f;
        if(!clockwise)start-=span;
        start%=length;if(start<0)start+=length;
        piece.rewind();
        float end=start+span;
        measure.getSegment(start,Math.min(end,length),piece,true);
        if(end>length)measure.getSegment(0,end-length,piece,false);
        piece.rLineTo(0,0);
        canvas.drawPath(piece,paint);
        return true;
    }

    /**
     * Animated masks use a shared worker-baked batch, never Path.op, stroke
     * expansion or perimeter sampling on the drawing thread. Paint and story
     * segment angles remain live. Sizes are rounded to physical pixels.
     */
    public void drawAnimated(Canvas canvas, Paint paint, float startAngle, float sweep,
                             OriGramAvatarShape animated, int frame, RectF image, RectF ring,
                             View host, boolean settled) {
        if (image.isEmpty() || ring.isEmpty() || paint == null) return;
        float gap = Math.min((ring.width()-image.width())/2f, (ring.height()-image.height())/2f);
        RectF bounds = gap > .01f ? image : ring;
        AnimatedCache.Key key = new AnimatedCache.Key(animated,
                Math.max(1, Math.round(bounds.width())), Math.max(1, Math.round(bounds.height())),
                Math.max(0, Math.round(gap)));
        AnimatedCache.Batch batch = AnimatedCache.get(key, host, settled);
        if (batch == null) return; // Never show a misleading circular or stale-frame ring.
        AnimatedCache.Frame baked = batch.frames[frame];
        if (baked == null || baked.length <= 0 || Math.abs(sweep) <= .001f) return;
        Path source;
        if (Math.abs(sweep) >= 359.999f) {
            source = baked.path;
        } else {
            float angle = sweep < 0f ? startAngle+sweep : startAngle;
            float span = Math.abs(sweep)*baked.length/360f;
            float start = baked.phase+(baked.clockwise ? angle+90f : -(angle+90f))*baked.length/360f;
            if (!baked.clockwise) start -= span;
            start %= baked.length;
            if (start < 0) start += baked.length;
            piece.rewind();
            float end = start+span;
            baked.measure.getSegment(start, Math.min(end,baked.length),piece,true);
            if (end>baked.length) baked.measure.getSegment(0,end-baked.length,piece,false);
            piece.rLineTo(0,0);
            source = piece;
        }
        // Transform the path, not the canvas: gradient and stroke width stay in
        // the original screen coordinates. During a short state transition a
        // nearby cached size may be scaled until the final geometry is ready.
        matrix.setScale(bounds.width()/batch.key.width, bounds.height()/batch.key.height);
        matrix.postTranslate(bounds.left,bounds.top);
        if (animatedOutput == null) animatedOutput = new Path();
        animatedOutput.rewind();
        source.transform(matrix,animatedOutput);
        canvas.drawPath(animatedOutput,paint);
    }

    private static final class AnimatedCache {
        private static final int LIMIT = 8 * 1024 * 1024;
        private static final int MAX_POINTS = 2048;
        private static final Handler ui = new Handler(Looper.getMainLooper());
        private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r,"OriGram-story-contour");
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
        // These collections are accessed only on the UI thread.
        private static final HashSet<Key> pending = new HashSet<>();
        private static final WeakHashMap<View, Boolean> waiters = new WeakHashMap<>();
        private static final LruCache<Key, Long> retryAfter = new LruCache<>(64);
        private static final LruCache<Key, Batch> cache = new LruCache<Key, Batch>(LIMIT) {
            @Override protected int sizeOf(Key key, Batch batch) { return batch.bytes; }
            @Override protected void entryRemoved(boolean evicted, Key key, Batch oldValue, Batch newValue) {
                if (evicted) retryAfter.put(key,SystemClock.uptimeMillis()+3000L);
            }
        };

        private static final class Key {
            final OriGramAvatarShape shape;
            final int width, height, gap;
            Key(OriGramAvatarShape shape,int width,int height,int gap) {
                this.shape=shape; this.width=width; this.height=height; this.gap=gap;
            }
            @Override public boolean equals(Object obj) {
                if (!(obj instanceof Key)) return false;
                Key k=(Key)obj;
                return shape==k.shape && width==k.width && height==k.height && gap==k.gap;
            }
            @Override public int hashCode() {
                int h=System.identityHashCode(shape);
                h=31*h+width; h=31*h+height; return 31*h+gap;
            }
        }

        private static final class Frame {
            final Path path;
            final PathMeasure measure;
            final float length, phase;
            final boolean clockwise;
            final int bytes;
            Frame(OriGramAvatarStoryContour prepared) {
                // Sample once in the worker at subpixel spacing, with a hard
                // bound even for extremely complex 96x96 raster silhouettes.
                final int count=Math.max(16,Math.min(MAX_POINTS,(int)Math.ceil(prepared.length*2f)));
                Path reduced=new Path();
                float[] point=new float[2];
                for(int i=0;i<count;i++) {
                    if (!prepared.measure.getPosTan(prepared.length*i/count,point,null)) continue;
                    if(i==0) reduced.moveTo(point[0],point[1]); else reduced.lineTo(point[0],point[1]);
                }
                reduced.close();
                path=reduced;
                measure=new PathMeasure(path,true);
                length=measure.getLength();
                phase=prepared.length>0 ? prepared.phase*length/prepared.length : 0f;
                clockwise=prepared.clockwise;
                // Conservative estimate includes path and native measure.
                bytes=512+count*64;
            }
        }

        private static final class Batch {
            final Key key;
            final Frame[] frames;
            int bytes=512;
            Batch(Key key) { this.key=key; frames=new Frame[key.shape.decorationFrameCount()]; }
        }

        static Batch get(Key key, View host, boolean settled) {
            Batch result=cache.get(key);
            if(result!=null) return result;
            // Do not queue a fresh 48-frame batch for every intermediate size
            // in the native 250ms read/unread transition.
            if (!settled) {
                Batch closest=null;
                float best=Float.MAX_VALUE;
                for(Map.Entry<Key,Batch> entry:cache.snapshot().entrySet()) {
                    Key old=entry.getKey();
                    if(old.shape!=key.shape) continue;
                    float score=Math.abs(old.width-key.width)+Math.abs(old.height-key.height)
                            +2f*Math.abs(old.gap-key.gap);
                    if(score<best){best=score;closest=entry.getValue();}
                }
                return closest;
            }
            Long retry=retryAfter.get(key);
            if(retry!=null && SystemClock.uptimeMillis()<retry) return null;
            if(host!=null) waiters.put(host,Boolean.TRUE);
            if(pending.size()>=2 || !pending.add(key)) return null;
            worker.execute(() -> {
                Batch baked;
                try { baked=bake(key); }
                catch(RuntimeException | OutOfMemoryError error) { baked=null; }
                final Batch finished=baked;
                ui.post(() -> {
                    pending.remove(key);
                    if(finished!=null && finished.bytes<=LIMIT) cache.put(key,finished);
                    else retryAfter.put(key,SystemClock.uptimeMillis()+10000L);
                    ArrayList<View> views=new ArrayList<>(waiters.keySet());
                    waiters.clear();
                    for(View view:views) if(view!=null && view.isAttachedToWindow() && view.isShown()) view.invalidate();
                });
            });
            return null;
        }

        private static Batch bake(Key key) {
            Batch batch=new Batch(key);
            RectF ring=new RectF(-key.gap,-key.gap,key.width+key.gap,key.height+key.gap);
            for(int i=0;i<batch.frames.length;i++) {
                int duplicate=-1;
                for(int j=0;j<i;j++) if(key.shape.sameDecorationFrame(i,j)){duplicate=j;break;}
                if(duplicate>=0) {batch.frames[i]=batch.frames[duplicate];continue;}
                OriGramAvatarStoryContour prepared=new OriGramAvatarStoryContour();
                // Use the independent worker path, including the custom frame
                // transform. Do not initialize the ImageReceiver's UI masks.
                key.shape.copyDecorationFramePath(i,prepared.photo);
                prepared.matrix.setScale(key.width,key.height);
                prepared.photo.transform(prepared.matrix);
                prepared.finishContour(key.gap,ring);
                if(prepared.length<=0) continue; // Transparent or degenerate mask.
                Frame frame=new Frame(prepared);
                batch.frames[i]=frame;
                batch.bytes+=frame.bytes;
            }
            return batch;
        }
    }
}
