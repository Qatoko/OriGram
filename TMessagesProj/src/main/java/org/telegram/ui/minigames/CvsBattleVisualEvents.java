package org.telegram.ui.minigames;

/** Bounded cosmetic event ring. No allocations during battle and no gameplay dependencies. */
final class CvsBattleVisualEvents {
    enum Type { STICKER_LAND, REACTOR_CHAIN }
    static final float DURATION=.42f;
    static final class Event {
        Type type;
        int lane;
        float from,to,age=DURATION;
        boolean active(){return type!=null && age<DURATION;}
    }
    final Event[] events=new Event[24];
    private int cursor;
    CvsBattleVisualEvents(){for(int i=0;i<events.length;i++)events[i]=new Event();}
    void add(Type type,int lane,float from,float to){
        Event e=events[cursor];cursor=(cursor+1)%events.length;
        e.type=type;e.lane=lane;e.from=from;e.to=to;e.age=0;
    }
    void step(float dt){
        for(Event e:events)if(e.active())e.age=Math.min(DURATION,e.age+dt);
    }
}
