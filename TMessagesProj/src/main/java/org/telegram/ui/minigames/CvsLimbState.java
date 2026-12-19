package org.telegram.ui.minigames;

/** Persistent mechanical damage per pooled walking bot; no per-tick allocation. */
final class CvsLimbState {
    static final int LEFT_ARM=0,RIGHT_ARM=1,LEFT_LEG=2,RIGHT_LEG=3,HEAD=4;
    final float[] age=new float[5];
    private int mask,variant;
    private boolean walker;
    CvsLimbState(){java.util.Arrays.fill(age,99);}
    static boolean walker(CvsBattleModel.EnemyKind kind){
        return kind==CvsBattleModel.EnemyKind.SPAM||kind==CvsBattleModel.EnemyKind.SCAM||kind==CvsBattleModel.EnemyKind.PREMIUM||kind==CvsBattleModel.EnemyKind.GIANT;
    }
    void reset(CvsBattleModel.EnemyKind kind,int seed){
        walker=walker(kind);variant=Math.floorMod(seed,6);mask=0;java.util.Arrays.fill(age,99);
    }
    boolean missing(int part){return (mask&(1<<part))!=0;}
    private void lose(int part){if(!missing(part)){mask|=1<<part;age[part]=0;}}
    void damage(float hp,float max){
        if(!walker||max<=0)return;
        float fraction=hp/max;int first=variant%2;
        // Leg-first variants retain arms long enough to pull themselves along.
        if(fraction<=(variant==5?.30f:.75f))lose(first);
        if(fraction<=(variant==5?.10f:variant==4?.15f:.5f))lose(1-first);
        if(fraction<=(variant==5?.70f:variant==4?.60f:.375f)&&variant>=2)lose(LEFT_LEG+first);
        if(fraction<=(variant==5?.45f:.40f)&&variant>=4)lose(LEFT_LEG+1-first);
        if(hp<=0)lose(HEAD);
    }
    int lostArms(){return Integer.bitCount(mask&3);}
    int lostLegs(){return Integer.bitCount(mask&12);}
    boolean crawling(){return lostLegs()==2;}
    float speedFactor(){return crawling()?.35f:lostLegs()==1?.72f:1f;}
    int attackDamage(int base){return base<=0?0:lostArms()==2?base*2:lostArms()==1?Math.max(1,base/2):base;}
    void step(float dt){for(int i=0;i<age.length;i++)age[i]=Math.min(99,age[i]+dt);}
}
