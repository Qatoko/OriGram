package org.telegram.ui.minigames;

import java.util.ArrayList;

/** First independent campaign slice. No writes to the legacy campaign or shop. */
final class FvsCampaignBattle {
    static final int CAP=9999,RESERVE=1000,MIN_DRAIN=100,WAVES=3;
    static final float WAVE_TIME=22f;
    static final int BANK_SLOTS=10;
    static final float PRODUCTION_PERIOD=5f;
    interface ProductionFeedback {void produced(FvsTrial.Actor actor,int amount);}
    private ProductionFeedback productionFeedback;
    void setProductionFeedback(ProductionFeedback value){productionFeedback=value;}
    static final class Star {
        final float x;final int lane,bankSlot;float life=12,age;
        Star(float x,int lane){this(x,lane,-1);}
        Star(float x,int lane,int bankSlot){this.x=x;this.lane=lane;this.bankSlot=bankSlot;}
        boolean banked(){return bankSlot>=0;}
        float flight(){float t=Math.max(0,Math.min(1,(age-bankSlot*.024f)/.55f));return 1-(1-t)*(1-t);}
        float displayX(){return banked()?1.02f+(x-1.02f)*flight():x;}
        float displayLane(){return banked()?2.5f+(lane+.5f-2.5f)*flight()-(float)Math.sin(Math.PI*flight())*.35f:lane+.5f;}
    }
    interface LootFeedback {void dropped(FvsTrial.Actor actor,int amount);}
    private LootFeedback lootFeedback;
    private FvsTrial.Feedback combatFeedback;
    final FvsLoot loot=new FvsLoot();
    final FvsBattleProgress progress=new FvsBattleProgress();
    void setLootFeedback(LootFeedback value){lootFeedback=value;}
    void setCombatFeedback(FvsTrial.Feedback value){combatFeedback=value;}
    final FvsTrial trial=new FvsTrial();
    final FvsUnit.Faction faction;
    final FvsUnit.Role role;
    final CvsStarBank bank=new CvsStarBank();
    final ArrayList<Star> stars=new ArrayList<>();
    final FvsUnit[] deck,enemy;
    final float[] cooldown=new float[FvsUnit.values().length];
    int wallet,reserve,wave=1;
    boolean drainRemainder,ended,won;
    private boolean concluding;
    private final CvsFinishDelay finishDelay=new CvsFinishDelay();
    boolean concluding(){return concluding&&!ended;}
    private float waveAge,spawnAge,incomeAge;
    private int serial,spawned;
    private int reloadLevel;
    FvsCampaignBattle(FvsUnit.Faction faction,FvsUnit.Role role){this(faction,role,FvsTrial.roster(faction));}
    FvsCampaignBattle(FvsUnit.Faction faction,FvsUnit.Role role,FvsUnit[] chosen){
        this.faction=faction;this.role=role;
        trial.setFeedback((event,source,target,amount)->{
            if(event==FvsTrial.Event.DEATH&&!concluding&&!ended&&target!=null){
                progress.record(target.unit.faction==faction?FvsBattleProgress.Event.ALLY_LOST:FvsBattleProgress.Event.ENEMY_LOST,1);
            }
            if(event==FvsTrial.Event.DEATH&&!concluding&&!ended&&target!=null&&target.unit.faction!=faction){
                int dropped=loot.defeat(target.stats.hp);
                if(dropped>0&&lootFeedback!=null)lootFeedback.dropped(target,dropped);
            }
            if(combatFeedback!=null)combatFeedback.emit(event,source,target,amount);
        });
        trial.defenders=role==FvsUnit.Role.DEFENSE?faction:opposite(faction);
        deck=validateDeck(faction,chosen);enemy=FvsTrial.roster(opposite(faction));
        wallet=role==FvsUnit.Role.DEFENSE?350:200;
        if(role==FvsUnit.Role.ATTACK){
            for(int lane=0;lane<FvsTrial.LANES;lane++)trial.spawn(enemy[(lane+1)%enemy.length],FvsUnit.Role.DEFENSE,lane,3+lane%2);
        }
    }
    /** Set before the battle view is attached; no enemy or sandbox modifiers. */
    void applyRoomUpgrades(int supply,int reload){
        wallet=(role==FvsUnit.Role.DEFENSE?350:200)+FvsRoomUpgrade.supply(supply);
        reloadLevel=FvsRoomUpgrade.level(reload);
    }
    static FvsUnit[] validateDeck(FvsUnit.Faction faction,FvsUnit[] chosen){
        if(chosen==null||chosen.length==0||chosen.length>FvsTrial.roster(faction).length)throw new IllegalArgumentException("Invalid deck size");
        java.util.EnumSet<FvsUnit> seen=java.util.EnumSet.noneOf(FvsUnit.class);
        for(FvsUnit unit:chosen)if(unit==null||unit.faction!=faction||!seen.add(unit))throw new IllegalArgumentException("Invalid deck member");
        return chosen.clone();
    }
    private boolean inDeck(FvsUnit unit){for(FvsUnit u:deck)if(u==unit)return true;return false;}
    private int cheapest(){int value=Integer.MAX_VALUE;for(FvsUnit u:deck)value=Math.min(value,cost(u,role));return value;}
    private static FvsUnit.Faction opposite(FvsUnit.Faction faction){
        return faction==FvsUnit.Faction.FREEDOM?FvsUnit.Faction.SAFETY:FvsUnit.Faction.FREEDOM;
    }
    static int cost(FvsUnit unit,FvsUnit.Role role){
        int price;
        switch(unit){
            case MOTH:case PARASITE:case OBSERVER:price=75;break;
            case CONDUCTOR:case RELAY:price=50;break;
            case SPAMMER:case CAPTCHA:price=100;break;
            case MULTIACCOUNT:case REGULATOR:case REPAIR:price=125;break;
            case TROLL:case CENSOR:case PAPERWORK:case SHARD:price=150;break;
            case GLUTTON:case ISOLATOR:price=225;break;
            default:throw new AssertionError(unit);
        }
        return price;
    }
    boolean isProducer(FvsUnit u){return u==FvsUnit.CONDUCTOR||u==FvsUnit.RELAY;}
    boolean canBuy(FvsUnit u){return !ended&&u!=null&&u.faction==faction&&inDeck(u)&&wallet>=cost(u,role)&&cooldown[u.ordinal()]<=0;}
    boolean buy(FvsUnit u,int lane,int col){
        if(!canBuy(u))return false;
        boolean placed=role==FvsUnit.Role.ATTACK&&isProducer(u)?trial.spawnFarm(u,lane):trial.spawn(u,role,lane,col);
        if(!placed)return false;
        int price=cost(u,role);wallet-=price;cooldown[u.ordinal()]=FvsRoomUpgrade.reload(isProducer(u)?2:3.5f,reloadLevel);
        progress.purchase(u,price);return true;
    }
    boolean removeAt(int lane,float x){
        if(ended)return false;
        boolean removed=trial.removeAt(lane,x,role);
        if(removed)progress.record(FvsBattleProgress.Event.ALLY_REMOVED,1);
        return removed;
    }
    void addReserve(int amount){if(amount>0)reserve=Math.min(RESERVE,reserve+amount);}
    boolean canDrain(){return !ended&&role==FvsUnit.Role.ATTACK&&wallet<CAP&&(reserve>=MIN_DRAIN||drainRemainder&&reserve>0);}
    boolean drain(){
        if(!canDrain())return false;
        int n=Math.min(reserve,CAP-wallet);reserve-=n;wallet+=n;drainRemainder=reserve>0;
        progress.record(FvsBattleProgress.Event.WIFI_DRAINED,n);return true;
    }
    boolean deposit(){if(ended||role!=FvsUnit.Role.DEFENSE)return false;int n=bank.deposit(wallet);wallet-=n;if(n>0)progress.record(FvsBattleProgress.Event.BANK_DEPOSIT,n);return n>0;}
    boolean bankAction(){
        if(ended||role!=FvsUnit.Role.DEFENSE)return false;
        boolean started=bank.start();if(started)progress.record(FvsBattleProgress.Event.BANK_STARTED,bank.principal());return started;
    }
    boolean collectAt(float nx,float lane){return takeStarAt(nx,lane)!=null;}
    Star takeStarAt(float nx,float lane){return takeStarAlong(nx,lane,nx,lane);}
    // The swept finger path is evaluated in the same normalized ellipse as
    // the star's on-screen hit region. Nearest hit wins on overlapping tokens.
    Star takeStarAlong(float ax,float ay,float bx,float by){
        if(ended||role!=FvsUnit.Role.DEFENSE||wallet>CAP-25||
                !Float.isFinite(ax)||!Float.isFinite(ay)||!Float.isFinite(bx)||!Float.isFinite(by))return null;
        final float rx=.065f,ry=.62f;
        float vx=(bx-ax)/rx,vy=(by-ay)/ry,length=vx*vx+vy*vy,best=Float.MAX_VALUE;
        int index=-1;
        for(int i=stars.size()-1;i>=0;i--){
            Star star=stars.get(i);float x=star.displayX(),y=star.displayLane();
            if(x<0||x>1)continue;
            float dx=(x-ax)/rx,dy=(y-ay)/ry;
            float u=length>0?Math.max(0,Math.min(1,(dx*vx+dy*vy)/length)):0;
            float px=dx-vx*u,py=dy-vy*u,dist=px*px+py*py;
            if(dist>1)continue;
            float score=u*2+dist*.001f;
            if(score<best){best=score;index=i;}
        }
        if(index<0)return null;
        Star star=stars.remove(index);wallet+=25;progress.record(FvsBattleProgress.Event.STAR_COLLECTED,25);return star;
    }
    private boolean star(float x,int lane){int regular=0;for(Star s:stars)if(!s.banked())regular++;if(regular>=24)return false;stars.add(new Star(Math.max(.04f,Math.min(.96f,x)),lane));return true;}
    int produce(FvsTrial.Actor actor){
        if(role==FvsUnit.Role.DEFENSE)return star(actor.x/FvsTrial.COLS,actor.lane)?25:0;
        int before=reserve;addReserve(25);return reserve-before;
    }
    void emitBankStars(){
        if(!bank.ready())return;
        int occupied=0;for(Star s:stars)if(s.banked())occupied|=1<<s.bankSlot;
        for(int i=0;i<BANK_SLOTS&&bank.ready();i++)if((occupied&(1<<i))==0&&bank.releaseStar())stars.add(new Star(.91f-(i/5)*.12f,i%5,i));
    }
    private boolean living(FvsUnit.Role r){for(FvsTrial.Actor a:trial.actors)if(a.alive()&&a.role==r)return true;return false;}
    private boolean livingFarm(){for(FvsTrial.Actor a:trial.actors)if(a.alive()&&a.farm)return true;return false;}
    float waveProgress(){return ended&&won?1:Math.max(0,Math.min(1,wave==WAVES?spawned/(float)(2+wave):waveAge/WAVE_TIME));}
    private void finish(boolean win){if(!concluding){concluding=true;won=win;progress.record(win?FvsBattleProgress.Event.WIN:FvsBattleProgress.Event.LOSS,1);}}
    void step(float dt){
        if(ended||!Float.isFinite(dt)||dt<=0||dt>.1f)return;
        if(concluding)trial.settle(dt);else{
            progress.advance(dt);int before=trial.breaches;trial.step(dt);
            int breached=trial.breaches-before;
            if(breached>0)progress.record(FvsBattleProgress.Event.BREACH,breached);
        }
        for(int i=0;i<cooldown.length;i++)cooldown[i]=Math.max(0,cooldown[i]-dt);
        if(role==FvsUnit.Role.DEFENSE)bank.step(dt);
        for(int i=stars.size()-1;i>=0;i--){Star s=stars.get(i);s.age+=dt;if(!s.banked()&&(s.life-=dt)<=0)stars.remove(i);}
        if(role==FvsUnit.Role.DEFENSE)emitBankStars();
        if(concluding){finishDelay.step(dt);if(finishDelay.ready())ended=true;return;}
        waveAge+=dt;spawnAge+=dt;incomeAge+=dt;
        if(wave<WAVES&&waveAge>=WAVE_TIME){wave++;waveAge-=WAVE_TIME;spawned=0;progress.record(FvsBattleProgress.Event.WAVE,wave);}
        if(incomeAge>=4){
            incomeAge-=4;
            if(role==FvsUnit.Role.DEFENSE){if(star(.15f+(serial%7)*.105f,serial++%5))progress.record(FvsBattleProgress.Event.PASSIVE_INCOME,25);}
            else if(wave<WAVES){int before=reserve;addReserve(50);if(reserve>before)progress.record(FvsBattleProgress.Event.PASSIVE_INCOME,reserve-before);}
        }
        for(FvsTrial.Actor a:trial.actors){
            if(!a.alive()||a.unit.faction!=faction||!isProducer(a.unit))continue;
            if(role==FvsUnit.Role.ATTACK&&!a.farm)continue;
            a.production+=dt;
            if(a.production>=PRODUCTION_PERIOD){
                a.production-=PRODUCTION_PERIOD;
                int amount=produce(a);
                if(amount>0){progress.record(FvsBattleProgress.Event.PRODUCED,amount);if(productionFeedback!=null)productionFeedback.produced(a,amount);}
            }
        }
        // Scheduled enemies only spawn on legal cells. A blocked launch is retried.
        if(spawnAge>=Math.max(2.5f,6-wave)&&spawned<2+wave){
            int lane=(serial+spawned+wave)%FvsTrial.LANES;
            FvsUnit unit=enemy[(spawned+wave*2)%enemy.length];
            FvsUnit.Role opponent=role==FvsUnit.Role.DEFENSE?FvsUnit.Role.ATTACK:FvsUnit.Role.DEFENSE;
            boolean ok=trial.spawn(unit,opponent,lane,2+(spawned+wave)%5);
            spawnAge=ok?0:Math.max(0,Math.max(2.5f,6-wave)-.4f);
            if(ok)spawned++;
            else if(role==FvsUnit.Role.ATTACK)spawned++; // no construction through advancing enemies
        }
        if(role==FvsUnit.Role.DEFENSE){
            if(trial.breaches>0)finish(false);
            else if(wave==WAVES&&spawned>=2+wave&&!living(FvsUnit.Role.ATTACK)&&!trial.bearHazards())finish(true);
        }else{
            if(trial.breaches>=3)finish(true);
            else if(wave==WAVES&&!living(FvsUnit.Role.ATTACK)&&!trial.bearHazards()&&!livingFarm()&&wallet<cheapest()&&(!canDrain()||wallet+reserve<cheapest()))finish(false);
        }
    }
}
