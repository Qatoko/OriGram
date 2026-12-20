package org.telegram.ui.minigames;

import org.telegram.messenger.OriGramMusicCatalog;
import org.telegram.messenger.OriGramMusicCatalog.Song;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import static org.telegram.ui.minigames.CvsSoundCue.*;

/** A battle needs a single adaptive pair for its chapter and, optionally, one for its boss. */
final class CvsLoadout {
    static Set<Song> songs(String list,boolean boss,int seed,Set<Song> local){
        Set<Song> result=new LinkedHashSet<>();
        pair(result,list,seed,local);
        if(boss)pair(result,"boss",seed,local);
        result.removeAll(local);
        return result;
    }
    private static void pair(Set<Song> result,String list,int seed,Set<Song> local){
        Song pick=null;
        int best=-1;
        for(int i=0;i<OriGramMusicCatalog.ALL.size();i++){
            Song s=OriGramMusicCatalog.ALL.get((i+seed)%OriGramMusicCatalog.ALL.size());
            if(!s.in(list)||s.family.isEmpty())continue;
            int rank=(local.contains(s)?8:0)+(s.energy==0?1:0);
            if(rank>best){best=rank;pick=s;}
        }
        if(pick!=null)for(Song song:OriGramMusicCatalog.ALL)
            if(song.family.equals(pick.family)&&song.in(list))result.add(song);
    }
    static EnumSet<CvsSoundCue> effects(CvsLevel level,CvsBattleModel.Kind[] team){
        return effects(level,team,1);
    }
    static EnumSet<CvsSoundCue> effects(CvsLevel level,CvsBattleModel.Kind[] team,int mission){
        EnumSet<CvsSoundCue> cues=EnumSet.of(SELECT,PLACE,REJECT,COLLECT,STAR_READY,WAVE,DEFEAT,COUNTDOWN,BATTLE_START,
                BOT_SPAWN_LIGHT,BOT_SPAWN_MEDIUM,BOT_SPAWN_HEAVY,FIGHTER_HIT,SHIELD_HIT);
        if(level==null){
            cues.addAll(EnumSet.of(EYE,EYE_DROP,WIFI_COLLECT,STAR_READY,WAVE_CLEAR,BOT_DOWN,FIGHTER_DOWN,SHOT,CHANNEL_SUMMON,REMOVE,IMPACT,ARMOR_BREAK,HEAL,REDIRECT,GIANT_STRIKE,SPAM_STRIKE,SILENT_SHOT,PIERCE,MODERATOR_SHOT,STICKER_THROW,VOICE_WAVE));
            if(mission>=2)cues.add(SHIELD_HIT);
            if(mission>=3)cues.add(MODERATOR_SHOT);
            for(int i=0;i<Math.min(mission+1,CvsRaid.UNITS.length);i++)
                if(CvsRaid.UNITS[i]!=CvsRaid.Unit.FARM)cues.add(CvsCharacterAudio.strike(CvsRaid.UNITS[i].model()));
            return cues;
        }
        if(level.storyMode)cues.addAll(EnumSet.of(BATTERY,BATTERY_DROP));
        cues.addAll(EnumSet.of(REMOVE,IMPACT,BOT_DOWN,FIGHTER_DOWN,SWEEP,WAVE_CLEAR,VOICE_WAVE));
        for(CvsBattleModel.Kind role:team){
            CvsSoundCue cue=CvsCharacterAudio.attack(role);
            if(cue!=null)cues.add(cue);
            if(role==CvsBattleModel.Kind.STICKER)cues.add(STICKER_LAND);
            if(role==CvsBattleModel.Kind.REACTOR)cues.add(REACTOR_CHAIN);
        }
        if(level.requiresBoss)cues.addAll(EnumSet.of(BOSS,BOSS_CHARGE,BOSS_PULSE,BOSS_DOWN,ARMOR_HIT));
        for(CvsBattleModel.EnemyKind kind:level.opponents()){
            cues.add(CvsCharacterAudio.strike(kind));
            switch(kind){
                case SCAM:cues.add(SCAM_REVEAL);break;
                case THIEF:cues.add(THIEF_STEAL);break;
                case AD:case PREMIUM:cues.add(ARMOR_HIT);cues.add(ARMOR_BREAK);break;
                case CHANNEL:case GIANT:cues.add(CHANNEL_SUMMON);break;
                case GHOST:cues.add(GHOST_PHASE);break;
                case BAIT:cues.add(BAIT_MESSAGE);break;
                case DIGGER:cues.add(DIG_START);cues.add(DIG_EMERGE);break;
            }
        }
        return cues;
    }
    private CvsLoadout(){}
}
