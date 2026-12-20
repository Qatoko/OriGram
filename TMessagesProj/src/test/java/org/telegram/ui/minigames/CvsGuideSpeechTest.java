package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class CvsGuideSpeechTest {
    @Test public void actualTextDrivesSyllablesAndPauses(){
        CvsGuideSpeech.Step[] a=CvsGuideSpeech.plan("Привет, мир!",true,0);
        CvsGuideSpeech.Step[] b=CvsGuideSpeech.plan("Привет, мир!",false,0);
        assertEquals(12,a.length);assertEquals(12,a[a.length-1].end);
        assertEquals(-1,a[6].vowel);assertTrue(a[6].delay>=100);
        int notes=0;for(CvsGuideSpeech.Step s:a)if(s.vowel>=0)notes++;
        assertEquals(3,notes);assertNotEquals(a[0].rate,b[0].rate,.0001f);
    }
    @Test public void unicodeRevealDoesNotSplitSurrogates(){
        CvsGuideSpeech.Step[] a=CvsGuideSpeech.plan("🙂 Да!",false,1);
        assertEquals(2,a[0].end);assertEquals(6,a[a.length-1].end);
    }
    @Test public void zapretkaSourceGrainsAreDistinctAndFade(){
        java.util.HashSet<Integer> hashes=new java.util.HashSet<>();
        for(int i=0;i<CvsGuideSpeech.VOWELS;i++){
            short[] pcm=CvsGuideSynth.syllable(false,i);
            assertEquals(CvsGuideSynth.LENGTH,pcm.length);assertEquals(0,pcm[0]);assertEquals(0,pcm[pcm.length-1]);
            int peak=0;for(short value:pcm)peak=Math.max(peak,Math.abs((int)value));
            assertTrue(peak>1000&&peak<32767);hashes.add(java.util.Arrays.hashCode(pcm));
        }
        assertEquals(6,hashes.size());
    }
    @Test public void generatedSoundIsFiniteAndFadesToSilence(){
        short[] a=CvsGuideSynth.syllable(true,0),b=CvsGuideSynth.syllable(false,0);
        assertEquals(CvsGuideSynth.LENGTH,a.length);assertEquals(0,a[0]);assertEquals(0,a[a.length-1]);
        assertFalse(java.util.Arrays.equals(a,b));
        int max=0;for(short sample:a)max=Math.max(max,Math.abs((int)sample));
        assertTrue(max>1000&&max<32767);
    }
}
