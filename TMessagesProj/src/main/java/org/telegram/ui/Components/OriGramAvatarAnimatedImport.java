package org.telegram.ui.Components;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.net.Uri;
import org.telegram.messenger.FileLog;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.zip.CRC32;

/**
 * Extracts animated WebP and APNG frames into ordinary still containers for
 * Android's bitmap decoder. Composite at source resolution before sampling alpha.
 * No per-avatar decoder, original file, or full-resolution frame is retained.
 */
final class OriGramAvatarAnimatedImport {
    private static final int MAX_BYTES=16*1024*1024,MAX_SIDE=2048,MAX_SOURCE_FRAMES=300;
    private static final long MAX_DECODE_PIXELS=100_000_000L;
    private static final int MAX_DURATION=12000;
    private static final byte[] PNG={(byte)137,80,78,71,13,10,26,10};
    private OriGramAvatarAnimatedImport(){}

    private static final class Frame {
        int x,y,w,h,ms,dispose;
        boolean replace;
        int offset,length;
        ByteArrayOutputStream pngData;
    }
    private static final class Animation {
        int w,h;
        boolean webp;
        byte[] header;
        final ByteArrayOutputStream shared=new ByteArrayOutputStream();
        final ArrayList<Frame> frames=new ArrayList<>();
    }

    static OriGramAvatarShape decode(ContentResolver resolver,Uri uri,float[] crop){
        try(InputStream in=resolver.openInputStream(uri)){
            if(in==null)return null;
            byte[] head=new byte[12];int read=0;
            while(read<head.length){int n=in.read(head,read,head.length-read);if(n<0)return null;if(n==0)continue;read+=n;}
            boolean webp=tag(head,0,"RIFF")&&tag(head,8,"WEBP");
            boolean png=Arrays.equals(PNG,Arrays.copyOf(head,8));
            if(!webp&&!png)return null;
            // Do not copy entire still photos if their header does not advertise animation.
            if(webp){
                byte[] chunk=new byte[9];readFully(in,chunk);
                if(!tag(chunk,0,"VP8X")||(chunk[8]&2)==0)return null;
                ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(head);out.write(chunk);
                copyBounded(in,out);byte[] bytes=out.toByteArray();
                return composite(parseWebp(bytes),bytes,crop);
            }
            // APNG acTL must precede IDAT. Scan through the initial chunks first.
            ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(head);
            int length=be32(head,8);boolean animated=false;
            while(!animated){
                if(length<0||length>MAX_BYTES-12||out.size()+8L+length>MAX_BYTES)return null;
                byte[] type=new byte[4];readFully(in,type);out.write(type);
                if(tag(type,0,"IDAT")||tag(type,0,"IEND"))return null;
                animated=tag(type,0,"acTL");
                byte[] chunk=new byte[length+4];readFully(in,chunk);out.write(chunk);
                if(!animated){byte[] next=new byte[4];readFully(in,next);out.write(next);length=be32(next,0);}
            }
            copyBounded(in,out);byte[] bytes=out.toByteArray();
            return composite(parsePng(bytes),bytes,crop);
        }catch(Exception e){FileLog.e(e);return null;}
    }
    private static void readFully(InputStream in,byte[] buffer)throws IOException{
        int pos=0;while(pos<buffer.length){int n=in.read(buffer,pos,buffer.length-pos);if(n<0)throw new IOException("Truncated animation");if(n>0)pos+=n;}
    }
    private static void copyBounded(InputStream in,ByteArrayOutputStream out)throws IOException{
        byte[] buffer=new byte[8192];int count;
        while((count=in.read(buffer))!=-1){if(out.size()+count>MAX_BYTES)throw new IOException("Animation too large");out.write(buffer,0,count);}
    }
    private static boolean tag(byte[] b,int p,String t){
        if(p<0||p+4>b.length)return false;
        for(int i=0;i<4;i++)if((b[p+i]&255)!=t.charAt(i))return false;
        return true;
    }
    private static int be32(byte[] b,int p){return (b[p]&255)<<24|(b[p+1]&255)<<16|(b[p+2]&255)<<8|(b[p+3]&255);}
    private static int be16(byte[] b,int p){return (b[p]&255)<<8|(b[p+1]&255);}
    private static int le24(byte[] b,int p){return (b[p]&255)|(b[p+1]&255)<<8|(b[p+2]&255)<<16;}
    private static long le32(byte[] b,int p){return (b[p]&255L)|(b[p+1]&255L)<<8|(b[p+2]&255L)<<16|(b[p+3]&255L)<<24;}
    private static void check(boolean valid)throws IOException{if(!valid)throw new IOException("Invalid animation container");}
    private static void dimensions(int w,int h)throws IOException{
        check(w>0&&h>0&&w<=MAX_SIDE&&h<=MAX_SIDE&&(long)w*h<=4_000_000L);
    }
    private static void add(Animation a,Frame f)throws IOException{
        check(a.frames.size()<MAX_SOURCE_FRAMES);
        dimensions(f.w,f.h);
        check(f.x>=0&&f.y>=0&&(long)f.x+f.w<=a.w&&(long)f.y+f.h<=a.h);
        check(f.ms>=0);
        f.ms=Math.max(10,Math.min(MAX_DURATION,f.ms));
        a.frames.add(f);
    }

    private static Animation parseWebp(byte[] b)throws IOException{
        Animation a=new Animation();a.webp=true;
        long end=le32(b,4)+8;
        check(end>=12&&end<=b.length);
        boolean anim=false;
        for(int p=12;p+8<=end;){
            long length=le32(b,p+4),next=p+8L+length+(length&1);
            check(next<=end&&length<=MAX_BYTES);
            int q=p+8,n=(int)length;
            if(tag(b,p,"VP8X")){
                check(n==10&&(b[q]&2)!=0);
                a.w=1+le24(b,q+4);a.h=1+le24(b,q+7);dimensions(a.w,a.h);
            }else if(tag(b,p,"ANIM")){
                check(n==6);anim=true;
                // The WebP background is an optional presentation hint. Masks
                // always composite on transparent pixels, not a solid matte.
            }else if(tag(b,p,"ANMF")){
                check(anim&&n>=24&&a.w>0);
                Frame f=new Frame();
                f.x=2*le24(b,q);f.y=2*le24(b,q+3);
                f.w=1+le24(b,q+6);f.h=1+le24(b,q+9);f.ms=le24(b,q+12);
                int flags=b[q+15]&255;check((flags&~3)==0);
                f.dispose=(flags&1)!=0?1:0;f.replace=(flags&2)!=0;
                f.offset=q+16;f.length=n-16;add(a,f);
            }
            p=(int)next;
        }
        check(a.frames.size()>=2);return a;
    }
    private static Animation parsePng(byte[] b)throws IOException{
        Animation a=new Animation();
        Frame f=null;boolean seenIdat=false,animated=false,ended=false;int count=0,sequence=0;
        for(int p=8;p+12<=b.length;){
            int n=be32(b,p);long next=p+12L+n;
            check(n>=0&&next<=b.length);
            int q=p+8;
            CRC32 crc=new CRC32();crc.update(b,p+4,n+4);
            check((int)crc.getValue()==be32(b,q+n));
            if(tag(b,p+4,"IHDR")){
                check(n==13&&a.header==null);a.header=Arrays.copyOfRange(b,q,q+13);
                a.w=be32(b,q);a.h=be32(b,q+4);dimensions(a.w,a.h);
            }else if(tag(b,p+4,"acTL")){
                check(n==8&&!seenIdat&&!animated);count=be32(b,q);
                check(count>=2&&count<=MAX_SOURCE_FRAMES);animated=true;
            }else if(tag(b,p+4,"fcTL")){
                check(animated&&a.header!=null&&n==26&&be32(b,q)==sequence++);
                if(f!=null){check(f.pngData.size()>0);add(a,f);}
                f=new Frame();f.w=be32(b,q+4);f.h=be32(b,q+8);
                f.x=be32(b,q+12);f.y=be32(b,q+16);
                int den=be16(b,q+22);if(den==0)den=100;
                f.ms=Math.round(1000f*be16(b,q+20)/den);
                f.dispose=b[q+24]&255;int blend=b[q+25]&255;
                check(f.dispose<=2&&blend<=1);
                f.replace=blend==0;f.pngData=new ByteArrayOutputStream();
            }else if(tag(b,p+4,"IDAT")){
                seenIdat=true;
                // A default poster without fcTL is not an animation frame.
                if(f!=null){check(a.frames.isEmpty()&&f.w==a.w&&f.h==a.h&&f.x==0&&f.y==0);f.pngData.write(b,q,n);}
            }else if(tag(b,p+4,"fdAT")){
                check(f!=null&&seenIdat&&n>=4&&be32(b,q)==sequence++);
                f.pngData.write(b,q+4,n-4);
            }else if(tag(b,p+4,"IEND")){
                check(n==0);ended=true;break;
            }else if(!seenIdat&&(tag(b,p+4,"PLTE")||tag(b,p+4,"tRNS")||tag(b,p+4,"sRGB")||tag(b,p+4,"gAMA")||tag(b,p+4,"cHRM")||tag(b,p+4,"iCCP"))){
                a.shared.write(b,p,n+12);
            }
            p=(int)next;
        }
        if(f!=null){check(f.pngData.size()>0);add(a,f);}
        check(ended&&animated&&seenIdat&&a.frames.size()==count);return a;
    }

    private static void ascii(ByteArrayOutputStream out,String s){for(int i=0;i<s.length();i++)out.write(s.charAt(i));}
    private static void little(ByteArrayOutputStream out,int v,int n){for(int i=0;i<n;i++)out.write(v>>>(8*i)&255);}
    private static void putBE(byte[] b,int p,int v){for(int i=0;i<4;i++)b[p+i]=(byte)(v>>>(24-8*i));}
    private static void pngChunk(ByteArrayOutputStream out,String type,byte[] data)throws IOException{
        DataOutputStream d=new DataOutputStream(out);
        d.writeInt(data.length);byte[] name=type.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        d.write(name);d.write(data);
        CRC32 crc=new CRC32();crc.update(name);crc.update(data);d.writeInt((int)crc.getValue());
    }
    private static byte[] still(Animation a,Frame f,byte[] b)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        if(a.webp){
            boolean alpha=false,image=false;
            for(int p=f.offset,end=f.offset+f.length;p<end;){
                check(p+8<=end);long n=le32(b,p+4),next=p+8L+n+(n&1);check(next<=end);
                if(tag(b,p,"ALPH"))alpha=true;
                if(tag(b,p,"VP8 ")||tag(b,p,"VP8L"))image=true;
                p=(int)next;
            }
            check(image);
            ascii(out,"RIFF");little(out,4+(alpha?18:0)+f.length,4);ascii(out,"WEBP");
            if(alpha){
                ascii(out,"VP8X");little(out,10,4);out.write(16);little(out,0,3);
                little(out,f.w-1,3);little(out,f.h-1,3);
            }
            out.write(b,f.offset,f.length);
        }else{
            out.write(PNG);
            byte[] header=a.header.clone();putBE(header,0,f.w);putBE(header,4,f.h);
            pngChunk(out,"IHDR",header);a.shared.writeTo(out);
            pngChunk(out,"IDAT",f.pngData.toByteArray());pngChunk(out,"IEND",new byte[0]);
        }
        return out.toByteArray();
    }
    private static OriGramAvatarShape composite(Animation a,byte[] bytes,float[] crop)throws IOException{
        int duration=0;long pixels=0;
        for(Frame f:a.frames){
            if(duration>=MAX_DURATION)break;
            duration+=Math.min(f.ms,MAX_DURATION-duration);
            pixels+=(long)f.w*f.h+(long)a.w*a.h*(f.dispose==2?2:0);
            check(pixels<=MAX_DECODE_PIXELS);
        }
        if(duration<160)return null;
        int count=Math.min(OriGramAvatarShape.MAX_ANIMATION_FRAMES,Math.max(2,duration/83));
        int frameMs=Math.max(80,Math.round(duration/(float)count));
        byte[][] masks=new byte[count][];
        Bitmap surface=Bitmap.createBitmap(a.w,a.h,Bitmap.Config.ARGB_8888);
        Bitmap previous=null;
        try{
            Canvas canvas=new Canvas(surface);
            Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
            Paint src=new Paint(Paint.FILTER_BITMAP_FLAG);src.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
            Paint clear=new Paint();clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            int time=0,sample=0;
            for(Frame f:a.frames){
                if(sample==count)break;
                if(f.dispose==2){
                    if(previous==null)previous=Bitmap.createBitmap(a.w,a.h,Bitmap.Config.ARGB_8888);
                    new Canvas(previous).drawBitmap(surface,0,0,src);
                }
                byte[] encoded=still(a,f,bytes);
                BitmapFactory.Options options=new BitmapFactory.Options();
                options.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(encoded,0,encoded.length,options);
                check(options.outWidth==f.w&&options.outHeight==f.h);
                options.inJustDecodeBounds=false;
                options.inPreferredConfig=Bitmap.Config.ARGB_8888;
                options.inScaled=false;
                Bitmap image=BitmapFactory.decodeByteArray(encoded,0,encoded.length,options);
                if(image==null)throw new IOException("Cannot decode animation frame");
                try{
                    check(image.getWidth()==f.w&&image.getHeight()==f.h);
                    canvas.drawBitmap(image,null,new RectF(f.x,f.y,f.x+f.w,f.y+f.h),f.replace?src:paint);
                }finally{image.recycle();}
                int end=Math.min(duration,time+f.ms);
                byte[] mask=null;
                while(sample<count&&Math.round(sample*duration/(float)count)<end){
                    if(mask==null){
                        // Match the exact preview transform, including rounding
                        // when Android scales the decoded preview dimensions.
                        int n=OriGramAvatarShape.MASK_SIDE;
                        boolean fit=crop[5]!=0;
                        float scale=fit?n/Math.max(crop[0],crop[1]):n/crop[4];
                        float w=crop[0]*scale,h=crop[1]*scale;
                        float x=fit?(n-w)/2f:-crop[2]*scale,y=fit?(n-h)/2f:-crop[3]*scale;
                        Bitmap result=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
                        try{
                            new Canvas(result).drawBitmap(surface,null,new RectF(x,y,x+w,y+h),paint);
                            mask=OriGramAvatarShape.maskBytes(result);
                        }finally{result.recycle();}
                    }
                    masks[sample++]=mask;
                }
                if(f.dispose==1)canvas.drawRect(f.x,f.y,f.x+f.w,f.y+f.h,clear);
                else if(f.dispose==2&&previous!=null)canvas.drawBitmap(previous,0,0,src);
                time=end;
            }
            check(sample==count);
            return OriGramAvatarShape.fromAnimation(masks,frameMs);
        }finally{
            surface.recycle();if(previous!=null)previous.recycle();
        }
    }
}
