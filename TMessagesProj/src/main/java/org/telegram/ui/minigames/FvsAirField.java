package org.telegram.ui.minigames;

/** Airborne field: fixed landing clouds and a drifting middle cloud in every lane.
 * Bridges are shared world objects, not attachments to the unit that built them. */
final class FvsAirField {
    static final float BUILD=1.5f,MAX_HP=100f;
    private static final float LEFT_END=3.0f,MIDDLE_START=4.2f,MIDDLE_END=7.1f,RIGHT_START=8.4f;
    final float[] offset=new float[FvsTrial.LANES];
    final float[][] progress=new float[FvsTrial.LANES][2],health=new float[FvsTrial.LANES][2];
    private float clock;
    private final java.util.ArrayList<java.util.ArrayList<FvsTrial.Actor>> groundByLane=new java.util.ArrayList<>(FvsTrial.LANES);
    FvsAirField(){for(int r=0;r<FvsTrial.LANES;r++)groundByLane.add(new java.util.ArrayList<>(20));}
    private void indexGround(FvsTrial field){
        for(int i=0;i<field.actors.size();i++){
            FvsTrial.Actor a=field.actors.get(i);
            if(a.alive()&&!flies(a))groundByLane.get(a.lane).add(a);
        }
    }
    private void clearGround(){for(int r=0;r<FvsTrial.LANES;r++)groundByLane.get(r).clear();}
    void reset(){
        clock=0;clearGround();
        java.util.Arrays.fill(offset,0);
        for(int r=0;r<FvsTrial.LANES;r++){
            java.util.Arrays.fill(progress[r],0);java.util.Arrays.fill(health[r],0);
        }
    }
    float start(int lane,int cloud){return cloud==0?0:cloud==1?MIDDLE_START+offset[lane]:RIGHT_START;}
    float end(int lane,int cloud){return cloud==0?LEFT_END:cloud==1?MIDDLE_END+offset[lane]:FvsTrial.COLS;}
    int cloudAt(int lane,float x){
        if(lane<0||lane>=FvsTrial.LANES)return -1;
        for(int i=0;i<3;i++)if(x>=start(lane,i)-.0001f&&x<=end(lane,i)+.0001f)return i;
        return -1;
    }
    int gapAt(int lane,float x){
        for(int i=0;i<2;i++)if(x>end(lane,i)&&x<start(lane,i+1))return i;
        return -1;
    }
    static boolean flies(FvsTrial.Actor a){
        if(a.role!=FvsUnit.Role.ATTACK||a.farm)return false;
        FvsUnit.Movement m=a.unit.attack.movement;
        return m==FvsUnit.Movement.FLY||m==FvsUnit.Movement.HOVER||m==FvsUnit.Movement.GLIDE;
    }
    static boolean heavy(FvsTrial.Actor a){return a.unit==FvsUnit.GLUTTON||a.unit==FvsUnit.ISOLATOR;}
    boolean ready(int lane,int gap){return health[lane][gap]>0;}
    void damage(FvsTrial field,int lane,int gap,float amount){
        damage(field,lane,gap,amount,field.actors);
    }
    private void damage(FvsTrial field,int lane,int gap,float amount,java.util.List<FvsTrial.Actor> candidates){
        if(lane<0||lane>=FvsTrial.LANES||gap<0||gap>=2||!Float.isFinite(amount)||amount<=0||!ready(lane,gap))return;
        health[lane][gap]=Math.max(0,health[lane][gap]-amount);
        if(health[lane][gap]>0)return;
        progress[lane][gap]=0;
        for(int i=0;i<candidates.size();i++){
            FvsTrial.Actor a=candidates.get(i);
            if(a.alive()&&a.lane==lane&&!flies(a)&&gapAt(lane,a.x)==gap)field.fall(a);
        }
    }
    void step(FvsTrial field,float dt){
        clock+=dt;
        indexGround(field);
        try{
        for(int lane=0;lane<FvsTrial.LANES;lane++){
            java.util.List<FvsTrial.Actor> ground=groundByLane.get(lane);
            float before=offset[lane],after=(float)Math.sin(clock*.38f+lane*.83f)*.58f;
            float dx=after-before;
            // Actors on the middle cloud keep their position relative to its surface.
            for(FvsTrial.Actor a:ground)if(a.alive()&&cloudAt(lane,a.x)==1){
                a.x+=dx;if(a.farm)a.farmTarget+=dx;
            }
            offset[lane]=after;
            for(int gap=0;gap<2;gap++){
                if(ready(lane,gap)){
                    float load=0;
                    for(FvsTrial.Actor a:ground)if(a.alive()&&gapAt(lane,a.x)==gap)
                        load+=heavy(a)?85:5;
                    if(load>0)damage(field,lane,gap,load*dt,ground);
                }else if(progress[lane][gap]>0){
                    // Continue only while a living ground attacker is at the building edge.
                    boolean builder=false;
                    float edge=start(lane,gap+1);
                    for(FvsTrial.Actor a:ground)if(a.alive()&&a.role==FvsUnit.Role.ATTACK&&!a.farm&&a.ice==0&&Math.abs(a.x-edge)<.28f){builder=true;break;}
                    if(builder){
                        progress[lane][gap]=Math.min(BUILD,progress[lane][gap]+dt);
                        if(progress[lane][gap]>=BUILD)health[lane][gap]=MAX_HP;
                    }else progress[lane][gap]=Math.max(0,progress[lane][gap]-dt);
                }
            }
        }
        }finally{clearGround();}
        // A retreating cloud can expose a unit on a broken/unbuilt crossing.
        for(FvsTrial.Actor a:field.actors)if(a.alive()&&!flies(a)&&cloudAt(a.lane,a.x)<0){
            int gap=gapAt(a.lane,a.x);
            if(gap>=0&&!ready(a.lane,gap))field.fall(a);
        }
    }
    float move(FvsTrial.Actor a,float next){
        if(flies(a)||next>=a.x)return next;
        int lane=a.lane,cloud=cloudAt(lane,a.x);
        if(cloud>0){
            int gap=cloud-1;float edge=start(lane,cloud);
            if(next<edge&&!ready(lane,gap)){
                if(!a.farm&&progress[lane][gap]<=0)progress[lane][gap]=.001f;
                return edge;
            }
        }
        return next;
    }
}
