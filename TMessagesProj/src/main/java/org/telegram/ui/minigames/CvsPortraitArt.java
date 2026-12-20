package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Independent portrait art, logical column zero remains the near edge.
 * Unit sprites stay upright, projection is shared by placement and rendering. */
final class CvsPortraitArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private CvsBattleBackdrop backdrop;
    private final CvsCourtyardArt courtyard=new CvsCourtyardArt();
    private CvsRoute route;
    private int placementSlot=-1;
    void setRoute(CvsRoute value){route=value;}
    void setLocation(CvsLocation value){courtyard.setLocation(value);}
    void setPlacementSlot(int value){placementSlot=value;}
    void setBackdrop(CvsBattleBackdrop value){backdrop=value;}
    private final Path path=new Path();
    private final CvsCharacterRig rig=new CvsCharacterRig();
    private final CvsFieldArt sweeper=new CvsFieldArt();
    private final CvsPortraitEffects fx=new CvsPortraitEffects();
    private final CvsPortraitMinRenderer min=new CvsPortraitMinRenderer();
    private final CvsPortraitPorts ports=new CvsPortraitPorts();
    private final CvsBattleModel.Enemy[] enemies=new CvsBattleModel.Enemy[CvsBattleModel.ROWS*CvsBattleModel.ENEMIES_PER_LANE];
    private final int[] lanes=new int[enemies.length];
    private int alpha=255;
    private void color(int tint){p.setColor(tint);p.setAlpha((tint>>>24)*alpha/255);p.setStyle(Paint.Style.FILL);}
    private void rect(Canvas c,int tint,float x,float y,float r,float b,float radius){color(tint);c.drawRoundRect(x,y,r,b,radius,radius,p);}
    private void line(Canvas c,int tint,float x,float y,float x2,float y2,float stroke){color(tint);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);}
    private void circle(Canvas c,int tint,float x,float y,float radius){color(tint);c.drawCircle(x,y,radius,p);}
    private void oval(Canvas c,int tint,float x,float y,float r,float b){color(tint);c.drawOval(x,y,r,b,p);}
    private void tile(Canvas c,CvsBoardGeometry g,float a,float lane,float b,float end,int tint){
        path.rewind();path.moveTo(g.x(a,lane),g.y(a,lane));
        path.lineTo(g.x(b,lane),g.y(b,lane));path.lineTo(g.x(b,end),g.y(b,end));path.lineTo(g.x(a,end),g.y(a,end));
        path.close();color(tint);c.drawPath(path,p);
    }
    private float pos(CvsBattleModel.Enemy e,float a){return CvsSkeleton.lerp(e.previousX,e.x,a);}
    // Only the rendered position fans out; attacks and lane coordinates remain unchanged.
    private float crowdOffset(CvsBattleModel battle,CvsBattleModel.Enemy e,int lane,float a){
        float offset=0, x=pos(e,a);
        for(CvsBattleModel.Enemy other:battle.enemies[lane]){
            if(other==e||!other.active||other.kind==CvsBattleModel.EnemyKind.MAX)continue;
            float proximity=1-CvsSkeleton.ease(Math.abs(x-pos(other,a))/.85f);
            float visible=other.deathAge<0?1:1-CvsSkeleton.clamp01(other.deathAge/CvsBattleModel.DEATH_DURATION);
            offset+=(e.visualSlot<other.visualSlot?-1:1)*.23f*proximity*visible;
        }
        return Math.max(-.34f,Math.min(.34f,offset));
    }
    void draw(Canvas c,CvsBoardGeometry g,CvsBattleModel battle,CvsRoster.Fighter[] team,float a,float time,
              int selected,boolean accepted,float feedbackAge,int dragSlot,int dragCell,
              boolean aiming,int aimCell,int castCell,float castAge){
        alpha=255;color(0xff192328);c.drawRect(0,0,g.designWidth(),g.designHeight(),p);
        if(g.horizontal()){
            float left=g.x(0,0),right=g.x(CvsBoardGeometry.COLS,0);
            courtyard.surroundings(c,g.designWidth(),g.designHeight(),left,right,g.y(0,0),g.y(0,CvsBoardGeometry.ROWS),route,battle.night);
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++)courtyard.lane(c,left,right,g.y(0,lane),g.y(0,lane+1),lane,battle.water(lane),battle.activeLane(lane),battle.night);
        }else{
            if(backdrop!=null)backdrop.draw(c,g.designWidth(),g.designHeight());
            tile(c,g,-.84f,-.08f,CvsBoardGeometry.COLS+.83f,CvsBoardGeometry.ROWS+.08f,backdrop==null?0xff101b20:0x9a101b20);
        }
        for(int col=CvsBoardGeometry.COLS-1;col>=0;col--)for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
            int cell=lane*CvsBoardGeometry.COLS+col;
            if(!battle.activeLane(lane)){
                if(!g.horizontal())tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,0xff1a292e);
                continue;
            }
            int floor=battle.water(lane)?0xff214657:
                    battle.night?((col+lane)%2==0?0xff28344b:0xff222e42):((col+lane)&1)==0?0xff304b48:0xff2a423f;
            if(!g.horizontal())tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,backdrop==null?floor:(floor&0xffffff)|0x9c000000);
            if(battle.defenders[lane][col].platform)tile(c,g,col+.09f,lane+.09f,col+.91f,lane+.91f,0xff867458);
            if(battle.obscured(lane,col)){
                if(g.horizontal())tile(c,g,col,lane,col+1,lane+1,0xc45b6977);else tile(c,g,col+.03f,lane+.03f,col+.97f,lane+.97f,0xb35b6977);
                if(col==battle.fogEdge)tile(c,g,col,lane+.05f,col+.08f,lane+.05f+.9f*(1-battle.scanCooldown/12f),0xff8ad9df);
            }
            // Small inset lane-edge marks make depth and cell boundaries legible.
            if(!g.horizontal())tile(c,g,col+.08f,lane+.055f,col+.13f,lane+.945f,0xff3d5650);
            else if(placementSlot>=0&&battle.canPlaceAt(lane,col,placementSlot))
                courtyard.placement(c,g.x(col+.5f,lane+.5f),g.y(col+.5f,lane+.5f),g.x(col+1,lane)-g.x(col,lane),g.y(col,lane+1)-g.y(col,lane));
            if(cell==selected && feedbackAge<.42f)tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,
                    ((int)(136*(1-CvsSkeleton.ease(feedbackAge/.42f)))<<24)|(accepted?0x0079d7b0:0x00e18379));
            if(dragSlot>=0 && cell==dragCell)tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,
                    battle.canPlaceAt(lane,col,dragSlot)?0x8879d7b0:0x88e18379);
        }
        // Area preview uses exactly the same cells as the simulation.
        if(aiming&&aimCell<0){
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++)if(battle.activeLane(lane))
                tile(c,g,0,lane,CvsBoardGeometry.COLS,lane+1,0x167ec9dd);
        }
        if(aiming&&aimCell>=0)
            abilityArea(c,g,battle,battle.power,aimCell,battle.canThrottleAt(aimCell/CvsBoardGeometry.COLS,aimCell%CvsBoardGeometry.COLS)?0x887ec9dd:0x55e18379);
        if(castCell>=0&&castAge<.65f)
            abilityArea(c,g,battle,battle.castPower,castCell,((int)(155*(1-castAge/.65f))<<24)|0x007ec9dd);
        min.warning(c,g,battle.boss);
        for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
            float r=lane+.5f;
            // Thin network traces run in the outer gutters, never across touch targets.
            if(!g.horizontal()&&(lane==0||lane==CvsBoardGeometry.ROWS-1)){
                float side=lane==0?-.15f:CvsBoardGeometry.ROWS+.15f;
                line(c,0xff30464a,g.x(0,side),g.y(0,side),g.x(CvsBoardGeometry.COLS,side),g.y(CvsBoardGeometry.COLS,side),1.2f);
                for(int col=1;col<CvsBoardGeometry.COLS;col+=3)
                    circle(c,0xff49605c,g.x(col,side),g.y(col,side),1.8f);
            }
            if(!battle.activeLane(lane))continue;
            CvsBattleModel.Sweep s=battle.sweeps[lane];
            if(!s.used || s.active){
                float col=s.active?CvsSkeleton.lerp(s.previousX,s.x,a):CvsBattleModel.SWEEP_HOME;
                if(s.active)fx.sweepTrail(c,g,col,r);
                sweeper.drawSweep(c,g.x(col,r),g.y(col,r),g.depthScale(col,r)*.8f,false,time);
            }
        }
        int count=0;
        for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++)for(CvsBattleModel.Enemy e:battle.enemies[lane])
            if(e.active && !battle.obscured(lane,e.x) && e.kind!=CvsBattleModel.EnemyKind.MAX){
                int i=count++;
                while(i>0 && pos(enemies[i-1],a)<pos(e,a)){enemies[i]=enemies[i-1];lanes[i]=lanes[i-1];i--;}
                enemies[i]=e;lanes[i]=lane;
            }
        min.draw(c,g,battle.boss,time,CvsCharacterRig.View.FRONT);
        ports.draw(c,g,battle);
        int next=0;
        // In landscape, paint complete lanes from the back to the front.
        if(g.horizontal()){
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
                for(int col=0;col<CvsBoardGeometry.COLS;col++)drawCell(c,g,battle,team,time,lane,col);
                for(int i=0;i<count;i++)if(lanes[i]==lane)enemy(c,g,enemies[i],lane+.5f,crowdOffset(battle,enemies[i],lane,a),a,time);
            }
            next=count;
        }
        // Painter order across all five lanes, not five separate overlapping stacks.
        for(int col=CvsBoardGeometry.COLS-1;!g.horizontal()&&col>=0;col--){
            while(next<count && pos(enemies[next],a)>col+.5f){
                enemy(c,g,enemies[next],lanes[next]+.5f,crowdOffset(battle,enemies[next],lanes[next],a),a,time);next++;
            }
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
                drawCell(c,g,battle,team,time,lane,col);
            }
        }
        while(next<count){enemy(c,g,enemies[next],lanes[next]+.5f,crowdOffset(battle,enemies[next],lanes[next],a),a,time);next++;}
        for(CvsBattleModel.Shot shot:battle.shots)if(shot.active)
            fx.shot(c,g,shot,battle.team[shot.slot],team[shot.slot].role.color,a);
        for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++)for(int col=0;col<CvsBoardGeometry.COLS;col++){
            CvsBattleModel.Defender d=battle.defenders[lane][col];
            if(d.slot>=0 && battle.team[d.slot]==CvsBattleModel.Kind.VOICE)
                fx.voice(c,g,col+.5f,lane+.5f,d.shotAge);
        }
        fx.events(c,g,battle.visuals);
        min.pulse(c,g,battle.boss);
        if(dragSlot>=0 && dragCell>=0){
            int lane=dragCell/CvsBoardGeometry.COLS,col=dragCell%CvsBoardGeometry.COLS;
            if(!battle.activeLane(lane))return;
            defender(c,g,team[dragSlot],null,col+.5f,lane+.5f,time,false,true,
                    battle.canPlaceAt(lane,col,dragSlot)?170:85);
        }
    }
    private void drawCell(Canvas c,CvsBoardGeometry g,CvsBattleModel battle,CvsRoster.Fighter[] team,float time,int lane,int col){
                CvsBattleModel.Defender d=battle.defenders[lane][col];
                int slot=d.slot>=0?d.slot:d.defeatedSlot;
                if(slot>=0 && slot<team.length)
                    defender(c,g,team[slot],d,col+.5f,lane+.5f,time,d.slot<0,false,255);
                if(d.slot>=0&&d.shield>0)
                    tile(c,g,col+.04f,lane+.12f,col+.13f,lane+.12f+.76f*d.shield/8f,0xff90cafe);
                if(d.slot>=0&&d.boost>0)
                    tile(c,g,col+.14f,lane+.12f,col+.22f,lane+.12f+.76f*d.boost/8f,0xffffcf76);
                if(d.slot>=0&&d.asleep){
                    float x=g.x(col+.5f,lane+.5f),y=g.y(col+.5f,lane+.5f);
                    rect(c,0xee192328,x-21,y-14,x+21,y+3,6);
                    color(0xff9edbff);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(10);
                    c.drawText("VPN 25",x,y-2,p);
                }
                if(d.blastAge<.48f)fx.blast(c,g,col+.5f,lane+.5f,d.blastAge);
    }
    private void abilityArea(Canvas c,CvsBoardGeometry g,CvsBattleModel battle,int power,int cell,int tint){
        int row=cell/CvsBoardGeometry.COLS,col=cell%CvsBoardGeometry.COLS;
        for(int r=0;r<CvsBoardGeometry.ROWS;r++)
            for(int x=0;x<CvsBoardGeometry.COLS;x++)
                if(battle.inArea(power,row,col,r,x))tile(c,g,x+.025f,r+.025f,x+.975f,r+.975f,tint);
    }
    private void defender(Canvas c,CvsBoardGeometry g,CvsRoster.Fighter f,CvsBattleModel.Defender d,
                          float col,float lane,float time,boolean defeated,boolean preview,int opacity){
        int save=c.save();
        float s=g.depthScale(col,lane);
        c.translate(g.x(col,lane),g.y(col,lane));
        CvsBattleModel.Kind kind=CvsBattleModel.Kind.valueOf(f.role.name());
        float entrance=preview||defeated?1:CvsFighterMotion.entrance(d.placeAge);
        c.scale(s*(.85f+.15f*entrance),s*(.85f+.15f*entrance));
        float death=defeated?CvsFighterMotion.death(d.defeatAge):0;
        alpha=(int)(opacity*(defeated?CvsFighterMotion.opacity(d.defeatAge):.45f+.55f*entrance));
        float action=preview||defeated?0:CvsFighterMotion.action(kind,d.shotAge);
        float hit=preview||defeated?0:CvsFighterMotion.recoil(d.hitAge);
        c.translate(0,-2*(1-entrance));
        oval(c,0x66000000,-27,-4,27,6);
        if(!preview&&!defeated){
            float prepare=d.readiness.preparing();
            c.rotate(prepare*(float)Math.sin(time*5+col*.6f+lane)*4);
            c.translate(0,-2.5f*prepare);
        }
        rig.fighter(c,kind,g.horizontal()?CvsCharacterRig.View.FRONT:CvsCharacterRig.View.BACK,f,f.role.color,time+col*.25f+lane*.31f,
                action,hit,death,preview?kind.interval:d.timer,alpha,preview?1:d.hitSide,preview||defeated?1:CvsSkeleton.clamp01(d.hp/Math.max(1,d.maxHp)));
        if(!preview&&!defeated&&kind==CvsBattleModel.Kind.MEDIC&&d.shotAge<.6f){
            float y=-70-d.shotAge*24;
            rect(c,0xff8ad7b8,-6,y-2,6,y+2,1);rect(c,0xff8ad7b8,-2,y-6,2,y+6,1);
        }
        if(!preview && !defeated){
            if(d.jam>0 && Math.sin(time*8)>0)circle(c,0xffe6b278,19,-40,3);
            if(d.distraction>0){
                float y=-79+2*(float)Math.sin(time*6);
                rect(c,0xff713b67,-12,y-9,12,y+9,4);
                circle(c,0xffffb9dc,-3,y-2,4);circle(c,0xffffb9dc,3,y-2,4);
                int heart=c.save();c.translate(0,y+1);c.rotate(45);rect(c,0xffffb9dc,-4,-4,4,4,1);c.restoreToCount(heart);
            }
        }
        if(!preview)fx.defender(c,d,f.role.color,defeated);
        c.restoreToCount(save);alpha=255;
    }
    void previewBoss(Canvas c,CvsBoardGeometry g,CvsBossState boss,float time){
        int save=c.save();c.translate(-210,96-g.y(CvsBossState.X,2.5f));
        min.draw(c,g,boss,time,CvsCharacterRig.View.FRONT);c.restoreToCount(save);
    }
    void previewEnemy(Canvas c,CvsBoardGeometry g,CvsBattleModel.Enemy e,float x,float y,float t){
        int save=c.save();c.translate(x,y);
        float zoom=Math.min(1.34f,1.08f/(g.depthScale(e.x,.5f)*e.kind.scale));
        c.scale(zoom,zoom);
        c.translate(-g.x(e.x,.5f),-g.y(e.x,.5f)+1.4f*(float)Math.sin(t*2.7));
        enemy(c,g,e,.5f,0,1,t);c.restoreToCount(save);
    }
    private void enemy(Canvas c,CvsBoardGeometry g,CvsBattleModel.Enemy e,float lane,float crowd,float a,float time){
        float col=pos(e,a);
        ports.summoned(c,g,e,lane);
        int save=c.save();
        float s=g.depthScale(col,lane)*e.kind.scale;
        c.translate(g.x(col,lane+crowd+e.laneOffset),g.y(col,g.horizontal()?lane+crowd+e.laneOffset:lane));
        c.scale(s,s);
        if(e.kind==CvsBattleModel.EnemyKind.DIGGER&&e.digStage==2&&e.hp>0){
            alpha=255;oval(c,0xaa594738,-28,-8,28,8);
            for(int i=0;i<5;i++){float x=(i-2)*11,y=-4-5*(float)Math.sin(time*11+i);circle(c,0xffb39a75,x,y,3+i%2);}
            c.restoreToCount(save);alpha=255;return;
        }
        if(e.kind==CvsBattleModel.EnemyKind.DIGGER&&e.hp>0&&(e.digStage==1||e.digStage==3)){
            alpha=255;oval(c,0xaa594738,-31,-9,31,9);
            float sink=e.digStage==1?1-CvsSkeleton.clamp01(e.digTimer/.65f):CvsSkeleton.clamp01((e.digTimer-1.85f)/.65f);
            c.clipRect(-80,-110,80,2);c.translate(0,70*CvsSkeleton.ease(sink));
        }
        float death=e.deathAge<0?0:CvsSkeleton.clamp01(e.deathAge/CvsBattleModel.DEATH_DURATION);
        float reveal=CvsSpawnMotion.reveal(e.kind,e.spawnAge,e.hitAge<.42f||e.deathAge>=0);
        alpha=(int)(255*CvsDamageArt.bodyOpacity(death)*(e.phased?.35f:1));
        if(e.freeze>0)oval(c,0xaa99deff,-21,-8,21,5);
        if(reveal<1){
            // The socket builds the sprite from feet to head. No offscreen
            // layer, no visual change to its simulated position or hitbox.
            c.clipRect(-75,-108*reveal,75,15);
            alpha=(int)(alpha*(.55f+.45f*reveal));
        }
        CvsEnemyAppearance art=CvsEnemyAppearance.forKind(e.kind);
        CvsEnemyMotion motion=CvsEnemyMotion.forKind(e.kind);
        float phase=CvsPortraitMotion.phase(CvsSkeleton.lerp(e.previousDistance,e.distance,a)*86,motion);
        float weight=CvsSkeleton.ease(CvsSkeleton.lerp(e.previousWalk,e.walk,a));
        float attack=motion.attack(e.attackAge,e.attackPeriod>0?e.attackPeriod:e.kind.interval);
        rig.bot(c,e.kind,e.digStage==4?CvsCharacterRig.View.BACK:CvsCharacterRig.View.FRONT,time+e.visualSlot*.19f,phase,weight,attack,
                CvsFighterMotion.recoil(e.hitAge),death,CvsDamageArt.stage(e.hp,e.maxHp),
                e.armLossAge,e.armor>0,e.revealed,alpha,e.hitSide,e.hitSide,null,e.limbs);
        if(e.slow>0)line(c,0xff91d8ef,-12,-15,12,-15,3);
        fx.enemy(c,e,art);
        if(e.freeze>0)oval(c,0xaa99deff,-21,-8,21,5);
        if(reveal<1){
            int scan=((int)(210*(1-reveal*.4f))<<24)|(art.accent&0xffffff);
            line(c,scan,-32,-108*reveal+1,32,-108*reveal+1,2.5f);
        }
        c.restoreToCount(save);alpha=255;
    }
}
