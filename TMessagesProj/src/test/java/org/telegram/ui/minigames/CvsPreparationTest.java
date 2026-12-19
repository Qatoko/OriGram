package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;
import static org.telegram.ui.minigames.CvsBattleModel.Kind.*;
import java.util.Collections;
import java.util.Set;
import org.telegram.messenger.OriGramMusicCatalog.Song;

public class CvsPreparationTest {
    @Test public void onlyNeededMusicAndEffects(){
        for(String chapter:new String[]{"battle","night","fog","water","finale"}){
            Set<Song> need=CvsLoadout.songs(chapter,false,5,Collections.emptySet());
            assertEquals(2,need.size());
            for(Song s:need)assertTrue(s.in(chapter));
            assertTrue(CvsLoadout.songs(chapter,false,5,need).isEmpty());
            assertEquals(1,CvsLoadout.songs(chapter,false,5,Collections.singleton(need.iterator().next())).size());
        }
        Set<CvsSoundCue> effects=CvsLoadout.effects(new CvsLevel(CvsStoryLevel.DAY_1),new CvsBattleModel.Kind[]{WRITER});
        assertTrue(effects.contains(CvsSoundCue.SHOT));
        assertTrue(effects.contains(CvsSoundCue.SPAM_STRIKE));
        assertFalse(effects.contains(CvsSoundCue.BOSS));assertFalse(effects.contains(CvsSoundCue.HEAL));
        assertTrue(new CvsLevel(CvsStoryLevel.FINAL_10).opponents().contains(CvsBattleModel.EnemyKind.MAX));
    }
    @Test public void dropCanReorderFullDeck(){
        CvsTeamSelection deck=new CvsTeamSelection(5,3);
        assertTrue(deck.put(2,0));assertTrue(deck.put(4,1));assertTrue(deck.put(1,1));
        assertEquals(1,deck.at(1));assertTrue(deck.put(4,0));assertEquals(4,deck.at(0));
        assertFalse(deck.put(3,0));assertFalse(deck.put(1,-1));assertEquals(3,deck.count());
    }
    @Test public void mineWaitsThenDetonatesOnProximity(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{MINE});
        b.enableStory(CvsStoryLevel.NIGHT_3);
        assertTrue(b.place(2,3,0));
        for(int i=0;i<240;i++)b.step(1f/60);
        assertTrue(b.defenders[2][3].timer>0);
        for(int i=0;i<120;i++)b.step(1f/60);
        assertEquals(0,b.defenders[2][3].slot);
        b.spawnEnemy(2);b.enemies[2][0].x=4;
        b.step(1f/60);assertEquals(-1,b.defenders[2][3].slot);
        assertEquals(1,b.kills);
    }
    @Test public void healingAndRedirectionPreserveState(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{MEDIC,ADMIN,ROUTER});
        b.enableStory(CvsStoryLevel.WATER_1);
        assertTrue(b.place(0,0,0));assertTrue(b.place(0,1,1));assertTrue(b.place(0,3,2));
        b.defenders[0][1].hp=300;
        b.spawnEnemy(0);CvsBattleModel.Enemy bot=b.enemies[0][0];bot.x=5;bot.originWave=3;
        for(int i=0;i<90;i++)b.step(1f/60);
        assertEquals(315,b.defenders[0][1].hp,0);assertSame(bot,b.enemies[1][0]);
        assertEquals(3,bot.originWave);assertTrue(bot.routeLock>0);
    }
}
