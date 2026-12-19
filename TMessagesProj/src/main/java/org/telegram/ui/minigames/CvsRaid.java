package org.telegram.ui.minigames;

/** Real-time offense. Distance is measured from the bottom launch pad, 0..10. */
final class CvsRaid {
    static final int LANES=5,MISSIONS=8;
    enum Unit {
        PING(20,72,.72f,14), FARM(45,90,0,0), RAM(55,235,.41f,33),
        PROXY(35,82,1.08f,12), THIEF(40,115,.69f,22), AD(45,125,.53f,19);
        final int cost,hp,power;
        final float speed;
        Unit(int cost,int hp,float speed,int power){this.cost=cost;this.hp=hp;this.speed=speed;this.power=power;}
    }
    static final Unit[] UNITS=Unit.values();
    static final class Bot {
        Unit unit;
        int lane,hp;
        boolean purchased;
        float x,previous,timer,hit;
        boolean paid;
    }
    static final class Guard {
        int hp,type;
        float timer,hit,jam;
        void build(int type){
            this.type=type;hp=type==1?175:type==2?88:100;
            timer=1.5f;hit=jam=0;
        }
    }
    // A wall absorbs rams, a moderator slows the leading bot, a writer fires rapidly.
    private static final String[] OPEN={"10101","11011","12021","13121","21212","31213","23132","32323"};
    final Bot[] bots=new Bot[64];
    final Guard[][] guards=new Guard[LANES][3];
    final boolean[] delivered=new boolean[LANES];
    final int[] breaches=new int[LANES];
    final float[] launch=new float[LANES],rush=new float[LANES];
    final CvsAbilityState surge=new CvsAbilityState(),silence=new CvsAbilityState();
    final int mission,unlocked,goal,waves;
    int wave=1,traffic,points,budget,building=-1,slot;
    float nextWave=18,income=2,buildDelay=7,construction,clock;
    boolean won,lost;
    CvsRaid(int mission,CvsCampaignProgress progress){
        if(mission<1||mission>MISSIONS||progress.campaign!=CvsCampaign.BOTS)throw new IllegalArgumentException();
        this.mission=mission;waves=3+mission/3;goal=3+(mission-1)/2;
        unlocked=Math.min(UNITS.length,mission+1);
        traffic=90+15*progress.rank(CvsUpgrade.BANDWIDTH);
        surge.configure(progress.rank(CvsUpgrade.SURGE));
        silence.configure(progress.rank(CvsUpgrade.SILENCE));
        budget=3+mission;
        for(int i=0;i<bots.length;i++)bots[i]=new Bot();
        for(int r=0;r<LANES;r++){
            for(int j=0;j<3;j++)guards[r][j]=new Guard();
            int type=OPEN[mission-1].charAt(r)-'0';
            if(type>0)guards[r][1].build(type-1);
        }
        reinforce();
    }
    boolean ended(){return won||lost;}
    boolean producing(){return wave<waves;}
    int distinct(){
        int n=0;
        for(boolean v:delivered)if(v)n++;
        return n;
    }
    boolean deploy(int lane,int index){
        if(ended()||lane<0||lane>=LANES||index<0||index>=unlocked||launch[lane]>0)return false;
        Unit u=UNITS[index];
        if(u==Unit.FARM){
            if(!producing())return false;
            for(Bot b:bots)if(b.hp>0&&b.lane==lane&&b.unit==u)return false;
        }
        if(traffic<u.cost||!spawn(lane,u,true))return false;
        launch[lane]=1.25f;traffic-=u.cost;return true;
    }
    boolean cast(int lane,boolean jam){
        if(ended()||lane<0||lane>=LANES)return false;
        CvsAbilityState skill=jam?silence:surge;
        if(!skill.ready())return false;
        boolean applied=false;
        if(jam){
            for(Guard g:guards[lane])if(g.hp>0){g.jam=skill.duration();applied=true;}
        }else for(Bot b:bots)if(b.hp>0&&b.lane==lane&&b.unit!=Unit.FARM){
            rush[lane]=skill.duration();applied=true;break;
        }
        if(applied)skill.activate();
        return applied;
    }
    private boolean spawn(int lane,Unit unit,boolean paid){
        for(Bot b:bots)if(b.hp<=0){
            b.purchased=paid;b.unit=unit;b.hp=unit.hp;b.lane=lane;b.x=b.previous=unit==Unit.FARM?.28f:.55f;
            b.timer=unit==Unit.FARM?5:0;b.hit=0;b.paid=false;return true;
        }
        return false;
    }
    private void reinforce(){
        for(int i=0;i<1+mission/5;i++)spawn((mission+wave+2*i)%LANES,
                wave>1&&i==0&&mission>=2?Unit.RAM:Unit.PING,false);
    }
    static float position(int slot){return 6.1f+1.35f*slot;}
    private void defend(float dt){
        if(building>=0){
            construction-=dt;
            if(construction<=0){
                guards[building][slot].build((mission+budget)%Math.min(3,mission));
                budget--;building=-1;buildDelay=6;
            }
        }else if(budget>0&&(buildDelay-=dt)<=0){
            int best=-1;
            for(int r=0;r<LANES;r++){
                int score=breaches[r]*4;
                for(Bot b:bots)if(b.hp>0&&b.lane==r&&b.unit!=Unit.FARM)score++;
                for(int j=0;j<3;j++)if(guards[r][j].hp<=0&&score>best){
                    best=score;building=r;slot=j;break;
                }
            }
            if(building>=0)construction=2.5f;else buildDelay=1;
        }
        for(int r=0;r<LANES;r++)for(int j=0;j<3;j++){
            Guard g=guards[r][j];
            if(g.hp<=0)continue;
            g.hit=Math.max(0,g.hit-dt);
            if(g.jam>0){g.jam-=dt;continue;}
            if((g.timer-=dt)>0)continue;
            Bot front=null;
            for(Bot b:bots)if(b.hp>0&&b.lane==r&&b.x<=position(j)+.1f&&(front==null||b.x>front.x))front=b;
            if(front==null){g.timer=.15f;continue;}
            front.hp-=g.type==1?6:g.type==2?12:15;front.hit=.24f;
            g.timer=g.type==1?2:1.28f;
        }
    }
    void step(float dt){
        if(ended()||dt<=0||dt>.1f)return;
        clock+=dt;surge.step(dt);silence.step(dt);
        if(producing()){
            if((nextWave-=dt)<=0){wave++;nextWave=18;reinforce();}
            if(producing()&&(income-=dt)<=0){traffic+=10;income+=2;}
        }
        for(int i=0;i<LANES;i++){launch[i]=Math.max(0,launch[i]-dt);rush[i]=Math.max(0,rush[i]-dt);}
        defend(dt);
        int moving=0;
        for(Bot b:bots)if(b.hp>0){
            b.previous=b.x;b.hit=Math.max(0,b.hit-dt);b.timer-=dt;
            if(b.unit==Unit.FARM){
                if(producing()&&b.timer<=0){traffic+=15;b.timer=5;}
                continue;
            }
            moving++;
            Guard contact=null;
            float speed=b.unit.speed*(rush[b.lane]>0?1.65f:1);
            for(int j=0;j<3;j++){
                Guard g=guards[b.lane][j];
                if(g.hp<=0||position(j)<b.x)continue;
                if(g.type==2&&g.jam<=0&&b.unit!=Unit.PROXY)speed*=.68f;
                if(position(j)-b.x<.56f)contact=g;
                break;
            }
            if(contact!=null){
                if(b.timer<=0){
                    contact.hp-=b.unit.power;contact.hit=.22f;b.timer=rush[b.lane]>0?.45f:.8f;
                    if(contact.hp<=0&&producing()&&b.unit==Unit.THIEF)traffic+=15;
                }
            }else b.x+=speed*dt;
            if(producing()&&b.unit==Unit.AD&&!b.paid&&b.x>=5){b.paid=true;traffic+=15;}
            if(b.x>=10){
                breaches[b.lane]++;if(b.purchased)delivered[b.lane]=true;points++;b.hp=0;moving--;
            }
        }
        won=points>=goal&&distinct()>=(mission<=2?2:3);
        lost=!won&&!producing()&&moving==0&&traffic<Unit.PING.cost;
    }
}
