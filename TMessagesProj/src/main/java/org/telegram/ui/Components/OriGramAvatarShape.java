package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import android.graphics.Path;
import org.telegram.messenger.MessagesController;

/** Immutable, normalized avatar outline. Null means native rounded rectangle. */
public final class OriGramAvatarShape {
    public static final int MAX_POINTS = 32;
    private static final String KEY = "origram_avatar_outline_v1_";
    private static final OriGramAvatarShape[] cache = new OriGramAvatarShape[7];
    private static final boolean[] loaded = new boolean[7];
    private final float[] xy;
    private final int[] rounding;
    private final Path unitPath = new Path();
    private float[] boundarySamples;
    public static final int MASK_SIDE=96;
    private static final int MASK_BYTES=MASK_SIDE*MASK_SIDE/8;
    private final byte[] mask;
    private final float[] frame;
    private final android.graphics.Matrix maskTransform;
    private float[] maskEdges;
    static final int MAX_ANIMATION_FRAMES=48;
    private static final int MAX_ANIMATION_ENCODED=80000;
    private static final float[] SQUARE_FRAME={0,0,1,0,1,1,0,1};
    private static final java.util.WeakHashMap<android.view.View,Long> scheduledFrames=new java.util.WeakHashMap<>();
    private AnimationData animation;
    private OriGramAvatarShape[] transformedFrames;
    private String encoded;

    private static final class AnimationData {
        final byte[][] masks;
        final int frameMs,previewIndex;
        final OriGramAvatarShape[] frames;
        final String payload;
        AnimationData(byte[][] masks,int frameMs,String storedPayload){
            if(masks.length<2||masks.length>MAX_ANIMATION_FRAMES||frameMs<80||frameMs>1000)throw new IllegalArgumentException("Invalid animation");
            this.masks=masks;this.frameMs=frameMs;frames=new OriGramAvatarShape[masks.length];
            int preview=-1;
            for(int i=0;i<masks.length;i++){
                if(masks[i].length!=MASK_BYTES)throw new IllegalArgumentException("Invalid frame");
                if(preview<0)for(byte b:masks[i])if(b!=0){preview=i;break;}
            }
            if(preview<0)throw new IllegalArgumentException("Empty animation");
            previewIndex=preview;
            // Decoding an existing preset already verified the compressed stream.
            if(storedPayload!=null){
                payload=storedPayload;
                return;
            }
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            try(java.util.zip.DeflaterOutputStream out=new java.util.zip.DeflaterOutputStream(bytes)){
                for(byte[] mask:masks)out.write(mask);
            }catch(java.io.IOException ex){throw new IllegalArgumentException(ex);}
            payload=android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP);
        }
        synchronized OriGramAvatarShape frame(int index){
            OriGramAvatarShape result=frames[index];
            if(result==null){
                // Hold frames in GIF, APNG and WebP often repeat the same bitmap.
                for(int i=0;i<frames.length;i++){
                    if(frames[i]!=null&&java.util.Arrays.equals(masks[i],masks[index]))return frames[index]=frames[i];
                }
                frames[index]=result=new OriGramAvatarShape(masks[index],null,true);
            }
            return result;
        }
    }
    private OriGramAvatarShape(AnimationData data,float[] corners){
        this(data.frame(data.previewIndex),corners==null?SQUARE_FRAME:corners);
        animation=data;
    }
    private OriGramAvatarShape(OriGramAvatarShape source,float[] corners){
        xy=new float[0];rounding=new int[0];mask=source.mask;frame=corners.clone();
        maskTransform=new android.graphics.Matrix();
        if(!validFrame(frame)||!maskTransform.setPolyToPoly(SQUARE_FRAME,0,frame,0,4))
            throw new IllegalArgumentException("Invalid animated mask frame");
        unitPath.set(source.unitPath);unitPath.transform(maskTransform);
    }
    public boolean isAnimated(){return animation!=null;}
    public int currentFrameIndex(){
        return animation==null ? 0 : (int)((android.os.SystemClock.uptimeMillis()/animation.frameMs)%animation.masks.length);
    }
    public OriGramAvatarShape currentFrame(){return frameAt(currentFrameIndex());}
    public OriGramAvatarShape frameAt(int index){
        if(animation==null)return this;
        OriGramAvatarShape source=animation.frame(index);
        if(java.util.Arrays.equals(frame,SQUARE_FRAME))return source;
        if(transformedFrames==null)transformedFrames=new OriGramAvatarShape[animation.masks.length];
        OriGramAvatarShape result=transformedFrames[index];
        if(result==null){
            try{transformedFrames[index]=result=new OriGramAvatarShape(source,frame);}
            catch(IllegalArgumentException ex){return this;}
        }
        return result;
    }
    int decorationFrameCount(){return animation==null?1:animation.masks.length;}
    boolean sameDecorationFrame(int a,int b){
        return animation==null||java.util.Arrays.equals(animation.masks[a],animation.masks[b]);
    }
    // Worker uses independent paths; no lock on AnimationData.frame or UI cache.
    void copyDecorationFramePath(int index, Path out){
        if(animation==null)copyPath(out);
        else new OriGramAvatarShape(animation.masks[index],null,true).copyPath(out);
        if(animation!=null&&!java.util.Arrays.equals(frame,SQUARE_FRAME)){
            android.graphics.Matrix transform=new android.graphics.Matrix();
            transform.setPolyToPoly(SQUARE_FRAME,0,frame,0,4);
            out.transform(transform);
        }
    }
    /** Invalidate only an attached view that actually draws a visible animation. */
    public void scheduleFrame(android.view.View view){
        if(animation==null||view==null||!view.isAttachedToWindow()||!view.isShown()||view.getWindowVisibility()!=android.view.View.VISIBLE)return;
        long now=android.os.SystemClock.uptimeMillis();
        long delay=animation.frameMs-now%animation.frameMs;
        long deadline=now+delay;
        Long pending=scheduledFrames.get(view);
        if(pending!=null&&pending>now&&pending<=deadline)return;
        scheduledFrames.put(view,deadline);
        view.postInvalidateDelayed(Math.max(1,delay));
    }
    static OriGramAvatarShape fromAnimation(byte[][] frames,int frameMs){
        if(frames==null||frames.length<2)return null;
        boolean different=false;
        for(int i=1;i<frames.length;i++)if(!java.util.Arrays.equals(frames[0],frames[i])){different=true;break;}
        if(!different)return null;
        try{
            AnimationData data=new AnimationData(frames,frameMs,null);
            for(int i=0;i<frames.length;i++)data.frame(i);
            return new OriGramAvatarShape(data,null);
        }catch(IllegalArgumentException ex){return null;}
    }

    private OriGramAvatarShape(float[] points, int[] corners) {
        mask=null;frame=null;maskTransform=null;
        xy = points.clone();
        rounding = corners.clone();
        buildPath();
    }

    private OriGramAvatarShape(byte[] bits){this(bits,null);}
    private OriGramAvatarShape(byte[] bits,float[] corners){this(bits,corners,false);}
    private OriGramAvatarShape(byte[] bits,float[] corners,boolean wholeSquare){
        xy=new float[0];rounding=new int[0];mask=bits.clone();
        android.graphics.Region region=new android.graphics.Region();
        for(int y=0;y<MASK_SIDE;y++){
            int x=0;
            while(x<MASK_SIDE){
                if(!maskAt(x,y)){x++;continue;}
                int left=x++;while(x<MASK_SIDE&&maskAt(x,y))x++;
                region.op(left,y,x,y+1,android.graphics.Region.Op.UNION);
            }
        }
        region.getBoundaryPath(unitPath);
        android.graphics.Matrix matrix=new android.graphics.Matrix();
        matrix.setScale(1f/MASK_SIDE,1f/MASK_SIDE);unitPath.transform(matrix);
        android.graphics.RectF bounds=new android.graphics.RectF();unitPath.computeBounds(bounds,true);
        float[] original=wholeSquare?SQUARE_FRAME.clone():new float[]{bounds.left,bounds.top,bounds.right,bounds.top,bounds.right,bounds.bottom,bounds.left,bounds.bottom};
        frame=corners==null?original:corners.clone();
        maskTransform=new android.graphics.Matrix();
        if(corners!=null){
            if(!validFrame(frame)||!maskTransform.setPolyToPoly(original,0,frame,0,4))
                throw new IllegalArgumentException("Invalid mask frame");
            unitPath.transform(maskTransform);
        }
    }
    public float[] maskFrame(){return frame==null?null:frame.clone();}
    private static boolean validFrame(float[] a){
        if(a==null||a.length!=8)return false;
        for(float v:a)if(!Float.isFinite(v)||v<0f||v>1f)return false;
        for(int i=0;i<4;i++){
            int j=(i+1)%4,k=(i+2)%4;
            if(cross(a[i*2],a[i*2+1],a[j*2],a[j*2+1],a[k*2],a[k*2+1])<.000001f)return false;
        }
        return true;
    }
    private static float frameCross(float[] a,int i){
        int j=(i+1)%4,k=(i+2)%4;
        return cross(a[2*i],a[2*i+1],a[2*j],a[2*j+1],a[2*k],a[2*k+1]);
    }
    public OriGramAvatarShape moveMaskCorner(int i,float x,float y){
        if(mask==null||i<0||i>3||!Float.isFinite(x)||!Float.isFinite(y))return this;
        float[] a=frame.clone();a[2*i]=Math.max(0,Math.min(1,x));a[2*i+1]=Math.max(0,Math.min(1,y));
        if(java.util.Arrays.equals(a,frame))return this;
        // Each corner cross product is affine when only one vertex moves.
        // Clip the requested segment at the first convexity/conditioning limit.
        // The three stationary vertices set a scale-independent safety margin.
        float margin=Math.max(.000001f,frameCross(frame,(i+1)%4)*.02f);
        float t=1f;
        for(int j=0;j<4;j++){
            float from=frameCross(frame,j),to=frameCross(a,j);
            float min=Math.max(.000001f,Math.min(from,margin));
            if(to<min&&to<from)t=Math.min(t,Math.max(0f,(from-min)/(from-to)));
        }
        if(t<1f){
            t*=.9999f;
            a[2*i]=frame[2*i]+(a[2*i]-frame[2*i])*t;
            a[2*i+1]=frame[2*i+1]+(a[2*i+1]-frame[2*i+1])*t;
        }
        if(!validFrame(a)||java.util.Arrays.equals(a,frame))return this;
        try{return animation==null?new OriGramAvatarShape(mask,a):new OriGramAvatarShape(animation,a);}catch(IllegalArgumentException ex){return this;}
    }
    private boolean maskAt(int x,int y){int i=y*MASK_SIDE+x;return (mask[i>>3]&(1<<(i&7)))!=0;}
    public boolean isMask(){return mask!=null;}
    static byte[] maskBytes(android.graphics.Bitmap bitmap){
        if(bitmap.getWidth()!=MASK_SIDE||bitmap.getHeight()!=MASK_SIDE)throw new IllegalArgumentException("Invalid mask size");
        int[] pixels=new int[MASK_SIDE*MASK_SIDE];bitmap.getPixels(pixels,0,MASK_SIDE,0,0,MASK_SIDE,MASK_SIDE);
        byte[] bits=new byte[MASK_BYTES];
        for(int i=0;i<pixels.length;i++)if((pixels[i]>>>24)>=128)bits[i>>3]|=(byte)(1<<(i&7));
        return bits;
    }
    public static OriGramAvatarShape fromMask(android.graphics.Bitmap bitmap){
        if(bitmap.getWidth()!=MASK_SIDE||bitmap.getHeight()!=MASK_SIDE)return null;
        byte[] bits=maskBytes(bitmap);
        for(byte b:bits)if(b!=0)return new OriGramAvatarShape(bits);
        return null;
    }
    public int size() { return rounding.length; }
    public float x(int i) { return xy[i * 2]; }
    public float y(int i) { return xy[i * 2 + 1]; }
    public int radius(int i) { return rounding[i]; }
    public void copyPath(Path out) { out.set(unitPath); }

    /** Project a normalized target onto the actual rounded outline. */
    public void nearestBoundary(float x, float y, float[] out) {
        if(animation!=null){
            OriGramAvatarShape active=currentFrame();
            if(active!=this){active.nearestBoundary(x,y,out);return;}
        }
        if(mask!=null){
            if(maskEdges==null){
                float[] edges=OriGramMaskBoundary.segments(mask,MASK_SIDE);
                maskTransform.mapPoints(edges);
                maskEdges=edges;
            }
            if(maskEdges.length==0){out[0]=x;out[1]=y;return;}
            float best=Float.MAX_VALUE;
            for(int j=0;j<maskEdges.length;j+=4){
                float ax=maskEdges[j],ay=maskEdges[j+1],dx=maskEdges[j+2]-ax,dy=maskEdges[j+3]-ay;
                float length=dx*dx+dy*dy;if(length<=0)continue;
                float t=Math.max(0,Math.min(1,((x-ax)*dx+(y-ay)*dy)/length));
                float px=ax+t*dx,py=ay+t*dy,d=(px-x)*(px-x)+(py-y)*(py-y);
                if(d<best){best=d;out[0]=px;out[1]=py;}
            }
            return;
        }
        if (boundarySamples == null) {
            android.graphics.PathMeasure measure = new android.graphics.PathMeasure(unitPath, true);
            final int count = 128;
            float[] samples = new float[(count + 1) * 2];
            float[] pos = new float[2];
            for (int j = 0; j <= count; j++) {
                measure.getPosTan(measure.getLength() * (j % count) / count, pos, null);
                samples[2*j] = pos[0]; samples[2*j+1] = pos[1];
            }
            boundarySamples = samples;
        }
        float best = Float.MAX_VALUE;
        for (int j = 0; j < boundarySamples.length - 2; j += 2) {
            float ax = boundarySamples[j], ay = boundarySamples[j+1];
            float dx = boundarySamples[j+2] - ax, dy = boundarySamples[j+3] - ay;
            float length = dx*dx + dy*dy;
            if (length <= 0f) continue;
            float t = Math.max(0f, Math.min(1f, ((x-ax)*dx+(y-ay)*dy)/length));
            float px = ax+t*dx, py = ay+t*dy;
            float distance = (px-x)*(px-x)+(py-y)*(py-y);
            if (distance < best) { best=distance; out[0]=px; out[1]=py; }
        }
    }

    private void buildPath() {
        for (int i = 0; i < size(); i++) {
            int p = (i + size() - 1) % size(), n = (i + 1) % size();
            float k = rounding[i] * .0049f;
            float ax = x(i) + (x(p) - x(i)) * k, ay = y(i) + (y(p) - y(i)) * k;
            float bx = x(i) + (x(n) - x(i)) * k, by = y(i) + (y(n) - y(i)) * k;
            if (i == 0) unitPath.moveTo(ax, ay); else unitPath.lineTo(ax, ay);
            unitPath.quadTo(x(i), y(i), bx, by);
        }
        unitPath.close();
    }

    private static float cross(float ax, float ay, float bx, float by, float cx, float cy) {
        return (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
    }
    private static boolean intersects(float[] a, int i, int j, int k, int l) {
        float ax=a[2*i], ay=a[2*i+1], bx=a[2*j], by=a[2*j+1];
        float cx=a[2*k], cy=a[2*k+1], dx=a[2*l], dy=a[2*l+1];
        if (Math.max(ax,bx) < Math.min(cx,dx) || Math.max(cx,dx) < Math.min(ax,bx)
                || Math.max(ay,by) < Math.min(cy,dy) || Math.max(cy,dy) < Math.min(ay,by)) return false;
        return cross(ax,ay,bx,by,cx,cy)*cross(ax,ay,bx,by,dx,dy) <= 0
                && cross(cx,cy,dx,dy,ax,ay)*cross(cx,cy,dx,dy,bx,by) <= 0;
    }
    private static OriGramAvatarShape validated(float[] a, int[] r) {
        int n = r.length;
        if (n < 3 || n > MAX_POINTS || a.length != n*2) return null;
        float area=0;
        for (int i=0;i<n;i++) {
            int j=(i+1)%n;
            float x=a[2*i], y=a[2*i+1], nx=a[2*j], ny=a[2*j+1];
            if (!Float.isFinite(x)||!Float.isFinite(y)||x<0||x>1||y<0||y>1||r[i]<0||r[i]>100
                    || Math.hypot(x-nx,y-ny)<.012) return null;
            area += x*ny-y*nx;
            for (int k=i+1;k<n;k++) {
                int l=(k+1)%n;
                if (i==k||i==l||j==k||j==l) continue;
                if (intersects(a,i,j,k,l)) return null;
            }
        }
        return Math.abs(area) < .05f ? null : new OriGramAvatarShape(a,r);
    }

    public OriGramAvatarShape move(int i, float x, float y) {
        if(mask!=null)return this;
        float[] a=xy.clone(); a[i*2]=Math.max(0,Math.min(1,x)); a[i*2+1]=Math.max(0,Math.min(1,y));
        if(a[i*2]==xy[i*2]&&a[i*2+1]==xy[i*2+1])return this;
        OriGramAvatarShape next=validated(a,rounding); return next==null?this:next;
    }
    public OriGramAvatarShape round(int i, int value) {
        if(mask!=null)return this;
        int[] r=rounding.clone();
        value=Math.max(0,Math.min(100,value));
        if (i<0) java.util.Arrays.fill(r,value); else r[i]=value;
        return java.util.Arrays.equals(r,rounding)?this:new OriGramAvatarShape(xy,r);
    }
    public OriGramAvatarShape insert(int after, float x, float y) {
        if(mask!=null)return this;
        if(size()>=MAX_POINTS) return this;
        int n=after+1;
        float[] a=new float[xy.length+2]; int[] r=new int[size()+1];
        System.arraycopy(xy,0,a,0,n*2); System.arraycopy(xy,n*2,a,n*2+2,xy.length-n*2);
        System.arraycopy(rounding,0,r,0,n); System.arraycopy(rounding,n,r,n+1,size()-n);
        a[n*2]=x; a[n*2+1]=y; r[n]=0;
        OriGramAvatarShape next=validated(a,r); return next==null?this:next;
    }
    public OriGramAvatarShape remove(int i) {
        if(mask!=null)return this;
        if(size()<=3) return this;
        float[] a=new float[xy.length-2]; int[] r=new int[size()-1];
        System.arraycopy(xy,0,a,0,i*2); System.arraycopy(xy,i*2+2,a,i*2,xy.length-i*2-2);
        System.arraycopy(rounding,0,r,0,i); System.arraycopy(rounding,i+1,r,i,size()-i-1);
        OriGramAvatarShape next=validated(a,r); return next==null?this:next;
    }
    // A mirror reverses cyclic vertex order. Accept only a complete pairing
    // so editing cannot silently move an unrelated vertex on an irregular shape.
    public static final int MIRROR_NONE=0, MIRROR_VERTICAL=1, MIRROR_HORIZONTAL=2;
    private static float mirrorX(float x,int mode){return mode==MIRROR_VERTICAL?1f-x:x;}
    private static float mirrorY(float y,int mode){return mode==MIRROR_HORIZONTAL?1f-y:y;}
    public int[] mirrorPairs(int mode){
        if(mode==MIRROR_NONE)return null;
        final int n=size();
        for(int offset=0;offset<n;offset++){
            int[] pair=new int[n];boolean valid=true;
            for(int i=0;i<n;i++){
                int j=(offset-i+n)%n;pair[i]=j;
                if(Math.abs(x(j)-mirrorX(x(i),mode))>.003f
                        || Math.abs(y(j)-mirrorY(y(i),mode))>.003f){valid=false;break;}
            }
            if(valid)return pair;
        }
        return null;
    }
    public OriGramAvatarShape symmetric(int mode){
        int[] pair=mirrorPairs(mode);if(pair==null)return this;
        float[] a=xy.clone();int[] r=rounding.clone();
        for(int i=0;i<size();i++){
            int j=pair[i];if(j<i)continue;
            float xx=(x(i)+mirrorX(x(j),mode))/2f, yy=(y(i)+mirrorY(y(j),mode))/2f;
            a[2*i]=xx;a[2*i+1]=yy;a[2*j]=mirrorX(xx,mode);a[2*j+1]=mirrorY(yy,mode);
            r[i]=r[j]=(rounding[i]+rounding[j]+1)/2;
        }
        if(java.util.Arrays.equals(a,xy)&&java.util.Arrays.equals(r,rounding))return this;
        OriGramAvatarShape next=validated(a,r);return next==null?this:next;
    }
    public OriGramAvatarShape moveMirrored(int i,float x,float y,int mode){
        int[] pair=mirrorPairs(mode);if(pair==null)return move(i,x,y);
        int j=pair[i];x=Math.max(0,Math.min(1,x));y=Math.max(0,Math.min(1,y));
        if(i==j){if(mode==MIRROR_VERTICAL)x=.5f;else y=.5f;}
        if(x==x(i)&&y==y(i))return this;
        float[] a=xy.clone();a[2*i]=x;a[2*i+1]=y;a[2*j]=mirrorX(x,mode);a[2*j+1]=mirrorY(y,mode);
        OriGramAvatarShape next=validated(a,rounding);return next==null?this:next;
    }
    public OriGramAvatarShape roundMirrored(int i,int value,int mode){
        int[] pair=mirrorPairs(mode);if(i<0||pair==null)return round(i,value);
        int[] r=rounding.clone();r[i]=r[pair[i]]=Math.max(0,Math.min(100,value));
        return java.util.Arrays.equals(r,rounding)?this:new OriGramAvatarShape(xy,r);
    }
    public int insertedIndex(int after,int mode){
        int[] pair=mirrorPairs(mode);
        int other=pair==null?after:pair[(after+1)%size()];
        return after+1+(other<after?1:0);
    }
    public OriGramAvatarShape insertMirrored(int after,float x,float y,int mode){
        int[] pair=mirrorPairs(mode);if(pair==null)return insert(after,x,y);
        int other=pair[(after+1)%size()];
        if(other==after){
            // A self-mirrored edge has exactly one fixed point at its midpoint.
            int next=(after+1)%size();
            return insert(after,(x(after)+x(next))/2f,(y(after)+y(next))/2f);
        }
        if(size()+2>MAX_POINTS)return this;
        float[] a=new float[(size()+2)*2];int[] r=new int[size()+2];int n=0;
        for(int k=0;k<size();k++){
            a[2*n]=x(k);a[2*n+1]=y(k);r[n++]=rounding[k];
            if(k==after||k==other){
                a[2*n]=k==after?x:mirrorX(x,mode);
                a[2*n+1]=k==after?y:mirrorY(y,mode);r[n++]=0;
            }
        }
        OriGramAvatarShape next=validated(a,r);return next==null?this:next;
    }
    public OriGramAvatarShape removeMirrored(int i,int mode){
        int[] pair=mirrorPairs(mode);if(pair==null||pair[i]==i)return remove(i);
        if(size()<5)return this;
        float[] a=new float[(size()-2)*2];int[] r=new int[size()-2];int n=0;
        for(int k=0;k<size();k++)if(k!=i&&k!=pair[i]){
            a[2*n]=x(k);a[2*n+1]=y(k);r[n++]=rounding[k];
        }
        OriGramAvatarShape next=validated(a,r);return next==null?this:next;
    }
    public OriGramAvatarShape rotateQuarter(){
        if(mask!=null)return this;
        float[] a=xy.clone();for(int i=0;i<size();i++){a[2*i]=1f-y(i);a[2*i+1]=x(i);}
        return new OriGramAvatarShape(a,rounding);
    }
    /** Convert the native radius into an editable, approximately equivalent outline. */
    public static OriGramAvatarShape editableNative(int radius){
        float r=Math.max(0f,Math.min(.5f,radius/56f));
        if(r<.04f)return square(Math.round(r*200));
        float[] a=new float[32];int[] corners=new int[16];int n=0;
        for(int k=0;k<4;k++){
            float cx=(k==0||k==3)?1f-r:r,cy=k<2?1f-r:r;
            // Clockwise: bottom right, bottom left, top left, top right.
            for(int j=0;j<4;j++){
                double angle=(k*90+j*30)*Math.PI/180;
                float xx=cx+r*(float)Math.cos(angle),yy=cy+r*(float)Math.sin(angle);
                xx=Math.max(0f,Math.min(1f,xx)); yy=Math.max(0f,Math.min(1f,yy));
                if(n>0&&Math.hypot(xx-a[2*n-2],yy-a[2*n-1])<.012)continue;
                if(n>0&&Math.hypot(xx-a[0],yy-a[1])<.012)continue;
                a[2*n]=xx;a[2*n+1]=yy;corners[n++]=35;
            }
        }
        OriGramAvatarShape next=validated(java.util.Arrays.copyOf(a,n*2),java.util.Arrays.copyOf(corners,n));
        return next==null?square(Math.round(r*200)):next;
    }

    public static OriGramAvatarShape polygon(int n, boolean star, int rounding) {
        return polygon(n,star,rounding,49);
    }

    /** Depth is the inward displacement as a percentage of the outer radius. */
    public static OriGramAvatarShape polygon(int n,boolean star,int rounding,int depth) {
        n=Math.max(3,Math.min(star?MAX_POINTS/2:MAX_POINTS,n));
        rounding=Math.max(0,Math.min(100,rounding));
        depth=Math.max(10,Math.min(75,depth));
        int count=star?n*2:n; float[] a=new float[count*2]; int[] r=new int[count];
        for(int i=0;i<count;i++){
            double angle=2*Math.PI*i/count-Math.PI/2;
            float rad=star&&i%2!=0?.49f*(1-depth/100f):.49f;
            a[2*i]=.5f+(float)Math.cos(angle)*rad; a[2*i+1]=.5f+(float)Math.sin(angle)*rad;
            r[i]=rounding;
        }
        return new OriGramAvatarShape(a,r);
    }

    public OriGramAvatarShape flip(boolean horizontal) {
        if(mask!=null)return this;
        float[] a=xy.clone();
        for(int i=0;i<size();i++) {
            if(horizontal)a[2*i]=1f-x(i);else a[2*i+1]=1f-y(i);
        }
        return new OriGramAvatarShape(a,rounding);
    }

    /** Fit the editing geometry uniformly, preserving the original mask pixels and rounding. */
    public OriGramAvatarShape fit() {
        // Animation frames can have different occupied bounds. Do not normalize
        // one preview frame and accidentally crop the rest of the animation.
        if(isAnimated())return this;
        float[] source=mask!=null?frame:xy;
        float l=1,t=1,r=0,b=0;
        for(int i=0;i<source.length;i+=2){
            l=Math.min(l,source[i]);t=Math.min(t,source[i+1]);
            r=Math.max(r,source[i]);b=Math.max(b,source[i+1]);
        }
        float extent=Math.max(r-l,b-t);
        if(!Float.isFinite(extent)||extent<=.0001f)return this;
        float cx=(l+r)/2f,cy=(t+b)/2f;
        // Already centered and fitted; avoid numerical drift on repeated taps.
        if(Math.abs(extent-1f)<.00001f&&Math.abs(cx-.5f)<.00001f&&Math.abs(cy-.5f)<.00001f)return this;
        float scale=1f/extent;
        float[] a=source.clone();
        for(int i=0;i<a.length;i+=2){
            a[i]=Math.max(0f,Math.min(1f,.5f+(source[i]-cx)*scale));
            a[i+1]=Math.max(0f,Math.min(1f,.5f+(source[i+1]-cy)*scale));
        }
        if(java.util.Arrays.equals(a,source))return this;
        if(mask!=null){
            try{return new OriGramAvatarShape(mask,a);}catch(IllegalArgumentException ex){return this;}
        }
        OriGramAvatarShape next=validated(a,rounding);return next==null?this:next;
    }
    public static OriGramAvatarShape square(int radius) {
        return new OriGramAvatarShape(new float[]{0,0,1,0,1,1,0,1},new int[]{radius,radius,radius,radius});
    }
    public static OriGramAvatarShape heart() {
        float[] a={.5f,.22f,.33f,.04f,.12f,.06f,.01f,.26f,.1f,.5f,.3f,.74f,.5f,.98f,.7f,.74f,.9f,.5f,.99f,.26f,.88f,.06f,.67f,.04f};
        int[] r={15,70,80,85,70,45,5,45,70,85,80,70};
        return new OriGramAvatarShape(a,r);
    }
    String encode() {
        if(encoded!=null)return encoded;
        if(animation!=null){
            StringBuilder result=new StringBuilder("anim:").append(animation.frameMs).append(':')
                    .append(animation.masks.length).append(':').append(animation.payload).append(':');
            for(int i=0;i<8;i++){if(i>0)result.append(',');result.append(frame[i]);}
            return encoded=result.toString();
        }
        if(mask!=null){
            StringBuilder result=new StringBuilder("mask:").append(android.util.Base64.encodeToString(mask,android.util.Base64.NO_WRAP)).append(':');
            for(int i=0;i<8;i++){if(i>0)result.append(',');result.append(frame[i]);}
            return encoded=result.toString();
        }
        StringBuilder b=new StringBuilder();
        for(int i=0;i<size();i++){
            if(i>0)b.append(';');
            b.append(x(i)).append(',').append(y(i)).append(',').append(radius(i));
        }
        return encoded=b.toString();
    }
    static OriGramAvatarShape decode(String value) {
        if(value==null||value.isEmpty()||value.length()>MAX_ANIMATION_ENCODED)return null;
        try{
            if(value.startsWith("anim:")){
                String[] parts=value.split(":",5);if(parts.length!=5)return null;
                int ms=Integer.parseInt(parts[1]),count=Integer.parseInt(parts[2]);
                if(count<2||count>MAX_ANIMATION_FRAMES||ms<80||ms>1000)return null;
                String[] coords=parts[4].split(",");if(coords.length!=8)return null;
                float[] corners=new float[8];for(int i=0;i<8;i++)corners[i]=Float.parseFloat(coords[i]);
                if(!validFrame(corners))return null;
                byte[] compressed=android.util.Base64.decode(parts[3],android.util.Base64.NO_WRAP);
                byte[][] frames=new byte[count][MASK_BYTES];
                try(java.io.DataInputStream in=new java.io.DataInputStream(new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(compressed)))){
                    for(byte[] frame:frames)in.readFully(frame);
                    if(in.read()!=-1)return null;
                }catch(java.io.IOException ex){return null;}
                return new OriGramAvatarShape(new AnimationData(frames,ms,parts[3]),corners);
            }
            if(value.length()>4096)return null;
            if(value.startsWith("mask:")){
                String[] parts=value.substring(5).split(":",-1);
                if(parts.length>2)return null;
                byte[] bits=android.util.Base64.decode(parts[0],android.util.Base64.NO_WRAP);
                if(bits.length!=MASK_BYTES)return null;
                float[] corners=null;
                if(parts.length==2){
                    String[] coords=parts[1].split(",");if(coords.length!=8)return null;
                    corners=new float[8];for(int i=0;i<8;i++)corners[i]=Float.parseFloat(coords[i]);
                    if(!validFrame(corners))return null;
                }
                for(byte b:bits)if(b!=0)return new OriGramAvatarShape(bits,corners);
                return null;
            }
            String[] p=value.split(";"); if(p.length<3||p.length>MAX_POINTS)return null;
            float[] a=new float[p.length*2];int[] r=new int[p.length];
            for(int i=0;i<p.length;i++){
                String[] t=p[i].split(","); if(t.length!=3)return null;
                a[i*2]=Float.parseFloat(t[0]);a[i*2+1]=Float.parseFloat(t[1]);r[i]=Integer.parseInt(t[2]);
            }
            return validated(a,r);
        }catch(RuntimeException e){return null;}
    }
    public static int typeForPeer(org.telegram.tgnet.TLObject peer) {
        int type = -1;
        if (peer instanceof org.telegram.tlgen.TLGen_User) {
            org.telegram.tlgen.TLGen_User user = (org.telegram.tlgen.TLGen_User) peer;
            if (!org.telegram.messenger.UserObject.isReplyUser(user)
                    && !org.telegram.messenger.UserObject.isAnonymous(user)) {
                type = user.bot ? org.telegram.ui.Cells.DialogCell.ORIGRAM_AVATAR_BOT
                        : org.telegram.ui.Cells.DialogCell.ORIGRAM_AVATAR_PERSON;
            }
        } else if (peer instanceof org.telegram.tlgen.TLGen_Chat) {
            org.telegram.tlgen.TLGen_Chat chat = (org.telegram.tlgen.TLGen_Chat) peer;
            if (!chat.monoforum && !org.telegram.messenger.ChatObject.isCommunity(chat)) {
                type = chat.forum ? org.telegram.ui.Cells.DialogCell.ORIGRAM_AVATAR_FORUM
                        : org.telegram.messenger.ChatObject.isChannelAndNotMegaGroup(chat)
                        ? org.telegram.ui.Cells.DialogCell.ORIGRAM_AVATAR_CHANNEL
                        : org.telegram.ui.Cells.DialogCell.ORIGRAM_AVATAR_GROUP;
            }
        }
        return type;
    }

    public static OriGramAvatarShape forPeer(org.telegram.tgnet.TLObject peer) {
        OriGramAvatarExceptions.Entry exception=OriGramAvatarExceptions.get(peer);
        if(exception!=null)return exception.shape;
        int type=typeForPeer(peer);
        return type<0 ? null : get(type);
    }

    public static int radiusForPeer(org.telegram.tgnet.TLObject peer,int nativeRadius,int fullRadius) {
        int type=typeForPeer(peer);
        int radius = nativeRadius;
        if (type >= 0) {
            final OriGramAvatarExceptions.Entry exception=OriGramAvatarExceptions.get(peer);
            if (exception!=null) return Math.round(fullRadius*exception.radius/28f);
            final int value = org.telegram.ui.Cells.DialogCell.getOriGramTypedAvatarRadius(type);
            final int baseline = org.telegram.ui.Cells.DialogCell.defaultOriGramTypedAvatarRadius(type);
            // Preserve each surface's native forum radius at the default setting.
            radius = value <= baseline ? Math.round(nativeRadius * value / (float)baseline)
                    : Math.round(nativeRadius + (fullRadius-nativeRadius)*(value-baseline)/(float)(28-baseline));
        }
        return radius;
    }

    /** Opt in only at a known peer-avatar surface, never at arbitrary ImageReceivers. */
    public static void applyTo(org.telegram.messenger.ImageReceiver receiver,
                               org.telegram.tgnet.TLObject peer, int nativeRadius, int fullRadius) {
        OriGramAvatarShape shape=forPeer(peer);
        int radius=shape==null ? radiusForPeer(peer,nativeRadius,fullRadius) : 0;
        receiver.setOriGramAvatarShape(shape);
        int[] old = receiver.getRoundRadius();
        if (old[0]!=radius || old[1]!=radius || old[2]!=radius || old[3]!=radius) {
            receiver.setRoundRadius(radius);
            receiver.invalidate();
        }
    }

    /**
     * Reusable normalized expansion. A rounded outward offset fills concavities
     * continuously without pairing unrelated vertices or introducing crossings.
     * The final rectangle is exact; this object belongs to one UI animation.
     */
    public static final class Expansion {
        private final Path original=new Path(), grown=new Path(), unit=new Path(), frame=new Path();
        private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Matrix matrix=new android.graphics.Matrix();
        private OriGramAvatarShape shape;
        private float fraction=-1f;
        private MaskExpansion maskExpansion;
        public Expansion() {
            paint.setStyle(android.graphics.Paint.Style.FILL_AND_STROKE);
            paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            frame.addRect(0f,0f,1f,1f,Path.Direction.CW);
        }
        public void copy(OriGramAvatarShape next,float progress,android.graphics.RectF bounds,Path out) {
            progress=Math.max(0f,Math.min(1f,progress));
            if(next!=null)next=next.currentFrame();
            if (shape!=next || fraction!=progress) {
                shape=next; fraction=progress;
                unit.rewind();
                if (progress>=1f || next==null) unit.set(frame);
                else {
                    next.copyPath(original);
                    unit.set(original);
                    if (progress>0f && next.isMask()) {
                        if (maskExpansion==null) maskExpansion=new MaskExpansion();
                        maskExpansion.copy(next,progress,unit);
                    } else if (progress>0f) {
                        // sqrt(2) is the maximum distance between points in the unit square.
                        paint.setStrokeWidth(2f*1.414214f*progress);
                        grown.rewind();
                        if (paint.getFillPath(original,grown) && grown.op(original,Path.Op.UNION)
                                && grown.op(frame,Path.Op.INTERSECT) && !grown.isEmpty()) unit.set(grown);
                    }
                }
            }
            out.set(unit);
            matrix.setScale(bounds.width(),bounds.height());
            matrix.postTranslate(bounds.left,bounds.top);
            out.transform(matrix);
        }
    }

    /**
     * Raster masks can contain thousands of edges. A bounded distance field avoids
     * stroking and intersecting their complete vector contours on every animation frame.
     * The exact source path is still used at progress zero; progress one is the square.
     */
    private static final class MaskExpansion {
        private static final int SIDE=128, INF=1<<20;
        private final int[] distance=new int[SIDE*SIDE];
        private final Path rasterPath=new Path(), expandedPath=new Path();
        private final android.graphics.Matrix matrix=new android.graphics.Matrix();
        private final android.graphics.Region region=new android.graphics.Region();
        private final android.graphics.Region bounds=new android.graphics.Region(0,0,SIDE,SIDE);
        private final android.graphics.Rect rect=new android.graphics.Rect();
        private OriGramAvatarShape source;
        private int lastThreshold=-1;
        private boolean hasPixels;

        private void prepare(OriGramAvatarShape next) {
            source=next;
            lastThreshold=-1;
            java.util.Arrays.fill(distance,INF);
            next.copyPath(rasterPath);
            matrix.setScale(SIDE,SIDE);
            rasterPath.transform(matrix);
            region.setPath(rasterPath,bounds);
            hasPixels=!region.isEmpty();
            if (!hasPixels) return;
            final android.graphics.RegionIterator iterator=new android.graphics.RegionIterator(region);
            while (iterator.next(rect)) {
                for (int y=rect.top;y<rect.bottom;y++) {
                    java.util.Arrays.fill(distance,y*SIDE+rect.left,y*SIDE+rect.right,0);
                }
            }
            // Two-pass 3/4 chamfer transform: each cell stores its distance
            // to the nearest opaque cell, in thirds of a grid cell.
            for (int y=0;y<SIDE;y++) {
                for (int x=0;x<SIDE;x++) {
                    final int i=y*SIDE+x;
                    int value=distance[i];
                    if (x>0) value=Math.min(value,distance[i-1]+3);
                    if (y>0) {
                        value=Math.min(value,distance[i-SIDE]+3);
                        if (x>0) value=Math.min(value,distance[i-SIDE-1]+4);
                        if (x+1<SIDE) value=Math.min(value,distance[i-SIDE+1]+4);
                    }
                    distance[i]=value;
                }
            }
            for (int y=SIDE-1;y>=0;y--) {
                for (int x=SIDE-1;x>=0;x--) {
                    final int i=y*SIDE+x;
                    int value=distance[i];
                    if (x+1<SIDE) value=Math.min(value,distance[i+1]+3);
                    if (y+1<SIDE) {
                        value=Math.min(value,distance[i+SIDE]+3);
                        if (x>0) value=Math.min(value,distance[i+SIDE-1]+4);
                        if (x+1<SIDE) value=Math.min(value,distance[i+SIDE+1]+4);
                    }
                    distance[i]=value;
                }
            }
        }

        void copy(OriGramAvatarShape next,float progress,Path out) {
            if (source!=next) prepare(next);
            final int threshold=Math.round(progress*1.414214f*SIDE*3f);
            if (!hasPixels || threshold<3) return;
            if (threshold!=lastThreshold) {
                lastThreshold=threshold;
                region.setEmpty();
                for (int y=0;y<SIDE;y++) {
                    final int offset=y*SIDE;
                    int x=0;
                    while (x<SIDE) {
                        if (distance[offset+x]>threshold) {x++;continue;}
                        final int left=x++;
                        while (x<SIDE && distance[offset+x]<=threshold) x++;
                        region.op(left,y,x,y+1,android.graphics.Region.Op.UNION);
                    }
                }
                expandedPath.rewind();
                region.getBoundaryPath(expandedPath);
                matrix.setScale(1f/SIDE,1f/SIDE);
                expandedPath.transform(matrix);
            }
            if (!expandedPath.isEmpty()) out.set(expandedPath);
        }
    }

    private static final Path backdropPath = new Path();
    private static final android.graphics.Matrix backdropMatrix = new android.graphics.Matrix();

    /** Draw a matching filled selection or separation silhouette on the UI thread. */
    public static boolean drawBackdrop(android.graphics.Canvas canvas,
                                       org.telegram.messenger.ImageReceiver receiver,
                                       float left, float top, float width, float height,
                                       float padding, android.graphics.Paint paint) {
        OriGramAvatarShape shape = receiver.getOriGramAvatarShape();
        if (shape == null || width <= 0 || height <= 0) return false;
        shape.currentFrame().copyPath(backdropPath);
        backdropMatrix.setScale(width,height);
        backdropMatrix.postTranslate(left,top);
        backdropPath.transform(backdropMatrix);
        android.graphics.Paint.Style style = paint.getStyle();
        android.graphics.Paint.Join join = paint.getStrokeJoin();
        float stroke = paint.getStrokeWidth();
        paint.setStyle(padding > 0 ? android.graphics.Paint.Style.FILL_AND_STROKE : android.graphics.Paint.Style.FILL);
        paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        paint.setStrokeWidth(padding*2f);
        canvas.drawPath(backdropPath,paint);
        paint.setStrokeWidth(stroke);
        paint.setStrokeJoin(join);
        paint.setStyle(style);
        return true;
    }

    /** Position a badge in the parent coordinate system, following scaled avatar bounds. */
    public static void anchor(org.telegram.messenger.ImageReceiver receiver,
                              float left, float top, float width, float height, float[] point) {
        OriGramAvatarShape shape = receiver.getOriGramAvatarShape();
        if (shape == null || width <= 0 || height <= 0) return;
        shape.nearestBoundary((point[0]-left)/width,(point[1]-top)/height,point);
        point[0]=left+point[0]*width; point[1]=top+point[1]*height;
    }

    public static synchronized OriGramAvatarShape get(int type) {
        if(type<0||type>=cache.length)return null;
        if(!loaded[type]){
            cache[type]=decode(MessagesController.getGlobalMainSettings().getString(KEY+type,null));
            loaded[type]=true;
        }
        return cache[type];
    }
    public static synchronized void set(int type, OriGramAvatarShape shape) {
        if(type<0||type>=cache.length)return;
        cache[type]=shape;loaded[type]=true;
        android.content.SharedPreferences.Editor e=MessagesController.getGlobalMainSettings().edit();
        if(shape==null)e.remove(KEY+type);else e.putString(KEY+type,shape.encode());
        e.apply();
    }
}
