package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsMusicDynamicsTest {
    private static final int RATE=48000;
    private float steady(CvsMusicDynamics d,float amplitude,int seconds,boolean enabled){
        double sum=0;int samples=0;
        for(int i=0;i<seconds*RATE;i++){
            float v=amplitude*(float)Math.sin(i*2*Math.PI*440/RATE);
            float output=v*d.frameGain(v*v,Math.abs(v),enabled);
            assertTrue(Math.abs(output)<= (enabled?CvsMusicDynamics.PEAK:1f)+.0001f);
            if(i>=(seconds-1)*RATE){sum+=output*output;samples++;}
        }
        return (float)Math.sqrt(sum/samples);
    }
    @Test public void reducesContrastWithoutFlatteningEntireSignal(){
        CvsMusicDynamics d=new CvsMusicDynamics();d.reset(RATE);
        float soft=steady(d,.05f,6,true);
        float loud=steady(d,.65f,6,true);
        assertTrue(soft>.05f);assertTrue(loud<.30f);assertTrue(loud/soft<3f);
        assertTrue(loud>soft);
    }
    @Test public void protectsAbruptPeakAfterQuietPassage(){
        CvsMusicDynamics d=new CvsMusicDynamics();d.reset(RATE);
        steady(d,.04f,6,true);
        float gain=d.frameGain(1,1,true);
        assertTrue(gain<=CvsMusicDynamics.PEAK+.0001f);
        assertTrue(gain>0);
    }
    @Test public void bypassSettlesToUnityAndSilenceIsSilent(){
        CvsMusicDynamics d=new CvsMusicDynamics();d.reset(RATE);
        steady(d,.65f,4,true);
        float rms=steady(d,.20f,8,false);
        assertEquals(.20f/(float)Math.sqrt(2),rms,.001f);
        for(int i=0;i<RATE;i++)assertEquals(0,CvsMusicDynamics.sample((short)0,d.frameGain(0,0,true)));
    }
}
