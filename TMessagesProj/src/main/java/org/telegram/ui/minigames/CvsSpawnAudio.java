package org.telegram.ui.minigames;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Audition candidates from the pinned CC0 archive. No repack needed. */
final class CvsSpawnAudio {
    private static final String DOORS="library/11_doors_locks/";
    private static final String MACHINES="library/17_machinery_technology/";
    private static final String ENERGY="library/18_sci_fi_energy/";
    private CvsSpawnAudio(){}
    static List<File> variants(File root,CvsSoundCue cue){
        String[] names;
        switch(cue){
            case BOT_SPAWN_LIGHT:names=new String[]{
                DOORS+"qubodup_door_open06_48kHz_16bit_0.39s_01_s41.ogg",
                MACHINES+"machine_03_48kHz_16bit_0.46s_01_s48.ogg",
                DOORS+"qubodup_door_open08_48kHz_16bit_0.51s_01_s41.ogg"};break;
            case BOT_SPAWN_MEDIUM:names=new String[]{
                DOORS+"unlock_48kHz_16bit_0.74s_01_s50.ogg",
                DOORS+"qubodup_door_open07_48kHz_16bit_0.89s_01_s41.ogg",
                DOORS+"key_lock_door_48kHz_16bit_0.95s_02_s26.ogg"};break;
            case BOSS:
            case BOT_SPAWN_HEAVY:names=new String[]{
                ENERGY+"magnet_off_48kHz_16bit_1.15s_01_s69.ogg",
                DOORS+"key_lock_door_17_48kHz_16bit_1.25s_01_s26.ogg",
                ENERGY+"magnet_start_48kHz_16bit_1.03s_01_s69.ogg"};break;
            default:return Collections.emptyList();
        }
        ArrayList<File> files=new ArrayList<>(names.length);
        for(String name:names){
            File file=new File(root,name);
            if(file.isFile()&&file.length()>0&&file.length()<=256*1024)files.add(file);
        }
        Collections.shuffle(files);
        return files;
    }
}
