package org.telegram.ui.minigames;

import org.telegram.messenger.OriGramMusicCatalog.Song;

/** Sampled at 2 Hz in simulation time. */
final class CvsScore {
    static int pressure(CvsBattleModel b){
        if(b.boss.active)return Math.min(2,b.boss.phase-1);
        int count=0;
        for(CvsBattleModel.Enemy[] lane:b.enemies)for(CvsBattleModel.Enemy e:lane){
            if(!CvsBattleModel.alive(e))continue;
            if(e.x<2f)return 2;
            count++;
        }
        if(count>=8)return 2;
        return count>=4||b.level.wave>=b.level.waveCount()?1:0;
    }
    static int rank(Song s,String list,int energy,Song previous){return FvsMusicPolicy.rank(s,list,energy,previous);}
    private CvsScore(){}
}
