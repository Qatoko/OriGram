package org.telegram.ui.minigames;

/** Per-form damage profile. An instance owns its lost flags and animation
 * ages. Profiles may contain zero or any number of independent stages.
 * A cosmetic stage has neutral modifiers; health itself never restores parts. */
final class FvsDamage {
    static final float DETACH_DURATION=.82f;
    static final class Stage {
        final String suffix;
        final float threshold,movement,action;
        Stage(String suffix,float threshold,float movement,float action){
            if(suffix==null||suffix.isEmpty()||!Float.isFinite(threshold)||threshold<=0||threshold>=1||
                    !Float.isFinite(movement)||movement<0||movement>1||!Float.isFinite(action)||action<0||action>1)
                throw new IllegalArgumentException("Invalid damage stage");
            this.suffix=suffix;this.threshold=threshold;this.movement=movement;this.action=action;
        }
    }
    private static Stage cosmetic(int i,float threshold){return new Stage("part"+i,threshold,1,1);}
    private static final Stage[] LEGACY_ATTACK={new Stage("part0",.65f,.48f,1),new Stage("part1",.30f,1,.42f)};
    private static final Stage[] LEGACY_DEFENSE={cosmetic(0,.65f),new Stage("part1",.30f,1,.42f)};
    private static final Stage[] PLUKH={cosmetic(0,.65f),cosmetic(1,.30f)};
    private static final Stage[] BEAR_DEFENSE={cosmetic(0,.77f),cosmetic(1,.50f),cosmetic(2,.24f)};
    private static final Stage[] BEAR_ATTACK={cosmetic(0,.80f),cosmetic(1,.60f),cosmetic(2,.40f),cosmetic(3,.20f)};
    private static Stage[] profile(FvsUnit unit,FvsUnit.Role role){
        if(unit==FvsUnit.SPAMMER)return PLUKH;
        if(unit==FvsUnit.GLUTTON)return role==FvsUnit.Role.ATTACK?BEAR_ATTACK:BEAR_DEFENSE;
        // The remaining temporary rigs retain their original two pieces
        // until their individual models and mechanics are redesigned.
        return role==FvsUnit.Role.ATTACK?LEGACY_ATTACK:LEGACY_DEFENSE;
    }
    private final Stage[] stages;
    private final boolean[] lost;
    private final float[] age;
    private float movement=1,action=1;
    FvsDamage(FvsUnit unit,FvsUnit.Role role){this(profile(unit,role));}
    FvsDamage(Stage... stages){
        this.stages=stages.clone();lost=new boolean[stages.length];age=new float[stages.length];
        for(Stage stage:this.stages)if(stage==null)throw new IllegalArgumentException("Null stage");
    }
    int count(){return stages.length;}
    Stage stage(int part){return stages[part];}
    boolean lost(int part){return part>=0&&part<lost.length&&lost[part];}
    boolean detach(int part){
        if(part<0||part>=lost.length||lost(part))return false;
        lost[part]=true;age[part]=0;
        movement*=stages[part].movement;action*=stages[part].action;return true;
    }
    boolean applyHealth(float ratio){
        if(!Float.isFinite(ratio)||ratio<=0)return false;
        boolean changed=false;
        for(int i=0;i<stages.length;i++)if(ratio<=stages[i].threshold)changed=detach(i)||changed;
        return changed;
    }
    float detachProgress(int part){return lost(part)?Math.min(1,age[part]/DETACH_DURATION):0;}
    void step(float dt){
        if(!Float.isFinite(dt)||dt<=0)return;
        for(int i=0;i<lost.length;i++)if(lost[i])age[i]=Math.min(DETACH_DURATION,age[i]+dt);
    }
    void reset(){java.util.Arrays.fill(lost,false);java.util.Arrays.fill(age,0);movement=action=1;}
    float movement(){return movement;}
    float action(){return action;}
}
