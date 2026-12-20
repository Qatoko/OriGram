package org.telegram.ui.minigames;

/** Persistent visual damage is component loss only: no scars, scratches, cracks,
 * discoloration, or body deformation. Lost components belong to an instance. */
final class FvsDamage {
    static final int PARTS=2;
    static final float DETACH_DURATION=.82f;
    private int lost;
    private final float[] age=new float[PARTS];
    boolean lost(int part){return part>=0&&part<PARTS&&(lost&(1<<part))!=0;}
    boolean detach(int part){
        if(part<0||part>=PARTS||lost(part))return false;
        lost|=1<<part;age[part]=0;return true;
    }
    float detachProgress(int part){return lost(part)?Math.min(1,age[part]/DETACH_DURATION):0;}
    void step(float dt){
        if(!Float.isFinite(dt)||dt<=0)return;
        for(int i=0;i<PARTS;i++)if(lost(i))age[i]=Math.min(DETACH_DURATION,age[i]+dt);
    }
    void reset(){lost=0;java.util.Arrays.fill(age,0);}
    float movement(){return lost(0)?.48f:1f;}
    float action(){return lost(1)?.42f:1f;}
}
