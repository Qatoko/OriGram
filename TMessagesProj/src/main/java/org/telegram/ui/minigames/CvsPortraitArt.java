package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Independent portrait art, logical column zero remains the near edge.
 * Unit sprites stay upright, projection is shared by placement and rendering. */
final class CvsPortraitArt {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final CvsFighterAvatar avatar=new CvsFighterAvatar();
    private final CvsRoleIcon icon=new CvsRoleIcon();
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
        tile(c,g,-.84f,-.08f,CvsBoardGeometry.COLS+.83f,CvsBoardGeometry.ROWS+.08f,0xff101b20);
        for(int col=CvsBoardGeometry.COLS-1;col>=0;col--)for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
            int cell=lane*CvsBoardGeometry.COLS+col;
            if(!battle.activeLane(lane)){
                tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,0xff1a292e);
                continue;
            }
            tile(c,g,col+.025f,lane+.025f,col+.975f,lane+.975f,battle.water(lane)?0xff214657:
                    battle.night?((col+lane)%2==0?0xff28344b:0xff222e42):((col+lane)&1)==0?0xff304b48:0xff2a423f);
            if(battle.defenders[lane][col].platform)tile(c,g,col+.09f,lane+.09f,col+.91f,lane+.91f,0xff867458);
            if(battle.obscured(lane,col)){
                tile(c,g,col+.03f,lane+.03f,col+.97f,lane+.97f,0xb35b6977);
                if(col==battle.fogEdge)tile(c,g,col,lane+.05f,col+.08f,lane+.05f+.9f*(1-battle.scanCooldown/12f),0xff8ad9df);
            }
            // Small inset lane-edge marks make depth and cell boundaries legible.
            tile(c,g,col+.08f,lane+.055f,col+.13f,lane+.945f,0xff3d5650);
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
            if(lane==0||lane==CvsBoardGeometry.ROWS-1){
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
        min.draw(c,g,battle.boss,time);
        ports.draw(c,g,battle);
        int next=0;
        // Painter order across all five lanes, not five separate overlapping stacks.
        for(int col=CvsBoardGeometry.COLS-1;col>=0;col--){
            while(next<count && pos(enemies[next],a)>col+.5f){
                enemy(c,g,enemies[next],lanes[next]+.5f,crowdOffset(battle,enemies[next],lanes[next],a),a,time);next++;
            }
            for(int lane=0;lane<CvsBoardGeometry.ROWS;lane++){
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
        c.rotate(45*death);
        float action=preview||defeated?0:CvsFighterMotion.action(kind,d.shotAge);
        float hit=preview||defeated?0:CvsFighterMotion.recoil(d.hitAge);
        float breath=preview||defeated?0:.45f*(float)Math.sin(time*2.7+col*.61+lane*.83);
        c.translate(0,-2*(1-entrance)+2*action);
        oval(c,0x66000000,-27,-4,27,6);
        float width=kind==CvsBattleModel.Kind.ADMIN?23:kind==CvsBattleModel.Kind.BLOGGER?16:19;
        // Layered feet, separate legs, shaped body and top-lit shoulder plates.
        for(int side=-1;side<=1;side+=2){
            float lx=side*width*.55f;
            line(c,0xff202c31,lx,-18,lx+side*2,-3,9);
            rect(c,0xff202c31,lx-7+side*2,-5,lx+7+side*2,2,3);
            line(c,0xff53636a,lx-4,-3,lx+4,-3,1.5f);
        }
        rect(c,0xff1a252a,-width-2,-38,width+2,-9,7);
        rect(c,f.role.color,-width,-36,width,-13,6);
        rect(c,0x55202d31,-width,-22,width,-13,3);
        line(c,0x66ffffff,-width+4,-34,width-4,-34,1.5f);
        rect(c,0xff26343a,-width+3,-15,width-3,-10,2);
        // Both shoulders track body width; grips stay attached to the equipment.
        for(int side=-1;side<=1;side+=2){
            float shoulder=side*(width-1), elbow=side*(width+4);
            float grip=side*24;
            float gripY=side==1||kind==CvsBattleModel.Kind.FLOODER?-27-3*action:-20;
            line(c,0xff26343a,shoulder,-30,elbow,-24,8);
            line(c,0xff26343a,elbow,-24,grip,gripY,7);
            circle(c,f.role.color,grip,gripY,3.8f);
        }
        // Equipment is behind the face and the head sits on a visible neck mount.
        rect(c,0xff26343a,-8,-43,8,-33,3);
        equipment(c,kind,f.role.color,action,preview||defeated?0:d.timer);
        int gear=c.save();c.translate(-8,-30);
        icon.draw(c,kind,16,16,(alpha<<24)|0x00e6edf0);
        c.restoreToCount(gear);
        avatar.draw(c,f,0,-53+1.3f*hit+breath,23,alpha);
        if(!preview&&!defeated&&kind==CvsBattleModel.Kind.MINE)
            circle(c,d.timer<=0?0xffff8b77:0xff9faeae,0,-6,3.8f);
        if(!preview&&!defeated&&kind==CvsBattleModel.Kind.MEDIC&&d.shotAge<.6f){
            float y=-70-d.shotAge*24;
            rect(c,0xff8ad7b8,-6,y-2,6,y+2,1);rect(c,0xff8ad7b8,-2,y-6,2,y+6,1);
        }
        if(!preview && !defeated){
            int damage=CvsDamageArt.stage(d.hp,CvsBattleModel.Kind.valueOf(f.role.name()).hp);
            if(damage>=1)line(c,0xff243137,-13,-23,-5,-17,2);
            if(damage>=2)line(c,0xff243137,12,-31,5,-20,2);
            if(damage>=3)rect(c,0xff27383d,7,-15,15,-11,2);
            if(d.jam>0 && Math.sin(time*8)>0)circle(c,0xffe6b278,19,-40,3);
        }
        if(!preview)fx.defender(c,d,f.role.color,defeated);
        c.restoreToCount(save);alpha=255;
    }
    private void equipment(Canvas c,CvsBattleModel.Kind kind,int tone,float action,float timer){
        switch(kind){
            case ADMIN:
                rect(c,0xff26383d,-30,-32,30,-13,6);
                rect(c,tone,-27,-30,27,-16,5);
                line(c,0xffd5e0dc,-22,-27,22,-27,2);
                break;
            case BLOGGER:
                rect(c,0xff26343a,16,-45,29,-24,3);
                circle(c,tone,22,-39,5+3*action);
                break;
            case EDITOR:
                line(c,tone,21,-24,31,-43,5);
                rect(c,0xffd8e4de,28,-46,34,-39,2);
                break;
            case ARGUMENT:
                circle(c,0xff39444a,23,-25,9);
                circle(c,0xffe6ad75,23,-25,3+3*CvsFighterMotion.fuse(timer));
                break;
            case STICKER:
                rect(c,tone,19,-37-6*action,32,-24-6*action,3);
                circle(c,0xff26343a,23,-33-6*action,1.5f);
                circle(c,0xff26343a,28,-33-6*action,1.5f);
                break;
            case VOICE:
                rect(c,tone,18,-40-4*action,29,-23-4*action,5);
                break;
            default:
                // Barrel is oriented towards the distant edge, not sideways.
                rect(c,0xff28353b,17,-43+4*action,29,-20,4);
                rect(c,tone,19,-46+4*action,27,-34+4*action,3);
                if(kind==CvsBattleModel.Kind.FLOODER)
                    rect(c,tone,-27,-44+4*action,-19,-25,3);
                if(action>.65f)circle(c,0xffffe0a1,23,-48,3*action);
                break;
        }
    }
    private void leg(Canvas c,CvsEnemyAppearance art,float hip,float phase,CvsEnemyMotion motion,float weight){
        float travel=CvsPortraitMotion.travel(phase,motion.stance)*weight;
        float lift=CvsPortraitMotion.lift(phase,motion.stance)*motion.lift*weight;
        float footX=hip*1.14f+travel*2,footY=5*travel-lift;
        float kneeX=hip+travel*3,kneeY=-9-lift*.35f;
        line(c,art.dark,hip,-20,kneeX,kneeY,8*art.limbWidth);
        line(c,art.body,kneeX,kneeY,footX,footY,7*art.limbWidth);
        rect(c,art.dark,footX-6*art.limbWidth,footY-3,footX+6*art.limbWidth,footY+4,3);
    }
    private void arm(Canvas c,CvsEnemyAppearance art,float shoulder,float swing,float attack){
        float side=Math.signum(shoulder);
        float elbowX=shoulder+side*(6+4*Math.max(0,attack));
        float elbowY=-23+4*swing-6*attack;
        float handX=elbowX+side*(2-4*attack);
        float handY=elbowY+12+5*swing+9*attack;
        line(c,art.dark,shoulder,-33,elbowX,elbowY,9*art.limbWidth);
        line(c,art.body,elbowX,elbowY,handX,handY,7*art.limbWidth);
        circle(c,art.light,handX,handY,4.5f*art.limbWidth);
    }
    void previewBoss(Canvas c,CvsBoardGeometry g,CvsBossState boss,float time){
        int save=c.save();c.translate(-210,96-g.y(CvsBossState.X,2.5f));
        min.draw(c,g,boss,time);c.restoreToCount(save);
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
        c.translate(g.x(col,lane+crowd+e.laneOffset),g.y(col,lane));
        c.scale(s,s);
        float death=e.deathAge<0?0:CvsSkeleton.clamp01(e.deathAge/CvsBattleModel.DEATH_DURATION);
        float reveal=CvsSpawnMotion.reveal(e.spawnAge,e.hitAge<.42f||e.deathAge>=0);
        alpha=(int)(255*(1-death)*(e.phased?.35f:1));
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
        float left=CvsPortraitMotion.shoulder(phase,motion.stance)*weight;
        float right=CvsPortraitMotion.shoulder(phase+.5f,motion.stance)*weight;
        float hit=CvsFighterMotion.recoil(e.hitAge);
        float attack=motion.attack(e.attackAge,e.attackPeriod>0?e.attackPeriod:e.kind.interval);
        c.rotate(motion.fallAngle*death);
        oval(c,0x66000000,-28,-5,28,8);
        c.translate(0,-motion.bodyLift(time,death));
        if(e.kind!=CvsBattleModel.EnemyKind.GHOST){
            leg(c,art,-10,phase,motion,weight);
            leg(c,art,10,phase+.5f,motion,weight);
        }
        c.translate(0,-2*hit+4*attack+motion.bob*weight*(float)Math.cos(phase*4*Math.PI));
        int damage=CvsDamageArt.stage(e.hp,e.maxHp);
        float width=18*art.torsoWidth;
        if(damage<2)arm(c,art,-width+2,left,attack);
        else if(e.armLossAge<.65f){
            float t=e.armLossAge/.65f;
            line(c,art.body,-width-7-15*t,-28+24*t,-width-10-19*t,-14+40*t,7);
        }
        arm(c,art,width-2,right,attack);
        rect(c,art.dark,-width-2,-39,width+2,-12,7);
        rect(c,e.armor>0?art.light:art.body,-width,-36,width,-15,5);
        rect(c,0x55202933,-width,-22,width,-15,3);
        line(c,0x66ffffff,-width+4,-34,width-4,-34,1.4f);
        switch(e.kind){
            case AD:case GIANT:
                rect(c,art.dark,-width-8,-42,-width+5,-20,4);
                rect(c,art.dark,width-5,-42,width+8,-20,4);
                rect(c,art.body,-width-6,-40,-width+3,-25,3);
                rect(c,art.body,width-3,-40,width+6,-25,3);
                break;
            case PREMIUM:
                if(e.armor>0){rect(c,art.dark,-width-3,-38,width+3,-23,4);line(c,art.accent,-width,-34,width,-34,2);}
                break;
            case THIEF:
                rect(c,art.dark,-width-12,-36,-width+1,-13,6);
                circle(c,art.accent,-width-6,-25,3);
                break;
            case CHANNEL:
                rect(c,art.dark,-width-5,-38,-width+5,-16,3);
                rect(c,art.light,width-5,-38,width+5,-16,3);
                break;
            case FLOOD:
                for(int i=0;i<3;i++)rect(c,art.dark,-12,-32+i*5,12,-29+i*5,1);
                break;
            case GHOST:
                oval(c,art.body,-width-4,-31,width+4,-5);break;
            default:
                rect(c,art.dark,-7,-29,7,-24,2);
        }
        int head=c.save();
        c.translate(left*motion.headSwing*.23f,0);
        float hw=e.kind==CvsBattleModel.EnemyKind.GIANT?28:e.kind==CvsBattleModel.EnemyKind.AD?27:e.kind==CvsBattleModel.EnemyKind.FLOOD?19:24;
        float ht=e.kind==CvsBattleModel.EnemyKind.FLOOD?-71:-79;
        rect(c,art.dark,-hw,ht,hw,-36,9);
        rect(c,art.light,-hw+3,ht+3,hw-3,-40,7);
        rect(c,art.body,-hw+4,ht+8,hw-4,-40,6);
        line(c,0x77ffffff,-hw+7,ht+4,hw-7,ht+4,1.5f);
        if(e.kind==CvsBattleModel.EnemyKind.CHANNEL){
            // Raised bezel behind the face, rather than a plate covering the eyes.
            rect(c,art.dark,-hw-2,-69,hw+2,-48,6);
        }
        rect(c,0xff20262d,-hw+7,-67,hw-7,-50,5);
        if(e.kind==CvsBattleModel.EnemyKind.GIANT || e.kind==CvsBattleModel.EnemyKind.AD){
            rect(c,art.accent,-12,-61,-4,-57,1);
            rect(c,art.accent,4,-61,12,-57,1);
        }else{
            circle(c,art.accent,-7,-58,3.3f);circle(c,art.accent,7,-58,3.3f);
        }
        if(e.kind==CvsBattleModel.EnemyKind.SCAM)rect(c,e.revealed?art.body:art.dark,-26,-79,26,-72,2);
        else if(e.kind==CvsBattleModel.EnemyKind.AD)rect(c,art.accent,-17,-35,17,-25,2);
        else if(e.kind==CvsBattleModel.EnemyKind.CHANNEL){ /* visor already drawn behind eyes */ }
        else if(e.kind==CvsBattleModel.EnemyKind.THIEF)line(c,art.accent,-width,-26,width,-26,5);
        else if(e.kind==CvsBattleModel.EnemyKind.PREMIUM && e.armor>0)rect(c,art.accent,-22,-76,22,-70,3);
        else if(e.kind==CvsBattleModel.EnemyKind.FLOOD){
            rect(c,art.dark,-14,-78,9,-69,3);
            rect(c,art.body,-12,-77,7,-71,2);
            rect(c,art.dark,4,-83,16,-75,2);
        }else if(e.kind==CvsBattleModel.EnemyKind.GHOST)oval(c,art.light,-24,-47,24,-30);
        else {line(c,art.dark,0,-78,0,-86,3);circle(c,art.accent,0,-87,3);}
        if(damage>=3){line(c,art.dark,11,-74,4,-65,2);line(c,art.dark,4,-65,12,-57,2);}
        c.restoreToCount(head);
        if(damage>=1)line(c,art.dark,5,-33,-3,-25,2);
        if(damage>=2)line(c,art.dark,-3,-25,5,-17,2);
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
