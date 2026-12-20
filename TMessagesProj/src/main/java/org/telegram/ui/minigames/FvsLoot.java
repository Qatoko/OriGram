package org.telegram.ui.minigames;

import java.util.Random;

/** Provisional reward tuning for the rebuilt battle. No shop purchases yet. */
final class FvsLoot {
    private final Random random;
    private int earned;
    FvsLoot(){this(new Random());}
    FvsLoot(Random random){this.random=random;}
    static int reward(float hp,float draw){
        if(!Float.isFinite(hp)||hp<=0||!Float.isFinite(draw)||draw<0||draw>=1)return 0;
        float chance=hp>=225?.60f:hp>=130?.35f:.20f;
        return draw<chance?(hp>=225?3:hp>=130?2:1):0;
    }
    int defeat(float hp){int amount=reward(hp,random.nextFloat());earned+=amount;return amount;}
    int earned(){return earned;}
}
