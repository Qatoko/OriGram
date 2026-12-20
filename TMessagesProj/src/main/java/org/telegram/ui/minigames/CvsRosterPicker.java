package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import org.telegram.messenger.OriGramSettingsStrings;

/** The preview uses the same wave plan and portrait rigs as the battle. */
final class CvsRosterPicker extends LinearLayout {
    interface Listener {void start(CvsRoster.Fighter[] team);}
    private final ArrayList<CvsRoster.Fighter> candidates;
    private final CvsTeamSelection selection;
    private final CvsRoleIcon icon=new CvsRoleIcon();
    private final TextView description;
    private final Button start;
    private final Card[] cards,slots;
    private final boolean story;
    private final int storyNumber;
    private final CvsRoute route;
    private final Preview enemyPreview;
    private String inspectedEnemy;
    private int focused=-1;
    private boolean leaving;
    private int dp(int n){return CvsGameUi.dp(getContext(),n);}
    private static String text(String key){return OriGramSettingsStrings.ogText(key);}

    CvsRosterPicker(Context c,ArrayList<CvsRoster.Fighter> team,Runnable back,Runnable settings,Listener listener){
        this(c,team,back,settings,listener,null);
    }
    CvsRosterPicker(Context c,ArrayList<CvsRoster.Fighter> team,Runnable back,Runnable settings,Listener listener,CvsStoryLevel level){
        this(c,team,back,settings,listener,level,null);
    }
    CvsRosterPicker(Context c,ArrayList<CvsRoster.Fighter> team,Runnable back,Runnable settings,Listener listener,CvsStoryLevel level,CvsRoute route){
        super(c);this.route=route;story=level!=null;storyNumber=story?level.number:0;
        candidates=new ArrayList<>(team);CvsRoster.sortByUnlockOrder(candidates);
        cards=new Card[team.size()];slots=new Card[Math.min(team.size(),CvsRoster.TEAM_SIZE)];
        selection=new CvsTeamSelection(cards.length,slots.length);
        setOrientation(VERTICAL);setBackgroundColor(0xff14191e);
        LinearLayout top=row(c);
        top.addView(action(CvsHudButton.Icon.BACK,"cvs_menu_back",back),new LayoutParams(dp(46),dp(46)));
        TextView title=label(text(story?"pvs_story_choose":"cvs_choose_fighters"),17);
        top.addView(title,new LayoutParams(0,-2,1));
        top.addView(action(CvsHudButton.Icon.MUSIC,"cvs_audio_settings",settings),new LayoutParams(dp(46),dp(46)));
        addView(top,new LayoutParams(-1,-2));
        Preview preview=new Preview(c,story?new CvsLevel(level):new CvsLevel(),level,detail->{
            inspectedEnemy=detail;focused=-1;refresh();
        });
        enemyPreview=preview;
        LinearLayout middle=row(c);middle.setBaselineAligned(false);
        addView(middle,new LayoutParams(-1,0,1));
        middle.addView(preview,new LayoutParams(0,-1,1));
        LinearLayout panel=new LinearLayout(c);panel.setOrientation(VERTICAL);
        panel.setBackground(CvsGameUi.shape(c,0xff192328,0xff192328,18));
        panel.setPadding(dp(8),dp(6),dp(8),dp(6));
        middle.addView(panel,new LayoutParams(0,-1,1.55f));
        description=label(text("pvs_inspect_hint"),13);
        ScrollView detail=new ScrollView(c);detail.addView(description,new ScrollView.LayoutParams(-1,-2));
        panel.addView(detail,new LayoutParams(-1,dp(44)));
        LinearLayout deck=row(c);panel.addView(deck,new LayoutParams(-1,dp(56)));
        for(int i=0;i<slots.length;i++){
            int pos=i;
            Card card=new Card(c,-1);
            card.setOnClickListener(v->{if(pos<selection.count()){clearInspection();selection.toggle(selection.at(pos));refresh();}});
            card.setOnDragListener((v,event)->{
                if(!(event.getLocalState() instanceof Card))return false;
                Card source=(Card)event.getLocalState();
                if(source.owner()!=this)return false;
                switch(event.getAction()){
                    case DragEvent.ACTION_DRAG_ENTERED:v.setAlpha(.5f);break;
                    case DragEvent.ACTION_DRAG_EXITED:case DragEvent.ACTION_DRAG_ENDED:v.setAlpha(1);break;
                    case DragEvent.ACTION_DROP:
                        clearInspection();selection.put(source.index,pos);focused=-1;refresh();break;
                }
                return true;
            });
            slots[i]=card;deck.addView(card,cell());
        }
        ScrollView scroll=new ScrollView(c);LinearLayout grid=new LinearLayout(c);grid.setOrientation(VERTICAL);
        scroll.addView(grid,new ScrollView.LayoutParams(-1,-2));panel.addView(scroll,new LayoutParams(-1,0,1));
        int columns=Math.min(5,Math.max(1,cards.length));
        for(int k=0;k<cards.length;k+=columns){
            LinearLayout line=row(c);grid.addView(line,new LayoutParams(-1,dp(66)));
            for(int j=k;j<Math.min(k+columns,cards.length);j++){
                int index=j;
                Card card=new Card(c,j);
                card.setOnClickListener(v->{
                    clearInspection();
                    if(focused==index){
                        if(selection.position(index)<0)selection.toggle(index);
                        focused=-1;
                    }else focused=index;
                    refresh();
                });
                cards[j]=card;line.addView(card,cell());
            }
        }
        start=new Button(c);CvsHudButton.styleText(start);
        start.setText(text(story?"pvs_story_start":"cvs_start_test"));
        start.setOnClickListener(v->{
            if(leaving||selection.count()==0)return;
            leaving=true;start.setEnabled(false);
            CvsRoster.Fighter[] chosen=new CvsRoster.Fighter[selection.count()];
            for(int i=0;i<chosen.length;i++)chosen[i]=candidates.get(selection.at(i));
            preview.animate().scaleX(1.13f).scaleY(1.13f).translationY(dp(-20)).alpha(0).setDuration(220).start();
            panel.animate().translationX(panel.getWidth()).alpha(0).setDuration(220).withEndAction(()->{
                if(isAttachedToWindow())listener.start(chosen);
            }).start();
        });
        panel.addView(start,new LayoutParams(-1,dp(40)));
        refresh();
    }
    private LinearLayout row(Context c){
        LinearLayout r=new LinearLayout(c);r.setGravity(Gravity.CENTER);r.setLayoutDirection(LAYOUT_DIRECTION_LTR);return r;
    }
    private LayoutParams cell(){
        LayoutParams lp=new LayoutParams(0,-1,1);lp.setMargins(dp(2),dp(3),dp(2),dp(3));return lp;
    }
    private View action(CvsHudButton.Icon icon,String title,Runnable run){
        CvsHudButton b=new CvsHudButton(getContext(),icon);b.setContentDescription(text(title));
        b.setOnClickListener(v->run.run());return b;
    }
    private TextView label(String value,int sp){
        TextView t=new TextView(getContext());t.setTextColor(0xffdce9e9);t.setGravity(Gravity.CENTER);
        t.setTextSize(sp);t.setText(value);return t;
    }
    private void clearInspection(){inspectedEnemy=null;enemyPreview.clearSelection();}
    private void refresh(){
        for(int i=0;i<cards.length;i++)cards[i].bind(i,i==focused,selection.position(i)>=0);
        for(int i=0;i<slots.length;i++)slots[i].bind(i<selection.count()?selection.at(i):-1,false,false);
        if(inspectedEnemy!=null)description.setText(inspectedEnemy);
        else if(focused>=0){
            CvsRoster.Role role=candidates.get(focused).role;
            String detail=role.description();
            if(route==CvsRoute.FREEDOM_DEFENSE&&role==CvsRoster.Role.WRITER)detail+="\n"+text("fvs_writer_independent");
            if(route==CvsRoute.SAFETY_DEFENSE&&role==CvsRoster.Role.ADMIN)detail+="\n"+text("fvs_admin_cover");
            if(role==CvsRoster.Role.BLOGGER&&storyNumber>=3)detail+=" · "+text("pvs_two_bloggers");
            description.setText(text("cvs_class_"+role.name().toLowerCase(java.util.Locale.ROOT))+" · "+detail);
        }else description.setText(text("pvs_inspect_hint")+"  "+selection.count()+" / "+slots.length);
        ((ScrollView)description.getParent()).scrollTo(0,0);
        start.setEnabled(story?selection.count()>0:selection.full());start.setAlpha(start.isEnabled()?1:.5f);
    }
    private final class Card extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        int index;String price;
        CvsBattleModel.Kind kind;
        CvsRosterPicker owner(){return CvsRosterPicker.this;}
        Card(Context c,int index){
            super(c);this.index=index;setFocusable(true);
            paint.setTextAlign(Paint.Align.CENTER);paint.setColor(0xffffd477);paint.setTextSize(dp(12));
            setOnLongClickListener(v->{
                if(this.index<0)return false;
                DragShadowBuilder shadow=new DragShadowBuilder(v);
                if(android.os.Build.VERSION.SDK_INT>=24)return v.startDragAndDrop(android.content.ClipData.newPlainText("PvS",""),shadow,this,0);
                return v.startDrag(android.content.ClipData.newPlainText("PvS",""),shadow,this,0);
            });
        }
        void bind(int i,boolean highlight,boolean selected){
            index=i;setSelected(selected);
            int tint=highlight?0xff3d6159:i<0?0xff141b21:0xff283a40;
            setBackground(CvsGameUi.shape(getContext(),tint,tint,10));setAlpha(selected?.42f:1);
            if(i>=0){
                CvsRoster.Role r=candidates.get(i).role;
                kind=CvsBattleModel.Kind.valueOf(r.name());price=Integer.toString(CvsBattleModel.storyPrice(storyNumber,kind));
                setContentDescription(text("cvs_class_"+r.name().toLowerCase(java.util.Locale.ROOT))+" · "+price);
            }else setContentDescription(null);
            invalidate();
        }
        @Override protected void onDraw(Canvas c){
            if(index<0)return;
            int side=Math.min(dp(30),Math.min(getWidth()-dp(4),getHeight()-dp(18)));
            int save=c.save();c.translate((getWidth()-side)*.5f,dp(2));
            icon.draw(c,kind,side,side,candidates.get(index).role.color);c.restoreToCount(save);
            c.drawText(price,getWidth()*.5f,getHeight()-dp(4),paint);
        }
    }
    private static final class Preview extends View {
        final CvsPortraitArt art=new CvsPortraitArt();
        final CvsBoardGeometry geometry=new CvsBoardGeometry();
        final CvsBattleModel.Enemy[] enemies;
        final CvsBossState boss=new CvsBossState();
        final CvsPreviewDecor decor;
        final Paint selectionPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final java.util.function.Consumer<String> inspect;
        int selected=-1;
        Preview(Context c,CvsLevel level,CvsStoryLevel story,java.util.function.Consumer<String> inspect){
            super(c);geometry.resize(420,760);this.inspect=inspect;
            decor=new CvsPreviewDecor(story==null?"DAY":story.chapter());
            setFocusable(true);setClickable(true);setContentDescription(text("pvs_inspect_enemies"));
            java.util.EnumSet<CvsBattleModel.EnemyKind> types=level.opponents();
            types.remove(CvsBattleModel.EnemyKind.MAX);
            enemies=new CvsBattleModel.Enemy[types.size()];
            int i=0;
            for(CvsBattleModel.EnemyKind type:types){
                CvsBattleModel.Enemy e=enemies[i++]=new CvsBattleModel.Enemy();
                e.kind=type;e.hp=e.maxHp=type.hp;e.armor=type.armor;e.revealed=true;e.x=e.previousX=4;
            }
            if(level.requiresBoss){boss.start();boss.entranceAge=5;boss.finalBoss=story==CvsStoryLevel.FINAL_10;}
        }
        private float total(){return Math.max(120,((enemies.length+4)/5)*120+(boss.active?100:0));}
        private float scale(){return Math.min(getWidth()/460f,getHeight()/total());}
        private float x(int i){int count=Math.min(5,enemies.length-i/5*5);return (i%5-(count-1)*.5f)*87;}
        private float y(int i){return 105+i/5*120+(boss.active?100:0);}
        void clearSelection(){selected=-1;setContentDescription(text("pvs_inspect_enemies"));invalidate();}
        private void choose(int i){
            selected=i;
            String info=i==enemies.length?(text(boss.finalBoss?"pvs_inspect_final":"pvs_inspect_max")):
                    text("pvs_inspect_"+enemies[i].kind.name().toLowerCase(java.util.Locale.ROOT));
            setContentDescription(info);inspect.accept(info);invalidate();
        }
        @Override public boolean performClick(){
            super.performClick();
            int count=enemies.length+(boss.active?1:0);
            if(count>0)choose((selected+1)%count);
            return true;
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            if(e.getActionMasked()==android.view.MotionEvent.ACTION_DOWN)return true;
            if(e.getActionMasked()==android.view.MotionEvent.ACTION_UP){
                float scale=scale();if(scale<=0)return true;
                float px=(e.getX()-getWidth()*.5f)/scale,py=(e.getY()-(getHeight()-total()*scale)*.5f)/scale;
                if(boss.active&&py>=0&&py<100){choose(enemies.length);return true;}
                for(int i=0;i<enemies.length;i++)if(Math.abs(px-x(i))<=43.5f&&py>=y(i)-112&&py<y(i)+8){choose(i);return true;}
            }
            return true;
        }
        @Override protected void onDraw(Canvas c){
            float t=android.os.SystemClock.uptimeMillis()%120000/1000f;
            float scale=scale();if(scale<=0)return;
            decor.draw(c,getWidth(),getHeight(),t);
            int save=c.save();c.translate(getWidth()*.5f,(getHeight()-total()*scale)*.5f);c.scale(scale,scale);
            selectionPaint.setStyle(Paint.Style.FILL);selectionPaint.setColor(0x4486d7bd);
            if(selected==enemies.length&&boss.active)c.drawRoundRect(-205,2,205,98,18,18,selectionPaint);
            else if(selected>=0&&selected<enemies.length)c.drawRoundRect(x(selected)-41,y(selected)-111,x(selected)+41,y(selected)+6,16,16,selectionPaint);
            if(boss.active)art.previewBoss(c,geometry,boss,t);
            for(int i=0;i<enemies.length;i++)art.previewEnemy(c,geometry,enemies[i],x(i),y(i),t+i*.48f);
            c.restoreToCount(save);
            if(getAlpha()>0&&hasWindowFocus()&&isShown())postInvalidateDelayed(33);
        }
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)invalidate();}
    }
}
