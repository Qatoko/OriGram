package org.telegram.ui.minigames;

/** Fictional local residents. No chat, account, network or real presence data. */
final class FvsWorldResidents {
    enum State { WALK, REST, CHAT, REACT }
    static final class Resident {
        final int id,tint;
        final float left,right,y,speed;
        float x,phase,timer,cooldown;
        int direction;
        State state=State.WALK;
        Resident(int id,int tint,float left,float right,float y,int direction){
            this.id=id;this.tint=tint;this.left=left;this.right=right;this.y=y;this.direction=direction;
            speed=27+(id%3)*7;x=direction>0?left+9:right-9;
        }
    }
    private static final int[] COLORS={0xff71988b,0xffa78c9e,0xffc49b71,0xff758ca8};
    final Resident[] people;
    private final java.util.Random random;
    FvsWorldResidents(FvsWorldCamera.Zone zone){
        random=new java.util.Random(0x465653L+zone.ordinal());
        if(zone==FvsWorldCamera.Zone.CENTER){
            people=new Resident[]{person(0,240,470,484,1),person(1,240,470,484,-1),
                    person(2,530,755,484,1),person(3,530,755,484,-1)};
        }else{
            // Keep the middle of side scenes free for the current route controls.
            people=new Resident[]{person(0,225,370,480,1),person(1,225,370,480,-1)};
        }
    }
    private Resident person(int id,float l,float r,float y,int dir){
        return new Resident(id,COLORS[id%COLORS.length],l,r,y,dir);
    }
    void react(int index){
        if(index<0||index>=people.length)return;
        Resident r=people[index];
        // End a conversation for both partners rather than leave one talking alone.
        Resident mate=people[index^1];
        if(mate.state==State.CHAT){mate.state=State.REST;mate.timer=.65f;mate.cooldown=4;}
        r.state=State.REACT;r.timer=1.15f;r.cooldown=4;
    }
    private void rest(Resident r,float seconds){r.state=State.REST;r.timer=seconds;}
    void step(float dt){
        if(!(dt>0)||!Float.isFinite(dt))return;
        dt=Math.min(.05f,dt);
        for(Resident r:people){
            r.cooldown=Math.max(0,r.cooldown-dt);
            if(r.state!=State.WALK){
                r.timer-=dt;
                if(r.timer<=0){
                    if(r.state==State.CHAT){r.direction=-r.direction;r.cooldown=4;}
                    r.state=State.WALK;r.timer=0;
                }
                continue;
            }
            float next=r.x+r.direction*r.speed*dt;
            r.x=Math.max(r.left,Math.min(r.right,next));
            r.phase=(r.phase+dt*2.7f)%1f;
            if(next<=r.left||next>=r.right){
                r.direction=-r.direction;rest(r,.65f+random.nextFloat()*1.1f);
            }
        }
        for(int i=0;i<people.length;i+=2){
            Resident a=people[i],b=people[i+1];
            if(a.state!=State.WALK||b.state!=State.WALK||a.cooldown>0||b.cooldown>0)continue;
            float distance=b.x-a.x;
            if(Math.abs(distance)>39||distance*a.direction<=0||distance*b.direction>=0)continue;
            float duration=1.5f+random.nextFloat()*1.4f;
            a.state=b.state=State.CHAT;a.timer=b.timer=duration;
        }
    }
}
