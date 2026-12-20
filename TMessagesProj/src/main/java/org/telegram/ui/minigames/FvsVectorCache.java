package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Picture;

/** Reusable vector command recording, not a full-resolution bitmap.
 * Hardware playback of Picture is supported from API 23. */
final class FvsVectorCache {
    interface Recorder {void draw(Canvas canvas);}
    private final Picture picture=new Picture();
    private int width=-1,height=-1,key=-1;
    boolean matches(int w,int h,int state){return width==w&&height==h&&key==state;}
    void record(int w,int h,int state,Recorder recorder){
        if(w<=0||h<=0)return;
        Canvas canvas=picture.beginRecording(w,h);
        try{recorder.draw(canvas);}finally{picture.endRecording();}
        width=w;height=h;key=state;
    }
    void draw(Canvas c){c.drawPicture(picture);}
    void clear(){width=height=key=-1;}
}
