package org.telegram.ui.minigames;

import java.util.EnumSet;
import static org.telegram.ui.minigames.CvsSoundCue.*;

/** Preload only cues used by the rebuilt battle and its transitions. */
final class FvsSoundPreload {
    private FvsSoundPreload(){}
    static EnumSet<CvsSoundCue> effects(){
        EnumSet<CvsSoundCue> cues=EnumSet.of(SELECT,PLACE,REJECT,COLLECT,REMOVE,STAR_READY,WAVE,WAVE_CLEAR,DEFEAT,
                IMPACT,ARMOR_BREAK,BOT_DOWN,FIGHTER_DOWN,HEAL,REDIRECT,WIFI_COLLECT,BATTLE_START,COUNTDOWN,
                BOT_SPAWN_LIGHT,BOT_SPAWN_MEDIUM,BOT_SPAWN_HEAVY);
        for(FvsUnit unit:FvsUnit.values())cues.add(FvsCombatFx.attackCue(unit));
        return cues;
    }
}
