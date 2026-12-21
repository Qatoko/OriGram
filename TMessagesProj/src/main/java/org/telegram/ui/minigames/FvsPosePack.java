package org.telegram.ui.minigames;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** FVP1 v1, Plukh export: 16 world-space body points, three SVG affine
 * matrices (mark, face, mouth), and whole-model opacity per pose.
 * No rendering, I/O on the caller's worker, or simulation ownership. */
final class FvsPosePack {
    static final int CLIPS=6, SAMPLES=25, STRIDE=51, BYTES=16+CLIPS*SAMPLES*STRIDE*4;
    private final float[] data;
    private FvsPosePack(float[] data){this.data=data;}
    static FvsPosePack read(File file)throws IOException{
        if(file==null||!file.isFile()||file.length()!=BYTES)throw new IOException("FVP1 length");
        byte[] bytes=new byte[BYTES];
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
            in.readFully(bytes);if(in.read()!=-1)throw new IOException("FVP1 trailing bytes");
        }
        return decode(bytes);
    }
    static FvsPosePack decode(byte[] bytes)throws IOException{
        if(bytes==null||bytes.length!=BYTES)throw new IOException("FVP1 length");
        ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if(b.getInt()!=0x31505646||b.getInt()!=CLIPS||b.getInt()!=SAMPLES||b.getInt()!=STRIDE)
            throw new IOException("FVP1 header");
        float[] values=new float[CLIPS*SAMPLES*STRIDE];
        for(int i=0;i<values.length;i++){
            float v=b.getFloat();int j=i%STRIDE;
            if(!Float.isFinite(v)||Math.abs(v)>4096||(j==50&&(v<0||v>1)))
                throw new IOException("FVP1 pose");
            values[i]=v;
        }
        return new FvsPosePack(values);
    }
    /** Normalized external phase; no per-frame allocation or independent clock. */
    void sample(int clip,float phase,float[] out){
        if(clip<0||clip>=CLIPS||out.length<STRIDE)throw new IllegalArgumentException("FVP1 sample");
        float f=(Float.isFinite(phase)?Math.max(0,Math.min(1,phase)):0)*(SAMPLES-1);
        int a=(int)f,b=Math.min(a+1,SAMPLES-1),base=clip*SAMPLES*STRIDE;
        int x=base+a*STRIDE,y=base+b*STRIDE;float t=f-a;
        for(int i=0;i<STRIDE;i++)out[i]=data[x+i]+(data[y+i]-data[x+i])*t;
    }
}
