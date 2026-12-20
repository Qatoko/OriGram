package org.telegram.ui.minigames;

/** Local, deterministic, bounded sandbox simulation. No Android or Telegram dependencies. */
final class CvsBattleModel {
    static final int ROWS = CvsBoardGeometry.ROWS, COLS = CvsBoardGeometry.COLS;
    static final int START_STARS = 150, MAX_STARS = 9999, ENEMY_HP = 200;
    static final int STAR_VALUE = 25;
    static final float DEATH_DURATION = 1.45f;
    static final int ENEMIES_PER_LANE = 6;
    static final int BOSS_SLOT = ENEMIES_PER_LANE;
    static final float SWEEP_HOME = -.55f, SWEEP_CONTACT = 0f, BREACH_X = -.45f;
    static final float SPAWN_X=COLS+.70f, EXIT_X=COLS+1.40f;
    static final float VOICE_RANGE = 2.6f, STICKER_RADIUS = .95f, REACTOR_RANGE = 1.35f;
    enum Kind {
        WRITER(100, 55, 20, 1.5f, 4), BLOGGER(50, 45, 0, 17f, 4),
        FLOODER(125, 50, 8, .42f, 5), ADMIN(75, 420, 0, 1, 8),
        VOICE(175, 70, 36, 1.85f, 6), STICKER(150, 55, 32, 1.9f, 6),
        MODERATOR(125, 50, 12, 1.5f, 5), REPOSTER(200, 55, 16, 1.7f, 7),
        SILENT(150, 50, 60, 3.1f, 6), ARGUMENT(175, 55, 180, .75f, 10),
        EDITOR(100, 50, 0, 1, 5), REACTOR(125, 55, 24, 1.3f, 5),
        MINE(75,35,440,5,11), PIERCER(150,45,17,1.9f,6),
        MEDIC(125,55,0,3.8f,7), ROUTER(100,50,0,9,8);
        final int price, hp, damage;
        final float interval, cooldown;
        Kind(int price, int hp, int damage, float interval, float cooldown) {
            this.price = price; this.hp = hp; this.damage = damage;
            this.interval = interval; this.cooldown = cooldown;
        }
    }

    /** Values are provisional; each enemy owns its state, not the shared type. */
    enum EnemyKind {
        SPAM(ENEMY_HP, 0, .30f, 24, 1.3f, 1f),
        SCAM(245, 0, .29f, 28, 1.3f, 1f),
        FLOOD(140, 0, .55f, 12, .95f, .82f),
        AD(510, 160, .19f, 32, 1.65f, 1.16f),
        PREMIUM(245, 220, .26f, 30, 1.45f, 1.06f),
        THIEF(165, 0, .44f, 18, 1.2f, .91f),
        CHANNEL(375, 0, .22f, 25, 1.5f, 1.12f),
        GHOST(200, 0, .33f, 22, 1.3f, 1f),
        GIANT(1150, 0, .15f, 115, 2.5f, 1.48f),
        MAX(CvsBossState.MAX_HP, 0, 0f, 0, 1f, 1f),
        BAIT(150,0,.36f,12,1.45f,.94f),
        DIGGER(230,0,.25f,22,1.65f,1.02f);

        final int hp, armor, damage;
        final float speed, interval, scale;
        float strikeTime() { return this == GIANT ? .85f : .35f; }
        EnemyKind(int hp, int armor, float speed, int damage, float interval, float scale) {
            this.hp = hp; this.armor = armor; this.speed = speed;
            this.damage = damage; this.interval = interval; this.scale = scale;
        }
    }
    private static final EnemyKind[] SANDBOX_TYPES = {
        EnemyKind.SPAM, EnemyKind.SCAM, EnemyKind.FLOOD, EnemyKind.AD,
        EnemyKind.PREMIUM, EnemyKind.THIEF, EnemyKind.CHANNEL, EnemyKind.GHOST, EnemyKind.BAIT
    };

    static final class Defender {
        boolean asleep,platform;
        float boost,shield;
        float distraction,distractionLock;
        boolean rearNext;
        final CvsCombatReadiness readiness=new CvsCombatReadiness();
        int slot = -1, defeatedSlot = -1;
        float hp,maxHp, timer, shotAge = 99, hitAge = 99, blastAge = 99, jam;
        float placeAge = 99, defeatAge = 99;
        float rhythm=1f;
        int hitSide=1;
    }
    static final class Enemy {
        boolean active;
        final CvsLimbState limbs=new CvsLimbState();
        EnemyKind kind = EnemyKind.SPAM;
        int maxHp=ENEMY_HP;
        float freeze,laneOffset,routeLock;
        float x, previousX, distance, previousDistance, hp, slow, armor;
        float armorBreakAge = 99, abilityAge = 99, abilityTimer, armLossAge=99;
        float spawnAge=99, spawnX;
        boolean revealed;
        int summoned, originWave,rewardId=-1,lane;
        int visualSlot;
        float phaseClock;
        boolean phased;
        // 0 approaching, 1 digging, 2 underground, 3 recovering, 4 rear attack, 5 normal again.
        int digStage;
        float digTimer,digStart;
        float walk, previousWalk, attackAge = -1, hitAge = 99, deathAge = -1;
        int hitSide=1;
        int target = -1;
        boolean struck;
        float speedFactor=1f,attackFactor=1f,attackPeriod;
    }
    static final class Shot {
        boolean active;
        int lane, damage, slot,direction;
        float x, previousX, startX, endX, age, duration;
    }
    static final class Sweep {
        boolean used, active;
        float x, previousX;
    }
    static final class Star {
        boolean active, sky, banked;
        float x, row, age;
    }
    final Defender[][] defenders = new Defender[ROWS][COLS];
    final Enemy[][] enemies = new Enemy[ROWS][ENEMIES_PER_LANE + 1];
    CvsLoot loot;
    final CvsBossState boss = new CvsBossState();
    final CvsSoundEvents sounds = new CvsSoundEvents();
    final CvsBattleVisualEvents visuals = new CvsBattleVisualEvents();
    CvsLevel level;
    boolean night,fog;
    int fogEdge=5;
    float vpnPulse;
    boolean blackout;
    int waterMask;
    float scanCooldown;
    final float[] scans=new float[ROWS];
    float enemyScale=1f;
    float skyInterval=CvsLevel.SKY_INTERVAL;
    private int storyNumber;
    boolean scarce,hardened,quota;

    boolean water(int row){return (waterMask&(1<<row))!=0;}
    boolean obscured(int row,float col){
        if(!fog||col<fogEdge||scans[row]>0)return false;
        for(Defender d:defenders[row])if(d.slot>=0&&!d.asleep&&team[d.slot]==Kind.MODERATOR)return false;
        return true;
    }
    boolean interact(int row,int col){
        if(!running()||!activeLane(row)||col<0||col>=COLS)return false;
        Defender d=defenders[row][col];
        if(d.asleep&&d.slot>=0&&balance>=25){balance-=25;d.asleep=false;d.placeAge=0;d.readiness.reset(team[d.slot],d.rhythm,true);return true;}
        if(obscured(row,col)&&scanCooldown<=0){scans[row]=8;scanCooldown=12;return true;}
        if(water(row)&&!d.platform&&balance>=25){balance-=25;d.platform=true;return true;}
        return false;
    }
    final Sweep[] sweeps = new Sweep[ROWS];
    private boolean bossDemo;
    private float bossIntroTimer = 75f;
    final float[] spawnTimers = new float[ROWS];
    final int[] spawnCounts = new int[ROWS];
    final Shot[] shots = new Shot[128];
    private static final int REGULAR_STARS=24,BANK_STARS=10;
    final Star[] stars = new Star[REGULAR_STARS+BANK_STARS];
    final Kind[] team;
    final float[] cooldowns;
    int balance = START_STARS, kills, breaches;
    final CvsStarBank bank=new CvsStarBank();
    boolean depositStars(){if(!running())return false;int amount=bank.deposit(balance);balance-=amount;return amount>0;}
    boolean startBank(){return running()&&bank.start();}
    boolean claimBank(){return false;} // Payout is collected on the field only.
    private void emitBankStars(){
        for(int i=REGULAR_STARS;i<stars.length&&bank.ready();i++){
            Star s=stars[i];if(s.active||!bank.releaseStar())continue;
            int slot=i-REGULAR_STARS,lanes=Math.max(1,Integer.bitCount(activeMask()));
            s.active=true;s.banked=true;s.sky=false;s.age=0;s.x=9.95f-(slot/lanes)*.88f;s.row=skyLane(slot)+.5f;
        }
    }
    EnemyKind breachKind;
    private CvsBattleUpgrades upgrades=CvsBattleUpgrades.NONE;
    private CvsRoute route;
    static final CvsUpgrade[] POWERS={CvsUpgrade.THROTTLE,CvsUpgrade.BOOST,CvsUpgrade.SHIELD,CvsUpgrade.FREEZE};
    final CvsAbilityState[] powers={new CvsAbilityState(),new CvsAbilityState(),new CvsAbilityState(),new CvsAbilityState()};
    int power,castPower;
    final CvsAbilityState throttle=powers[0];
    private float skyTimer = 2f;
    private int skyIndex;

    private final java.util.Random rhythmRandom;
    CvsBattleModel(Kind[] team) {this(team,0x505653L);}
    CvsBattleModel(Kind[] team,long seed) {
        rhythmRandom=new java.util.Random(seed);
        this.team = team.clone();
        cooldowns = new float[team.length];
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) defenders[r][c] = new Defender();
            for (int i = 0; i <= ENEMIES_PER_LANE; i++) {
                enemies[r][i] = new Enemy();
                enemies[r][i].visualSlot = i;
            }
            spawnTimers[r] = 8f + r * 2.4f;
            sweeps[r] = new Sweep();
        }
        for (int i = 0; i < shots.length; i++) shots[i] = new Shot();
        for (int i = 0; i < stars.length; i++) stars[i] = new Star();
    }

    private float vary(float amplitude) {
        return 1f+(rhythmRandom.nextFloat()*2f-1f)*amplitude;
    }
    private float nextInterval(Defender d,Kind kind) {
        return kind.interval*d.rhythm*vary(.055f);
    }
    private float nextAttack(Enemy e) {
        return Math.max(e.kind.strikeTime()+.12f,e.kind.interval*e.attackFactor*vary(.045f));
    }

    void enableLevel() {enableLevel(true);}
    void enableLevel(boolean boss) {
        if (level != null) return;
        level = new CvsLevel(boss);
        balance = CvsLevel.START_BALANCE;
    }

    void enableStory(CvsStoryLevel story){enableStory(story,CvsBattleUpgrades.NONE);}
    void enableStory(CvsStoryLevel story,CvsBattleUpgrades upgrades) {enableStory(story,upgrades,null);}
    void enableStory(CvsStoryLevel story,CvsBattleUpgrades upgrades,CvsRoute route) {
        if(level!=null || story==null || !story.playable || upgrades==null)throw new IllegalArgumentException("Invalid story");
        if(route!=null&&route.mode!=CvsCampaign.CHATS)throw new IllegalArgumentException("Invalid defense route");
        this.route=route;
        level=new CvsLevel(story);
        if(upgrades.progress!=null)loot=new CvsLoot(upgrades.progress,story.number);
        night=story.night();fog=story.fog();waterMask=story.waterMask();
        enemyScale=1.08f+Math.max(0,story.number-6)*.011f;
        scarce=story==CvsStoryLevel.NIGHT_8||story==CvsStoryLevel.FOG_6||story==CvsStoryLevel.FINAL_3;
        hardened=story==CvsStoryLevel.NIGHT_9||story==CvsStoryLevel.FOG_8||story==CvsStoryLevel.WATER_7||story==CvsStoryLevel.FINAL_6;
        quota=story==CvsStoryLevel.FOG_4||story==CvsStoryLevel.WATER_5||story==CvsStoryLevel.FINAL_5;
        storyNumber=story.number;
        skyInterval=storyNumber<=2?CvsLevel.SKY_INTERVAL:storyNumber<=6?12f:scarce?22f:storyNumber<=16?15f:18f;
        fogEdge=story.number>=22?4:6;
        blackout=story==CvsStoryLevel.NIGHT_6||story==CvsStoryLevel.NIGHT_10||story==CvsStoryLevel.FINAL_7;
        vpnPulse=42;
        boss.finalBoss=story==CvsStoryLevel.FINAL_10;
        this.upgrades=upgrades;
        for(int i=0;i<powers.length;i++)powers[i].configure(upgrades.rank(POWERS[i]));
        balance=Math.min(MAX_STARS,level.initialStars+upgrades.startStars);
    }
    /** Keep economy cards affordable; chapter costs are shared with preparation and HUD. */
    static int storyPrice(int number,Kind kind){
        if(kind==Kind.BLOGGER||number<=6)return kind.price;
        int percent=number<=16?115:number<=36?125:135;
        return Math.max(kind.price,Math.round(kind.price*percent/2500f)*25);
    }
    int placementPrice(int slot){return storyPrice(storyNumber,team[slot]);}
    static float bloggerPeriod(int number){return number<=2?17f:number<=6?19f:number<=16?21f:23f;}
    float placementCooldown(int slot){return team[slot].cooldown*upgrades.cooldownFactor;}
    boolean canThrottle(){return running()&&powers[power].ready();}
    boolean throttleCell(int centerRow,int centerCol,int row,int col){
        return inArea(power,centerRow,centerCol,row,col);
    }
    boolean inArea(int index,int r,int c,int row,int col){
        if(!activeLane(r)||!activeLane(row)||c<0||c>=COLS||col<0||col>=COLS)return false;
        int dr=Math.abs(r-row),dc=Math.abs(c-col);
        switch(POWERS[index]){
            case BOOST:return dr==0;
            case SHIELD:return (dr==0||dc==0)&&dr+dc<=2;
            case FREEZE:return dr*dr+dc*dc<=4;
            default:return dr<=1&&dc<=1;
        }
    }
    private boolean affect(int row,int col,boolean apply){
        if(!canThrottle())return false;
        float duration=powers[power].duration();
        boolean found=false;
        CvsUpgrade skill=POWERS[power];
        for(int r=0;r<ROWS;r++){
            if(skill==CvsUpgrade.BOOST||skill==CvsUpgrade.SHIELD){
                for(int c=0;c<COLS;c++){
                    Defender d=defenders[r][c];
                    if(d.slot<0||!throttleCell(row,col,r,c))continue;
                    if(!apply)return true;
                    if(skill==CvsUpgrade.BOOST)d.boost=duration;else d.shield=duration;
                    found=true;
                }
            }else for(Enemy e:enemies[r]){
                if(!alive(e)||e.kind==EnemyKind.MAX||e.x<0||!throttleCell(row,col,r,(int)e.x))continue;
                if(!apply)return true;
                if(skill==CvsUpgrade.FREEZE)e.freeze=duration;else e.slow=Math.max(e.slow,duration);
                found=true;
            }
        }
        return found;
    }
    boolean canThrottleAt(int row,int col){return affect(row,col,false);}
    boolean activateThrottle(int row,int col){
        if(!affect(row,col,true))return false;
        castPower=power;
        powers[power].activate();
        sounds.emit(CvsSoundCue.VOICE_WAVE,CvsSoundEvents.boardPan(col+.5f,row+.5f));
        return true;
    }
    int activeMask(){return level==null?0b11111:level.mask;}
    boolean activeLane(int row){return row>=0 && row<ROWS && (activeMask()&(1<<row))!=0;}
    private int skyLane(int index){
        int n=Math.floorMod(index,Integer.bitCount(activeMask()));
        for(int row=0;row<ROWS;row++)if(activeLane(row) && n--==0)return row;
        return 2;
    }

    boolean running() { return level == null || level.result == CvsLevel.Result.RUNNING; }

    boolean hasOrdinaryEnemies() {
        for (Enemy[] lane : enemies) for (Enemy e : lane)
            if (e.active && e.kind != EnemyKind.MAX) return true;
        return false;
    }

    boolean hasWaveEnemies(int wave) {
        for(Enemy[] lane:enemies) for(Enemy e:lane)
            if(e.active && e.kind!=EnemyKind.MAX && e.originWave==wave)return true;
        return false;
    }

    boolean canPlace(int slot) {
        if (!running()) return false;
        return slot >= 0 && slot < team.length && balance >= placementPrice(slot) && cooldowns[slot] <= 0f;
    }

    boolean canPlaceAt(int row,int col,int slot) {
        return activeLane(row) && col>=0 && col<COLS && (!water(row)||defenders[row][col].platform) && canPlace(slot) && defenders[row][col].slot<0;
    }

    boolean place(int row, int col, int slot) {
        if (!canPlaceAt(row,col,slot)) return false;
        Defender d = defenders[row][col];
        // A free cell can be defended even with an enemy standing on it.
        Kind kind = team[slot];
        balance -= placementPrice(slot);
        cooldowns[slot] = placementCooldown(slot);
        d.slot = slot;
        d.asleep=night&&kind!=Kind.VOICE&&kind!=Kind.SILENT&&kind!=Kind.EDITOR&&kind!=Kind.MINE;
        d.boost=d.shield=0;
        d.hp = d.maxHp = Math.round(kind.hp*(1+.08f*upgrades.armor));
        d.rhythm=vary(.075f);
        d.readiness.reset(kind,d.rhythm,true);
        d.timer = kind==Kind.MINE?5f:kind == Kind.BLOGGER ? 3f*vary(.12f) : kind == Kind.ARGUMENT ? .75f
                : CvsCombatReadiness.isShooter(kind)?0:.06f+rhythmRandom.nextFloat()*.94f;
        d.shotAge = d.hitAge = d.blastAge = 99f;
        d.hitSide=1;
        d.placeAge = 0;
        d.defeatedSlot = -1; d.defeatAge = 99;
        d.jam = d.distraction = d.distractionLock = 0;d.rearNext=false;
        return true;
    }

    boolean remove(int row,int col){return remove(row,col,false);}
    boolean remove(int row, int col,boolean aftermath) {
        if ((!running()&&!aftermath) || !activeLane(row) || col < 0 || col >= COLS || defenders[row][col].slot < 0) return false;
        defenders[row][col].slot = -1;
        return true; // No refund or cooldown reset.
    }

    boolean collect(int index){return collect(index,false);}
    boolean collect(int index,boolean aftermath) {
        if ((!running()&&!aftermath) || index < 0 || index >= stars.length || !stars[index].active) return false;
        if(stars[index].banked&&balance>MAX_STARS-STAR_VALUE)return false;
        stars[index].active = false;
        balance = Math.min(MAX_STARS, balance + STAR_VALUE);
        return true;
    }

    private boolean spawnStar(float x, float row, boolean sky) {
        for (Star star : stars) {
            if (star.active && Math.abs(star.x - x) < .24f && Math.abs(star.row - row) < .24f) return false;
        }
        for (int i=0;i<REGULAR_STARS;i++) {Star star=stars[i];if(!star.active){
            star.active = true; star.banked=false; star.sky = sky; star.x = x; star.row = row; star.age = 0; return true;
        }}
        return false;
    }

    private boolean spawnShot(int lane, int slot, float x, int damage, float targetX) {
        for (Shot shot : shots) if (!shot.active) {
            shot.active = true; shot.lane = lane; shot.slot = slot; shot.damage = damage;
            shot.x = shot.previousX = shot.startX = x;
            shot.direction=targetX<x?-1:1;
            shot.endX=x+shot.direction*Math.max(.1f,Math.abs(targetX-x));
            shot.age = 0;
            shot.duration = team[slot] == Kind.STICKER
                    ? Math.max(.40f, Math.min(1.25f, Math.abs(shot.endX - x) / 4f)) : 0f;
            return true;
        }
        return false;
    }

    void hurt(Enemy enemy,int damage,boolean slow){hurt(enemy,damage,slow,CvsAttackHeight.ANY);}
    private void hurt(Enemy enemy, int damage, boolean slow,int approach) {
        if (!alive(enemy) || damage <= 0 || enemy.phased) return;
        float pan=CvsSoundEvents.boardPan(enemy.x,enemy.lane+.5f+enemy.laneOffset);
        if (enemy.kind == EnemyKind.MAX) { damageBoss(damage,pan); return; }
        boolean guarded=enemy.armor>0&&CvsAttackHeight.protectedFrom(enemy.kind,approach);
        float remaining = hardened&&guarded&&damage<=20?Math.max(1,damage/4):damage;
        if (guarded) {
            float absorbed = Math.min(enemy.armor, remaining);
            enemy.armor -= absorbed;
            remaining -= absorbed;
            if (enemy.armor <= 0) {
                enemy.armorBreakAge = 0;
                sounds.impact(CvsSoundCue.ARMOR_BREAK,pan,absorbed);
            } else sounds.impact(CvsSoundCue.ARMOR_HIT,pan,absorbed);
        }
        float oldHp=enemy.hp;
        enemy.hp = Math.max(0, enemy.hp - remaining);
        if(!guarded&&oldHp>enemy.hp)sounds.impact(CvsSoundCue.IMPACT,pan,oldHp-enemy.hp);
        enemy.limbs.damage(enemy.hp,enemy.maxHp);
        if(oldHp>enemy.maxHp*.5f && enemy.hp<=enemy.maxHp*.5f)
            enemy.armLossAge=0;
        enemy.spawnAge=99; // Once hit, the socket reveal must never cover the body again.
        enemy.hitAge = 0;enemy.hitSide=CvsDamageArt.nextSide(enemy.hitSide);
        reveal(enemy);
        if (slow) enemy.slow = Math.max(enemy.slow,2.5f);
        if (enemy.hp == 0) {
            enemy.deathAge = 0;
            if(loot!=null)loot.defeat(enemy.rewardId,CvsLoot.tier(enemy.kind),enemy.lane+.5f+enemy.laneOffset,enemy.x);
            enemy.attackAge = -1;
            enemy.target = -1;
            kills++;
            sounds.emit(CvsSoundCue.BOT_DOWN,CvsSoundEvents.boardPan(enemy.x,enemy.lane+.5f+enemy.laneOffset));
        }
    }

    private void reveal(Enemy e) {
        if(!e.revealed && e.kind==EnemyKind.SCAM) sounds.emit(CvsSoundCue.SCAM_REVEAL,CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));
        e.revealed=true;
    }

    static boolean alive(Enemy e) { return e.active && e.hp > 0; }

    Enemy nearestAhead(int lane, float x) {
        return nearestAhead(lane,x,null);
    }
    private Enemy nearestAhead(int lane,float x,Kind attacker){
        Enemy nearest=null;
        for(Enemy e:enemies[lane])if(alive(e)&&!e.phased&&e.x>=x&&CvsAttackHeight.canHit(attacker,e.limbs.crawling(),false)&&(nearest==null||e.x<nearest.x))nearest=e;
        return nearest;
    }

    Enemy nearestBehind(int lane,float x){
        Enemy nearest=null;
        for(Enemy e:enemies[lane])if(alive(e)&&!e.phased&&e.x<x&&(nearest==null||e.x>nearest.x))nearest=e;
        return nearest;
    }
    private boolean hitArea(int lane,float x,float radius,int damage){return hitArea(lane,x,radius,damage,CvsAttackHeight.ANY);}
    private boolean hitArea(int lane, float x, float radius, int damage,int approach) {
        boolean hit = false;
        for (Enemy e : enemies[lane]) {
            if (alive(e) && !e.phased && Math.abs(e.x - x) <= radius) {
                hurt(e, damage, false,approach);
                hit = true;
            }
        }
        return hit;
    }

    private boolean voice(int lane, float origin, int damage) {
        boolean hit = false;
        for (Enemy e : enemies[lane]) {
            if (alive(e) && !e.phased && e.x >= origin && e.x - origin <= VOICE_RANGE) {
                hurt(e, damage, false);
                hit = true;
            }
        }
        return hit;
    }

    private boolean hasAttackTarget(Kind k,int r,int c){
        float x=c+.5f;
        if(k==Kind.REPOSTER){
            for(int y=Math.max(0,r-1);y<=Math.min(ROWS-1,r+1);y++)if(nearestAhead(y,x,k)!=null)return true;
            return false;
        }
        Enemy front=nearestAhead(r,x,k);
        if(k==Kind.VOICE)return front!=null&&front.x-x<=VOICE_RANGE;
        if(k==Kind.FLOODER||k==Kind.STICKER)return front!=null||nearestBehind(r,x)!=null;
        return front!=null;
    }
    float support(int r, int c) {
        for (int dr = -1; dr <= 1; dr++) for (int dc = -1; dc <= 1; dc++) {
            if (Math.abs(dr) + Math.abs(dc) != 1) continue;
            int y = r + dr, x = c + dc;
            if (y < 0 || y >= ROWS || x < 0 || x >= COLS) continue;
            int slot = defenders[y][x].slot;
            if (slot >= 0 && team[slot] == Kind.EDITOR) return 1.25f;
        }
        return 1f;
    }

    void step(float dt) {
        if (!running() || !(dt > 0) || dt > .1f) return;
        float beforeBank=bank.burst();bank.step(dt);
        if(bank.burst()>beforeBank)sounds.emit(CvsSoundCue.STAR_READY);
        emitBankStars();
        if(blackout&&(vpnPulse-=dt)<=0){
            vpnPulse=42;
            for(Defender[] lane:defenders)for(Defender d:lane)if(d.slot>=0&&!d.asleep&&team[d.slot]==Kind.BLOGGER){
                d.asleep=true;break;
            }
        }
        if(fog){
            scanCooldown=Math.max(0,scanCooldown-dt);
            for(int r=0;r<ROWS;r++)scans[r]=Math.max(0,scans[r]-dt);
        }
        visuals.step(dt);
        for(CvsAbilityState state:powers)state.step(dt);
        for (int i = 0; i < cooldowns.length; i++) cooldowns[i] = Math.max(0, cooldowns[i] - dt);
        for (Star star : stars) if (star.active) {
            star.age += dt;
            if (!star.banked&&star.age >= 13f) star.active = false;
        }
        skyTimer -= dt;
        if (skyTimer <= 0) {
            int k = skyIndex++ % 15;
            spawnStar(1.0f + (k * 7 % (COLS-1)), .24f + skyLane(k), true);
            skyTimer += level == null ? 11f : skyInterval;
        }
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                Defender d = defenders[r][c];
                d.blastAge = Math.min(99, d.blastAge + dt);
                if (d.defeatedSlot >= 0) {
                    d.defeatAge += dt;
                    if (d.defeatAge >= CvsFighterMotion.DEATH_DURATION) d.defeatedSlot = -1;
                }
                if (d.slot < 0) continue;
                d.placeAge = Math.min(99, d.placeAge + dt);
                d.hitAge = Math.min(99, d.hitAge + dt);
                d.shotAge = Math.min(99, d.shotAge + dt);
                Kind k = team[d.slot];
                d.jam = Math.max(0, d.jam - dt);
                d.distraction=Math.max(0,d.distraction-dt);
                d.distractionLock=Math.max(0,d.distractionLock-dt);
                d.boost=Math.max(0,d.boost-dt);
                d.shield=Math.max(0,d.shield-dt);
                if(d.asleep){d.readiness.reset(k,d.rhythm,false);continue;}
                boolean ready=!CvsCombatReadiness.isShooter(k)||d.readiness.step(hasAttackTarget(k,r,c),dt);
                d.timer -= dt * (d.boost>0?1.8f:1f) * support(r, c) * (d.jam > 0 ? .50f : 1f) * factionFireRate(r,c,k);
                if (d.timer > 0) continue;
                if(!ready)continue;
                if(d.distraction>0&&canDistract(k)&&(nearestAhead(r,c+.5f)!=null||k==Kind.FLOODER&&nearestBehind(r,c+.5f)!=null)){
                    // A fake incoming message consumes one opportunity, not a
                    // permanent stun or an attack-speed multiplier.
                    d.distraction=0;d.timer=Math.min(1.3f,nextInterval(d,k));
                    continue;
                }
                if(k==Kind.MINE){
                    Enemy target=nearestAhead(r,c+.15f);
                    if(target==null||target.kind==EnemyKind.MAX||target.x>c+1.25f)continue;
                    hitArea(r,c+.65f,1.18f,k.damage);
                    d.blastAge=0;d.slot=-1;sounds.emit(CvsSoundCue.MINE_POP,CvsSoundEvents.boardPan(c+.5f,r+.5f));
                }else if(k==Kind.MEDIC){
                    boolean healed=false;
                    for(int y=Math.max(0,r-1);y<=Math.min(ROWS-1,r+1);y++)
                        for(int x=Math.max(0,c-1);x<=Math.min(COLS-1,c+1);x++){
                            Defender ally=defenders[y][x];
                            if(ally.slot<0||team[ally.slot]==Kind.MEDIC)continue;
                            float cap=Math.round(team[ally.slot].hp*(1+.08f*upgrades.armor));
                            if(ally.hp>=cap)continue;
                            ally.hp=Math.min(cap,ally.hp+15);healed=true;
                        }
                    d.timer=healed?k.interval:.3f;
                    if(healed){d.shotAge=0;sounds.emit(CvsSoundCue.HEAL,CvsSoundEvents.boardPan(c+.5f,r+.5f));}
                }else if(k==Kind.ROUTER){
                    if(redirect(r,c)){
                        d.timer=k.interval;d.shotAge=0;sounds.emit(CvsSoundCue.REDIRECT,CvsSoundEvents.boardPan(c+.5f,r+.5f));
                    }else d.timer=.25f;
                }else if (k == Kind.BLOGGER) {
                    if (spawnStar(c + .5f, r + .22f, false)) {
                        d.timer = nextInterval(d,k)*(bloggerPeriod(storyNumber)/k.interval)*(quota?1.65f:1f); d.shotAge = 0;
                        sounds.emit(CvsSoundCue.STAR_READY,CvsSoundEvents.boardPan(c+.5f,r+.5f));
                    }
                } else if (k == Kind.ARGUMENT) {
                    for (int y = Math.max(0, r - 1); y <= Math.min(ROWS - 1, r + 1); y++)
                        hitArea(y, c + .5f, 1.8f, k.damage);
                    d.blastAge = 0;
                    d.slot = -1;
                    sounds.emit(CvsSoundCue.BLAST,CvsSoundEvents.boardPan(c+.5f,r+.5f));
                } else if (k.damage > 0) {
                    boolean fired = false;
                    if (k == Kind.REPOSTER) {
                        for (int y = Math.max(0, r - 1); y <= Math.min(ROWS - 1, r + 1); y++) {
                            Enemy target = nearestAhead(y, c + .5f,k);
                            if (target != null) fired |= spawnShot(y, d.slot, c + .72f, k.damage, target.x);
                        }
                    } else if (k == Kind.VOICE) {
                        fired = voice(r, c + .5f, k.damage);
                    } else if(k==Kind.FLOODER||k==Kind.STICKER){
                        Enemy front=nearestAhead(r,c+.5f),rear=nearestBehind(r,c+.5f);
                        boolean back=rear!=null&&(front==null||(k==Kind.FLOODER?d.rearNext:c+.5f-rear.x<front.x-c-.5f));
                        Enemy target=back?rear:front;
                        if(target!=null){
                            float origin=c+(back?.28f:.72f);
                            float aim=target.x;
                            if(k==Kind.STICKER&&target.target<0&&target.digStage!=3){
                                float lead=Math.min(.60f,Math.abs(aim-origin)*.096f);
                                aim+=target.digStage==4?lead:-lead;
                            }
                            fired=spawnShot(r,d.slot,origin,k.damage,aim);
                            if(fired&&k==Kind.FLOODER)d.rearNext=!back;
                        }
                    } else {
                        Enemy target = nearestAhead(r, c + .5f,k);
                        if (target != null) {
                            float aim = target.x;
                            if (k == Kind.STICKER && target.target < 0)
                                aim -= Math.min(.60f, Math.max(0, aim - c - .72f) * .096f);
                            fired = spawnShot(r, d.slot, c + .72f, k.damage, aim);
                        }
                    }
                    if (fired) {
                        d.timer = nextInterval(d,k); d.shotAge = 0;
                        sounds.emit(CvsCharacterAudio.attack(k),CvsSoundEvents.boardPan(c+.5f,r+.5f));
                    }
                }
            }
        }
        for (int r = 0; r < ROWS; r++) {
            if(activeLane(r))advanceLane(r, dt);
            if (!running()) return;
        }
        for (Shot s : shots) if (s.active) advanceShot(s, dt);
        advanceBoss(dt);
        if (level != null) {
            level.advance(this, dt);
            level.advanceHud(this, dt);
        }
    }

    private void advanceShot(Shot s, float dt) {
        Kind kind = team[s.slot];
        s.previousX = s.x;
        s.age += dt;
        if (kind == Kind.STICKER) {
            float t = Math.min(1, s.age / s.duration);
            s.x = s.startX + (s.endX - s.startX) * t;
            if (t >= 1) {
                hitArea(s.lane, s.endX, STICKER_RADIUS, s.damage,CvsAttackHeight.TOP);
                for(int lane=Math.max(0,s.lane-1);lane<=Math.min(ROWS-1,s.lane+1);lane++)if(lane!=s.lane&&activeLane(lane)){
                    hitArea(lane,s.endX,STICKER_RADIUS*.72f,s.damage/2,CvsAttackHeight.TOP);
                    visuals.add(CvsBattleVisualEvents.Type.STICKER_LAND,lane,s.endX,s.endX);
                }
                visuals.add(CvsBattleVisualEvents.Type.STICKER_LAND,s.lane,s.endX,s.endX);
                sounds.emit(CvsSoundCue.STICKER_LAND,CvsSoundEvents.boardPan(s.endX,s.lane+.5f));
                s.active = false;
            }
            return;
        }
        float speed = kind == Kind.FLOODER ? 7.5f : kind == Kind.SILENT ? 4.2f : 5.5f;
        s.x += speed * dt*s.direction;
        // Find the earliest swept collision, not the first allocated enemy.
        Enemy target = null;
        float first = Float.POSITIVE_INFINITY;
        for (Enemy e : enemies[s.lane]) {
            if (!alive(e) || e.phased || !CvsAttackHeight.canHit(kind,e.limbs.crawling(),false)) continue;
            float before = (s.previousX - e.previousX)*s.direction, after = (s.x - e.x)*s.direction;
            if (before > .28f || after < -.28f) continue;
            float crossing = before >= -.28f ? 0f : (-.28f - before) / (after - before);
            if (crossing < first || (crossing == first && target != null && (e.x-target.x)*s.direction<0)) {
                first = crossing; target = e;
            }
        }
        if (target != null) {
            int approach=s.direction>0?CvsAttackHeight.FRONT:CvsAttackHeight.REAR;
            if(target.digStage==4)approach=approach==CvsAttackHeight.FRONT?CvsAttackHeight.REAR:CvsAttackHeight.FRONT;
            hurt(target,s.damage+(kind==Kind.PIERCER&&target.armor>0&&CvsAttackHeight.protectedFrom(target.kind,approach)?110:0),kind==Kind.MODERATOR,approach);
            if (kind == Kind.REACTOR) {
                Enemy next = null;
                float distance = REACTOR_RANGE;
                for (Enemy e : enemies[s.lane]) {
                    float d = Math.abs(e.x - target.x);
                    if (e != target && alive(e) && !e.phased && d <= distance) { next = e; distance = d; }
                }
                if (next != null) {
                    hurt(next, s.damage / 2, false);
                    visuals.add(CvsBattleVisualEvents.Type.REACTOR_CHAIN,s.lane,target.x,next.x);
                    sounds.emit(CvsSoundCue.REACTOR_CHAIN,CvsSoundEvents.boardPan(next.x,s.lane+.5f));
                }
            }
            s.active = false;
        } else if (s.x > EXIT_X||s.x<SWEEP_HOME-.5f) s.active = false;
    }

    /** Wave scheduler can use this bounded entry point in the next stage. */
    boolean spawnEnemy(int row) { return spawnEnemy(row, EnemyKind.SPAM); }

    boolean spawnEnemy(int row, EnemyKind kind) {
        return spawnAt(row,kind,SPAWN_X,level==null?0:level.wave);
    }

    private boolean spawnAt(int row, EnemyKind kind, float x,int originWave) {
        return spawnAt(row,kind,x,originWave,-1);
    }
    boolean spawnScheduled(int row,EnemyKind kind,int id){
        return spawnAt(row,kind,SPAWN_X,level.wave,id);
    }
    private boolean spawnAt(int row,EnemyKind kind,float x,int originWave,int rewardId){
        if (!activeLane(row) || kind == null || kind == EnemyKind.MAX || x > SPAWN_X || x < 0f) return false;
        Enemy free = null;
        for (Enemy e : enemies[row]) {
            if (e.visualSlot != BOSS_SLOT && !e.active && free == null) free = e;
        }
        if (free == null) return false;
        // A summoned enemy must not appear inside an existing defender.
        for (int c = 0; c < COLS; c++)
            if (defenders[row][c].slot >= 0 && Math.abs(c + .5f - x) < .85f) return false;
        free.active = true;free.lane=row;free.rewardId=rewardId;
        free.kind = kind; free.originWave=originWave;
        free.speedFactor=vary(.09f);free.attackFactor=vary(.08f);free.attackPeriod=nextAttack(free);
        free.x = free.previousX = x;
        free.spawnX=x;free.spawnAge=0;
        free.distance = free.previousDistance = 0;
        free.hp=free.maxHp=Math.round(kind.hp*enemyScale);
        free.armor=hardened&&kind!=EnemyKind.GHOST?Math.max(70,kind.armor*1.5f):kind.armor;
        free.walk = free.previousWalk = 0;
        free.routeLock=free.laneOffset=free.freeze=0;free.slow = 0; free.attackAge = free.deathAge = -1; free.hitAge = 99;
        free.armorBreakAge = free.abilityAge = free.armLossAge = 99;
        free.hitSide=(free.visualSlot%2==0?1:-1);
        free.limbs.reset(kind,free.visualSlot+row*7+originWave*3);
        free.abilityTimer = kind == EnemyKind.CHANNEL ? 4f : kind==EnemyKind.BAIT?2f:0f; free.summoned = 0;
        free.revealed = kind != EnemyKind.SCAM;
        free.phaseClock = 0; free.phased = false;free.digStage=0;free.digTimer=free.digStart=0;
        free.target = -1; free.struck = false;
        sounds.emit(CvsSpawnMotion.cue(kind),CvsSoundEvents.boardPan(x,row+.5f));
        return true;
    }

    // Move the existing instance, preserving armor, wave ownership and damage.
    private boolean redirect(int row,int col){
        int to=activeLane(row+1)?row+1:row-1;
        if(!activeLane(to))return false;
        for(int i=0;i<ENEMIES_PER_LANE;i++){
            Enemy e=enemies[row][i];
            if(!alive(e)||e.kind==EnemyKind.GIANT||e.phased||e.routeLock>0||e.x<col+.4f||e.x>col+2.6f)continue;
            for(int j=0;j<ENEMIES_PER_LANE;j++){
                Enemy spare=enemies[to][j];
                if(spare.active)continue;
                enemies[to][j]=e;enemies[row][i]=spare;
                e.visualSlot=j;spare.visualSlot=i;
                e.lane=to;e.laneOffset=row-to;e.routeLock=6;e.freeze=Math.max(e.freeze,.75f);
                e.target=-1;e.attackAge=-1;
                return true;
            }
        }
        return false;
    }

    private void advanceLane(int row, float dt) {
        // Enemies are non-solid to each other. Each walks and attacks independently.
        // Defenders still block every enemy that reaches their cell.
        for (Enemy e : enemies[row]) if (e.active && e.kind != EnemyKind.MAX) {
            advanceEnemy(row, e, dt);
            if (!running()) return;
        }
        // Summoning happens after movement. A channel can create at most two bots.
        for (Enemy e : enemies[row]) if (alive(e) && e.freeze<=0 && e.kind == EnemyKind.CHANNEL && e.summoned < 2) {
            e.abilityTimer -= dt;
            if (e.abilityTimer <= 0 && e.x < COLS-.2f) {
                boolean spawned = false;
                for (float x = e.x + .9f; x <= SPAWN_X; x += .8f) {
                    if (spawnAt(row, EnemyKind.SPAM, x,e.originWave)) { spawned = true; break; }
                }
                if (spawned) {
                    e.summoned++;
                    sounds.emit(CvsSoundCue.CHANNEL_SUMMON,CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));
                    e.abilityTimer = 5f;
                    e.abilityAge = 0;
                } else e.abilityTimer = .5f;
            }
        }
        // A surviving giant deploys one small bot ahead of itself below half HP.
        // Retry only when a valid pool slot and unoccupied landing cell exist.
        for (Enemy e : enemies[row]) if (alive(e) && e.kind == EnemyKind.GIANT
                && e.hp <= e.maxHp * .5f && e.summoned == 0) {
            e.abilityTimer -= dt;
            if (e.abilityTimer <= 0) {
                for (float x = e.x - 1.6f; x >= Math.max(.5f, e.x - 3.2f); x -= .8f) {
                    if (spawnAt(row, EnemyKind.SPAM, x,e.originWave)) {
                        e.summoned = 1; e.abilityAge = 0;
                        sounds.emit(CvsSoundCue.CHANNEL_SUMMON,CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));
                        break;
                    }
                }
                e.abilityTimer = .5f;
            }
        }
        if (level != null) { advanceSweep(row, dt); return; }
        if (boss.active) return;
        spawnTimers[row] -= dt;
        if (spawnTimers[row] <= 0f) {
            int n = spawnCounts[row];
            EnemyKind kind = n == 0 ? EnemyKind.SPAM
                    : SANDBOX_TYPES[1 + ((n - 1) % (SANDBOX_TYPES.length - 1) + row) % (SANDBOX_TYPES.length - 1)];
            if (spawnEnemy(row, kind)) {
                spawnCounts[row] = n == Integer.MAX_VALUE ? 1 : n + 1;
                spawnTimers[row] = 8.5f;
            } else spawnTimers[row] = .5f;
        }
    }

    private static boolean canDistract(Kind kind){
        return kind==Kind.WRITER||kind==Kind.FLOODER||kind==Kind.MODERATOR||
                kind==Kind.SILENT||kind==Kind.PIERCER||kind==Kind.REACTOR;
    }
    boolean distract(int row,Enemy e){
        if(!alive(e)||e.kind!=EnemyKind.BAIT||e.freeze>0)return false;
        Defender chosen=null;float best=3.4f;
        for(int col=0;col<COLS;col++){
            Defender d=defenders[row][col];float distance=e.x-(col+.5f);
            if(d.slot<0||d.asleep||d.distractionLock>0||distance<0||distance>best||!canDistract(team[d.slot]))continue;
            best=distance;chosen=d;
        }
        if(chosen==null)return false;
        chosen.distraction=2.4f;chosen.distractionLock=7f;e.abilityAge=0;
        sounds.emit(CvsSoundCue.BAIT_MESSAGE,CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));return true;
    }
    private void advanceEnemy(int row, Enemy e, float dt) {
        e.previousX = e.x;
        e.previousDistance = e.distance;
        e.previousWalk = e.walk;
        e.hitAge = Math.min(99, e.hitAge + dt);
        e.spawnAge=Math.min(99,e.spawnAge+dt);
        e.armorBreakAge = Math.min(99, e.armorBreakAge + dt);
        e.armLossAge=Math.min(99,e.armLossAge+dt);e.limbs.step(dt);
        e.abilityAge = Math.min(99, e.abilityAge + dt);
        if (e.hp <= 0) {
            e.deathAge += dt;
            e.walk = 0;
            if (e.deathAge >= DEATH_DURATION) e.active = false;
            return;
        }
        e.routeLock=Math.max(0,e.routeLock-dt);
        if(e.laneOffset!=0)e.laneOffset=Math.copySign(Math.max(0,Math.abs(e.laneOffset)-dt*2.7f),e.laneOffset);
        if(e.freeze>0){e.freeze=Math.max(0,e.freeze-dt);return;}
        if(e.kind==EnemyKind.DIGGER&&e.digStage>=1&&e.digStage<=3){
            e.digTimer=Math.max(0,e.digTimer-dt);e.walk=0;
            if(e.digStage==2){
                e.x=CvsSkeleton.lerp(e.digStart,.08f,1-e.digTimer/1.45f);
            }
            if(e.digTimer<=0){
                if(e.digStage==1){e.digStage=2;e.phased=true;e.digTimer=1.45f;e.digStart=e.x;}
                else if(e.digStage==2){e.digStage=3;e.phased=false;e.x=e.previousX=.08f;e.digTimer=2.5f;e.abilityAge=0;sounds.emit(CvsSoundCue.DIG_EMERGE,CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));}
                else e.digStage=4;
            }
            return;
        }
        e.slow = Math.max(0, e.slow - dt);
        if(e.kind==EnemyKind.BAIT&&(e.abilityTimer-=dt)<=0)e.abilityTimer=distract(row,e)?6f:.5f;
        if (e.kind == EnemyKind.GHOST) {
            e.phaseClock = (e.phaseClock + dt) % 4f;
            boolean phased=water(row)?e.target<0&&e.x>COLS*.5f:e.phaseClock>=2.8f;
            if(phased!=e.phased) sounds.emit(CvsSoundCue.GHOST_PHASE,CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));
            e.phased=phased;
        }
        float speed = e.kind.speed * e.limbs.speedFactor() * e.speedFactor * (e.slow > 0 ? .52f : 1f) * (level!=null?.84f:1f);
        if(water(row)&&e.kind==EnemyKind.FLOOD)speed*=1.35f;
        if (e.kind == EnemyKind.SCAM && e.revealed) speed *= 1.45f;
        boolean rear=e.kind==EnemyKind.DIGGER&&e.digStage==4;
        float next = e.x + (rear?speed*.65f:-speed) * dt;
        int target = -1;
        if(rear){
            for(int c=0;c<COLS;c++)if(defenders[row][c].slot>=0&&e.x<=c+.5f&&next>=c-.12f){target=c;break;}
        }else for (int c = COLS - 1; c >= 0; c--) {
            if (defenders[row][c].slot >= 0 && e.x >= c && next <= c + 1.10f) {
                target = c; break;
            }
        }
        if (target >= 0) {
            if(e.kind==EnemyKind.DIGGER&&e.digStage==0){
                e.digStage=1;e.digTimer=.65f;e.abilityAge=0;e.walk=0;e.attackAge=-1;e.target=-1;
                sounds.emit(CvsSoundCue.DIG_START,CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));return;
            }
            if(!rear)e.x = Math.min(e.x, target + 1.10f);
            e.walk = Math.max(0, e.walk - dt * 5);
            if (e.target != target || e.attackAge < 0) {
                e.target = target; e.attackAge = 0; e.struck = false;
                e.attackPeriod=nextAttack(e);
            }
            e.attackAge += dt;
            if (e.kind == EnemyKind.SCAM) reveal(e);
            Defender d = defenders[row][target];
            if (!e.struck && e.attackAge >= e.kind.strikeTime()) {
                e.struck = true;
                sounds.emit(CvsCharacterAudio.strike(e.kind),CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));
                damageDefender(row,target,e.limbs.attackDamage(e.kind.damage),CvsSoundEvents.boardPan(target+.5f,row+.5f));
                if (e.kind == EnemyKind.FLOOD) { d.jam = 2f; e.abilityAge = 0; }
            }
            if (e.attackAge >= e.attackPeriod) { e.attackAge = 0; e.struck = false; e.attackPeriod=nextAttack(e); }
        } else {
            e.target = -1; e.attackAge = -1; e.struck = false;
            boolean moving = Math.abs(next-e.x)>.00001f;
            e.x = next;
            e.walk = moving ? Math.min(1, e.walk + dt * 5) : Math.max(0, e.walk - dt * 5);
            if(rear){
                // After clearing the rear line he returns normally, never digs twice.
                if(e.x>=COLS+.35f){e.digStage=5;e.x=COLS+.35f;}
            }else if (level != null) {
                Sweep sweep = sweeps[row];
                // Front of the enemy meets the visible device before the breach line.
                if (!sweep.used && e.x <= SWEEP_CONTACT) {
                    sweep.used = sweep.active = true;
                    sweep.x = sweep.previousX = SWEEP_HOME;
                    sounds.emit(CvsSoundCue.SWEEP,CvsSoundEvents.boardPan(sweep.x,row+.5f));
                    eliminateBySweep(e);
                } else if (e.x <= SWEEP_CONTACT && sweep.active) {
                    eliminateBySweep(e);
                } else if (e.x < BREACH_X) {
                    breaches++;
                    breachKind=e.kind;
                    level.lose();
                    return;
                }
            } else if (e.x < BREACH_X) {
                breaches++;
                e.active = false;
            }
        }
        e.distance += Math.abs(e.previousX - e.x);
        if (alive(e) && e.kind == EnemyKind.THIEF) {
            e.abilityTimer = Math.max(0, e.abilityTimer - dt);
            stealStar(row, e);
        }
    }

    // Only orthogonal, live, occupied cells count. No allocation in the simulation.
    private boolean adjacentAlly(int row,int col,boolean adminOnly){
        for(int y=Math.max(0,row-1);y<=Math.min(ROWS-1,row+1);y++)
            for(int x=Math.max(0,col-1);x<=Math.min(COLS-1,col+1);x++){
                if(Math.abs(y-row)+Math.abs(x-col)!=1)continue;
                Defender ally=defenders[y][x];
                if(ally.slot>=0&&ally.hp>0&&(!adminOnly||!ally.asleep&&team[ally.slot]==Kind.ADMIN))return true;
            }
        return false;
    }
    float factionFireRate(int row,int col,Kind kind){
        return route==CvsRoute.FREEDOM_DEFENSE&&kind==Kind.WRITER&&!adjacentAlly(row,col,false)?1.20f:1f;
    }
    int factionIncomingDamage(int row,int col,int damage){
        if(route!=CvsRoute.SAFETY_DEFENSE||damage<=0||!adjacentAlly(row,col,true))return damage;
        return Math.max(1,Math.round(damage*.80f));
    }
    private void damageDefender(int row,int col,int damage,float pan) {
        Defender d=defenders[row][col];
        if(d.slot<0||damage<=0)return;
        if(d.shield>0){sounds.impact(CvsSoundCue.SHIELD_HIT,pan,damage);return;}
        float oldHp=d.hp;
        d.hp=Math.max(0,d.hp-factionIncomingDamage(row,col,damage));
        d.hitAge=0;d.hitSide=CvsDamageArt.nextSide(d.hitSide);
        sounds.impact(team[d.slot]==Kind.ADMIN?CvsSoundCue.SHIELD_HIT:CvsSoundCue.FIGHTER_HIT,pan,oldHp-d.hp);
        if(d.hp<=0) {
            d.defeatedSlot=d.slot;
            d.defeatAge=0;
            d.slot=-1;
            sounds.emit(CvsSoundCue.FIGHTER_DOWN,pan);
        }
    }

    private void eliminateBySweep(Enemy e) {
        if (!alive(e) || e.kind == EnemyKind.MAX||e.kind==EnemyKind.DIGGER&&e.digStage==2) return;
        // The emergency block bypasses ordinary armor and temporary phasing.
        e.phased = false;
        hurt(e,e.maxHp+(int)e.armor,false);
    }

    private void advanceSweep(int row, float dt) {
        Sweep s = sweeps[row];
        if (!s.active) return;
        s.previousX = s.x;
        s.x += 6f * dt;
        for (Enemy e : enemies[row])
            if (alive(e) && e.kind != EnemyKind.MAX
                    && e.x <= s.x + .35f && e.previousX >= s.previousX - .35f)
                eliminateBySweep(e);
        if (s.x >= COLS+1.1f) s.active = false;
    }

    void enableBossDemo() { bossDemo = true; }

    /** One boss, five lane targets, shared HP. Reserved targets cannot consume the normal pool. */
    boolean startBoss() {
        if (boss.active || boss.defeated || activeMask()!=0b11111) return false;
        boss.start();
        sounds.emit(CvsSoundCue.BOSS);
        for (int r = 0; r < ROWS; r++) {
            Enemy e = enemies[r][BOSS_SLOT];
            e.kind = EnemyKind.MAX; e.active = true; e.hp = boss.maxHp();
            e.x = e.previousX = CvsBossState.X;
            e.armor = 0; e.phased = false; e.hitAge = 99;
            e.deathAge = -1; e.target = -1;
        }
        return true;
    }

    private void damageBoss(int damage,float pan) {
        if (!boss.active) return;
        float oldHp=boss.hp;
        boss.hp = Math.max(0, boss.hp - damage);
        boss.hitAge = 0;
        sounds.impact(CvsSoundCue.ARMOR_HIT,pan,oldHp-boss.hp);
        for (int r = 0; r < ROWS; r++) enemies[r][BOSS_SLOT].hp = boss.hp;
        if (boss.hp == 0) {
            boss.active = false;
            boss.defeated = true;
            if(loot!=null)loot.defeat(CvsLoot.BOSS,CvsLoot.Tier.BOSS,2.5f,CvsBossState.X);
            boss.deathAge = 0;
            boss.warningLane = -1;
            boss.warningTime = 0;
            for (int r = 0; r < ROWS; r++) enemies[r][BOSS_SLOT].active = false;
            kills++;
            sounds.emit(CvsSoundCue.BOSS_DOWN);
        }
    }

    private void advanceBoss(float dt) {
        if (boss.defeated) {
            boss.deathAge = Math.min(99, boss.deathAge + dt);
            return;
        }
        if (!boss.active) {
            if (bossDemo && (bossIntroTimer -= dt) <= 0) startBoss();
            return;
        }
        boss.hitAge = Math.min(99, boss.hitAge + dt);
        boss.pulseAge = Math.min(99, boss.pulseAge + dt);
        boss.advanceVisuals(dt);
        boss.updatePhase();
        if (boss.warningLane >= 0) {
            boss.warningTime -= dt;
            if (boss.warningTime <= 0) {
                int lane = boss.warningLane;
                // Telegraphed lane strike. No instant full-health kills;
                // fragile attackers need replacement, while barriers endure.
                for (int col=0;col<COLS;col++) {
                    Defender d=defenders[lane][col];
                    if(d.slot<0)continue;
                    damageDefender(lane,col,boss.pulseDamage(),CvsSoundEvents.lanePan(lane+.5f));
                    if(d.slot>=0) d.jam=Math.max(d.jam,boss.pulseJam());
                }
                if(boss.finalBoss){
                    scans[lane]=0;
                    for(Defender d:defenders[lane])if(d.slot>=0&&team[d.slot]!=Kind.EDITOR){d.asleep=true;break;}
                }
                boss.pulseLane = lane; boss.pulseAge = 0;
                sounds.emit(CvsSoundCue.BOSS_PULSE,CvsSoundEvents.lanePan(lane+.5f));
                boss.warningLane = -1;
                boss.attackTimer = boss.phase == 3 ? 5.5f : 8f;
            }
        } else if ((boss.attackTimer -= dt) <= 0) {
            boss.warningLane = boss.nextLane;
            boss.nextLane = (boss.nextLane + 2) % ROWS;
            boss.warningTime = CvsBossState.WARNING_DURATION;
            sounds.emit(CvsSoundCue.BOSS_CHARGE,CvsSoundEvents.lanePan(boss.warningLane+.5f));
        }
        boss.spawnTimer -= dt;
        if (boss.spawnTimer <= 0) {
            int lane = boss.reinforcementLane;
            EnemyKind kind = boss.finalBoss&&boss.phase==3&&lane==2?EnemyKind.GIANT:boss.phase == 1 ? EnemyKind.SPAM
                    : boss.phase == 2 ? EnemyKind.PREMIUM : EnemyKind.FLOOD;
            if (spawnEnemy(lane, kind)) {
                boss.summonLane = lane;
                boss.summonAge = 0;
                boss.reinforcementLane = (lane + 1) % ROWS;
                boss.spawnTimer = level != null ? (boss.phase == 3 ? 4f : 6f)
                        : (boss.phase == 3 ? 2.5f : 4.5f);
            } else {
                boss.reinforcementLane = (lane + 1) % ROWS;
                boss.spawnTimer = .5f;
            }
        }
    }

    private void stealStar(int row, Enemy e) {
        if (e.abilityTimer > 0) return;
        for (Star star : stars) {
            if (star.active && !star.banked && CvsStarMotion.landed(star) && (int) star.row == row && Math.abs(star.x - e.x) < .5f) {
                star.active = false;
                e.abilityAge = 0;
                e.abilityTimer = 2f;
                sounds.emit(CvsSoundCue.THIEF_STEAL,CvsSoundEvents.boardPan(e.x,e.lane+.5f+e.laneOffset));
                return;
            }
        }
    }
}
