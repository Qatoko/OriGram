package org.telegram.ui.minigames;

import java.util.Random;

/** Two finite logic games. The switch puzzle starts from a reachable state. */
final class CvsPackets {
    static final int SIZE=5,COUNT=25;
    final boolean switches;
    final boolean[] cells=new boolean[COUNT],open=new boolean[COUNT];
    int lives=3,remaining=19,moves=16;
    CvsPackets(boolean switches,long seed){
        this.switches=switches;
        Random rand=new Random(seed);
        for(int i=0;i<6;){
            int k=rand.nextInt(COUNT);
            if(open[k])continue;
            open[k]=true;i++;
            if(switches)flip(k);else cells[k]=true;
        }
        java.util.Arrays.fill(open,false);
    }
    private void flip(int k){
        remaining=0;
        for(int i=0;i<COUNT;i++){
            if(Math.abs(k/SIZE-i/SIZE)+Math.abs(k%SIZE-i%SIZE)<=1)cells[i]=!cells[i];
            if(cells[i])remaining++;
        }
    }
    int nearby(int k){
        int n=0;
        for(int i=0;i<COUNT;i++)if(i!=k&&cells[i]&&Math.abs(k/SIZE-i/SIZE)<=1&&Math.abs(k%SIZE-i%SIZE)<=1)n++;
        return n;
    }
    boolean ended(){return remaining==0||lives==0||moves==0;}
    void tap(int k){
        if(k<0||k>=COUNT||ended())return;
        if(switches){moves--;flip(k);return;}
        if(open[k])return;
        open[k]=true;
        if(cells[k]){lives--;return;}
        remaining--;
        if(nearby(k)==0)for(int i=0;i<COUNT;i++)
            if(Math.abs(k/SIZE-i/SIZE)<=1&&Math.abs(k%SIZE-i%SIZE)<=1)tap(i);
    }
}
