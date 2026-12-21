package org.telegram.ui.minigames;

import java.util.ArrayList;

/** Simulation-time rolling objects. Wheels hit in spatial order, lose power
 * only when penetrating a kill, and become harmless on rebound. Wrecks
 * never count as living units or breaches. */
final class FvsBearPhysics {
    static final float WHEEL_SPEED=4.5f, PENETRATION=.70f, WRECK_LIFE=2.4f, DEFENSE_FUSE=1.35f;
    static final float BLAST_DAMAGE=150, BLAST_X=1.65f, BLAST_LANES=1.45f, BLAST_LIFE=.68f;
    static final int CAP=64;
    static final float DROP_TIME=.16f, LAUNCH_OFFSET=.48f;
    static final class Roller {
        final boolean wreck;
        final boolean movingWreck;
        final FvsUnit.Faction faction;
        final int lane;
        final float origin;
        float x,previous,damage,age,rotation,backAge=-1;
        boolean stopped;
        final ArrayList<FvsTrial.Actor> hit=new ArrayList<>();
        Roller(boolean wreck,boolean movingWreck,FvsUnit.Faction faction,int lane,float x,float damage){
            this.wreck=wreck;this.movingWreck=movingWreck;this.faction=faction;this.lane=lane;this.x=previous=x;this.damage=damage;
            origin=wreck?x:x-LAUNCH_OFFSET;
        }
        boolean bouncing(){return backAge>=0;}
        float fuse(){return movingWreck?WRECK_LIFE:DEFENSE_FUSE;}
    }
    static final class Blast {
        final int lane;
        final float x;
        float age;
        boolean soundPending=true;
        Blast(int lane,float x){this.lane=lane;this.x=x;}
    }
    final ArrayList<Roller> rollers=new ArrayList<>();
    final ArrayList<Blast> blasts=new ArrayList<>();
    void clear(){rollers.clear();blasts.clear();}
    private void ageBlasts(float dt){
        for(int i=blasts.size()-1;i>=0;i--)if((blasts.get(i).age+=dt)>=BLAST_LIFE)blasts.remove(i);
    }
    void settle(float dt){rollers.clear();ageBlasts(dt);}
    private void detonate(FvsTrial field,Roller r){
        blasts.add(new Blast(r.lane,r.x));
        // Area damage is one event per enemy; allies and dead actors are untouched.
        for(FvsTrial.Actor a:field.actors){
            if(!a.alive()||a.unit.faction==r.faction)continue;
            float dx=(a.x-r.x)/BLAST_X,dy=(a.lane-r.lane)/BLAST_LANES;
            float distance=(float)Math.sqrt(dx*dx+dy*dy);
            if(distance>=1)continue;
            field.hurt(a,BLAST_DAMAGE*(1-distance*.80f));
        }
    }
    boolean activeWreck(){for(Roller r:rollers)if(r.wreck)return true;return false;}
    void launch(FvsTrial.Actor a){
        if(rollers.size()>=CAP)return;
        rollers.add(new Roller(false,false,a.unit.faction,a.lane,a.x+LAUNCH_OFFSET,a.stats.damage*a.damage.action()));
    }
    void wreck(FvsTrial.Actor a){
        rollers.add(new Roller(true,a.role==FvsUnit.Role.ATTACK,a.unit.faction,a.lane,a.x,80));
    }
    private static boolean surface(FvsTrial field,int lane,float x){
        if(x<0||x>=FvsTrial.COLS)return false;
        int col=(int)x;
        if(field.environment.broken[lane][col]>0)return false;
        if(field.environment.active!=FvsEnvironment.Mode.AIR)return true;
        FvsAirField air=field.environment.air;
        int gap=air.gapAt(lane,x);
        return air.cloudAt(lane,x)>=0||gap>=0&&air.ready(lane,gap);
    }
    private static FvsTrial.Actor nextTarget(FvsTrial field,Roller r,float next){
        FvsTrial.Actor best=null;
        float bestDistance=Float.MAX_VALUE,sign=r.wreck?-1:1;
        float radius=r.wreck?.65f:.33f;
        for(FvsTrial.Actor a:field.actors){
            if(!a.alive()||a.lane!=r.lane||a.role!=(r.wreck?FvsUnit.Role.DEFENSE:FvsUnit.Role.ATTACK)
                    ||FvsAirField.flies(a)||r.hit.contains(a))continue;
            float distance=(a.x-r.x)*sign;
            if(distance < -radius||distance>(next-r.x)*sign+radius)continue;
            float ordered=Math.max(0,distance);
            if(ordered<bestDistance){bestDistance=ordered;best=a;}
        }
        return best;
    }
    void step(FvsTrial field,float dt){
        if(!Float.isFinite(dt)||dt<=0)return;
        ageBlasts(dt);
        // The current wheel can only kill attackers; a newly spawned wreck is
        // appended and begins on the next step, not within the same collision.
        int count=rollers.size();
        for(int i=count-1;i>=0;i--){
            Roller r=rollers.get(i);r.previous=r.x;r.age+=dt;
            if(!r.wreck&&r.age<DROP_TIME)continue;
            if(r.bouncing()){
                r.backAge+=dt;r.x-=2.2f*dt*(1-Math.min(1,r.backAge/.48f));
                r.rotation-=dt*470;
                if(r.backAge>=.48f)rollers.remove(i);
                continue;
            }
            if(r.wreck&&r.age>=r.fuse()){
                rollers.remove(i);detonate(field,r);continue;
            }
            if(r.wreck&&(!r.movingWreck||r.stopped))continue;
            float speed=r.wreck?2.8f*(1-r.age/r.fuse())+.35f:WHEEL_SPEED;
            float sign=r.wreck?-1:1,next=r.x+sign*speed*dt;
            if(!surface(field,r.lane,r.x)||!surface(field,r.lane,next)){
                if(r.wreck){
                    // Stop on the last valid surface, then detonate on schedule.
                    // A disappearing surface itself consumes the wreck.
                    if(!surface(field,r.lane,r.x)){rollers.remove(i);continue;}
                    r.stopped=true;continue;
                }
                rollers.remove(i);continue;
            }
            boolean bounced=false;
            for(int n=0;n<FvsTrial.MAX;n++){
                FvsTrial.Actor a=nextTarget(field,r,next);if(a==null)break;
                r.hit.add(a);
                float force=r.wreck?r.damage*(1-.65f*r.age/r.fuse()):r.damage;
                field.hurt(a,force);
                if(!r.wreck){
                    if(a.alive()){
                        r.x=Math.max(r.x,Math.min(next,a.x-.30f));r.backAge=0;bounced=true;break;
                    }
                    r.damage*=PENETRATION;
                    if(r.damage<1){r.backAge=0;bounced=true;break;}
                }
            }
            if(!bounced)r.x=next;
            r.rotation+=(r.x-r.previous)*225;
        }
    }
}
