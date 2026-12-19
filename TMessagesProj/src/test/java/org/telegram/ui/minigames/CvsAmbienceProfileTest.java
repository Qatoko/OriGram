package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsAmbienceProfileTest {
    @Test public void actualLevelSelectsOneTextureIndependentOfMusic(){
        assertEquals(CvsAmbienceProfile.DAY,CvsAmbienceProfile.forStory(null));
        assertEquals(CvsAmbienceProfile.DAY,CvsAmbienceProfile.forStory(CvsStoryLevel.DAY_6));
        assertNull(CvsAmbienceProfile.DAY.path);
        assertEquals(CvsAmbienceProfile.NIGHT,CvsAmbienceProfile.forStory(CvsStoryLevel.NIGHT_1));
        assertEquals(CvsAmbienceProfile.FOG,CvsAmbienceProfile.forStory(CvsStoryLevel.FOG_2));
        assertEquals(CvsAmbienceProfile.WATER,CvsAmbienceProfile.forStory(CvsStoryLevel.WATER_1));
        assertEquals(CvsAmbienceProfile.FINALE,CvsAmbienceProfile.forStory(CvsStoryLevel.FINAL_10));
        for(CvsAmbienceProfile profile:CvsAmbienceProfile.values()){
            if(profile.path==null)assertEquals(0,profile.bus,.001f);
            else{
                assertTrue(profile.path.endsWith(".ogg"));
                assertTrue(profile.bus>0&&profile.bus<=1);
            }
        }
    }
}
