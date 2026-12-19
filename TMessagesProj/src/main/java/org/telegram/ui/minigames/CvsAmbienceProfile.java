package org.telegram.ui.minigames;

/** One quiet texture above the shared computer hum. Gains are conservative
 * offline estimates based on decoded mono RMS and peak, not device calibration.
 * No extra voice for the ordinary daytime or sandbox battle. */
enum CvsAmbienceProfile {
    DAY(null,0),
    NIGHT("library/16_ambiences/atmoseerie04_mp3_48kHz_16bit_20.04s_01_s05.ogg",.13f),
    FOG("library/15_nature_weather/wind_48kHz_16bit_60s_01_s20.ogg",.65f),
    WATER("library/14_water_mud_slime/loop_water_loop_48kHz_16bit_9.71s_03_s49.ogg",.20f),
    FINALE("library/16_ambiences/dungeon_loop_48kHz_16bit_94.31s_01_s08.ogg",.09f),
    RAID("library/17_machinery_technology/computer_noise_48kHz_16bit_5s_02_s15.ogg",.025f);

    final String path;
    final float bus;
    CvsAmbienceProfile(String path,float bus){this.path=path;this.bus=bus;}

    static CvsAmbienceProfile forStory(CvsStoryLevel story){
        if(story==null)return DAY;
        // Final levels deliberately retain a distinct atmosphere even when
        // their visual rules combine night, fog and water.
        if(story.number>=37)return FINALE;
        if(story.waterMask()!=0)return WATER;
        if(story.fog())return FOG;
        if(story.night())return NIGHT;
        return DAY;
    }
}
