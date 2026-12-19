package org.telegram.ui.minigames;

/** First finite test level. Only advances on simulation ticks. */
final class CvsLevel {
    enum Result { RUNNING, WON, LOST }
    static final int WAVES = 4;
    static final int START_BALANCE = 250;
    static final float SKY_INTERVAL = 10f;
    private static final float[] DELAYS = {18f, 7f, 7f, 6f};
    private static final int[] REWARDS = {50, 75, 100, 125};
    private static final CvsBattleModel.EnemyKind[][] TYPES = {
        {CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.SPAM,
         CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.SPAM},
        {CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.SCAM, CvsBattleModel.EnemyKind.FLOOD,
         CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.THIEF, CvsBattleModel.EnemyKind.SPAM},
        {CvsBattleModel.EnemyKind.AD, CvsBattleModel.EnemyKind.FLOOD, CvsBattleModel.EnemyKind.PREMIUM,
         CvsBattleModel.EnemyKind.SCAM, CvsBattleModel.EnemyKind.GHOST, CvsBattleModel.EnemyKind.SPAM},
        {CvsBattleModel.EnemyKind.CHANNEL, CvsBattleModel.EnemyKind.PREMIUM, CvsBattleModel.EnemyKind.FLOOD,
         CvsBattleModel.EnemyKind.THIEF, CvsBattleModel.EnemyKind.AD, CvsBattleModel.EnemyKind.GHOST,
         CvsBattleModel.EnemyKind.SPAM, CvsBattleModel.EnemyKind.FLOOD}
    };
    private static final int[][] LANES = {
        {2, 0, 4, 1, 3}, {1, 3, 0, 4, 2, 1},
        {4, 2, 0, 3, 1, 2}, {2, 2, 2, 0, 4, 1, 3, 3}
    };
    private final float[] delays,spacing;
    private final int[] rewards;
    private final CvsBattleModel.EnemyKind[][] types;
    private final int[][] lanes;
    private final boolean[] rewarded;
    private int deployed;
    private float hudProgress,hudWaitAge;
    private int hudWaitWave=-1;
    static final float OVERLAP_WAIT=20f;
    final boolean requiresBoss;
    final int mask,initialStars;
    boolean endless,storyMode;
    int rounds;
    int wave, next;
    float timer;
    CvsLevel() {this(true);}
    CvsLevel(boolean boss) {
        this(0b11111,START_BALANCE,boss,DELAYS,REWARDS,new float[]{4.2f,3.5f,3.5f,1.7f},TYPES,LANES);
    }
    CvsLevel(CvsStoryLevel story) {this(story,new StoryPlan(story));}
    private CvsLevel(CvsStoryLevel story,StoryPlan plan){
        this(story.mask,story.initialStars,story==CvsStoryLevel.DAY_6||story==CvsStoryLevel.FINAL_10,
                plan.delays,plan.rewards,plan.spacing,plan.types,plan.lanes);
        storyMode=true;
    }

    /** Extend the authored waves without renumbering their existing loot slots.
     * Each wave has ten reserved IDs; 60 remains the shared boss ID.
     * The opening tutorials and the separate test/endless mode are untouched. */
    private static final class StoryPlan {
        final float[] delays,spacing;
        final int[] rewards;
        final CvsBattleModel.EnemyKind[][] types;
        final int[][] lanes;
        StoryPlan(CvsStoryLevel story){
            CvsBattleModel.EnemyKind[][] original=storyTypes(story);
            int[][] originalLanes=storyLanes(story);
            int n=original.length;
            int extra=story.number<=2?0:story.number<=16?1:2;
            int count=Math.min(CvsLoot.BOSS/10,n+extra);
            delays=java.util.Arrays.copyOf(story.plan!=null?timing(story,true):story.number<=2?new float[]{18,8}:story.number<=4?new float[]{18,8,7}:new float[]{18,8,7,6},count);
            rewards=java.util.Arrays.copyOf(story.plan!=null?payout(story):story.number<=2?new int[]{50,75}:story.number<=4?new int[]{50,75,100}:new int[]{50,75,100,125},count);
            spacing=java.util.Arrays.copyOf(story.plan!=null?timing(story,false):story==CvsStoryLevel.DAY_1?new float[]{8,6}:story==CvsStoryLevel.DAY_2?new float[]{5,4}:story.number<=4?new float[]{5,4,3}:story.number==5?new float[]{4.8f,4,3.2f,2.8f}:new float[]{5,4,3,2.4f},count);
            types=java.util.Arrays.copyOf(original,count);
            lanes=java.util.Arrays.copyOf(originalLanes,count);
            for(int w=n;w<count;w++){
                int phase=w-n;
                // Keep enemy introductions intact: the reinforcement mixes
                // already encountered types from the authored final two waves.
                CvsBattleModel.EnemyKind[] a=original[n-1],b=original[Math.max(0,n-2)];
                int length=story.number<=6?7:story.number<=26?8:9;
                types[w]=new CvsBattleModel.EnemyKind[length];
                lanes[w]=new int[length];
                boolean giant=false,channel=false;
                for(int j=0;j<length;j++){
                    CvsBattleModel.EnemyKind[] source=(j%3==1?b:a);
                    CvsBattleModel.EnemyKind kind=source[(j+phase*2+story.number)%source.length];
                    // Distinct heavy threats, with room for their summoned bots.
                    if(kind==CvsBattleModel.EnemyKind.GIANT){if(giant)kind=k("SPAM");else giant=true;}
                    if(kind==CvsBattleModel.EnemyKind.CHANNEL){if(channel)kind=k("SPAM");else channel=true;}
                    types[w][j]=kind;
                    int[] route=originalLanes[n-1];
                    // Alternate a concentrated push with a cross-lane follow-up.
                    lanes[w][j]=phase==0&&j%3!=2?route[(story.number+j/3)%route.length]:
                            route[(j+phase*2+story.number)%route.length];
                }
                if(story.number>=9&&(story.number==9||story.number%3==0||phase==1)){
                    // Replace a light slot, preserving encounter identity and wave size.
                    int index=-1;
                    for(int j=0;j<length;j++)if(types[w][j]==k("SPAM")){index=j;break;}
                    if(index<0)index=1;
                    types[w][index]=k("BAIT");
                }
                if(story.number>=19&&(story.number==19||story.number%4==0||phase==1)){
                    int index=-1;
                    for(int j=length-1;j>=0;j--)if(types[w][j]==k("SPAM")){index=j;break;}
                    if(index<0)for(int j=length-1;j>=0;j--)if(types[w][j]!=k("BAIT")){index=j;break;}
                    if(index>=0)types[w][index]=k("DIGGER");
                }
                delays[w]=6;
                // No global speed/HP increase. Keep a sustained attack with
                // less downtime between spawns than the first waves.
                spacing[w]=Math.max(1.9f,spacing[n-1]-.12f*phase);
                rewards[w]=Math.min(175,rewards[n-1]+25+phase*25);
            }
        }
    }
    private CvsLevel(int mask,int initialStars,boolean boss,float[] delays,int[] rewards,float[] spacing,
                     CvsBattleModel.EnemyKind[][] types,int[][] lanes) {
        this.mask=mask;this.initialStars=initialStars;this.requiresBoss=boss;
        this.delays=delays;this.rewards=rewards;this.spacing=spacing;this.types=types;this.lanes=lanes;
        if(types.length==0 || types.length!=lanes.length || types.length!=delays.length
                || types.length!=rewards.length || types.length!=spacing.length)throw new IllegalArgumentException("Invalid wave plan");
        for(int w=0;w<types.length;w++){
            if(types[w].length==0 || types[w].length!=lanes[w].length)throw new IllegalArgumentException("Invalid wave");
            for(int lane:lanes[w])if(lane<0 || lane>=CvsBoardGeometry.ROWS || (mask&(1<<lane))==0)
                throw new IllegalArgumentException("Inactive wave lane");
        }
        rewarded=new boolean[types.length];
        timer=delays[0];
    }
    java.util.EnumSet<CvsBattleModel.EnemyKind> opponents(){
        java.util.EnumSet<CvsBattleModel.EnemyKind> kinds=java.util.EnumSet.noneOf(CvsBattleModel.EnemyKind.class);
        for(CvsBattleModel.EnemyKind[] group:types)java.util.Collections.addAll(kinds,group);
        if(requiresBoss){
            kinds.add(k("MAX"));kinds.add(k("PREMIUM"));kinds.add(k("FLOOD"));kinds.add(k("SPAM"));
        }
        if(kinds.contains(k("GIANT"))||kinds.contains(k("CHANNEL")))kinds.add(k("SPAM"));
        return kinds;
    }
    int waveCount(){return types.length;}
    int encounterCount(int wave){return types[wave].length;}
    int encounterLane(int wave,int index){return lanes[wave][index];}

    enum WaveMark { UPCOMING, SPAWNING, DEPLOYED, CLEARED }
    /** Each node follows its own wave, including out-of-order clear events. */
    WaveMark waveMark(int number) {
        if(number<1 || number>waveCount())return WaveMark.UPCOMING;
        if(rewarded[number-1])return WaveMark.CLEARED;
        if(number<=deployed)return WaveMark.DEPLOYED;
        if(number==wave && !preparing)return WaveMark.SPAWNING;
        return WaveMark.UPCOMING;
    }
    /** Deployment progress, not an estimate of remaining battle time or HP. */
    float waveProgress() {
        if(bossStarted)return waveCount()+1f;
        if(wave==0 || waitingForClear)return deployed;
        return deployed+next/(float)types[wave-1].length;
    }
    // Continuous cosmetic rail, independent of the spawn scheduler and rewards.
    float hudProgress(){return hudProgress;}
    int hudSegments(){return waveCount()+(requiresBoss?1:0);}
    void advanceHud(CvsBattleModel battle,float dt){
        if(result==Result.LOST)return;
        if(result==Result.WON){hudProgress=hudSegments();return;}
        if(waitingForClear && !bossStarted){
            if(hudWaitWave!=wave){hudWaitWave=wave;hudWaitAge=0;}
            hudWaitAge+=dt;
        }else{hudWaitWave=-1;hudWaitAge=0;}
        float target;
        if(bossStarted){
            target=waveCount()+Math.min(.97f,CvsSkeleton.clamp01(1-battle.boss.hp/battle.boss.maxHp()));
        }else if(wave==0){
            target=.20f*CvsSkeleton.clamp01(1-timer/delays[0]);
        }else if(waitingForClear){
            // Even the final wave has a visual wait clock, without changing its scheduler.
            float wait=wave==waveCount()?hudWaitAge:OVERLAP_WAIT-timer;
            target=wave-1+.68f+.29f*CvsSkeleton.clamp01(wait/OVERLAP_WAIT);
        }else{
            float start=wave==1?.20f:0f;
            float fraction=next==0?0:CvsSkeleton.clamp01(
                    (next-1+CvsSkeleton.clamp01(1-timer/interval()))/Math.max(1,types[wave-1].length-1));
            target=wave-1+start+(.68f-start)*fraction;
        }
        // Time-based movement during combat; a large early-clear jump is
        // traversed quickly, without teleporting the visible leading edge.
        float remaining=Math.max(0,target-hudProgress);
        hudProgress+=remaining*Math.min(1,dt*11f);
    }
    private static CvsBattleModel.EnemyKind k(String name){return CvsBattleModel.EnemyKind.valueOf(name);}
    // Wave archetypes. The route and spacing are authored per encounter.
    private static final String[] FORMATIONS={"SSCSS","SFSCFS","APSFCT","SGSAPS","TPTCFAS","HPHFSHT","GCFPTGA"};
    private static final String CODES="SCFAPTGH";
    private static final String[] TYPES_BY_CODE={"SPAM","SCAM","FLOOD","AD","PREMIUM","THIEF","GIANT","GHOST"};
    private static float[] timing(CvsStoryLevel level,boolean delay){
        float[] result=new float[level.plan.length()];
        for(int i=0;i<result.length;i++)result[i]=delay?(i==0?18:6):Math.max(1.7f,level.spacing-.44f*i);
        return result;
    }
    private static int[] payout(CvsStoryLevel level){
        int[] result=new int[level.plan.length()];
        for(int i=0;i<result.length;i++)result[i]=75+25*i;
        return result;
    }
    private static CvsBattleModel.EnemyKind[][] storyTypes(CvsStoryLevel story) {
        if(story.plan!=null){
            CvsBattleModel.EnemyKind[][] waves=new CvsBattleModel.EnemyKind[story.plan.length()][];
            for(int i=0;i<waves.length;i++){
                String spec=FORMATIONS[story.plan.charAt(i)-'0'];
                waves[i]=new CvsBattleModel.EnemyKind[spec.length()];
                for(int j=0;j<spec.length();j++)waves[i][j]=k(TYPES_BY_CODE[CODES.indexOf(spec.charAt(j))]);
                if(story==CvsStoryLevel.NIGHT_9||story==CvsStoryLevel.FOG_8||story==CvsStoryLevel.WATER_7||story==CvsStoryLevel.FINAL_6)
                    waves[i][2]=k("PREMIUM");
                if(i>0&&story.number%2==0&&story.number!=8)waves[i][spec.length()-1]=k("CHANNEL");
            }
            return waves;
        }
        switch(story){
            case DAY_1:return new CvsBattleModel.EnemyKind[][]{
                {k("SPAM"),k("SPAM")},{k("SPAM"),k("SPAM"),k("SPAM")}};
            case DAY_2:return new CvsBattleModel.EnemyKind[][]{
                {k("SPAM"),k("SPAM"),k("SPAM"),k("SCAM")},
                {k("SPAM"),k("SCAM"),k("FLOOD"),k("SPAM"),k("SPAM")}};
            case DAY_3:return new CvsBattleModel.EnemyKind[][]{
                {k("SPAM"),k("SPAM"),k("SPAM"),k("SPAM"),k("SPAM")},
                {k("SCAM"),k("SPAM"),k("FLOOD"),k("SPAM"),k("SCAM"),k("SPAM")},
                {k("AD"),k("SPAM"),k("FLOOD"),k("SPAM"),k("SCAM"),k("SPAM")}};
            case DAY_4:return new CvsBattleModel.EnemyKind[][]{
                {k("SPAM"),k("SPAM"),k("SCAM"),k("SPAM"),k("FLOOD")},
                {k("AD"),k("SPAM"),k("PREMIUM"),k("SPAM"),k("FLOOD"),k("SCAM")},
                {k("SPAM"),k("FLOOD"),k("GIANT"),k("SPAM"),k("SCAM")}};
            case DAY_5:return new CvsBattleModel.EnemyKind[][]{
                {k("SPAM"),k("FLOOD"),k("SCAM"),k("SPAM"),k("AD")},
                {k("THIEF"),k("PREMIUM"),k("FLOOD"),k("SCAM"),k("SPAM"),k("GHOST")},
                {k("CHANNEL"),k("AD"),k("FLOOD"),k("THIEF"),k("PREMIUM"),k("SPAM")},
                {k("GIANT"),k("SPAM"),k("GHOST"),k("FLOOD"),k("SCAM"),k("PREMIUM"),k("THIEF")}};
            case DAY_6:return new CvsBattleModel.EnemyKind[][]{
                {k("SPAM"),k("SCAM"),k("FLOOD"),k("AD"),k("SPAM")},
                {k("PREMIUM"),k("FLOOD"),k("THIEF"),k("GHOST"),k("SCAM"),k("SPAM")},
                {k("CHANNEL"),k("AD"),k("PREMIUM"),k("FLOOD"),k("THIEF"),k("GIANT")},
                {k("FLOOD"),k("GHOST"),k("PREMIUM"),k("SCAM"),k("CHANNEL"),k("SPAM")}};
            default:throw new IllegalArgumentException("Story level not implemented");
        }
    }
    private static int[][] storyLanes(CvsStoryLevel story) {
        if(story.plan!=null){
            int[][] waves=new int[story.plan.length()][];
            for(int i=0;i<waves.length;i++){
                waves[i]=new int[FORMATIONS[story.plan.charAt(i)-'0'].length()];
                for(int j=0;j<waves[i].length;j++)waves[i][j]=story.lanes.charAt((j+i*2)%5)-'0';
            }
            return waves;
        }
        switch(story){
            case DAY_1:return new int[][]{{2,2},{2,2,2}};
            case DAY_2:return new int[][]{{2,1,3,2},{1,3,2,1,3}};
            case DAY_3:return new int[][]{{2,0,4,1,3},{1,3,0,4,2,1},{4,2,0,3,1,2}};
            case DAY_4:return new int[][]{{2,0,4,1,3},{1,3,2,0,4,1},{0,4,2,1,3}};
            case DAY_5:return new int[][]{{2,0,4,1,3},{1,3,0,4,2,1},{4,2,0,3,1,2},{2,0,4,1,3,2,0}};
            case DAY_6:return new int[][]{{2,0,4,1,3},{1,3,0,4,2,1},{4,2,0,3,1,2},{2,0,4,1,3,2}};
            default:throw new IllegalArgumentException("Story level not implemented");
        }
    }
    boolean waitingForClear, bossStarted, preparing = true;
    int cleared;
    Result result = Result.RUNNING;

    private float interval(){return spacing[wave-1]*1.20f/(1+Math.min(3,rounds*.12f));}
    void advance(CvsBattleModel battle, float dt) {
        if (result != Result.RUNNING) return;
        if (bossStarted) {
            if (battle.boss.defeated && battle.boss.deathAge >= 1.6f && !battle.hasOrdinaryEnemies())
                result = Result.WON;
            return;
        }
        // Rewards follow actual elimination, not expiry of the overlap timer.
        for(int w=0;w<deployed;w++)if(!rewarded[w] && !battle.hasWaveEnemies(w+1)) {
            rewarded[w]=true;cleared++;
            battle.balance=Math.min(CvsBattleModel.MAX_STARS,battle.balance+rewards[w]);
            battle.sounds.emit(CvsSoundCue.WAVE_CLEAR);
        }
        if (waitingForClear) {
            if (wave == waveCount()) {
                // A timer never awards victory with enemies still on the field.
                if(battle.hasOrdinaryEnemies())return;
                if(endless){
                    rounds++;
                    battle.enemyScale=Math.min(8,1+rounds*.28f);
                    wave=next=deployed=cleared=0;
                    waitingForClear=false;preparing=true;
                    hudProgress=hudWaitAge=0;hudWaitWave=-1;
                    java.util.Arrays.fill(rewarded,false);
                    timer=6;
                    return;
                }
                if(requiresBoss)bossStarted=battle.startBoss();
                else result=Result.WON;
                return;
            }
            timer-=dt;
            if(timer>0 && battle.hasOrdinaryEnemies())return;
            waitingForClear=false;
            wave++;
            timer=0;
            preparing=false;
            return;
        }
        timer -= dt;
        if (timer > 0) return;
        if (wave == 0) wave = 1;
        if (battle.spawnScheduled(lanes[wave - 1][next], types[wave - 1][next],(wave-1)*10+next)) {
            preparing = false;
            next++;
            if (next >= types[wave - 1].length) {
                waitingForClear = true;
                deployed=wave;
                timer=OVERLAP_WAIT;
                next = 0;
            } else timer = interval();
        } else timer = .35f;
    }

    int nextReward() { return cleared < waveCount() ? rewards[cleared] : 0; }
    void lose() { result = Result.LOST; }
}
