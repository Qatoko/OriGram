package org.telegram.ui.minigames;

/** Fictional local residents. No chat, account, network or real presence data. */
final class FvsWorldResidents {
    // The full avatar width at a 16:9 viewport is 65.25 world units.
    static final float MIN_GAP=68;
    enum State { WALK, REST, CHAT, REACT, INSPECT, INTERACT, CLEAN }
    interface PropEvent { void touch(int index); }
    static final class Resident {
        final int id,tint;
        final float left,right,y,speed;
        float x,phase,elapsed,timer,cooldown,visitCooldown;
        boolean cleaner;
        int direction,prop=-1;
        FvsWorldProps.Kind activity;
        State state=State.WALK;
        Resident(int id,int tint,float left,float right,float y,int direction){
            this.id=id;this.tint=tint;this.left=left;this.right=right;this.y=y;this.direction=direction;
            speed=27+(id%3)*7;x=direction>0?left+9:right-9;
            visitCooldown=8+id*3;
        }
    }
    private static final int[] COLORS={0xff71988b,0xffa78c9e,0xffc49b71,0xff758ca8};
    final Resident[] people;
    private final FvsWorldProps.Placement[] props;
    private final java.util.Random random;
    private PropEvent event;
    FvsWorldResidents(FvsWorldCamera.Zone zone){
        random=new java.util.Random(0x465653L+zone.ordinal());
        props=FvsWorldProps.forZone(zone);
        if(zone==FvsWorldCamera.Zone.ROOTS){
            people=new Resident[0];
        }else if(zone==FvsWorldCamera.Zone.CENTER){
            people=new Resident[]{person(0,FvsAccountHomeLayout.LEFT_WALK_MIN,FvsAccountHomeLayout.LEFT_WALK_MAX,FvsAccountHomeLayout.WALK_Y,1),
                    person(1,FvsAccountHomeLayout.LEFT_WALK_MIN,FvsAccountHomeLayout.LEFT_WALK_MAX,FvsAccountHomeLayout.WALK_Y,-1),
                    person(2,FvsAccountHomeLayout.RIGHT_WALK_MIN,FvsAccountHomeLayout.RIGHT_WALK_MAX,FvsAccountHomeLayout.RIGHT_WALK_Y,1),
                    person(3,FvsAccountHomeLayout.RIGHT_WALK_MIN,FvsAccountHomeLayout.RIGHT_WALK_MAX,FvsAccountHomeLayout.RIGHT_WALK_Y,-1)};
            for(Resident r:people)r.cleaner=true;
        }else if(zone==FvsWorldCamera.Zone.ALMANAC){
            people=new Resident[]{person(0,205,370,480,1),person(1,205,370,480,-1)};
        }else{
            // The route controls occupy the center; the outer walk ends near a prop.
            boolean freedom=zone==FvsWorldCamera.Zone.FREEDOM;
            float l=freedom?650:188,r=freedom?812:350;
            float l2=freedom?310:530,r2=freedom?490:730;
            people=new Resident[]{person(0,l,r,480,1),person(1,l,r,480,-1),
                    person(2,l2,r2,455,1),person(3,l2,r2,455,-1)};
        }
    }
    void setPropEvent(PropEvent value){event=value;}
    private Resident person(int id,float l,float r,float y,int dir){
        return new Resident(id,COLORS[id%COLORS.length],l,r,y,dir);
    }
    private void leaveProp(Resident r){r.prop=-1;r.activity=null;}
    void react(int index){
        if(index<0||index>=people.length)return;
        Resident r=people[index];
        Resident mate=people[index^1];
        if(mate.state==State.CHAT){mate.direction=(mate.id&1)==0?-1:1;mate.state=State.REST;mate.timer=.65f;mate.cooldown=4;}
        if(r.prop>=0){r.direction=-r.direction;leaveProp(r);r.visitCooldown=12;}
        if(r.state==State.CHAT)r.direction=(r.id&1)==0?-1:1;
        r.state=State.REACT;r.timer=1.15f;r.cooldown=4;
    }
    private void rest(Resident r,float seconds){r.state=State.REST;r.timer=seconds;}
    private boolean reserved(int index){
        for(Resident other:people)if(other.prop==index)return true;
        return false;
    }
    private boolean tryVisit(Resident r){
        if(r.visitCooldown>0)return false;
        int nearest=-1;float best=Float.MAX_VALUE;
        for(int i=0;i<props.length;i++){
            FvsWorldProps.Placement p=props[i];
            float dx=p.x-r.x,dy=p.y-r.y;
            // Do not jump, cross the screen, or turn toward an object behind the actor.
            if(dx*r.direction<=0||Math.abs(dx)>p.width*.5f+44||Math.abs(dy)>14||reserved(i))continue;
            if(p.kind!=FvsWorldProps.Kind.BENCH&&p.kind!=FvsWorldProps.Kind.DUCK&&
                    p.kind!=FvsWorldProps.Kind.BIN&&p.kind!=FvsWorldProps.Kind.BOOK&&p.kind!=FvsWorldProps.Kind.CRATE)continue;
            float distance=dx*dx+dy*dy;
            if(distance<best){best=distance;nearest=i;}
        }
        if(nearest<0)return false;
        r.prop=nearest;r.activity=props[nearest].kind;
        r.state=State.INSPECT;r.timer=.55f+random.nextFloat()*.4f;
        r.visitCooldown=15+random.nextFloat()*10;
        return true;
    }
    private void advanceActivity(Resident r){
        if(r.state==State.INSPECT){
            r.state=State.INTERACT;
            r.timer=r.activity==FvsWorldProps.Kind.BENCH?2.2f:1.2f;
            if(event!=null)event.touch(r.prop);
            return;
        }
        if(r.state==State.INTERACT){r.direction=-r.direction;leaveProp(r);r.cooldown=3;}
        if(r.state==State.CHAT){r.direction=-r.direction;r.cooldown=4;}
        if(r.state==State.CLEAN){r.direction=-r.direction;r.cooldown=2;}
        r.state=State.WALK;r.timer=0;
    }
    private void advance(Resident r,Resident mate,float dt,boolean left){
        r.elapsed=(r.elapsed+dt)%120;
        r.cooldown=Math.max(0,r.cooldown-dt);
        r.visitCooldown=Math.max(0,r.visitCooldown-dt);
        if(r.state!=State.WALK){
            r.timer-=dt;
            if(r.timer<=0)advanceActivity(r);
            return;
        }
        float next=r.x+r.direction*r.speed*dt;
        float limit=left?Math.min(r.right,mate.x-MIN_GAP):Math.max(r.left,mate.x+MIN_GAP);
        float dest=left?Math.max(r.left,Math.min(limit,next)):Math.min(r.right,Math.max(limit,next));
        float distance=Math.abs(dest-r.x);
        r.x=dest;
        // The feet only cycle while the resident actually travels.
        r.phase=(r.phase+distance/r.speed*2.7f)%1f;
        boolean end=r.direction<0?dest<=r.left+.01f:dest>=r.right-.01f;
        if(!end)return;
        if(tryVisit(r))return;
        if(r.cleaner&&random.nextFloat()<.72f){
            r.state=State.CLEAN;r.timer=1.6f+random.nextFloat()*.8f;
        }else{
            r.direction=-r.direction;rest(r,.65f+random.nextFloat()*1.1f);
        }
    }
    private void meet(Resident a,Resident b){
        if(b.x-a.x>MIN_GAP+2)return;
        boolean approachingA=a.state==State.WALK&&a.direction>0;
        boolean approachingB=b.state==State.WALK&&b.direction<0;
        if(approachingA&&approachingB&&a.cooldown<=0&&b.cooldown<=0){
            float duration=1.5f+random.nextFloat()*1.4f;
            a.state=b.state=State.CHAT;a.timer=b.timer=duration;
            return;
        }
        // When someone is busy or a chat is on cooldown, yield instead
        // of walking through that resident or pushing them around.
        if(approachingA){a.direction=-1;rest(a,.45f+random.nextFloat()*.35f);}
        if(approachingB){b.direction=1;rest(b,.45f+random.nextFloat()*.35f);}
    }
    void step(float dt){
        if(!(dt>0)||!Float.isFinite(dt))return;
        dt=Math.min(.05f,dt);
        for(int i=0;i<people.length;i+=2){
            Resident a=people[i],b=people[i+1];
            // All pairs keep their left/right ordering, including when
            // a touch interrupts a conversation.
            advance(a,b,dt,true);
            advance(b,a,dt,false);
            meet(a,b);
        }
    }
}
