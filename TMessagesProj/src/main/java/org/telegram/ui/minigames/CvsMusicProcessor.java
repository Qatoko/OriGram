package org.telegram.ui.minigames;

import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Local PCM stage in the music player's sink, before the user volume slider. */
@UnstableApi
final class CvsMusicProcessor extends BaseAudioProcessor {
    private final CvsMusicDynamics dynamics=new CvsMusicDynamics();
    private volatile boolean enabled;
    private volatile boolean processing;
    CvsMusicProcessor(boolean enabled){this.enabled=enabled;}
    void setEnabled(boolean enabled){this.enabled=enabled;}
    boolean isProcessing(){return processing;}
    @Override protected AudioFormat onConfigure(AudioFormat format){
        return format.encoding==C.ENCODING_PCM_16BIT&&format.channelCount>0?format:AudioFormat.NOT_SET;
    }
    @Override protected void onFlush(){
        processing=false;
        if(inputAudioFormat.sampleRate>0)dynamics.reset(inputAudioFormat.sampleRate);
    }
    @Override protected void onReset(){processing=false;}
    @Override public void queueInput(ByteBuffer input){
        int channels=inputAudioFormat.channelCount;
        int frameBytes=channels*2;
        ByteBuffer output=replaceOutputBuffer(input.remaining()).order(ByteOrder.nativeOrder());
        input.order(ByteOrder.nativeOrder());
        boolean level=enabled;processing=level;
        while(input.remaining()>=frameBytes){
            int start=input.position();
            float energy=0,peak=0;
            for(int ch=0;ch<channels;ch++){
                float value=input.getShort(start+ch*2)/32768f;
                energy+=value*value;peak=Math.max(peak,Math.abs(value));
            }
            float gain=dynamics.frameGain(energy/channels,peak,level);
            for(int ch=0;ch<channels;ch++)output.putShort(CvsMusicDynamics.sample(input.getShort(),gain));
        }
        // PCM from the decoder is frame-aligned; preserve any unexpected tail.
        if(input.hasRemaining())output.put(input);
        output.flip();
    }
}
