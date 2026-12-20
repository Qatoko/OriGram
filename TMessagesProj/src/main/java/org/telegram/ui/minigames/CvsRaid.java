package org.telegram.ui.minigames;

/** Real-time offense. Distance is measured from the bottom launch pad, 0..10. */
final class CvsRaid {
    static final int LANES=5,MISSIONS=8;
    static final int WIFI_DRAIN_MIN=100, WIFI_CAPACITY=1000, MAX_WIFI=9999;
    static final float FARM_HOME=.28f,FARM_GAP=1.05f,FARM_EDGE=9.35f,FARM_PUSH_SPEED=3.8f;
    static final int BLOGGER=3;
    static final int BLOGGER_INCOME=25;
    static final float BLOGGER_PERIOD=13f;
    static final float BUILD_TIME=2.5f;
    static int guardPrice(int type){return type==1?75:type==2?65:type==BLOGGER?40:50;}
    static int guardHealth(int type){return type==1?175:type==2?88:type==BLOGGER?65:100;}
    // Real-time presentation pace. The deterministic model retains its original
    // simulation seconds, so the relative economy, damage and wave balance stay intact.
    static final float PACE=.65f;
    static int realSeconds(float simulationSeconds){return (int)Math.ceil(Math.max(0,simulationSeconds)/PACE);}
    void stepRealTime(float dt){step(dt*PACE);}
    enum Unit {
        PING(20,72,.72f,14), FARM(45,90,0,0), RAM(55,235,.41f,33),
        PROXY(35,82,1.08f,12), THIEF(40,115,.69f,22), AD(45,125,.53f,19);
        CvsBattleModel.EnemyKind model(){
            switch(this){
                case FARM:return CvsBattleModel.EnemyKind.CHANNEL;
                case RAM:return CvsBattleModel.EnemyKind.GIANT;
                case PROXY:return CvsBattleModel.EnemyKind.GHOST;
                case THIEF:return CvsBattleModel.EnemyKind.THIEF;
                case AD:return CvsBattleModel.EnemyKind.AD;
                default:return CvsBattleModel.EnemyKind.SPAM;
            }
        }
        final int cost,hp,power;
        final float speed;
        Unit(int cost,int hp,float speed,int power){this.cost=cost;this.hp=hp;this.speed=speed;this.power=power;}
    }
    static final Unit[] UNITS=Unit.values();
    static final class Bot {
        Unit unit;
        int lane,hp;
        boolean purchased;
        float x,previous,timer,hit,death,attack,signal,farmTarget;
        boolean paid;
        int hitSide=1;
        float armLossAge=99,spawnAge=99;
        final CvsLimbState limbs=new CvsLimbState();
    }
    static final class Guard {
        int hp,type,id;
        CvsBattleModel.Kind role(){
            return type==1?CvsBattleModel.Kind.ADMIN:type==2?CvsBattleModel.Kind.MODERATOR:type==BLOGGER?CvsBattleModel.Kind.BLOGGER:CvsBattleModel.Kind.WRITER;
        }
        float timer,hit,jam,death,attack,aim,signal;
        final CvsCombatReadiness readiness=new CvsCombatReadiness();
        int hitSide=1;
        void build(int type){
            this.type=type;hp=guardHealth(type);
            timer=type==BLOGGER?7f:0;hit=jam=death=attack=signal=0;hitSide=1;
            readiness.reset(type==1?CvsBattleModel.Kind.SILENT:role(),1f,true);
        }
    }
    // A wall absorbs rams, a moderator slows the leading bot, a writer fires rapidly.
    private static final String[] OPEN={"10101","11011","12021","13121","21212","31213","23132","32323"};
    final CvsLoot loot;
    final CvsSoundEvents sounds=new CvsSoundEvents();
    final Bot[] bots=new Bot[64];
    // Scratch buffers reused only during purchases, never allocated per frame.
    private final Bot[] farmChain=new Bot[bots.length];
    private final float[] farmPlan=new float[bots.length];
    final Guard[][] guards=new Guard[LANES][3];
    final boolean[] delivered=new boolean[LANES];
    final int[] breaches=new int[LANES];
    final float[] launch=new float[LANES],rush=new float[LANES];
    final CvsAbilityState surge=new CvsAbilityState(),silence=new CvsAbilityState();
    final int mission,unlocked,goal,waves;
    final CvsRoute route;
    private int deckMask;
    int wave=1,wifi,storedWifi,points,defenderStars,building=-1,slot,buildType;
    private int buildOrders,nextGuardId=5;
    private float defenderIncome=10;
    float nextWave=18,income=2,buildDelay=7,construction,clock;
    boolean won,lost;
    CvsRaid(int mission,CvsCampaignProgress progress){this(mission,progress,null);}
    CvsRaid(int mission,CvsCampaignProgress progress,CvsRoute route){
        if(route!=null&&route.mode!=CvsCampaign.BOTS)throw new IllegalArgumentException("Invalid attack route");
        this.route=route;
        if(mission<1||mission>MISSIONS||progress.campaign!=CvsCampaign.BOTS)throw new IllegalArgumentException();
        loot=new CvsLoot(progress,mission);
        this.mission=mission;waves=3+mission/3;goal=3+(mission-1)/2;
        unlocked=Math.min(UNITS.length,mission+1);
        deckMask=(1<<unlocked)-1;
        wifi=90+15*progress.rank(CvsUpgrade.BANDWIDTH);
        surge.configure(progress.rank(CvsUpgrade.SURGE));
        silence.configure(progress.rank(CvsUpgrade.SILENCE));
        defenderStars=90+10*mission;
        for(int i=0;i<bots.length;i++)bots[i]=new Bot();
        for(int r=0;r<LANES;r++){
            for(int j=0;j<3;j++)guards[r][j]=new Guard();
            int type=OPEN[mission-1].charAt(r)-'0';
            guards[r][1].id=r;
            if(type>0)guards[r][1].build(type-1);
        }
        // Income units are placed behind the initial defense and are real targets.
        for(int i=0;i<desiredBloggers();i++){
            int lane=(mission+2*i)%LANES;
            Guard g=guards[lane][2];g.build(BLOGGER);g.id=32+lane;
            g.timer=5+i*2f;
        }
        reinforce();
    }
    private int desiredBloggers(){return mission==1?0:mission<=4?1:mission<=6?2:3;}
    int livingBloggers(){
        int n=0;for(Guard[] row:guards)for(Guard g:row)if(g.hp>0&&g.type==BLOGGER)n++;return n;
    }
    static int hudHeight(int width){return Math.round(width*32f/420);}
    /** Both resource bands are excluded from field input. */
    static int laneAt(float x,float y,int width,int height){
        if(width<=0||!(x>=0&&x<width&&y>=hudHeight(width)&&y<height-hudHeight(width)))return -1;
        return Math.min(LANES-1,(int)(LANES*x/width));
    }
    static float botX(int index,Bot b,float laneWidth){return (b.lane+.5f+(b.unit==Unit.FARM?0:(index%3-1)*.14f))*laneWidth;}
    static float botY(float position,float fieldHeight){return fieldHeight-(fieldHeight/11f)*(.5f+position);}
    static float botSize(Bot b,float position,float laneWidth,float fieldHeight){
        return Math.min(laneWidth*.31f,fieldHeight/11f*.43f)*(1.08f-position*.021f)*b.unit.model().scale;
    }
    /** Choose the closest visible live bot, not every bot in the tapped lane. */
    int botAt(float x,float y,int width,int height,float alpha){
        if(laneAt(x,y,width,height)<0)return -1;
        float laneWidth=width/(float)LANES,fieldHeight=height-2*hudHeight(width);
        float best=1;int index=-1;
        for(int i=0;i<bots.length;i++){
            Bot b=bots[i];if(b.hp<=0)continue;
            float pos=CvsSkeleton.lerp(b.previous,b.x,alpha);
            float size=botSize(b,pos,laneWidth,fieldHeight);
            float dx=(x-botX(i,b,laneWidth))/Math.max(laneWidth*.20f,size);
            float dy=(y-hudHeight(width)-botY(pos,fieldHeight))/Math.max(laneWidth*.20f,size*1.12f);
            float distance=dx*dx+dy*dy;
            if(distance<=best){best=distance;index=i;}
        }
        return index;
    }
    boolean remove(int index){return remove(index,false);}
    boolean remove(int index,boolean aftermath){
        if((ended()&&!aftermath)||index<0||index>=bots.length||bots[index].hp<=0)return false;
        Bot b=bots[index];b.hp=0;b.previous=b.x;b.death=.48f;b.attack=b.signal=0;
        return true;
    }
    boolean ended(){return won||lost;}
    // The final reinforcement wave closes automatic income and reinforcements,
    // not purchases, combat, or the output of player-owned Farms.
    boolean producing(){return wave<waves;}
    void earnWifi(int amount){
        if(amount>0)storedWifi=(int)Math.min(WIFI_CAPACITY,(long)storedWifi+amount);
    }
    private boolean drainRemainder;
    boolean canDrainWifi(){return !ended()&&wifi<MAX_WIFI&&(storedWifi>=WIFI_DRAIN_MIN||drainRemainder&&storedWifi>0);}
    boolean drainWifi(){
        if(!canDrainWifi())return false;
        int transfer=Math.min(storedWifi,MAX_WIFI-wifi);
        if(transfer<=0)return false;
        wifi+=transfer;storedWifi-=transfer;drainRemainder=storedWifi>0;
        return true;
    }
    boolean livingFarm(){
        for(Bot b:bots)if(b.hp>0&&b.unit==Unit.FARM)return true;
        return false;
    }
    private boolean canFundAttack(){
        return wifi>=Unit.PING.cost||storedWifi>=WIFI_DRAIN_MIN||livingFarm();
    }
    int distinct(){
        int n=0;
        for(boolean v:delivered)if(v)n++;
        return n;
    }
    /** Ping is always available, including after the last income wave. */
    void setDeck(int[] deck){
        if(deck==null||deck.length==0||deck.length>unlocked)throw new IllegalArgumentException("Invalid deck");
        int mask=0;
        for(int i:deck){
            if(i<0||i>=unlocked||(mask&(1<<i))!=0)throw new IllegalArgumentException("Invalid unit");
            mask|=1<<i;
        }
        if((mask&1)==0)throw new IllegalArgumentException("Ping required");
        deckMask=mask;
    }
    /** A purchase plans the entire push first. No displacement or spending on failure. */
    private int planFarms(int lane){
        int n=0;
        for(Bot b:bots)if(b.hp>0&&b.lane==lane&&b.unit==Unit.FARM){
            int i=n++;
            while(i>0&&farmChain[i-1].farmTarget>b.farmTarget){
                farmChain[i]=farmChain[i-1];i--;
            }
            farmChain[i]=b;
        }
        float next=FARM_HOME+FARM_GAP;
        for(int i=0;i<n;i++){
            Bot b=farmChain[i];
            float target=Math.max(b.farmTarget,next);
            if(target>FARM_EDGE+.0001f)return -1;
            // Do not push a Farm through an existing or incoming defender.
            if(target>b.farmTarget+.0001f){
                for(int j=0;j<3;j++){
                    if(guards[lane][j].hp<=0&&!(building==lane&&slot==j))continue;
                    float wall=position(j);
                    if(wall>=b.x-.1f&&target>wall-.65f)return -1;
                }
            }
            farmPlan[i]=target;next=target+FARM_GAP;
        }
        return n;
    }
    boolean canDeploy(int lane,int index){
        if(ended()||lane<0||lane>=LANES||index<0||index>=unlocked||(deckMask&(1<<index))==0||launch[lane]>0)return false;
        Unit u=UNITS[index];
        if(wifi<u.cost)return false;
        boolean free=false;
        for(Bot b:bots)if(b.hp<=0&&b.death<=0){free=true;break;}
        if(!free)return false;
        return u!=Unit.FARM||planFarms(lane)>=0;
    }
    boolean deploy(int lane,int index){
        if(!canDeploy(lane,index))return false;
        Unit u=UNITS[index];
        int count=u==Unit.FARM?planFarms(lane):0;
        if(count<0||!spawn(lane,u,true))return false;
        for(int i=0;i<count;i++)farmChain[i].farmTarget=farmPlan[i];
        launch[lane]=1.25f;wifi-=u.cost;return true;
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
        for(Bot b:bots)if(b.hp<=0&&b.death<=0){
            b.purchased=paid;b.unit=unit;b.hp=unit.hp;b.lane=lane;b.x=b.previous=unit==Unit.FARM?FARM_HOME:.55f;
            b.farmTarget=b.x;
            b.timer=unit==Unit.FARM?5:0;b.hit=b.attack=b.signal=0;b.paid=false;
            b.hitSide=lane%2==0?1:-1;b.armLossAge=99;b.spawnAge=0;
            b.limbs.reset(unit.model(),lane+wave*3+java.util.Arrays.asList(bots).indexOf(b));
            sounds.emit(CvsSpawnMotion.cue(unit.model()),CvsSoundEvents.lanePan(lane+.5f));return true;
        }
        return false;
    }
    private void reinforce(){
        for(int i=0;i<1+mission/5;i++)spawn((mission+wave+2*i)%LANES,
                wave>1&&i==0&&mission>=2?Unit.RAM:Unit.PING,false);
    }
    static float position(int slot){return 6.1f+1.35f*slot;}
    // A defender needs a clear footprint, including any reserved Farm path.
    // Recheck at completion: advancing bots may enter during construction.
    boolean clearDefenseSite(int lane,int slot){
        float wall=position(slot);
        for(Bot b:bots){
            if(b.hp<=0||b.lane!=lane)continue;
            float end=b.unit==Unit.FARM?Math.max(b.x,b.farmTarget):b.x;
            if(wall>b.x-.65f&&wall<end+.65f)return false;
        }
        return true;
    }
    private void orderDefense(){
        int bestLane=-1,bestSlot=-1,bestScore=Integer.MIN_VALUE;
        boolean danger=false;
        for(Bot bot:bots)if(bot.hp>0&&bot.unit!=Unit.FARM&&bot.x>4.5f){danger=true;break;}
        boolean economy=mission>=2&&producing()&&livingBloggers()<desiredBloggers()&&!danger;
        int type=economy?BLOGGER:(mission+buildOrders)%Math.min(3,mission);
        if(defenderStars<guardPrice(type))type=0;
        if(defenderStars<guardPrice(type)){buildDelay=1;return;}
        // Most orders respond to pressure. A bounded, reproducible bad decision
        // occasionally places an affordable unit in the forward cell.
        boolean mistake=mission>=3&&producing()&&(buildOrders+1)%5==0;
        if(mistake&&defenderStars>=guardPrice(BLOGGER))type=BLOGGER;
        for(int r=0;r<LANES;r++){
            int pressure=breaches[r]*4,occupied=0;
            for(Bot bot:bots)if(bot.hp>0&&bot.lane==r){
                if(bot.unit!=Unit.FARM)pressure+=1+(bot.x>4?2:0);
                // After automatic income ends a live Farm is a strategic target.
                else if(!producing())pressure+=3;
            }
            for(Guard g:guards[r])if(g.hp>0&&g.type!=BLOGGER)occupied++;
            for(int j=0;j<3;j++){
                Guard g=guards[r][j];if(g.hp>0||g.death>0||!clearDefenseSite(r,j))continue;
                int score;
                if(mistake)score=(j==0?100:0)-pressure;
                else if(type==BLOGGER)score=j*12+occupied*5-pressure*3;
                else score=pressure*10-occupied*3-j;
                if(score>bestScore){bestScore=score;bestLane=r;bestSlot=j;}
            }
        }
        if(bestLane<0){buildDelay=1;return;}
        building=bestLane;slot=bestSlot;buildType=type;
        defenderStars-=guardPrice(type);buildOrders++;
        construction=BUILD_TIME;
    }
    // Distances are in the same field units as farm spacing.
    private boolean nearbyMobile(Bot bot,boolean ramOnly){
        for(Bot ally:bots)if(ally!=bot&&ally.hp>0&&ally.lane==bot.lane&&ally.unit!=Unit.FARM
                &&(!ramOnly||ally.unit==Unit.RAM)&&Math.abs(ally.x-bot.x)<=1.25f)return true;
        return false;
    }
    float factionSpeed(Bot bot){
        return route==CvsRoute.FREEDOM_ATTACK&&bot.unit==Unit.PING&&!nearbyMobile(bot,false)?1.20f:1f;
    }
    int factionIncomingDamage(Bot bot,int damage){
        if(route!=CvsRoute.SAFETY_ATTACK||damage<=0||bot.unit==Unit.FARM||bot.unit==Unit.RAM||!nearbyMobile(bot,true))return damage;
        return Math.max(1,Math.round(damage*.75f));
    }
    private void defend(float dt){
        // Income stops with the raid's production phase. Existing stars may
        // still be spent; removing a Blogger never deletes already earned stars.
        if(producing()&&(defenderIncome-=dt)<=0){defenderStars+=15;defenderIncome+=10;}
        if(building>=0){
            construction-=dt;
            if(construction<=0&&!clearDefenseSite(building,slot)){
                // No fighter materializes inside a bot. Refund the abandoned order.
                defenderStars+=guardPrice(buildType);
                building=-1;construction=0;buildDelay=1;
            }else if(construction<=0){
                Guard g=guards[building][slot];g.build(buildType);
                // Preserve legacy construction claim IDs 5..31; initial
                // Bloggers use 32..36. Later reinforcements have no loot slot.
                g.id=nextGuardId<32?nextGuardId++:-1;
                building=-1;buildDelay=6;
            }
        }else if((buildDelay-=dt)<=0)orderDefense();
        for(int r=0;r<LANES;r++)for(int j=0;j<3;j++){
            Guard g=guards[r][j];
            if(g.hp<=0){g.death=Math.max(0,g.death-dt);continue;}
            g.attack=Math.max(0,g.attack-dt);
            g.hit=Math.max(0,g.hit-dt);g.signal=Math.max(0,g.signal-dt);
            if(g.jam>0){g.jam-=dt;continue;}
            if(g.type==BLOGGER){
                if(producing()&&(g.timer-=dt)<=0){defenderStars+=BLOGGER_INCOME;g.timer+=BLOGGER_PERIOD;g.signal=.9f;}
                continue;
            }
            g.timer-=dt;
            Bot front=null;
            for(Bot b:bots)if(b.hp>0&&b.lane==r&&(b.unit==Unit.FARM||b.x<=position(j)+.1f)&&(front==null||b.x>front.x))front=b;
            boolean ready=g.readiness.step(front!=null,dt);
            if(!ready||front==null||g.timer>0)continue;
            int oldHp=front.hp;
            front.hp=Math.max(0,front.hp-factionIncomingDamage(front,g.type==1?6:g.type==2?12:15));front.hit=.24f;front.spawnAge=99;
            front.limbs.damage(front.hp,front.unit.hp);
            sounds.impact(CvsSoundCue.IMPACT,CvsSoundEvents.lanePan(r+.5f),oldHp-front.hp);
            front.hitSide=CvsDamageArt.nextSide(front.hitSide);
            if(oldHp>front.unit.hp*.5f&&front.hp<=front.unit.hp*.5f)front.armLossAge=0;
            g.attack=.24f;g.aim=front.x;
            sounds.emit(CvsCharacterAudio.attack(g.role()),CvsSoundEvents.lanePan(r+.5f));
            if(front.hp<=0){front.death=.48f;front.previous=front.x;sounds.emit(CvsSoundCue.BOT_DOWN,CvsSoundEvents.lanePan(front.lane+.5f));}
            g.timer=g.type==1?2:1.28f;
        }
    }
    void step(float dt){
        if(ended()||dt<=0||dt>.1f)return;
        clock+=dt;surge.step(dt);silence.step(dt);
        if(producing()){
            if((nextWave-=dt)<=0){wave++;nextWave=18;reinforce();}
            if(producing()&&(income-=dt)<=0){earnWifi(10);income+=2;}
        }
        for(int i=0;i<LANES;i++){launch[i]=Math.max(0,launch[i]-dt);rush[i]=Math.max(0,rush[i]-dt);}
        for(Bot b:bots){
            if(b.death>0)b.death=Math.max(0,b.death-dt);
            if(b.hp>0||b.death>0){
                b.armLossAge=Math.min(99,b.armLossAge+dt);
                b.spawnAge=Math.min(99,b.spawnAge+dt/PACE); // sound duration is real time
                b.limbs.step(dt);
            }
        }
        defend(dt);
        int moving=0;
        for(Bot b:bots)if(b.hp>0){
            b.signal=Math.max(0,b.signal-dt);
            b.attack=Math.max(0,b.attack-dt);b.previous=b.x;b.hit=Math.max(0,b.hit-dt);b.timer-=dt;
            if(b.unit==Unit.FARM){
                b.x=Math.min(b.farmTarget,b.x+FARM_PUSH_SPEED*dt);
                if(b.timer<=0){earnWifi(15);b.signal=.65f;b.timer=5;b.attack=.24f;}
                continue;
            }
            moving++;
            Guard contact=null;int target=0;
            float speed=b.unit.speed*b.limbs.speedFactor()*(rush[b.lane]>0?1.65f:1)*factionSpeed(b);
            for(int j=0;j<3;j++){
                Guard g=guards[b.lane][j];
                if(g.hp<=0||position(j)<b.x)continue;
                if(g.type==2&&g.jam<=0&&b.unit!=Unit.PROXY)speed*=.68f;
                if(position(j)-b.x<.56f){contact=g;target=j;}
                break;
            }
            if(contact!=null){
                if(b.timer<=0){
                    int oldHp=contact.hp;
                    contact.hp-=b.limbs.attackDamage(b.unit.power);contact.hit=.22f;b.timer=rush[b.lane]>0?.45f:.8f;
                    sounds.impact(contact.type==1?CvsSoundCue.SHIELD_HIT:CvsSoundCue.FIGHTER_HIT,
                            CvsSoundEvents.lanePan(b.lane+.5f),oldHp-Math.max(0,contact.hp));
                    contact.hitSide=CvsDamageArt.nextSide(contact.hitSide);
                    b.attack=.24f;sounds.emit(CvsCharacterAudio.strike(b.unit.model()),CvsSoundEvents.lanePan(b.lane+.5f));
                    if(contact.hp<=0){
                        contact.death=.48f;
                        sounds.emit(CvsSoundCue.FIGHTER_DOWN,CvsSoundEvents.lanePan(b.lane+.5f));
                        loot.defeat(contact.id,CvsLoot.tier(contact.role()),b.lane+.5f,position(target));
                        if(b.unit==Unit.THIEF){earnWifi(15);b.signal=.65f;}
                    }
                }
            }else b.x+=speed*dt;
            if(b.unit==Unit.AD&&!b.paid&&b.x>=5){b.paid=true;earnWifi(15);b.signal=.65f;}
            if(b.x>=10){
                breaches[b.lane]++;if(b.purchased)delivered[b.lane]=true;points++;b.hp=0;moving--;
            }
        }
        won=points>=goal&&distinct()>=(mission<=2?2:3);
        lost=!won&&!producing()&&moving==0&&!canFundAttack();
    }
}
