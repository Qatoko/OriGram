package org.telegram.ui.minigames;

import java.util.ArrayList;
import java.util.Random;

/** Independent field rules. Mode is a trial preset, not a campaign chapter. */
final class FvsEnvironment {
    enum Mode { DAY, NIGHT, FOG, SNOW, AUTUMN, WATER;
        String key(){return "fvs_env_"+name().toLowerCase(java.util.Locale.ROOT);}
    }
    static final float BLIZZARD_RATE=.55f;
    private final Random random;
    Mode mode=Mode.DAY;
    final boolean[][] holes=new boolean[FvsTrial.LANES][FvsTrial.COLS];
    final boolean[][] leaves=new boolean[FvsTrial.LANES][FvsTrial.COLS];
    int waterMask;
    float blizzard,gust,warning,nextEvent;
    int windDirection;
    FvsEnvironment(){this(new Random());}
    FvsEnvironment(Random random){this.random=random;}
    void configure(Mode next){
        mode=next;blizzard=gust=warning=0;windDirection=0;waterMask=0;nextEvent=8+random.nextInt(7);
        for(int lane=0;lane<FvsTrial.LANES;lane++){
            java.util.Arrays.fill(holes[lane],false);java.util.Arrays.fill(leaves[lane],false);
        }
        if(mode==Mode.SNOW){
            for(int i=0;i<5;i++)holes[i][2+random.nextInt(FvsTrial.COLS-4)]=true;
        }else if(mode==Mode.AUTUMN){
            for(int i=0;i<FvsTrial.LANES;i++)leaves[i][2+random.nextInt(FvsTrial.COLS-4)]=true;
        }else if(mode==Mode.WATER)waterMask=(1<<1)|(1<<3);
    }
    boolean water(int lane){return lane>=0&&lane<FvsTrial.LANES&&(waterMask&(1<<lane))!=0;}
    float rate(){return blizzard>0?BLIZZARD_RATE:1;}
    boolean unsafe(FvsTrial.Actor a){
        int col=(int)Math.floor(a.x);
        return mode==Mode.SNOW&&col>=0&&col<FvsTrial.COLS&&holes[a.lane][col];
    }
    void startBlizzard(){if(mode==Mode.SNOW)blizzard=6;}
    void step(FvsTrial field,float dt){
        if(mode==Mode.DAY||mode==Mode.NIGHT||mode==Mode.FOG||mode==Mode.WATER)return;
        blizzard=Math.max(0,blizzard-dt);gust=Math.max(0,gust-dt);
        if(warning>0){
            warning=Math.max(0,warning-dt);
            if(warning==0){applyWind(field,windDirection);gust=1.2f;}
        }
        nextEvent-=dt;if(nextEvent>0)return;
        nextEvent=12+random.nextInt(10);
        if(mode==Mode.SNOW)startBlizzard();
        else if(mode==Mode.AUTUMN){
            if(random.nextBoolean()){windDirection=random.nextBoolean()?1:-1;warning=1.4f;}
            else reveal(field);
        }
    }
    /** Move each unit at most one cell in world coordinates. No overlap or edge ejection. */
    void applyWind(FvsTrial field,int direction){
        if(direction!=1&&direction!=-1)return;
        ArrayList<FvsTrial.Actor> order=new ArrayList<>(field.actors);
        order.sort((a,b)->direction*Float.compare(b.x,a.x));
        for(FvsTrial.Actor a:order){
            if(!a.alive())continue;
            float target=a.x+direction;
            if(target<.5f||target>FvsTrial.COLS-.25f||
                    a.role==FvsUnit.Role.DEFENSE&&target>=FvsTrial.COLS-1)continue;
            boolean blocked=false;
            for(FvsTrial.Actor other:field.actors)
                if(other!=a&&other.alive()&&other.lane==a.lane&&Math.abs(other.x-target)<.65f){blocked=true;break;}
            if(blocked)continue;
            if(a.farm){
                float farmTarget=a.farmTarget+direction;
                if(farmTarget<.65f||farmTarget>FvsTrial.COLS-.25f)continue;
                a.farmTarget=farmTarget;
            }
            a.x=target;a.previous=target;
        }
    }
    /** A pile is consumed only after a successful spawn; faction follows the actual side. */
    boolean reveal(FvsTrial field){
        int start=random.nextInt(FvsTrial.LANES*FvsTrial.COLS);
        for(int i=0;i<FvsTrial.LANES*FvsTrial.COLS;i++){
            int index=(start+i)%(FvsTrial.LANES*FvsTrial.COLS),lane=index/FvsTrial.COLS,col=index%FvsTrial.COLS;
            if(!leaves[lane][col])continue;
            FvsUnit.Role role=random.nextBoolean()?FvsUnit.Role.DEFENSE:FvsUnit.Role.ATTACK;
            FvsUnit[] roster=FvsTrial.roster(role==FvsUnit.Role.DEFENSE?field.defenders:field.attackers());
            if(field.spawnAt(roster[random.nextInt(roster.length)],role,lane,col+.5f)){
                leaves[lane][col]=false;return true;
            }
        }
        return false;
    }
}
