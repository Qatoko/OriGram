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
            case GLUTTON:return new Stats(340,a?.42f:0,1.15f,115,3.8f);
            case CENSOR:return new Stats(165,a?.65f:0,a?1.7f:3.1f,26,1.9f);
            case ISOLATOR:return new Stats(370,a?.48f:0,1.1f,12,1.55f);
            case REGULATOR:return new Stats(120,a?.82f:0,a?2.2f:3.6f,19,1.65f);
            default:throw new IllegalArgumentException("Unit not in trial");
        }
    }
    static FvsUnit[] roster(FvsUnit.Faction faction){
        return faction==FvsUnit.Faction.FREEDOM?
            new FvsUnit[]{FvsUnit.SPAMMER,FvsUnit.TROLL,FvsUnit.GLUTTON}:
            new FvsUnit[]{FvsUnit.CENSOR,FvsUnit.ISOLATOR,FvsUnit.REGULATOR};
    }
    static final class Actor {
        final FvsUnit unit;
        final FvsUnit.Role role;
        final Stats stats;
        final int lane;
        final FvsDamage damage=new FvsDamage();
        final FvsMotion motion=new FvsMotion();
        float x,previous,hp,cooldown,muted,slow,windup=-1,deathAge=-1;
        Actor target;
        Actor(FvsUnit unit,FvsUnit.Role role,int lane,float x){
            this.unit=unit;this.role=role;this.lane=lane;this.x=previous=x;stats=stats(unit,role);hp=stats.hp;
        }
        boolean alive(){return hp>0;}
        float ratio(){return Math.max(0,hp/stats.hp);}
    }
    final List<Actor> actors=new ArrayList<>();
    FvsUnit.Faction defenders=FvsUnit.Faction.FREEDOM;
    int breaches,defeated;
    float clock;
    FvsUnit.Faction attackers(){return defenders==FvsUnit.Faction.FREEDOM?FvsUnit.Faction.SAFETY:FvsUnit.Faction.FREEDOM;}
    void reset(){actors.clear();breaches=defeated=0;clock=0;}
    void flip(){reset();defenders=attackers();}
    boolean spawn(FvsUnit unit,FvsUnit.Role role,int lane,int col){
        if(lane<0||lane>=LANES||actors.size()>=MAX||unit.faction!=(role==FvsUnit.Role.DEFENSE?defenders:attackers()))return false;
        boolean available=false;for(FvsUnit u:roster(unit.faction))if(u==unit)available=true;
        if(!available)return false;
        float pos=role==FvsUnit.Role.DEFENSE?col+.5f:COLS-.25f;
        if(role==FvsUnit.Role.DEFENSE&&(col<0||col>=COLS-1))return false;
        for(Actor a:actors)if(a.alive()&&a.lane==lane&&Math.abs(a.x-pos)<(role==FvsUnit.Role.DEFENSE?.5f:.65f))return false;
        actors.add(new Actor(unit,role,lane,pos));return true;
    }
    private boolean inFront(Actor a,Actor b){return a.role==FvsUnit.Role.DEFENSE?b.x>=a.x-.16f:b.x<=a.x+.16f;}
    private Actor target(Actor a){
        Actor best=null;float score=Float.MAX_VALUE;
        for(Actor b:actors){
            if(!b.alive()||b.role==a.role||b.lane!=a.lane||!inFront(a,b))continue;
            float distance=Math.abs(a.x-b.x);
            if(distance>a.stats.range)continue;
            // Troll attracts attacks in range, not targets across the whole board.
            float priority=distance-(b.unit==FvsUnit.TROLL?1.2f:0);
            if(priority<score){score=priority;best=b;}
        }
        return best;
    }
    private boolean covered(Actor target){
        for(Actor a:actors)if(a!=target&&a.alive()&&a.role==target.role&&a.unit==FvsUnit.ISOLATOR
                &&a.lane==target.lane&&Math.abs(a.x-target.x)<=1.4f&&inFront(target,a))return true;
        return false;
    }
    void hurt(Actor a,float amount){
        if(!a.alive()||amount<=0||!Float.isFinite(amount))return;
        if(covered(a))amount*=.65f;
        a.hp=Math.max(0,a.hp-amount);
        if(a.hp<=0){
            a.windup=-1;a.target=null;a.deathAge=0;a.motion.play(FvsMotion.Clip.DEATH);
            if(a.role==FvsUnit.Role.ATTACK)defeated++;
        }else{
            if(a.ratio()<=.65f)a.damage.detach(0);
            if(a.ratio()<=.30f)a.damage.detach(1);
            // Hit feedback does not erase an action that has already started.
            if(a.windup<0&&a.motion.clip()!=FvsMotion.Clip.ACTION)a.motion.play(FvsMotion.Clip.HIT);
        }
    }
    private void strike(Actor a,Actor b){
        if(b==null||!b.alive()||!inFront(a,b)||Math.abs(a.x-b.x)>a.stats.range+.25f||a.muted>0)return;
        float power=a.stats.damage*a.damage.action();
        switch(a.unit){
            case SPAMMER:
                // A short burst damages the main target and the next nearby opponent.
                hurt(b,power);
                for(Actor other:actors)if(other!=b&&other.alive()&&other.role!=a.role&&other.lane==a.lane
                        &&inFront(a,other)&&Math.abs(other.x-b.x)<.85f){hurt(other,power*.40f);break;}
                break;
            case CENSOR:hurt(b,power);if(b.alive()){b.muted=Math.max(b.muted,1.05f*a.damage.action());b.windup=-1;b.target=null;}break;
            case REGULATOR:hurt(b,power);if(b.alive())b.slow=Math.max(b.slow,2.1f*a.damage.action());break;
            default:hurt(b,power);break;
        }
    }
    void step(float dt){
        if(!Float.isFinite(dt)||dt<=0||dt>.1f)return;
        clock+=dt;
        for(Actor a:actors){
            a.previous=a.x;a.motion.step(dt);a.damage.step(dt);
            if(!a.alive()){a.deathAge+=dt;continue;}
            a.muted=Math.max(0,a.muted-dt);a.slow=Math.max(0,a.slow-dt);a.cooldown=Math.max(0,a.cooldown-dt);
            if(a.windup>=0){
                a.windup+=dt;
                if(a.windup>=CONTACT){strike(a,a.target);a.target=null;a.windup=-1;}
                continue;
            }
            if(a.motion.clip()==FvsMotion.Clip.ACTION||a.motion.clip()==FvsMotion.Clip.HIT)continue;
            Actor b=target(a);
            if(b!=null){
                if(a.cooldown<=0&&a.muted<=0){a.target=b;a.windup=0;a.cooldown=a.stats.interval*(a.slow>0?1.6f:1);a.motion.play(FvsMotion.Clip.ACTION);}
                else if(a.motion.clip()!=FvsMotion.Clip.IDLE)a.motion.play(FvsMotion.Clip.IDLE);
            }else if(a.role==FvsUnit.Role.ATTACK){
                float next=a.x-a.stats.speed*a.damage.movement()*(a.slow>0?.48f:1)*dt;
                // Keep a minimum spacing between same-side walkers.
                for(Actor other:actors)if(other!=a&&other.alive()&&other.role==a.role&&other.lane==a.lane&&other.x<a.x)
                    next=Math.max(next,Math.min(a.x,other.x+.48f));
                if(next<a.x&&a.motion.clip()!=FvsMotion.Clip.MOVE)a.motion.play(FvsMotion.Clip.MOVE);
                if(next>=a.x&&a.motion.clip()!=FvsMotion.Clip.IDLE)a.motion.play(FvsMotion.Clip.IDLE);
                a.x=next;
                if(a.x<=0){a.hp=0;a.deathAge=2;breaches++;}
            }else if(a.motion.clip()!=FvsMotion.Clip.IDLE)a.motion.play(FvsMotion.Clip.IDLE);
        }
        for(int i=actors.size()-1;i>=0;i--)if(actors.get(i).deathAge>1.5f)actors.remove(i);
    }
}
