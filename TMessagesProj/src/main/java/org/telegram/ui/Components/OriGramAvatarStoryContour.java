package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;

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
}
