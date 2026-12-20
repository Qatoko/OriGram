package org.telegram.ui.minigames;

import java.util.ArrayList;
import java.util.Random;

/** Independent field rules. Mode is a trial preset, not a campaign chapter. */
final class FvsEnvironment {
    enum Mode { DAY, NIGHT, FOG, SNOW, AUTUMN, WATER, AIR, CHAOS;
        String key(){return "fvs_env_"+name().toLowerCase(java.util.Locale.ROOT);}
    }
    static final float BLIZZARD_RATE=.55f;
    private final Random random;
    Mode mode=Mode.DAY,active=Mode.DAY;
    final FvsAirField air=new FvsAirField();
    final int[][] cracks=new int[FvsTrial.LANES][FvsTrial.COLS];
    final float[][] broken=new float[FvsTrial.LANES][FvsTrial.COLS];
    private float crackTimer,chaosTimer,freezeTimer;
    final boolean[][] leaves=new boolean[FvsTrial.LANES][FvsTrial.COLS];
    int waterMask;
    float blizzard,gust,warning,nextEvent;
    int windDirection;
    FvsEnvironment(){this(new Random());}
    FvsEnvironment(Random random){this.random=random;}
    void configure(Mode next){
        mode=next;chaosTimer=20;
        enter(next==Mode.CHAOS?Mode.DAY:next);
    }
    private void enter(Mode next){
        air.reset();active=next;blizzard=gust=warning=0;windDirection=0;waterMask=0;
        nextEvent=8+random.nextInt(7);crackTimer=1;freezeTimer=1;
        for(int lane=0;lane<FvsTrial.LANES;lane++){
            java.util.Arrays.fill(cracks[lane],0);java.util.Arrays.fill(broken[lane],0);
            java.util.Arrays.fill(leaves[lane],false);
        }
        if(active==Mode.SNOW){
            // Weak ice is a risk, not a pre-opened hole.
            for(int i=0;i<5;i++)cracks[random.nextInt(FvsTrial.LANES)][random.nextInt(FvsTrial.COLS)]=1+random.nextInt(2);
        }else if(active==Mode.AUTUMN){
            for(int i=0;i<FvsTrial.LANES;i++)leaves[i][2+random.nextInt(FvsTrial.COLS-4)]=true;
        }else if(active==Mode.WATER)waterMask=(1<<1)|(1<<3);
    }
    boolean water(int lane){return lane>=0&&lane<FvsTrial.LANES&&(waterMask&(1<<lane))!=0;}
    float rate(){return blizzard>0?BLIZZARD_RATE:1;}
    void startBlizzard(){if(active==Mode.SNOW){blizzard=6;freezeTimer=.5f;}}
    boolean thaw(FvsTrial field,int lane,float x){
        FvsTrial.Actor best=null;float dist=.65f;
        for(FvsTrial.Actor a:field.actors)if(a.alive()&&a.ice>0&&a.lane==lane&&Math.abs(a.x-x)<dist){
            best=a;dist=Math.abs(a.x-x);
        }
        if(best==null)return false;
        best.ice--;return true;
    }
    // A one-shot collapse takes any occupants with it and then restores the cell.
    void breakCell(FvsTrial field,int lane,int col){
        if(active!=Mode.SNOW||lane<0||lane>=FvsTrial.LANES||col<0||col>=FvsTrial.COLS)return;
        for(FvsTrial.Actor a:field.actors)
            if(a.alive()&&a.lane==lane&&(int)Math.floor(a.x)==col)field.fall(a);
        cracks[lane][col]=0;broken[lane][col]=.9f;
    }
    private void snowStep(FvsTrial field,float dt){
        for(int r=0;r<FvsTrial.LANES;r++)for(int col=0;col<FvsTrial.COLS;col++)
            broken[r][col]=Math.max(0,broken[r][col]-dt);
        if(blizzard>0){
            freezeTimer-=dt;
            if(freezeTimer<=0){
                freezeTimer+=1.2f;
                for(FvsTrial.Actor a:field.actors)
                    if(a.alive()&&a.ice==0&&!a.frozenThisStorm&&random.nextFloat()<.12f){
                        a.ice=3;a.frozenThisStorm=true;
                    }
            }
        }
        crackTimer-=dt;
        if(crackTimer<=0){
            crackTimer+=1.25f;
            // Each tick can weaken any cell; weight on a crack increases the chance,
            // but neither occupation nor the final crack guarantees collapse.
            int lane=random.nextInt(FvsTrial.LANES),col=random.nextInt(FvsTrial.COLS);
            if(broken[lane][col]<=0&&cracks[lane][col]<3)cracks[lane][col]++;
            for(int r=0;r<FvsTrial.LANES;r++)for(int k=0;k<FvsTrial.COLS;k++){
                if(cracks[r][k]==0||broken[r][k]>0)continue;
                boolean occupied=false;
                for(FvsTrial.Actor a:field.actors)if(a.alive()&&a.lane==r&&(int)Math.floor(a.x)==k){occupied=true;break;}
                if(occupied&&random.nextFloat()<.22f&&cracks[r][k]<3)cracks[r][k]++;
                if(cracks[r][k]>=3&&random.nextFloat()<(occupied?.28f:.07f))breakCell(field,r,k);
            }
        }
    }
    void step(FvsTrial field,float dt){
        if(mode==Mode.CHAOS){
            chaosTimer-=dt;
            if(chaosTimer<=0){
                Mode[] options={Mode.DAY,Mode.NIGHT,Mode.FOG,Mode.SNOW,Mode.AUTUMN,Mode.WATER};
                Mode next;
                do{next=options[random.nextInt(options.length)];}while(next==active);
                if(active==Mode.SNOW)for(FvsTrial.Actor a:field.actors){a.ice=0;a.frozenThisStorm=false;}
                enter(next);chaosTimer=20;
            }
        }
        if(active==Mode.AIR){air.step(field,dt);return;}
        if(active==Mode.DAY||active==Mode.NIGHT||active==Mode.FOG||active==Mode.WATER)return;
        blizzard=Math.max(0,blizzard-dt);gust=Math.max(0,gust-dt);
        if(active==Mode.SNOW)snowStep(field,dt);
        if(warning>0){
            warning=Math.max(0,warning-dt);
            if(warning==0){applyWind(field,windDirection);gust=1.2f;}
        }
        nextEvent-=dt;if(nextEvent>0)return;
        nextEvent=12+random.nextInt(10);
        if(active==Mode.SNOW){
            for(FvsTrial.Actor a:field.actors)a.frozenThisStorm=false;
            startBlizzard();
        }else if(active==Mode.AUTUMN){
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
            a.windDirection=direction;a.windRemaining=FvsSurfaceMotion.WIND_DURATION;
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
