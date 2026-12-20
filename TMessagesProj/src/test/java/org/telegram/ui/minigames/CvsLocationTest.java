package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.EnumSet;
import static org.junit.Assert.*;

public class CvsLocationTest {
    @Test public void allDefenseChaptersHaveLocations(){
        assertEquals(CvsLocation.COURTYARD,CvsLocation.defense(null));
        assertEquals(CvsLocation.COURTYARD,CvsLocation.defense(CvsStoryLevel.DAY_6));
        assertEquals(CvsLocation.HOUSE,CvsLocation.defense(CvsStoryLevel.NIGHT_1));
        assertEquals(CvsLocation.ROOFTOP,CvsLocation.defense(CvsStoryLevel.FOG_1));
        assertEquals(CvsLocation.CANAL,CvsLocation.defense(CvsStoryLevel.WATER_1));
        assertEquals(CvsLocation.SERVER_ROOM,CvsLocation.defense(CvsStoryLevel.FINAL_10));
        for(CvsStoryLevel story:CvsStoryLevel.values())assertNotNull(CvsLocation.defense(story));
    }
    @Test public void allLocationsAppearInOffense(){
        EnumSet<CvsLocation> found=EnumSet.noneOf(CvsLocation.class);
        for(int i=1;i<=CvsRaid.MISSIONS;i++)found.add(CvsLocation.attack(i));
        assertEquals(EnumSet.allOf(CvsLocation.class),found);
    }
}
