package org.telegram.ui.minigames;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Curated, short CC0 recordings in the authenticated effects pack.
 * Per-file attenuation measured offline from decoded RMS and peak.
 * The bank keeps only the variants needed by its current cue set. */
final class CvsRecordedAudio {
    static final class Sample {
        final File file;
        final float gain;
        Sample(File file,float gain){this.file=file;this.gain=gain;}
    }
    private CvsRecordedAudio(){}
    static List<Sample> variants(File root,CvsSoundCue cue){
        ArrayList<Sample> list=new ArrayList<>(3);
        switch(cue){
            case WIFI_COLLECT:
                // Short real mechanical transients; the separate synthesized
                // voice supplies the flow and wallet chime.
                add(list,root,"01_ui_interface","switch_004_48kHz_16bit_0.22s_01_s13.ogg",0.772f);
                add(list,root,"01_ui_interface","switch_005_48kHz_16bit_0.22s_01_s13.ogg",0.712f);
                add(list,root,"01_ui_interface","toggle_48kHz_16bit_0.14s_02_s13.ogg",0.486f);
                break;
            case SELECT:
                add(list,root,"01_ui_interface","select_48kHz_16bit_0.04s_01_s13.ogg",0.781f);
                add(list,root,"01_ui_interface","select_48kHz_16bit_0.04s_02_s13.ogg",0.720f);
                add(list,root,"01_ui_interface","click_48kHz_16bit_0.09s_03_s16.ogg",0.753f);
                break;
            case PLACE:
                add(list,root,"01_ui_interface","switch_004_48kHz_16bit_0.22s_01_s13.ogg",0.772f);
                add(list,root,"01_ui_interface","switch_005_48kHz_16bit_0.22s_01_s13.ogg",0.712f);
                add(list,root,"01_ui_interface","toggle_48kHz_16bit_0.14s_01_s13.ogg",0.598f);
                break;
            case REMOVE:
                add(list,root,"01_ui_interface","close_48kHz_16bit_0.15s_01_s13.ogg",0.698f);
                add(list,root,"01_ui_interface","back_48kHz_16bit_0.09s_03_s13.ogg",0.704f);
                add(list,root,"01_ui_interface","close_004_48kHz_16bit_0.32s_01_s13.ogg",0.708f);
                break;
            case REJECT:
                add(list,root,"01_ui_interface","error_48kHz_16bit_0.16s_01_s13.ogg",0.776f);
                add(list,root,"01_ui_interface","negative_48kHz_16bit_0.31s_01_s18.ogg",0.701f);
                break;
            case BATTLE_START:
                add(list,root,"01_ui_interface","power_up_48kHz_16bit_0.61s_01_s11.ogg",0.582f);
                add(list,root,"01_ui_interface","power_up_48kHz_16bit_0.63s_02_s11.ogg",0.532f);
                add(list,root,"01_ui_interface","power_up_48kHz_16bit_0.8s_03_s11.ogg",0.542f);
                break;
            case SHOT:
                add(list,root,"12_items_inventory","bottle_clay_uncork_48kHz_16bit_0.33s_01_s32.ogg",0.678f);
                add(list,root,"12_items_inventory","bottle_cork_48kHz_16bit_0.49s_01_s32.ogg",0.691f);
                add(list,root,"12_items_inventory","bottle_uncork_48kHz_16bit_0.48s_01_s32.ogg",0.626f);
                break;
            case FLOODER_SHOT:
                add(list,root,"18_sci_fi_energy","laser_light_48kHz_16bit_0.24s_01_s15.ogg",1.000f);
                add(list,root,"18_sci_fi_energy","laser_light_48kHz_16bit_0.25s_02_s15.ogg",1.000f);
                add(list,root,"18_sci_fi_energy","laser_retro_003_48kHz_16bit_0.25s_01_s15.ogg",0.332f);
                break;
            case VOICE_WAVE:
                add(list,root,"04_combat_melee","tube_plastic_whoosh_01_48kHz_16bit_0.34s_01_s32.ogg",0.673f);
                add(list,root,"04_combat_melee","tube_plastic_whoosh_02_48kHz_16bit_0.39s_01_s32.ogg",0.693f);
                add(list,root,"04_combat_melee","tin_whistle_whoosh_48kHz_16bit_0.37s_01_s32.ogg",0.671f);
                break;
            case STICKER_THROW:
                add(list,root,"13_paper_books","book_flip_48kHz_16bit_0.23s_02_s14.ogg",1.000f);
                add(list,root,"13_paper_books","book_flip_48kHz_16bit_0.43s_01_s14.ogg",1.000f);
                add(list,root,"13_paper_books","book_open_48kHz_16bit_0.15s_01_s14.ogg",1.000f);
                break;
            case STICKER_LAND:
                add(list,root,"13_paper_books","book_place1_48kHz_16bit_0.28s_01_s14.ogg",0.651f);
                add(list,root,"13_paper_books","book_place2_48kHz_16bit_0.35s_01_s14.ogg",0.618f);
                add(list,root,"13_paper_books","book_place3_48kHz_16bit_0.26s_01_s14.ogg",0.584f);
                break;
            case MODERATOR_SHOT:
                add(list,root,"18_sci_fi_energy","phaser_down_48kHz_16bit_0.27s_02_s11.ogg",0.738f);
                add(list,root,"18_sci_fi_energy","phaser_down_48kHz_16bit_0.43s_01_s11.ogg",0.617f);
                add(list,root,"18_sci_fi_energy","phaser_down_48kHz_16bit_0.46s_03_s11.ogg",0.693f);
                break;
            case REPOSTER_SHOT:
                add(list,root,"04_combat_melee","swosh_48kHz_16bit_0.28s_01_s45.ogg",0.689f);
                add(list,root,"04_combat_melee","swosh_48kHz_16bit_0.2s_02_s45.ogg",1.000f);
                break;
            case SILENT_SHOT:
                add(list,root,"04_combat_melee","swing_48kHz_16bit_0.14s_05_s35.ogg",0.678f);
                add(list,root,"04_combat_melee","swing_48kHz_16bit_0.15s_04_s35.ogg",0.661f);
                add(list,root,"04_combat_melee","swing_48kHz_16bit_0.22s_06_s35.ogg",0.669f);
                break;
            case REACTOR_SHOT:
                add(list,root,"18_sci_fi_energy","phaser_up_48kHz_16bit_0.38s_02_s11.ogg",0.766f);
                add(list,root,"18_sci_fi_energy","phaser_up_48kHz_16bit_0.46s_01_s11.ogg",0.740f);
                add(list,root,"18_sci_fi_energy","phaser_up_48kHz_16bit_0.48s_03_s11.ogg",0.725f);
                break;
            case REACTOR_CHAIN:
                add(list,root,"18_sci_fi_energy","laser_heavy_48kHz_16bit_0.68s_01_s15.ogg",0.688f);
                add(list,root,"18_sci_fi_energy","laser_heavy_48kHz_16bit_0.72s_02_s15.ogg",0.699f);
                break;
            case PIERCE:
                add(list,root,"04_combat_melee","wpn_sword_48kHz_16bit_0.11s_01_s30.ogg",0.435f);
                add(list,root,"04_combat_melee","wpn_sword_48kHz_16bit_0.1s_02_s30.ogg",0.383f);
                add(list,root,"04_combat_melee","blade_03_48kHz_16bit_0.33s_01_s56.ogg",0.731f);
                break;
            case HEAL:
                add(list,root,"07_magic_spells","cure_48kHz_16bit_0.61s_01_s29.ogg",1.000f);
                add(list,root,"07_magic_spells","magic_48kHz_16bit_0.7s_07_s35.ogg",0.661f);
                break;
            case REDIRECT:
                add(list,root,"18_sci_fi_energy","magnet_on_48kHz_16bit_0.73s_01_s69.ogg",1.000f);
                add(list,root,"18_sci_fi_energy","unlink_48kHz_16bit_1s_01_s69.ogg",1.000f);
                break;
            case MINE_POP:
                add(list,root,"06_explosions_destruction","bit_bomb_explosion_48kHz_16bit_0.58s_01_s19.ogg",0.522f);
                add(list,root,"06_explosions_destruction","explosion_48kHz_16bit_0.53s_03_s29.ogg",1.000f);
                add(list,root,"06_explosions_destruction","explosion_48kHz_16bit_0.59s_01_s29.ogg",0.856f);
                break;
            case BLAST:
                add(list,root,"06_explosions_destruction","explosion_crunch_48kHz_16bit_0.78s_01_s15.ogg",0.573f);
                add(list,root,"06_explosions_destruction","explosion_crunch_48kHz_16bit_1.26s_03_s15.ogg",0.761f);
                add(list,root,"06_explosions_destruction","explosion_crunch_48kHz_16bit_1.36s_02_s15.ogg",0.461f);
                break;
            case SPAM_STRIKE:
                add(list,root,"04_combat_melee","wpn_punch_48kHz_16bit_0.1s_01_s30.ogg",1.000f);
                add(list,root,"04_combat_melee","wpn_punch_48kHz_16bit_0.1s_02_s30.ogg",1.000f);
                add(list,root,"04_combat_melee","wpn_punch_48kHz_16bit_0.1s_03_s30.ogg",0.899f);
                break;
            case SCAM_STRIKE:
                add(list,root,"04_combat_melee","slap_48kHz_16bit_0.48s_01_s27.ogg",0.663f);
                add(list,root,"04_combat_melee","punch_48kHz_16bit_0.35s_02_s12.ogg",0.725f);
                add(list,root,"04_combat_melee","punch_48kHz_16bit_0.36s_01_s12.ogg",0.730f);
                break;
            case FLOOD_JAM:
                add(list,root,"17_machinery_technology","synth_beep_03_48kHz_16bit_0.23s_01_s55.ogg",0.445f);
                add(list,root,"17_machinery_technology","beep_03_48kHz_16bit_0.24s_01_s54.ogg",0.929f);
                break;
            case AD_STRIKE:
                add(list,root,"04_combat_melee","punch_heavy_48kHz_16bit_0.54s_02_s12.ogg",0.739f);
                add(list,root,"04_combat_melee","punch_heavy_48kHz_16bit_0.65s_01_s12.ogg",0.708f);
                break;
            case PREMIUM_STRIKE:
                add(list,root,"12_items_inventory","metal_small1_48kHz_16bit_0.2s_01_s35.ogg",0.709f);
                add(list,root,"12_items_inventory","metal_small2_48kHz_16bit_0.28s_01_s35.ogg",0.605f);
                add(list,root,"12_items_inventory","metal_small3_48kHz_16bit_0.34s_01_s35.ogg",0.675f);
                break;
            case THIEF_STRIKE:
                add(list,root,"03_movement_cloth_gear","movement_jump_landing_48kHz_16bit_0.07s_01_s30.ogg",1.000f);
                add(list,root,"03_movement_cloth_gear","movement_jump_landing_48kHz_16bit_0.08s_02_s30.ogg",1.000f);
                add(list,root,"03_movement_cloth_gear","movement_jump_landing_48kHz_16bit_0.1s_03_s30.ogg",1.000f);
                break;
            case THIEF_STEAL:
                add(list,root,"12_items_inventory","coin_flip_48kHz_16bit_0.35s_01_s32.ogg",0.605f);
                add(list,root,"12_items_inventory","money_48kHz_16bit_0.24s_02_s26.ogg",1.000f);
                add(list,root,"12_items_inventory","money_48kHz_16bit_0.62s_03_s26.ogg",1.000f);
                break;
            case CHANNEL_STRIKE:
                add(list,root,"04_combat_melee","sword_draw_48kHz_16bit_0.36s_01_s35.ogg",0.562f);
                add(list,root,"04_combat_melee","sword_draw_48kHz_16bit_0.43s_02_s35.ogg",0.648f);
                break;
            case CHANNEL_SUMMON:
                add(list,root,"17_machinery_technology","switch_48kHz_16bit_0.22s_01_s48.ogg",0.692f);
                add(list,root,"17_machinery_technology","switch_48kHz_16bit_0.3s_02_s48.ogg",0.765f);
                break;
            case GHOST_STRIKE:
                add(list,root,"07_magic_spells","teleport_48kHz_16bit_0.32s_02_s54.ogg",0.878f);
                add(list,root,"07_magic_spells","spell_48kHz_16bit_0.53s_03_s56.ogg",0.677f);
                add(list,root,"07_magic_spells","spell_48kHz_16bit_0.63s_02_s56.ogg",0.712f);
                break;
            case GHOST_PHASE:
                add(list,root,"18_sci_fi_energy","force_field_48kHz_16bit_0.94s_01_s15.ogg",0.427f);
                add(list,root,"18_sci_fi_energy","force_field_48kHz_16bit_0.94s_02_s15.ogg",0.430f);
                break;
            case GIANT_STRIKE:
                add(list,root,"04_combat_melee","hit29_mp3_48kHz_16bit_0.53s_01_s66.ogg",0.694f);
                break;
            case BAIT_STRIKE:
                add(list,root,"04_combat_melee","swing_48kHz_16bit_0.32s_01_s37.ogg",0.692f);
                add(list,root,"04_combat_melee","swing_48kHz_16bit_0.36s_03_s37.ogg",0.710f);
                add(list,root,"04_combat_melee","swing_48kHz_16bit_0.57s_02_s37.ogg",0.679f);
                break;
            case BAIT_MESSAGE:
                add(list,root,"01_ui_interface","warm_digital_accept_button_48kHz_16bit_0.25s_01_s01.ogg",1.000f);
                add(list,root,"01_ui_interface","triplet_accept_button_48kHz_16bit_0.31s_01_s01.ogg",1.000f);
                break;
            case DIG_STRIKE:
                add(list,root,"04_combat_melee","handsaw_knife_scrape_48kHz_16bit_0.46s_02_s32.ogg",0.814f);
                add(list,root,"04_combat_melee","handsaw_knife_scrape_48kHz_16bit_0.75s_01_s32.ogg",0.633f);
                break;
            case DIG_START:
                add(list,root,"03_movement_cloth_gear","velcro_48kHz_16bit_0.64s_03_s26.ogg",1.000f);
                add(list,root,"03_movement_cloth_gear","velcro_48kHz_16bit_0.82s_02_s26.ogg",1.000f);
                add(list,root,"03_movement_cloth_gear","velcro_48kHz_16bit_1.04s_01_s26.ogg",1.000f);
                break;
            case DIG_EMERGE:
                add(list,root,"03_movement_cloth_gear","jump_land_48kHz_16bit_0.41s_01_s21.ogg",0.680f);
                add(list,root,"03_movement_cloth_gear","jump_land_48kHz_16bit_0.43s_02_s21.ogg",0.727f);
                break;
            case FIGHTER_DOWN:
                add(list,root,"08_creatures_monsters","creature_hurt_48kHz_16bit_0.47s_04_s57.ogg",0.702f);
                add(list,root,"08_creatures_monsters","creature_hurt_48kHz_16bit_0.49s_03_s57.ogg",0.855f);
                add(list,root,"08_creatures_monsters","creature_hurt_48kHz_16bit_0.52s_01_s56.ogg",0.871f);
                break;
            case BOSS_PULSE:
                add(list,root,"18_sci_fi_energy","zap_48kHz_16bit_0.97s_01_s11.ogg",0.485f);
                add(list,root,"18_sci_fi_energy","zap2_48kHz_16bit_1.18s_01_s11.ogg",0.380f);
                break;
            case BOSS_DOWN:
                add(list,root,"06_explosions_destruction","explosion_low_48kHz_16bit_1s_02_s15.ogg",0.698f);
                break;
            case SHIELD_HIT:
                add(list,root,"18_sci_fi_energy","space_shield_sounds_8_48kHz_16bit_1.12s_01_s59.ogg",1.000f);
                add(list,root,"18_sci_fi_energy","wall_48kHz_16bit_0.95s_01_s69.ogg",1.000f);
                break;
            case BATTERY_DROP:
                add(list,root,"12_items_inventory","metal_small1_48kHz_16bit_0.2s_01_s35.ogg",0.709f);
                add(list,root,"12_items_inventory","metal_small2_48kHz_16bit_0.28s_01_s35.ogg",0.605f);
                add(list,root,"12_items_inventory","metal_small3_48kHz_16bit_0.34s_01_s35.ogg",0.675f);
                break;
            case EYE_DROP:
                add(list,root,"12_items_inventory","bubble2_48kHz_16bit_0.42s_01_s35.ogg",0.680f);
                add(list,root,"12_items_inventory","bubble_48kHz_16bit_0.45s_01_s35.ogg",0.694f);
                add(list,root,"12_items_inventory","bubble3_48kHz_16bit_0.68s_01_s35.ogg",0.672f);
                break;
            default:break;
        }
        Collections.shuffle(list);
        return list;
    }
    private static void add(List<Sample> list,File root,String category,String name,float gain){
        File file=new File(root,"library/"+category+"/"+name);
        if(file.isFile()&&file.length()>0&&file.length()<=256*1024)list.add(new Sample(file,gain));
    }
}
