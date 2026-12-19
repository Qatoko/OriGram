package org.telegram.ui.minigames;

import org.junit.Test;
import org.telegram.messenger.OriGramMusicCatalog;
import org.telegram.messenger.OriGramMusicCatalog.Song;
import static org.junit.Assert.*;

public class CvsScoreTest {
    @Test public void captionsAndCuts(){
        assertEquals(52,OriGramMusicCatalog.ALL.size());
        for(Song song:OriGramMusicCatalog.ALL){
            assertSame(song,OriGramMusicCatalog.find(song.id));
            assertSame(song,OriGramMusicCatalog.match(song.caption(),song.bytes));
            assertNull(OriGramMusicCatalog.match(song.caption(),song.bytes+1));
            assertNull(OriGramMusicCatalog.match(song.caption().replace(song.sha256,"bad"),song.bytes));
            assertTrue(song.boundary(1000)>=1000);
        }
        for(String list:OriGramMusicCatalog.LISTS){
            int count=0;
            for(Song song:OriGramMusicCatalog.ALL)if(song.in(list))count++;
            assertTrue(list,count>=2);
        }
    }
    @Test public void threatAndPhase(){
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        b.enableLevel();
        assertEquals(0,CvsScore.pressure(b));
        b.spawnEnemy(0);b.enemies[0][0].x=1;
        assertEquals(2,CvsScore.pressure(b));
        b.boss.start();assertEquals(0,CvsScore.pressure(b));
        b.boss.phase=2;assertEquals(1,CvsScore.pressure(b));
    }
}
