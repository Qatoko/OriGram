package org.telegram.ui.minigames;

import java.util.ArrayList;
import java.util.List;

/** Isolated new-army trial, not a campaign or a reward source.
 * Coordinates are logical columns; defenders face right, attackers left. */
final class FvsTrial {
    static final int LANES=5,COLS=11,MAX=96;
    static final float CONTACT=FvsMotion.Clip.ACTION.duration*.42f;
    static final class Stats {
        final float hp,speed,range,damage,interval;
        Stats(float hp,float speed,float range,float damage,float interval){
            this.hp=hp;this.speed=speed;this.range=range;this.damage=damage;this.interval=interval;
        }
    }
    static Stats stats(FvsUnit unit,FvsUnit.Role role){
        boolean a=role==FvsUnit.Role.ATTACK;
        switch(unit){
            case SPAMMER:return new Stats(105,a?.9f:0,a?2.3f:4.3f,24,1.35f);
            case TROLL:return new Stats(230,a?.70f:0,1.05f,29,1.45f);
            case GLUTTON:return new Stats(340,a?.42f:0,a?.80f:COLS,a?65:170,a?.45f:3.8f);
            case CENSOR:return new Stats(165,a?.65f:0,a?1.7f:3.1f,26,1.9f);
            case ISOLATOR:return new Stats(370,a?.48f:0,1.1f,12,1.55f);
            case REGULATOR:return new Stats(120,a?.82f:0,a?2.2f:3.6f,19,1.65f);
            case MOTH:return new Stats(75,a?1.18f:0,a?1.8f:3.2f,14,1.18f);
            case PARASITE:return new Stats(85,a?1.05f:0,1.02f,19,.98f);
            case MULTIACCOUNT:return new Stats(145,a?.82f:0,1.8f,16,1.25f);
            case CONDUCTOR:return new Stats(115,a?.68f:0,3.2f,12,1.45f);
            case SHARD:return new Stats(110,a?1.05f:0,a?1.25f:3.8f,34,1.45f);
            case CAPTCHA:return new Stats(130,a?.72f:0,2.4f,17,1.45f);
            case OBSERVER:return new Stats(80,a?1.15f:0,4.2f,13,1.32f);
            case PAPERWORK:return new Stats(180,a?.55f:0,2.8f,22,1.65f);
            case RELAY:return new Stats(110,a?.60f:0,3.4f,10,1.55f);
            case REPAIR:return new Stats(155,a?.62f:0,1.6f,12,1.45f);
            default:throw new IllegalArgumentException("Unknown unit");
        }
    }
    static FvsUnit[] roster(FvsUnit.Faction faction){
        java.util.List<FvsUnit> army=FvsUnit.army(faction);
        return army.toArray(new FvsUnit[0]);
    }
    static final class Actor {
        final FvsUnit unit;
        final FvsUnit.Role role;
        final Stats stats;
        final int lane;
        final FvsDamage damage=new FvsDamage();
        final FvsMotion motion=new FvsMotion();
        float x,previous,hp,cooldown,muted,slow,marked,windup=-1,deathAge=-1;
        Actor target;
        private boolean plukhFacesLeft;
        boolean farm,fallen,fallenAir,frozenThisStorm;
        float windRemaining,windDirection;
        int ice;
        float animationTime;
        float farmTarget,production;
        Actor(FvsUnit unit,FvsUnit.Role role,int lane,float x){
            this.unit=unit;this.role=role;this.lane=lane;this.x=previous=x;stats=stats(unit,role);hp=stats.hp;
            plukhFacesLeft=role==FvsUnit.Role.ATTACK;
        }
        void faceTarget(Actor other){
            if(unit==FvsUnit.SPAMMER&&other!=null&&Math.abs(other.x-x)>.015f)plukhFacesLeft=other.x<x;
        }
        FvsUnit.Role visualRole(){
            if(unit==FvsUnit.SPAMMER&&motion.clip()==FvsMotion.Clip.ACTION)
                return plukhFacesLeft?FvsUnit.Role.ATTACK:FvsUnit.Role.DEFENSE;
            return role;
        }
        boolean alive(){return hp>0;}
        float ratio(){return Math.max(0,hp/stats.hp);}
    }
    enum Event { STRIKE, HIT, BREAK, DEATH, FALL, HEAL, SUPPORT }
    interface Feedback {void emit(Event event,Actor source,Actor target,float amount);}
    private Feedback feedback;
    void setFeedback(Feedback value){feedback=value;}
    private void emit(Event event,Actor source,Actor target,float amount){if(feedback!=null)feedback.emit(event,source,target,amount);}
    final List<Actor> actors=new ArrayList<>();
    final FvsBearPhysics bearPhysics=new FvsBearPhysics();
    boolean bearHazards(){return bearPhysics.activeWreck();}
    // Only indexed during the actor phase: weather can spawn, move or kill
    // actors before it. Outside the phase, queries use the authoritative list.
    private final ArrayList<ArrayList<Actor>> byLane=new ArrayList<>(LANES);
    private final ArrayList<Actor> farmScratch=new ArrayList<>(MAX);
    private final float[] farmTargets=new float[MAX];
    private boolean indexed;
    FvsTrial(){for(int r=0;r<LANES;r++)byLane.add(new ArrayList<>(MAX/LANES+4));}
    private void indexLanes(){
        for(int i=0;i<LANES;i++)byLane.get(i).clear();
        for(int i=0;i<actors.size();i++){
            Actor a=actors.get(i);
            if(a.alive())byLane.get(a.lane).add(a);
        }
        indexed=true;
    }
    private void clearLaneIndex(){
        indexed=false;
        for(int i=0;i<LANES;i++)byLane.get(i).clear();
    }
    private List<Actor> candidates(Actor a){return indexed?byLane.get(a.lane):actors;}
    final FvsEnvironment environment=new FvsEnvironment();
    FvsUnit.Faction defenders=FvsUnit.Faction.FREEDOM;
    int breaches,defeated;
    float clock;
    FvsUnit.Faction attackers(){return defenders==FvsUnit.Faction.FREEDOM?FvsUnit.Faction.SAFETY:FvsUnit.Faction.FREEDOM;}
    void reset(){bearPhysics.clear();actors.clear();breaches=defeated=0;clock=0;environment.configure(environment.mode);}
    void flip(){reset();defenders=attackers();}
    boolean spawn(FvsUnit unit,FvsUnit.Role role,int lane,int col){
        if(role==FvsUnit.Role.DEFENSE&&(col<0||col>=COLS-1))return false;
        return spawnAt(unit,role,lane,role==FvsUnit.Role.DEFENSE?col+.5f:COLS-.25f);
    }
    boolean canSpawnAt(FvsUnit unit,FvsUnit.Role role,int lane,float pos){
        if(unit==null||role==null||lane<0||lane>=LANES||actors.size()>=MAX||!Float.isFinite(pos)||
                pos<.5f||pos>COLS-.25f||role==FvsUnit.Role.DEFENSE&&pos>=COLS-1||
                unit.faction!=(role==FvsUnit.Role.DEFENSE?defenders:attackers()))return false;
        if(environment.active==FvsEnvironment.Mode.AIR&&environment.air.cloudAt(lane,pos)<0)return false;
        // Only a living defender reserves a defensive tile. Moving attackers
        // may share positions and do not reserve cells or the entry point.
        if(role==FvsUnit.Role.DEFENSE)for(Actor a:actors)
            if(a.alive()&&a.lane==lane&&a.role==FvsUnit.Role.DEFENSE&&(int)Math.floor(a.x)==(int)Math.floor(pos))return false;
        return true;
    }
    boolean spawnAt(FvsUnit unit,FvsUnit.Role role,int lane,float pos){
        if(!canSpawnAt(unit,role,lane,pos))return false;
        actors.add(new Actor(unit,role,lane,pos));return true;
    }
    // Farms are stationary attackers. New farms enter at the right and push older farms left.
    boolean canSpawnFarm(FvsUnit unit,int lane){return farmPlacement(unit,lane,false);}
    boolean spawnFarm(FvsUnit unit,int lane){return farmPlacement(unit,lane,true);}
    private boolean farmPlacement(FvsUnit unit,int lane,boolean commit){
        if(unit==null||unit.faction!=attackers()||lane<0||lane>=LANES||actors.size()>=MAX||
                (unit!=FvsUnit.CONDUCTOR&&unit!=FvsUnit.RELAY))return false;
        // Reuse storage for frequent dry-run previews. Stable insertion order
        // matches the previous stable descending sort, including ties.
        try{
            for(int i=0;i<actors.size();i++){
                Actor a=actors.get(i);
                if(!a.alive()||a.lane!=lane||a.role!=FvsUnit.Role.ATTACK)continue;
                if(!a.farm){if(a.x>COLS-.95f)return false;continue;}
                int pos=farmScratch.size();farmScratch.add(a);
                while(pos>0&&Float.compare(farmScratch.get(pos-1).farmTarget,a.farmTarget)<0){
                    farmScratch.set(pos,farmScratch.get(pos-1));pos--;
                }
                farmScratch.set(pos,a);
            }
            float next=COLS-.25f-1.05f;
            for(int i=0;i<farmScratch.size();i++){
                Actor a=farmScratch.get(i);float target=Math.min(a.farmTarget,next);
                if(target<.65f)return false;
                for(int j=0;j<actors.size();j++){
                    Actor other=actors.get(j);
                    if(other.alive()&&other!=a&&other.lane==lane&&!other.farm&&
                            other.x<=a.x+.25f&&other.x>=target-.55f)return false;
                }
                farmTargets[i]=target;next=target-1.05f;
            }
            if(!commit)return true;
            for(int i=0;i<farmScratch.size();i++)farmScratch.get(i).farmTarget=farmTargets[i];
            Actor a=new Actor(unit,FvsUnit.Role.ATTACK,lane,COLS-.25f);
            a.farm=true;a.farmTarget=a.x;actors.add(a);return true;
        }finally{farmScratch.clear();}
    }
    // Deliberate removal is not a kill or reward and gives no refund.
    Actor removalTarget(int lane,float x,FvsUnit.Role allowed){
        Actor best=null;float distance=.65f;
        for(Actor a:actors)if(a.alive()&&a.lane==lane&&(allowed==null||a.role==allowed)&&Math.abs(a.x-x)<distance){best=a;distance=Math.abs(a.x-x);}
        return best;
    }
    boolean removeAt(int lane,float x,FvsUnit.Role allowed){
        Actor best=removalTarget(lane,x,allowed);
        if(best==null)return false;actors.remove(best);best.hp=0;return true;
    }
    private boolean inFront(Actor a,Actor b){
        // A newly placed defender can engage an attacker already on its tile,
        // even if the attacker's center is just past the defender's center.
        if(a.role!=b.role&&(int)Math.floor(a.x)==(int)Math.floor(b.x))return true;
        return a.role==FvsUnit.Role.DEFENSE?b.x>=a.x-.16f:b.x<=a.x+.16f;
    }
    private Actor target(Actor a){
        Actor best=null;float score=Float.MAX_VALUE;
        for(Actor b:candidates(a)){
            if(!b.alive()||b.role==a.role||b.lane!=a.lane||!inFront(a,b))continue;
            float distance=Math.abs(a.x-b.x);
            if(distance>a.stats.range)continue;
            // Troll attracts attacks in range, not targets across the whole board.
            float priority=distance-(b.unit==FvsUnit.TROLL?1.2f:b.unit==FvsUnit.MOTH?.65f:0);
            if(priority<score){score=priority;best=b;}
        }
        return best;
    }
    private boolean covered(Actor target){
        for(Actor a:candidates(target))if(a!=target&&a.alive()&&a.role==target.role&&a.unit==FvsUnit.ISOLATOR
                &&a.lane==target.lane&&Math.abs(a.x-target.x)<=1.4f&&inFront(target,a))return true;
        return false;
    }
    void hurt(Actor a,float amount){
        if(!a.alive()||amount<=0||!Float.isFinite(amount))return;
        if(covered(a))amount*=.65f;
        if(a.marked>0)amount*=1.18f;
        float before=a.hp;
        a.hp=Math.max(0,a.hp-amount);
        emit(Event.HIT,null,a,before-a.hp);
        if(a.hp<=0){
            a.windup=-1;a.target=null;a.deathAge=0;a.motion.play(FvsMotion.Clip.DEATH);
            if(a.role==FvsUnit.Role.ATTACK)defeated++;
            emit(Event.DEATH,null,a,0);
            if(a.unit==FvsUnit.GLUTTON&&a.role==FvsUnit.Role.ATTACK)bearPhysics.wreck(a);
        }else{
            boolean detached=false;
            if(a.ratio()<=.65f)detached=a.damage.detach(0);
            if(a.ratio()<=.30f)detached=a.damage.detach(1)||detached;
            if(detached)emit(Event.BREAK,null,a,0);
            // Hit feedback does not erase an action that has already started.
            if(a.windup<0&&a.motion.clip()!=FvsMotion.Clip.ACTION)a.motion.play(FvsMotion.Clip.HIT);
        }
    }
    private void strike(Actor a,Actor b){
        if(b==null||!b.alive()||!inFront(a,b)||Math.abs(a.x-b.x)>a.stats.range+.25f||a.muted>0)return;
        if(a.unit==FvsUnit.GLUTTON&&a.role==FvsUnit.Role.DEFENSE){
            bearPhysics.launch(a);return;
        }
        a.faceTarget(b);
        float power=a.stats.damage*a.damage.action();
        emit(Event.STRIKE,a,b,power);
        switch(a.unit){
            case SPAMMER:
                // A short burst damages the main target and the next nearby opponent.
                hurt(b,power);
                for(Actor other:candidates(a))if(other!=b&&other.alive()&&other.role!=a.role&&other.lane==a.lane
                        &&inFront(a,other)&&Math.abs(other.x-b.x)<.85f){hurt(other,power*.40f);break;}
                break;
            case CENSOR:hurt(b,power);if(b.alive()){b.muted=Math.max(b.muted,1.05f*a.damage.action());b.windup=-1;b.target=null;}break;
            case REGULATOR:hurt(b,power);if(b.alive())b.slow=Math.max(b.slow,2.1f*a.damage.action());break;
            case PARASITE:
                float before=b.hp;hurt(b,power);
                float oldHp=a.hp;a.hp=Math.min(a.stats.hp,a.hp+(before-b.hp)*.35f);
                if(a.hp>oldHp)emit(Event.HEAL,a,a,a.hp-oldHp);break;
            case MULTIACCOUNT:
                hurt(b,power);
                for(Actor other:candidates(a))if(other!=b&&other.alive()&&other.role!=a.role&&other.lane==a.lane&&inFront(a,other)&&Math.abs(other.x-b.x)<1.1f){hurt(other,power*.55f);break;}
                break;
            case SHARD:
                hurt(b,power);
                for(Actor other:candidates(a))if(other!=b&&other.alive()&&other.role!=a.role&&other.lane==a.lane&&inFront(a,other)&&Math.abs(other.x-b.x)<.7f)hurt(other,power*.32f);
                break;
            case CAPTCHA:case PAPERWORK:
                hurt(b,power);if(b.alive())b.slow=Math.max(b.slow,1.25f*a.damage.action());break;
            case OBSERVER:
                hurt(b,power);if(b.alive())b.marked=Math.max(b.marked,2.5f*a.damage.action());break;
            case REPAIR:
                hurt(b,power);break;
            default:hurt(b,power);break;
        }
    }
    // Support units operate on nearby allies even without an enemy target.
    private boolean support(Actor a){
        if(a.cooldown>0||a.muted>0||a.motion.clip()==FvsMotion.Clip.ACTION||a.motion.clip()==FvsMotion.Clip.HIT)return false;
        if(a.unit==FvsUnit.REPAIR){
            Actor best=null;
            for(Actor other:candidates(a))if(other!=a&&other.alive()&&other.role==a.role&&other.lane==a.lane
                    &&Math.abs(other.x-a.x)<=1.8f&&other.hp<other.stats.hp&&(best==null||other.ratio()<best.ratio()))best=other;
            if(best==null)return false;
            float before=best.hp;best.hp=Math.min(best.stats.hp,best.hp+18*a.damage.action());
            emit(Event.HEAL,a,best,best.hp-before);
        }else if(a.unit==FvsUnit.CONDUCTOR||a.unit==FvsUnit.RELAY){
            // The trial has no wallet: exercise the support animation and ally cooldown instead.
            Actor best=null;
            for(Actor other:candidates(a))if(other!=a&&other.alive()&&other.role==a.role&&other.lane==a.lane
                    &&other.unit!=FvsUnit.CONDUCTOR&&other.unit!=FvsUnit.RELAY
                    &&Math.abs(other.x-a.x)<=2.2f&&other.cooldown>.35f&&(best==null||other.cooldown>best.cooldown))best=other;
            if(best==null)return false;
            best.cooldown=Math.max(0,best.cooldown-.35f*a.damage.action());
            emit(Event.SUPPORT,a,best,0);
        }else return false;
        a.cooldown=a.stats.interval;a.motion.play(FvsMotion.Clip.ACTION);return true;
    }
    void fall(Actor a){
        if(!a.alive())return;
        a.hp=0;a.windup=-1;a.target=null;a.deathAge=0;a.fallen=true;a.fallenAir=environment.active==FvsEnvironment.Mode.AIR;a.windRemaining=0;a.motion.play(FvsMotion.Clip.DEATH);
        if(a.role==FvsUnit.Role.ATTACK)defeated++;
        emit(Event.FALL,null,a,0);
    }
    /** Keep poses, detachments and deaths moving after the outcome is fixed;
     * do not start attacks, move actors, generate breaches or change scores. */
    void settle(float dt){
        bearPhysics.clear();
        clock+=dt;
        for(Actor a:actors){a.previous=a.x;a.animationTime+=dt;a.motion.step(dt);a.damage.step(dt);a.windRemaining=Math.max(0,a.windRemaining-dt);
            if(a.alive()){a.windup=-1;a.target=null;if(a.motion.clip()==FvsMotion.Clip.MOVE)a.motion.play(FvsMotion.Clip.IDLE);}
            else a.deathAge+=dt;
        }
        for(int i=actors.size()-1;i>=0;i--)if(actors.get(i).deathAge>1.5f)actors.remove(i);
    }
    void step(float dt){
        if(!Float.isFinite(dt)||dt<=0||dt>.1f)return;
        clock+=dt;
        for(Actor a:actors){a.previous=a.x;a.windRemaining=Math.max(0,a.windRemaining-dt);}
        environment.step(this,dt);
        float actorDt=dt*environment.rate();
        indexLanes();
        try{
        for(Actor a:actors){
            if(!a.alive()){a.motion.step(dt);a.damage.step(dt);a.deathAge+=dt;continue;}
            if(a.ice>0)continue;
            a.animationTime+=actorDt;a.motion.step(actorDt);a.damage.step(actorDt);
            a.muted=Math.max(0,a.muted-dt);a.slow=Math.max(0,a.slow-dt);a.marked=Math.max(0,a.marked-dt);a.cooldown=Math.max(0,a.cooldown-actorDt);
            if(a.farm){
                float next=Math.max(a.farmTarget,a.x-3.8f*actorDt);
                for(Actor other:candidates(a))if(other!=a&&other.alive()&&other.lane==a.lane&&other.x<a.x)
                    next=Math.max(next,Math.min(a.x,other.x+.55f));
                if(environment.active==FvsEnvironment.Mode.AIR)next=environment.air.move(a,next);
                a.x=next;continue;
            }
            if(a.unit==FvsUnit.GLUTTON&&a.role==FvsUnit.Role.ATTACK){
                float next=a.x-a.stats.speed*a.damage.movement()*(a.slow>0?.48f:1)*actorDt;
                if(environment.active==FvsEnvironment.Mode.AIR)next=environment.air.move(a,next);
                if(next<a.x&&a.motion.clip()!=FvsMotion.Clip.MOVE)a.motion.play(FvsMotion.Clip.MOVE);
                if(next>=a.x&&a.motion.clip()!=FvsMotion.Clip.IDLE)a.motion.play(FvsMotion.Clip.IDLE);
                a.x=next;
                if(a.muted<=0&&a.cooldown<=0){
                    boolean crushed=false;
                    for(Actor b:candidates(a))if(b.alive()&&b.role!=a.role&&b.lane==a.lane&&Math.abs(b.x-a.x)<=.80f){
                        emit(Event.STRIKE,a,b,a.stats.damage*a.damage.action());
                        hurt(b,a.stats.damage*a.damage.action());crushed=true;
                    }
                    if(crushed)a.cooldown=a.stats.interval;
                }
                if(a.x<=0){a.hp=0;a.deathAge=2;breaches++;}
                continue;
            }
            if(a.windup>=0){
                a.windup+=actorDt;
                if(a.windup>=CONTACT){strike(a,a.target);a.target=null;a.windup=-1;}
                continue;
            }
            if(a.motion.clip()==FvsMotion.Clip.ACTION||a.motion.clip()==FvsMotion.Clip.HIT)continue;
            if(support(a))continue;
            Actor b=target(a);
            if(b!=null){
                if(a.cooldown<=0&&a.muted<=0){a.target=b;a.faceTarget(b);a.windup=0;a.cooldown=a.stats.interval*(a.slow>0?1.6f:1);a.motion.play(FvsMotion.Clip.ACTION);}
                else if(a.motion.clip()!=FvsMotion.Clip.IDLE)a.motion.play(FvsMotion.Clip.IDLE);
            }else if(a.role==FvsUnit.Role.ATTACK){
                float next=a.x-a.stats.speed*a.damage.movement()*(a.slow>0?.48f:1)*actorDt;
                // Attackers overlap and overtake allies, forming actual crowds.
                // Stationary farms retain their own placement/push rules.
                if(environment.active==FvsEnvironment.Mode.AIR)next=environment.air.move(a,next);
                if(next<a.x&&a.motion.clip()!=FvsMotion.Clip.MOVE)a.motion.play(FvsMotion.Clip.MOVE);
                if(next>=a.x&&a.motion.clip()!=FvsMotion.Clip.IDLE)a.motion.play(FvsMotion.Clip.IDLE);
                a.x=next;
                if(a.x<=0){a.hp=0;a.deathAge=2;breaches++;}
            }else if(a.motion.clip()!=FvsMotion.Clip.IDLE)a.motion.play(FvsMotion.Clip.IDLE);
        }
        bearPhysics.step(this,actorDt);
        }finally{clearLaneIndex();}
        for(int i=actors.size()-1;i>=0;i--)if(actors.get(i).deathAge>1.5f)actors.remove(i);
    }
}
